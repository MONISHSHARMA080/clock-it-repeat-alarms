package com.coolApps.MultipleAlarmClock.presentation.trigger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.coolApps.MultipleAlarmClock.data.mission.TypingPhraseProvider
import com.coolApps.MultipleAlarmClock.data.sensor.ShakeSensorSource
import com.coolApps.MultipleAlarmClock.domain.mission.ActiveMission
import com.coolApps.MultipleAlarmClock.domain.mission.DEFAULT_MATH_PROBLEMS
import com.coolApps.MultipleAlarmClock.domain.mission.DEFAULT_SHAKES
import com.coolApps.MultipleAlarmClock.domain.mission.DEFAULT_TYPING_PHRASES
import com.coolApps.MultipleAlarmClock.domain.mission.MathProblem
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType
import com.coolApps.MultipleAlarmClock.domain.mission.ShakeDetector
import com.coolApps.MultipleAlarmClock.domain.mission.generateMathProblems
import com.coolApps.MultipleAlarmClock.domain.mission.isTypingMatch
import com.coolApps.MultipleAlarmClock.domain.mission.resolveForRing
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
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

internal const val MAX_MATH_INPUT_LENGTH = 6
private const val MAX_TYPING_OVERFLOW = 12

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class AlarmRingingViewModel(
	private val alarmRepository: AlarmRepository,
	private val shakeSensorSource: ShakeSensorSource,
	private val typingPhraseProvider: TypingPhraseProvider,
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
	private var shakeJob: Job? = null
	private var mathProblems: List<MathProblem> = emptyList()
	private var typingPhrases: List<String> = emptyList()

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
					shakeJob?.cancel()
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
		shakeJob?.cancel()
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
				startActiveMission(
					mission = mission.resolveForRing(random = missionRandom),
					message = message,
					allowRandomFallback = mission == MissionType.RANDOM,
				)
			}
		}
	}

	private fun startActiveMission(
		mission: ActiveMission,
		message: String,
		allowRandomFallback: Boolean,
	) {
		if (mission == ActiveMission.SHAKE) {
			startShakeMission(message = message, allowRandomFallback = allowRandomFallback)
			return
		}
		val initialState = when (mission) {
			ActiveMission.MATH -> {
				mathProblems = generateMathProblems(DEFAULT_MATH_PROBLEMS)
				AlarmRingingUiState.MathMission(
					message = message,
					currentProblemIndex = 0,
					totalProblems = mathProblems.size,
					expression = mathProblems.first().expression,
				)
			}
			ActiveMission.TYPING -> {
				typingPhrases = typingPhraseProvider.phrases().shuffled(missionRandom).take(DEFAULT_TYPING_PHRASES)
				typingPhrases.firstOrNull()?.let { firstPhrase ->
					AlarmRingingUiState.TypingMission(
						message = message,
						currentPhraseIndex = 0,
						totalPhrases = typingPhrases.size,
						targetPhrase = firstPhrase,
					)
				} ?: AlarmRingingUiState.NormalRinging(message)
			}
			ActiveMission.SHAKE -> AlarmRingingUiState.NormalRinging(message)
		}
		_uiState.update { state ->
			if (state is AlarmRingingUiState.Dismissed) state else initialState
		}
	}

	fun onStopNormalAlarm() {
		if (_uiState.value is AlarmRingingUiState.NormalRinging) {
			completeCurrentAlarm()
		}
	}

	fun onMathInputChanged(rawInput: String) {
		val sanitized = rawInput.filter(Char::isDigit).take(MAX_MATH_INPUT_LENGTH)
		_uiState.update { state ->
			if (state !is AlarmRingingUiState.MathMission || sanitized == state.input) {
				state
			} else {
				state.copy(input = sanitized, isWrongAnswer = false)
			}
		}
	}

	fun onMathSubmit() {
		var shouldComplete = false
		_uiState.update { state ->
			if (state !is AlarmRingingUiState.MathMission || state.input.isEmpty()) {
				return@update state
			}
			val expected = mathProblems.getOrNull(state.currentProblemIndex)?.answer ?: return@update state
			if (state.input.toIntOrNull() != expected) {
				return@update state.copy(
					input = "",
					isWrongAnswer = true,
					errorAttemptCount = state.errorAttemptCount + 1,
				)
			}
			val nextIndex = state.currentProblemIndex + 1
			if (nextIndex >= mathProblems.size) {
				shouldComplete = true
				state
			} else {
				state.copy(
					currentProblemIndex = nextIndex,
					expression = mathProblems[nextIndex].expression,
					input = "",
					isWrongAnswer = false,
					correctCount = state.correctCount + 1,
				)
			}
		}
		if (shouldComplete) completeCurrentAlarm()
	}

	fun onTypingInputChanged(text: String) {
		var shouldComplete = false
		_uiState.update { state ->
			if (state !is AlarmRingingUiState.TypingMission) return@update state
			val capped = text.take(state.targetPhrase.length + MAX_TYPING_OVERFLOW)
			if (!isTypingMatch(input = capped, target = state.targetPhrase)) {
				return@update state.withUpdatedTypingInput(capped)
			}
			val nextPhrase = typingPhrases.getOrNull(state.currentPhraseIndex + 1)
			if (nextPhrase == null) {
				shouldComplete = true
				state
			} else {
				state.copy(
					currentPhraseIndex = state.currentPhraseIndex + 1,
					targetPhrase = nextPhrase,
					input = "",
					matchedTick = state.matchedTick + 1,
				)
			}
		}
		if (shouldComplete) completeCurrentAlarm()
	}

	private fun startShakeMission(
		message: String,
		allowRandomFallback: Boolean,
	) {
		val samples = shakeSensorSource.accelerometerSamples()
		if (samples == null) {
			handleUnavailableShakeSensor(message = message, allowRandomFallback = allowRandomFallback)
			return
		}
		val initial = AlarmRingingUiState.ShakeMission(message, currentShakes = 0, targetShakes = DEFAULT_SHAKES)
		_uiState.update { state -> state.takeIf { it is AlarmRingingUiState.Dismissed } ?: initial }
		val detector = ShakeDetector()
		shakeJob = viewModelScope.launch {
			samples.filter(detector::onSample).collect {
				var isCompleted = false
				_uiState.update { current ->
					val shake = current as? AlarmRingingUiState.ShakeMission ?: return@update current
					val nextCount = shake.currentShakes + 1
					isCompleted = nextCount >= shake.targetShakes
					shake.takeIf { isCompleted } ?: shake.copy(currentShakes = nextCount, shakeTick = shake.shakeTick + 1)
				}
				if (isCompleted) completeCurrentAlarm()
			}
			if (_uiState.value is AlarmRingingUiState.ShakeMission) {
				handleUnavailableShakeSensor(message = message, allowRandomFallback = allowRandomFallback)
			}
		}
	}

	private fun handleUnavailableShakeSensor(
		message: String,
		allowRandomFallback: Boolean,
	) {
		if (allowRandomFallback) {
			val fallbackMission = MissionType.RANDOM.resolveForRing(
				random = missionRandom,
				exclude = setOf(ActiveMission.SHAKE),
			)
			startActiveMission(fallbackMission, message, allowRandomFallback = false)
		} else {
			_uiState.update { state ->
				if (state is AlarmRingingUiState.Dismissed) state else AlarmRingingUiState.NormalRinging(message)
			}
		}
	}

	private fun completeCurrentAlarm() {
		loadJob?.cancel()
		shakeJob?.cancel()
		val activeSession = alarmSessionManager.activeAlarm.value
		if (activeSession != null) {
			_uiState.update { AlarmRingingUiState.Loading }
			_dismissRequests.trySend(activeSession.intentData)
		} else {
			_uiState.update { AlarmRingingUiState.Dismissed }
		}
	}
}
