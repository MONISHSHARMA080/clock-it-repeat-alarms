package com.coolApps.MultipleAlarmClock.presentation.onboarding.v4

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.coolApps.MultipleAlarmClock.data.billing.EntitlementManager.RevenueCatEntitlements
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.local.RepeatDays
import com.coolApps.MultipleAlarmClock.data.paywall.OfferingState
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallEvent
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallEventHandler
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallTriggerType
import com.coolApps.MultipleAlarmClock.data.preferences.OnboardingFlow
import com.coolApps.MultipleAlarmClock.di.ApplicationContext
import com.coolApps.MultipleAlarmClock.domain.repository.AlarmRepository
import com.coolApps.MultipleAlarmClock.domain.repository.BillingRepository
import com.coolApps.MultipleAlarmClock.domain.repository.UserPreferencesRepository
import com.coolApps.MultipleAlarmClock.domain.usecase.CancelAlarmUseCase
import com.coolApps.MultipleAlarmClock.domain.usecase.RescheduleAlarmUseCase
import com.coolApps.MultipleAlarmClock.presentation.picker.AlarmEditorMode
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.logD
import com.coolApps.MultipleAlarmClock.util.onFailure
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
@Suppress("LongParameterList")
class OnboardingViewModel4(
	val analytics: Analytics,
	alarmRepository: AlarmRepository,
	private val userPreferencesRepository: UserPreferencesRepository,
	private val billingRepository: BillingRepository,
	private val paywallEventHandler: PaywallEventHandler,
	private val cancelAlarm: CancelAlarmUseCase,
	private val rescheduleAlarm: RescheduleAlarmUseCase,
	@ApplicationContext private val context: Context,
) : ViewModel() {

	private var shouldRestoreAlarmOnFinish = false

	private val _displayState = MutableStateFlow(OnboardingUiState4())

	val displayState: StateFlow<OnboardingUiState4> = combine(
		_displayState,
		alarmRepository.getAlarmsStream(),
	) { uiState, alarmList ->
		val alarm = uiState.savedAlarmId?.let { id ->
			alarmList.firstOrNull { it.id == id } ?: uiState.alarmData
		}
		val previewTimes = alarm?.alarmTimeSequence()?.toList()?.ifEmpty { listOf(alarm.startTime) }.orEmpty()
		uiState.copy(alarmData = alarm, previewAlarmTimes = previewTimes)
	}.stateIn(
		scope = viewModelScope,
		started = SharingStarted.Eagerly,
		initialValue = OnboardingUiState4(),
	)

	private val _onboardingOffering = MutableStateFlow<OfferingState>(OfferingState.Loading)
	val onboardingOffering: StateFlow<OfferingState> = _onboardingOffering.asStateFlow()

	init {
		viewModelScope.launch {
			assignOnboardingFlow()
			_onboardingOffering.value = billingRepository.getOfferingForPlacement(
				PaywallTriggerType.OnboardingEnd.placementId,
			).fold(
				onSuccess = { OfferingState.Loaded(it) },
				onError = { OfferingState.Failed },
			)
		}
	}

	private suspend fun assignOnboardingFlow() {
		val stored = userPreferencesRepository.getSettings().onboardingFlow
		if (
			stored == OnboardingFlow.ONBOARDING_FLOW_UNSPECIFIED ||
			stored == OnboardingFlow.UNRECOGNIZED
		) {
			return
		}
		logD("[OnboardingViewModel4] onboarding flow: assigned $stored")
		_displayState.update { it.copy(onboardingFlow = stored) }
	}

	fun onStrugglesSelected(struggles: Set<String>) {
		val primary = OnboardingStruggle.resolvePrimary(struggles)
		_displayState.update {
			it.copy(selectedStruggles = struggles, primaryStruggle = primary)
		}
	}

	fun onProfileSelected(profile: String?) {
		_displayState.update { it.copy(selectedProfile = profile) }
	}

	fun onWakeUpTimeChanged(hour: Int, minute: Int) {
		_displayState.update { it.copy(wakeUpHour = hour, wakeUpMinute = minute) }
	}

	fun onAlarmSaved(alarm: AlarmData) {
		_displayState.update { it.copy(savedAlarmId = alarm.id, alarmData = alarm) }
	}

	fun resolveEditorMode(): AlarmEditorMode {
		val saved = displayState.value.alarmData
		return if (saved != null) AlarmEditorMode.Edit(saved) else AlarmEditorMode.Create(buildPresetAlarm())
	}

	private fun buildPresetAlarm(): AlarmData {
		val state = _displayState.value
		val defaultMessage = context.getString(state.primaryStruggle.toPersonalization().defaultAlarmMessageRes)
		val minSpan = state.defaultFrequencyMin.toInt().coerceAtLeast(1)
		val maxEndMin = 23 * 60 + 59
		val rawStartMin = state.wakeUpHour * 60 + state.wakeUpMinute
		val startTotalMin = rawStartMin.coerceAtMost(maxEndMin - minSpan)
		val endTotalMin = (startTotalMin + state.defaultWindowMinutes).coerceAtMost(maxEndMin)

		val isWeeklyRepeatPremium = analytics.featureFlagsData.value?.isWeeklyRepeatPremium == true
		val presetRepeatDays = if (isWeeklyRepeatPremium) null else RepeatDays.of(DEFAULT_WEEKDAY_REPEAT)

		val zoneId = ZoneId.systemDefault()
		val today = LocalDate.now(zoneId)
		val targetDate = presetRepeatDays?.nextRepeatDate(today) ?: today
		val startMillis = targetDate.atTime(LocalTime.of(startTotalMin / 60, startTotalMin % 60))
			.atZone(zoneId)
			.toInstant()
			.toEpochMilli()
		val endMillis = targetDate.atTime(LocalTime.of(endTotalMin / 60, endTotalMin % 60))
			.atZone(zoneId)
			.toInstant()
			.toEpochMilli()

		val rolled = AlarmData(
			startTime = startMillis,
			endTime = endMillis,
			message = defaultMessage,
			frequencyInMin = state.defaultFrequencyMin,
			sound = null,
			isReadyToUse = true,
			repeatDays = presetRepeatDays,
		).rollOverIfTimeIntervalPassed()

		if (rolled.getNextAlarmTriggerTime() != null) return rolled

		val tomorrowStart = Instant.ofEpochMilli(rolled.startTime).atZone(zoneId).plusDays(1).toInstant().toEpochMilli()
		val tomorrowEnd = Instant.ofEpochMilli(rolled.endTime).atZone(zoneId).plusDays(1).toInstant().toEpochMilli()
		return rolled.copy(startTime = tomorrowStart, endTime = tomorrowEnd)
	}

	fun onNextClicked(currentStep: Onboarding4Route): Onboarding4Route? {
		val currentState = _displayState.value
		val stepProps = buildMap<String, Any> {
			put("step", currentStep.stepName)
			put(KEY_ONBOARDING_FLOW, currentState.onboardingFlow.name)
			put("has_alarm", displayState.value.alarmData != null)
			currentState.primaryStruggle?.let { put(KEY_PRIMARY_STRUGGLE, it.analyticsKey) }
		}
		analytics.captureEvent("onboarding_next_clicked", stepProps)

		when (currentStep) {
			Onboarding4Route.UserStruggles -> {
				if (currentState.selectedStruggles.isNotEmpty()) {
					val props = buildMap<String, Any> {
						put(KEY_STRUGGLES, currentState.selectedStruggles.toList())
						currentState.primaryStruggle?.let { put(KEY_PRIMARY_STRUGGLE, it.analyticsKey) }
					}
					analytics.captureEvent(event = "onboarding_struggles_submitted", properties = props, userProperties = props)
				}
			}
			Onboarding4Route.UserProfile -> {
				currentState.selectedProfile?.let { profile ->
					val props = mapOf(KEY_PROFILE to profile)
					analytics.captureEvent(event = "onboarding_profile_submitted", properties = props, userProperties = props)
				}
			}
			Onboarding4Route.WakeUpTime -> {
				val props = buildMap<String, Any> {
					put("hour", currentState.wakeUpHour)
					put("minute", currentState.wakeUpMinute)
					currentState.primaryStruggle?.let { put(KEY_PRIMARY_STRUGGLE, it.analyticsKey) }
				}
				val wakeUpUserProps = mapOf(KEY_WAKEUP_HOUR to currentState.wakeUpHour, KEY_WAKEUP_MINUTE to currentState.wakeUpMinute)
				analytics.captureEvent(event = "onboarding_wakeup_time_submitted", properties = props, userProperties = wakeUpUserProps)
			}
			Onboarding4Route.Problem,
			Onboarding4Route.Problem3,
			Onboarding4Route.CreateFirstAlarm,
			Onboarding4Route.AlarmPreview,
			Onboarding4Route.PrePaywall,
			Onboarding4Route.OnboardingPaywall -> Unit
		}

		val isHardPaywallEnabled = analytics.featureFlagsData.value?.isHardPaywallEnabled == true
		return when (currentStep) {
			Onboarding4Route.Problem,
			Onboarding4Route.Problem3 -> Onboarding4Route.UserStruggles
			Onboarding4Route.UserStruggles -> Onboarding4Route.UserProfile
			Onboarding4Route.UserProfile -> Onboarding4Route.WakeUpTime
			Onboarding4Route.WakeUpTime -> Onboarding4Route.CreateFirstAlarm
			Onboarding4Route.CreateFirstAlarm -> Onboarding4Route.AlarmPreview
			Onboarding4Route.AlarmPreview -> if (isHardPaywallEnabled) Onboarding4Route.PrePaywall else Onboarding4Route.OnboardingPaywall
			Onboarding4Route.PrePaywall -> Onboarding4Route.OnboardingPaywall
			Onboarding4Route.OnboardingPaywall -> null
		}
	}

	fun onPreviousClicked(currentStep: Onboarding4Route) {
		analytics.captureEvent("onboarding_previous_clicked", mapOf("step" to currentStep.stepName))
	}

	fun onPaywallEvent(event: PaywallEvent) {
		val isHardPaywall = analytics.featureFlagsData.value?.isHardPaywallEnabled == true
		val hasUnlockedPremium = when (event) {
			is PaywallEvent.PurchaseCompleted -> true
			is PaywallEvent.RestoreCompleted ->
				event.customerInfo.entitlements[RevenueCatEntitlements.PREMIUM]?.isActive == true
			is PaywallEvent.PurchaseStarted,
			PaywallEvent.PurchaseCancelled,
			is PaywallEvent.PurchaseError,
			PaywallEvent.RestoreStarted,
			is PaywallEvent.RestoreError -> false
		}
		if (isHardPaywall && hasUnlockedPremium) {
			shouldRestoreAlarmOnFinish = true
		}
		paywallEventHandler.handle(event)
	}

	fun stopAlarm(alarmData: AlarmData) {
		viewModelScope.launch {
			cancelAlarm(alarmData).onFailure { error ->
				logD("[OnboardingViewModel4] Failed to cancel alarm ${alarmData.id}: $error")
			}
		}
	}

	fun finishedOnboarding() {
		val currentState = _displayState.value
		val savedAlarm = displayState.value.alarmData
		val finishedProps = buildMap<String, Any> {
			put(KEY_ONBOARDING_FLOW, currentState.onboardingFlow.name)
			put("has_alarm", savedAlarm != null)
			put("has_repeat_days", savedAlarm?.repeatDays != null)
			put("repeat_days_count", savedAlarm?.repeatDays?.toSet()?.size ?: 0)
			currentState.primaryStruggle?.let { put(KEY_PRIMARY_STRUGGLE, it.analyticsKey) }
			currentState.selectedProfile?.let { put(KEY_PROFILE, it) }
		}
		val finishedUserProps = buildMap<String, Any> {
			put(KEY_ONBOARDING_FLOW, currentState.onboardingFlow.name)
			put(KEY_ONBOARDING_COMPLETED, true)
			if (currentState.selectedStruggles.isNotEmpty()) {
				put(KEY_STRUGGLES, currentState.selectedStruggles.toList())
			}
			currentState.primaryStruggle?.let { put(KEY_PRIMARY_STRUGGLE, it.analyticsKey) }
			currentState.selectedProfile?.let { put(KEY_PROFILE, it) }
			put(KEY_WAKEUP_HOUR, currentState.wakeUpHour)
			put(KEY_WAKEUP_MINUTE, currentState.wakeUpMinute)
		}
		analytics.captureEvent(
			event = "onboarding_finished",
			properties = finishedProps,
			userProperties = finishedUserProps,
		)
		val alarmToRestore = if (shouldRestoreAlarmOnFinish) savedAlarm else null
		viewModelScope.launch {
			if (alarmToRestore != null) {
				rescheduleAlarm(alarmToRestore).onFailure { error ->
					logD("[OnboardingViewModel4] Failed to reschedule alarm ${alarmToRestore.id}: $error")
				}
			}
			userPreferencesRepository.markOnboardingFinished(System.currentTimeMillis())
		}
	}

	private companion object {
		const val KEY_PRIMARY_STRUGGLE = "primary_struggle"
		const val KEY_STRUGGLES = "struggles"
		const val KEY_PROFILE = "profile"
		const val KEY_WAKEUP_HOUR = "wakeup_hour"
		const val KEY_WAKEUP_MINUTE = "wakeup_minute"
		const val KEY_ONBOARDING_FLOW = "onboarding_flow"
		const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"

		val DEFAULT_WEEKDAY_REPEAT: Set<DayOfWeek> = setOf(
			DayOfWeek.MONDAY,
			DayOfWeek.TUESDAY,
			DayOfWeek.WEDNESDAY,
			DayOfWeek.THURSDAY,
			DayOfWeek.FRIDAY,
		)
	}
}
