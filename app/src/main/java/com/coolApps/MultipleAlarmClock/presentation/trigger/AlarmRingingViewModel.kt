package com.coolApps.MultipleAlarmClock.presentation.trigger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.coolApps.MultipleAlarmClock.data.mission.ItemHuntEnvironment
import com.coolApps.MultipleAlarmClock.data.mission.TypingPhraseProvider
import com.coolApps.MultipleAlarmClock.data.sensor.PushUpSensorSource
import com.coolApps.MultipleAlarmClock.data.sensor.ShakeSensorSource
import com.coolApps.MultipleAlarmClock.domain.repository.AlarmRepository
import com.coolApps.MultipleAlarmClock.receiver.AlarmSessionManager
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

internal const val MAX_MATH_INPUT_LENGTH = 6

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class AlarmRingingViewModel(
	private val alarmRepository: AlarmRepository,
	shakeSensorSource: ShakeSensorSource,
	pushUpSensorSource: PushUpSensorSource,
	typingPhraseProvider: TypingPhraseProvider,
	itemHuntEnvironment: ItemHuntEnvironment,
	private val alarmSessionManager: AlarmSessionManager,
) : ViewModel() {

	private val _uiState = MutableStateFlow<AlarmRingingUiState>(AlarmRingingUiState.Loading)
	val uiState: StateFlow<AlarmRingingUiState> = _uiState.asStateFlow()

	private val _dismissRequests = Channel<AlarmActivityIntentData>(Channel.BUFFERED)
	val dismissRequests: Flow<AlarmActivityIntentData> = _dismissRequests.receiveAsFlow()

	internal var missionRandom: Random = Random.Default

	private var loadedRingKey: Pair<Int, Long>? = null
	private var hasObservedActiveSession = false
	private var loadJob: Job? = null

	private val missionRunner = MissionSessionRunner(
		scope = viewModelScope,
		uiState = _uiState,
		shakeSensorSource = shakeSensorSource,
		pushUpSensorSource = pushUpSensorSource,
		typingPhraseProvider = typingPhraseProvider,
		itemHuntEnvironment = itemHuntEnvironment,
		onMissionCompleted = ::completeCurrentAlarm,
	)

	init {
		viewModelScope.launch {
			alarmSessionManager.activeAlarm.collect { session ->
				if (session != null) {
					hasObservedActiveSession = true
					loadSession(
						alarmId = session.intentData.alarmIdInDb,
						triggerTime = session.intentData.alarmTriggerTime,
						fallbackMessage = session.intentData.message,
					)
				} else if (hasObservedActiveSession) {
					loadJob?.cancel()
					missionRunner.cancel()
					_uiState.update { AlarmRingingUiState.Dismissed }
				}
			}
		}
	}

	fun loadAlarm(
		alarmId: Int,
		triggerTime: Long,
		fallbackMessage: String,
	) {
		if (alarmSessionManager.activeAlarm.value != null) return
		loadSession(alarmId = alarmId, triggerTime = triggerTime, fallbackMessage = fallbackMessage)
	}

	private fun loadSession(
		alarmId: Int,
		triggerTime: Long,
		fallbackMessage: String,
	) {
		val ringKey = alarmId to triggerTime
		if (loadedRingKey == ringKey) return

		loadedRingKey = ringKey
		loadJob?.cancel()
		missionRunner.cancel()
		_uiState.update { AlarmRingingUiState.Loading }

		loadJob = viewModelScope.launch {
			val alarm = if (alarmId > 0) alarmRepository.getAlarmById(alarmId) else null
			val message = alarm?.message ?: fallbackMessage
			val mission = alarm?.mission
			if (mission == null) {
				_uiState.update { state ->
					if (state is AlarmRingingUiState.Dismissed) state else AlarmRingingUiState.NormalRinging(message)
				}
			} else {
				missionRunner.start(
					mission = mission,
					message = message,
					random = missionRandom,
					itemHuntTarget = alarm.itemHuntTarget,
				)
			}
		}
	}

	fun onStopNormalAlarm() {
		if (_uiState.value is AlarmRingingUiState.NormalRinging) {
			completeCurrentAlarm()
		}
	}

	fun onMathInputChanged(rawInput: String) = missionRunner.onMathInputChanged(rawInput)

	fun onMathSubmit() = missionRunner.onMathSubmit()

	fun onTypingInputChanged(text: String) = missionRunner.onTypingInputChanged(text)

	fun onItemHuntEvent(event: ItemHuntEvent) = missionRunner.onItemHuntEvent(event)

	private fun completeCurrentAlarm() {
		loadJob?.cancel()
		missionRunner.cancel()
		val activeSession = alarmSessionManager.activeAlarm.value
		if (activeSession != null) {
			_uiState.update { AlarmRingingUiState.Loading }
			_dismissRequests.trySend(activeSession.intentData)
		} else {
			_uiState.update { AlarmRingingUiState.Dismissed }
		}
	}
}
