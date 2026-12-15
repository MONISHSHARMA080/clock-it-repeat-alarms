package com.coolApps.MultipleAlarmClock.presentation.picker

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.coolApps.MultipleAlarmClock.ErrorHandling.ErrorHandler
import com.coolApps.MultipleAlarmClock.data.ads.AdManager
import com.coolApps.MultipleAlarmClock.data.ads.BannerAdEvent
import com.coolApps.MultipleAlarmClock.data.ads.BannerPlacement
import com.coolApps.MultipleAlarmClock.data.billing.EntitlementManager
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.local.AlarmDataValidationResult
import com.coolApps.MultipleAlarmClock.data.local.RepeatDays
import com.coolApps.MultipleAlarmClock.data.mission.ItemHuntEnvironment
import com.coolApps.MultipleAlarmClock.data.model.AlarmSound
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallTriggerType
import com.coolApps.MultipleAlarmClock.data.repository.AlarmSoundRepository
import com.coolApps.MultipleAlarmClock.di.ApplicationContext
import com.coolApps.MultipleAlarmClock.domain.mission.HuntItem
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType
import com.coolApps.MultipleAlarmClock.domain.mission.requiresCamera
import com.coolApps.MultipleAlarmClock.domain.mission.forMission
import com.coolApps.MultipleAlarmClock.domain.usecase.DeleteAlarmUseCase
import com.coolApps.MultipleAlarmClock.domain.usecase.StartAlarmSeriesUseCase
import com.coolApps.MultipleAlarmClock.util.logD
import com.coolApps.MultipleAlarmClock.presentation.util.Permissions.PermissionUtils
import com.coolApps.MultipleAlarmClock.receiver.PlayAlarm
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.FeatureFlagsData
import com.coolApps.MultipleAlarmClock.util.Result
import com.coolApps.MultipleAlarmClock.util.isMissionPremium
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

@AssistedInject
class AlarmPickerViewModel(
	private val analytics: Analytics,
	private val startAlarmSeries: StartAlarmSeriesUseCase,
	private val deleteAlarm: DeleteAlarmUseCase,
	private val entitlementManager: EntitlementManager,
	private val adManager: AdManager,
	private val errorHandler: ErrorHandler,
	private val alarmSoundRepository: AlarmSoundRepository,
	private val playAlarm: PlayAlarm,
	private val itemHuntEnvironment: ItemHuntEnvironment,
	@ApplicationContext private val context: Context,
	@Assisted private val mode: AlarmEditorMode,
) : ViewModel() {

	@AssistedFactory
	@ManualViewModelAssistedFactoryKey
	@ContributesIntoMap(AppScope::class)
	fun interface Factory : ManualViewModelAssistedFactory {
		fun create(mode: AlarmEditorMode): AlarmPickerViewModel
	}

	private val initialAlarmData = when (mode) {
		is AlarmEditorMode.Create -> createDefaultAlarm(mode.preset)
		is AlarmEditorMode.Edit -> mode.alarm
	}

	private val _uiState = MutableStateFlow(
		AlarmPickerUiState(
			alarmData = initialAlarmData,
			initialAlarm = (mode as? AlarmEditorMode.Edit)?.alarm,
			areAllPermissionsGranted = PermissionUtils.allRequiredPermissionsGranted(
				context = context,
				includeCamera = initialAlarmData.mission.requiresCamera(),
			),
		),
	)
	val uiState: StateFlow<AlarmPickerUiState> = _uiState.asStateFlow()

	val listOfAlarms: StateFlow<List<AlarmSound>> = alarmSoundRepository
		.getAlarmSoundsStream()
		.stateIn(
			scope = viewModelScope,
			started = SharingStarted.Eagerly,
			initialValue = emptyList(),
		)

	private val _previewingSound = MutableStateFlow<AlarmSound?>(null)
	val previewingSound = _previewingSound.asStateFlow()

	private val _previewingRandom = MutableStateFlow(false)
	val previewingRandom = _previewingRandom.asStateFlow()

	private val _selectedAlarmSound = MutableStateFlow<AlarmSound?>(null)
	val selectedAlarmSound = _selectedAlarmSound.asStateFlow()

	val isPremium: StateFlow<Boolean> = entitlementManager.isPremium
	val lockedMissions: StateFlow<Set<MissionType>> = combine(
		isPremium,
		analytics.featureFlagsData,
		::computeLockedMissions,
	).stateIn(
		scope = viewModelScope,
		started = SharingStarted.Eagerly,
		initialValue = computeLockedMissions(isPremium.value, analytics.featureFlagsData.value),
	)
	val shouldShowInterstitialAds: StateFlow<Boolean> = adManager.shouldShowInterstitialAds
	val shouldShowBannerAds: StateFlow<Boolean> = adManager.shouldShowBannerAds

	init {
		_uiState.value.alarmData.sound?.let { initialSoundUri ->
			viewModelScope.launch {
				_selectedAlarmSound.value = alarmSoundRepository.resolveSound(initialSoundUri)
			}
		}
		observePremiumAccess()
	}

	fun consumePaywallTrigger() {
		_uiState.update { it.copy(paywallTriggerType = null) }
	}

	fun onSetAlarmClicked() {
		val current = _uiState.value
		if (current.isLoading) return
		analytics.captureEvent("set alarm clicked", mapOf("Ui state" to current.toString()))

		val alarmToUse = current.alarmData.rollOverIfTimeIntervalPassed()
		val validationResult = alarmToUse.validate()

		_uiState.update { it.copy(alarmData = alarmToUse, validationResult = validationResult) }
		logD("[AlarmPickerViewModel] validation=$validationResult, allPermissions=${current.areAllPermissionsGranted}")

		if (validationResult !is AlarmDataValidationResult.Success) {
			captureUiStateAndSendAnalytics(_uiState.value)
			return
		}
		val isCameraRequired = alarmToUse.mission.requiresCamera()
		if (!PermissionUtils.allRequiredPermissionsGranted(context, includeCamera = isCameraRequired)) {
			val missing = PermissionUtils.getRequiredPermissionSteps(context, includeCamera = isCameraRequired)
			_uiState.update { it.copy(showPermissionDialog = true, missingSteps = missing) }
			captureUiStateAndSendAnalytics(_uiState.value)
			return
		}

		_uiState.update { it.copy(isLoading = true) }
		viewModelScope.launch {
			try {
				val savedAlarm = setNewOrUpdateAlarm(alarmToUse, current.initialAlarm)
				if (savedAlarm != null) {
					_uiState.update { state ->
						state.copy(
							alarmData = savedAlarm,
							initialAlarm = savedAlarm,
							completedAction = AlarmCompletionAction.Saved(savedAlarm),
						)
					}
				}
				captureUiStateAndSendAnalytics(_uiState.value)
			} finally {
				_uiState.update { it.copy(isLoading = false) }
			}
		}
	}

	fun preloadSetAlarmAd() {
		adManager.preloadSetAlarmInterstitial()
	}

	fun showSetAlarmAd(activity: Activity?, onFinished: () -> Unit) {
		adManager.showSetAlarmInterstitial(activity, onFinished)
	}

	fun consumeAlarmOperationCompleted() {
		_uiState.update { it.copy(completedAction = null) }
	}

	fun consumeSoundSelectionCompleted() {
		_uiState.update { it.copy(soundSelectionCompletedGoBack = false) }
	}

	fun consumeMissionSelectionCompleted() {
		_uiState.update { it.copy(isMissionSelectionCompleted = false) }
	}

	fun previewSound(sound: AlarmSound?) {
		val soundToPlay = sound ?: listOfAlarms.value.randomOrNull() ?: return
		val sameItemTapped = (sound == null && _previewingRandom.value) ||
			(sound != null && _previewingSound.value?.soundUri == sound.soundUri)

		if (sameItemTapped) {
			stopPreview()
			return
		}

		stopPreview()
		playAlarm.play(soundToPlay.soundUri)
		_previewingSound.value = soundToPlay
		_previewingRandom.value = (sound == null)
	}

	fun stopPreview() {
		playAlarm.stop()
		_previewingSound.value = null
		_previewingRandom.value = false
	}

	fun captureUiStateAndSendAnalytics(state: AlarmPickerUiState) {
		val isNotificationsEnabled = ContextCompat.checkSelfPermission(
			context,
			Manifest.permission.POST_NOTIFICATIONS,
		) == PackageManager.PERMISSION_GRANTED
		captureEvent(
			"alarmPickerUi_state_change",
			mapOf(
				"are all permission granted" to state.areAllPermissionsGranted,
				"validation error message" to state.validationResult.toString(),
				"ui_state" to uiState.value.toString(),
				"did user choose random alarmSound" to (state.alarmData.sound == null),
				"notification permission granted" to isNotificationsEnabled,
			),
		)
	}

	private fun updateAlarmData(transform: (AlarmData) -> AlarmData) {
		val zone = ZoneId.systemDefault()
		_uiState.update { state ->
			val finalAlarm = transform(state.alarmData).normalizeAlarmData(zone)
			state.copy(
				alarmData = finalAlarm,
				validationResult = finalAlarm.validate(),
			)
		}
	}

	private fun AlarmData.normalizeAlarmData(zone: ZoneId): AlarmData {
		val corrected = rollOverIfTimeIntervalPassed()
		return corrected.copy(
			startTime = corrected.startTime.truncatedToMinute(zone),
			endTime = corrected.endTime.truncatedToMinute(zone),
		)
	}

	fun updateStartTime(hour: Int, minute: Int) {
		val zone = ZoneId.systemDefault()
		updateAlarmData { alarm ->
			val newStart = alarm.startTime.withLocalTime(hour, minute, zone)
			val adjustedEnd = if (newStart >= alarm.endTime) {
				shiftEndTimeAfterStart(
					previousStartMs = alarm.startTime,
					previousEndMs = alarm.endTime,
					newStartMs = newStart,
					zone = zone,
				)
			} else {
				alarm.endTime
			}
			alarm.copy(startTime = newStart, endTime = adjustedEnd)
		}
		captureUiStateAndSendAnalytics(_uiState.value)
	}

	fun updateEndTime(hour: Int, minute: Int) {
		val zone = ZoneId.systemDefault()
		updateAlarmData { alarm ->
			alarm.copy(endTime = alarm.endTime.withLocalTime(hour, minute, zone))
		}
		captureUiStateAndSendAnalytics(_uiState.value)
	}

	fun onAlarmSoundSelected(sound: AlarmSound?) {
		val isSoundPickerPremium = analytics.featureFlagsData.value?.isSoundPickerPremium ?: true
		if (isSoundPickerPremium && !isPremium.value && sound != null) {
			_uiState.update { state ->
				state.copy(
					paywallTriggerType = PaywallTriggerType.PremiumFeature,
					pendingPremiumAction = PendingPremiumAction.Sound(sound),
				)
			}
			return
		}

		_selectedAlarmSound.value = sound
		_uiState.update { state ->
			state.copy(
				alarmData = state.alarmData.copy(sound = sound?.soundUri?.toString()),
				soundSelectionCompletedGoBack = true,
			)
		}
		captureUiStateAndSendAnalytics(_uiState.value)
	}

	private fun createDefaultAlarm(alarm: AlarmData?): AlarmData {
		if (alarm != null) return alarm

		val zone = ZoneId.systemDefault()
		val now = ZonedDateTime.now(zone)
		val startTime = now.plusMinutes(1).truncatedTo(ChronoUnit.MINUTES)
		val endOfDay = now.with(LocalTime.of(23, 59)).truncatedTo(ChronoUnit.MINUTES)
		val durationMin = 45L

		val (selectedStart, selectedEnd) = if (!startTime.isBefore(endOfDay)) {
			val start = now.toLocalDate().plusDays(1).atStartOfDay(zone)
			start to start.plusMinutes(durationMin)
		} else {
			val requestedEnd = startTime.plusMinutes(durationMin)
			startTime to if (requestedEnd.isAfter(endOfDay)) endOfDay else requestedEnd
		}

		return AlarmData(
			startTime = selectedStart.toInstant().toEpochMilli(),
			endTime = selectedEnd.toInstant().toEpochMilli(),
			message = "",
			frequencyInMin = 5,
			sound = null,
			isReadyToUse = true,
		)
	}

	fun checkPermissions() {
		val isCameraRequired = _uiState.value.alarmData.mission.requiresCamera()
		val isAllGranted = PermissionUtils.allRequiredPermissionsGranted(context, includeCamera = isCameraRequired)
		_uiState.update { it.copy(areAllPermissionsGranted = isAllGranted) }
		captureUiStateAndSendAnalytics(_uiState.value)
	}

	fun dismissPermissionDialog() {
		_uiState.update { it.copy(showPermissionDialog = false) }
		captureUiStateAndSendAnalytics(_uiState.value)
		checkPermissions()
	}

	fun onAllCriticalPermissionsGranted() {
		_uiState.update { it.copy(showPermissionDialog = false) }
		checkPermissions()
		onSetAlarmClicked()
	}

	fun onDeleteClicked() {
		val alarmData: AlarmData = uiState.value.initialAlarm ?: return
		viewModelScope.launch {
			deleteAlarm(alarmData).fold(
				onSuccess = {
					analytics.captureEvent("alarm successfully deleted", mapOf("alarmId" to alarmData.id))
					_uiState.update { state -> state.copy(completedAction = AlarmCompletionAction.Deleted) }
					captureUiStateAndSendAnalytics(_uiState.value)
				},
				onError = { error ->
					logD("[AlarmPickerViewModel] error deleting alarm: ${error.internalErrorMessage}")
					errorHandler.handleError(Result.Failure(error))
				},
			)
		}
	}

	fun updateDate(targetDate: LocalDate) {
		updateAlarmData { alarm ->
			alarm.withLocalDate(targetDate).copy(repeatDays = null)
		}
		captureUiStateAndSendAnalytics(_uiState.value)
	}

	fun updateFrequency(newFreq: Long) {
		updateAlarmData { alarm -> alarm.copy(frequencyInMin = newFreq) }
	}

	fun updateRingDuration(newDuration: Long) {
		val isSnoozePremium = analytics.featureFlagsData.value?.isSnoozePremium ?: false
		if (isSnoozePremium && !isPremium.value) {
			_uiState.update { state ->
				state.copy(
					paywallTriggerType = PaywallTriggerType.PremiumFeature,
					pendingPremiumAction = PendingPremiumAction.RingDuration(newDuration),
				)
			}
			return
		}
		updateAlarmData { alarm -> alarm.copy(ringDurationInMin = newDuration) }
	}

	fun updateMessage(newMessage: String) {
		_uiState.update { it.copy(alarmData = it.alarmData.copy(message = newMessage)) }
	}

	fun onMissionSelected(
		mission: MissionType?,
		itemHuntTarget: HuntItem? = null,
	) {
		val normalizedTarget = itemHuntTarget.forMission(mission)
		if (mission != null && !isPremium.value &&
			analytics.featureFlagsData.value?.isMissionPremium(mission) == true
		) {
			_uiState.update { state ->
				state.copy(
					paywallTriggerType = PaywallTriggerType.PremiumFeature,
					pendingPremiumAction = PendingPremiumAction.Mission(
						mission = mission,
						itemHuntTarget = normalizedTarget,
					),
				)
			}
			return
		}
		applyMissionSelection(mission = mission, itemHuntTarget = normalizedTarget)
	}

	private fun applyMissionSelection(
		mission: MissionType?,
		itemHuntTarget: HuntItem? = null,
	) {
		if (mission == MissionType.ITEM_HUNT || mission == MissionType.RANDOM) {
			itemHuntEnvironment.prepareModel()
		}
		_uiState.update { state ->
			state.copy(
				alarmData = state.alarmData.copy(
					mission = mission,
					itemHuntTarget = itemHuntTarget.forMission(mission),
				),
				pendingPremiumAction = state.pendingPremiumAction.takeUnless { it is PendingPremiumAction.Mission },
				isMissionSelectionCompleted = true,
				areAllPermissionsGranted = PermissionUtils.allRequiredPermissionsGranted(
					context = context,
					includeCamera = mission.requiresCamera(),
				),
			)
		}
	}

	fun clearPendingMission() {
		_uiState.update { state ->
			if (state.pendingPremiumAction is PendingPremiumAction.Mission) {
				state.copy(pendingPremiumAction = null)
			} else {
				state
			}
		}
	}

	private fun computeLockedMissions(isPremium: Boolean, flags: FeatureFlagsData?): Set<MissionType> =
		if (isPremium || flags == null) emptySet() else MissionType.entries.filter(flags::isMissionPremium).toSet()

	fun updateAlarmVolume(alarmVolume: Float?) {
		val isCustomAlarmVolumePremium = analytics.featureFlagsData.value?.isCustomAlarmVolumePremium ?: true
		if (alarmVolume == null || !isCustomAlarmVolumePremium || isPremium.value) {
			_uiState.update {
				it.copy(alarmData = it.alarmData.copy(alarmVolume = alarmVolume?.coerceIn(0f, 1f)))
			}
		} else {
			_uiState.update { it.copy(paywallTriggerType = PaywallTriggerType.PremiumFeature) }
		}
	}

	fun onBannerAdEvent(placement: BannerPlacement, event: BannerAdEvent) {
		adManager.trackBannerEvent(placement = placement, event = event)
	}

	fun captureEvent(name: String, properties: Map<String, Any>) {
		analytics.captureEvent(name, properties)
	}

	fun screen(screenName: String, properties: Map<String, Any>? = null) {
		analytics.screen(screenName, properties)
	}

	private suspend fun setNewOrUpdateAlarm(newAlarmData: AlarmData, oldAlarm: AlarmData?): AlarmData? {
		val alarmScheduledResult = startAlarmSeries(newAlarmData.copy(id = oldAlarm?.id ?: newAlarmData.id))
		return alarmScheduledResult.fold(
			onSuccess = { savedAlarm ->
				val eventText = if (oldAlarm != null) "alarm_edited" else "new_alarm_set"
				analytics.captureEvent(
					eventText,
					mapOf(
						"alarmData" to savedAlarm.toString(),
						"oldAlarm" to oldAlarm.toString(),
					),
				)
				savedAlarm
			},
			onError = { error ->
				errorHandler.handleError(Result.Failure(error))
				logD("[AlarmPickerViewModel] error saving alarm: ${error.internalErrorMessage}")
				null
			},
		)
	}

	fun onRepeatDayClicked(day: DayOfWeek) {
		val isWeeklyRepeatPremium = analytics.featureFlagsData.value?.isWeeklyRepeatPremium ?: true
		if (!isWeeklyRepeatPremium || isPremium.value) {
			toggleRepeatDay(day)
		} else {
			_uiState.update { state ->
				state.copy(
					paywallTriggerType = PaywallTriggerType.PremiumFeature,
					pendingPremiumAction = PendingPremiumAction.RepeatDay(day),
				)
			}
		}
	}

	fun toggleRepeatDay(day: DayOfWeek) {
		updateAlarmData { current -> toggleRepeatDayData(current, day) }
		captureUiStateAndSendAnalytics(_uiState.value)
	}

	private fun toggleRepeatDayData(current: AlarmData, day: DayOfWeek): AlarmData {
		val currentSet = current.repeatDays?.toSet().orEmpty()
		val newSet = if (day in currentSet) currentSet - day else currentSet + day
		val newRepeatDays = RepeatDays.of(newSet)
		val targetDate = newRepeatDays?.nextRepeatDate(LocalDate.now()) ?: LocalDate.now()
		return current.withLocalDate(targetDate).copy(repeatDays = newRepeatDays)
	}

	private fun observePremiumAccess() {
		viewModelScope.launch {
			entitlementManager.isPremium.collect { isPremium ->
				if (isPremium) {
					applyPendingPremiumActions()
				}
			}
		}
	}

	private fun applyPendingPremiumActions() {
		val zone = ZoneId.systemDefault()
		val previous = _uiState.getAndUpdate { state ->
			val action = state.pendingPremiumAction ?: return@getAndUpdate state
			applyPendingActionToState(state, action, zone)
		}
		when (val action = previous.pendingPremiumAction) {
			is PendingPremiumAction.RepeatDay -> captureUiStateAndSendAnalytics(_uiState.value)
			is PendingPremiumAction.Sound -> _selectedAlarmSound.value = action.sound
			is PendingPremiumAction.Mission -> {
				if (action.mission == MissionType.ITEM_HUNT || action.mission == MissionType.RANDOM) {
					itemHuntEnvironment.prepareModel()
				}
			}
			is PendingPremiumAction.RingDuration, null -> Unit
		}
	}

	private fun applyPendingActionToState(
		state: AlarmPickerUiState,
		action: PendingPremiumAction,
		zone: ZoneId,
	): AlarmPickerUiState {
		val cleared = state.copy(paywallTriggerType = null, pendingPremiumAction = null)
		return when (action) {
			is PendingPremiumAction.RepeatDay -> {
				val updated = toggleRepeatDayData(state.alarmData, action.day).normalizeAlarmData(zone)
				cleared.copy(alarmData = updated, validationResult = updated.validate())
			}
			is PendingPremiumAction.RingDuration -> {
				val updated = state.alarmData.copy(ringDurationInMin = action.durationInMin).normalizeAlarmData(zone)
				cleared.copy(alarmData = updated, validationResult = updated.validate())
			}
			is PendingPremiumAction.Sound -> cleared.copy(
				alarmData = state.alarmData.copy(sound = action.sound.soundUri.toString()),
				soundSelectionCompletedGoBack = true,
			)
			is PendingPremiumAction.Mission -> {
				val corrected = state.alarmData.copy(
					mission = action.mission,
					itemHuntTarget = action.itemHuntTarget.forMission(action.mission),
				)
				cleared.copy(
					alarmData = corrected,
					isMissionSelectionCompleted = true,
					areAllPermissionsGranted = PermissionUtils.allRequiredPermissionsGranted(
						context = context,
						includeCamera = corrected.mission.requiresCamera(),
					),
				)
			}
		}
	}

	override fun onCleared() {
		super.onCleared()
		stopPreview()
		playAlarm.destroy()
	}

	private fun Long.truncatedToMinute(zone: ZoneId): Long =
		Instant.ofEpochMilli(this).atZone(zone).truncatedTo(ChronoUnit.MINUTES).toInstant().toEpochMilli()

	private fun Long.withLocalTime(hour: Int, minute: Int, zone: ZoneId): Long =
		Instant.ofEpochMilli(this)
			.atZone(zone)
			.with(LocalTime.of(hour, minute))
			.truncatedTo(ChronoUnit.MINUTES)
			.toInstant()
			.toEpochMilli()

	private fun shiftEndTimeAfterStart(
		previousStartMs: Long,
		previousEndMs: Long,
		newStartMs: Long,
		zone: ZoneId,
	): Long {
		val priorDurationMs = (previousEndMs - previousStartMs).takeIf { it > 0L } ?: DEFAULT_AUTO_SHIFT_MS
		val endOfDayMs = Instant.ofEpochMilli(newStartMs)
			.atZone(zone)
			.with(LocalTime.of(END_OF_DAY_HOUR, END_OF_DAY_MINUTE))
			.truncatedTo(ChronoUnit.MINUTES)
			.toInstant()
			.toEpochMilli()
		return (newStartMs + priorDurationMs).coerceAtMost(endOfDayMs)
	}

	private companion object {
		const val DEFAULT_AUTO_SHIFT_MS = 45L * 60_000L
		const val END_OF_DAY_HOUR = 23
		const val END_OF_DAY_MINUTE = 59
	}
}
