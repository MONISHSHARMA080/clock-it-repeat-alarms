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
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes

internal const val MAX_MATH_INPUT_LENGTH = 6
private const val MAX_TYPING_OVERFLOW = 12

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class AlarmRingingViewModel(
	private val alarmRepository: AlarmRepository,
	private val shakeSensorSource: ShakeSensorSource,
	private val typingPhraseProvider: TypingPhraseProvider,
) : ViewModel() {

	private val _uiState = MutableStateFlow<AlarmRingingUiState>(AlarmRingingUiState.Loading)
	val uiState: StateFlow<AlarmRingingUiState> = _uiState.asStateFlow()

	internal var missionRandom: Random = Random.Default

	private var loadedRingKey: Pair<Int, Long>? = null
	private var loadJob: Job? = null
	private var shakeJob: Job? = null
	private var timeoutJob: Job? = null
	private var mathProblems: List<MathProblem> = emptyList()
	private var typingPhrases: List<String> = emptyList()

	fun loadAlarm(
		alarmId: Int,
		triggerTime: Long,
		fallbackMessage: String,
		fallbackRingDurationInMin: Long,
	) {
		val ringKey = alarmId to triggerTime
		if (loadedRingKey == ringKey) return

		loadedRingKey = ringKey
		loadJob?.cancel()
		shakeJob?.cancel()
		timeoutJob?.cancel()
		_uiState.value = AlarmRingingUiState.Loading

		loadJob = viewModelScope.launch {
			val alarm = if (alarmId > 0) alarmRepository.getAlarmById(alarmId) else null
			val message = alarm?.message ?: fallbackMessage
			val durationMin = (alarm?.ringDurationInMin ?: fallbackRingDurationInMin).coerceAtLeast(1L)
			timeoutJob = viewModelScope.launch {
				delay(durationMin.minutes)
				dismissAlarm()
			}
			val mission = alarm?.mission
			if (mission == null) {
				_uiState.value = AlarmRingingUiState.NormalRinging(message)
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
		when (mission) {
			ActiveMission.SHAKE -> startShakeMission(message = message, allowRandomFallback = allowRandomFallback)
			ActiveMission.MATH -> {
				mathProblems = generateMathProblems(DEFAULT_MATH_PROBLEMS)
				_uiState.value = AlarmRingingUiState.MathMission(
					message = message,
					currentProblemIndex = 0,
					totalProblems = mathProblems.size,
					expression = mathProblems.first().expression,
				)
			}
			ActiveMission.TYPING -> startTypingMission(message)
		}
	}

	private fun startTypingMission(message: String) {
		typingPhrases = typingPhraseProvider.phrases().shuffled(missionRandom).take(DEFAULT_TYPING_PHRASES)
		_uiState.value = if (typingPhrases.isEmpty()) {
			AlarmRingingUiState.NormalRinging(message)
		} else {
			AlarmRingingUiState.TypingMission(
				message = message,
				currentPhraseIndex = 0,
				totalPhrases = typingPhrases.size,
				targetPhrase = typingPhrases.first(),
			)
		}
	}

	fun onStopNormalAlarm() {
		if (_uiState.value is AlarmRingingUiState.NormalRinging) dismissAlarm()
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
		val state = _uiState.value as? AlarmRingingUiState.MathMission ?: return
		if (state.input.isEmpty()) return
		val expected = mathProblems.getOrNull(state.currentProblemIndex)?.answer ?: return
		if (state.input.toIntOrNull() != expected) {
			_uiState.value = state.copy(input = "", isWrongAnswer = true)
			return
		}
		val nextIndex = state.currentProblemIndex + 1
		if (nextIndex >= mathProblems.size) {
			dismissAlarm()
		} else {
			_uiState.value = state.copy(
				currentProblemIndex = nextIndex,
				expression = mathProblems[nextIndex].expression,
				input = "",
				isWrongAnswer = false,
			)
		}
	}

	fun onTypingInputChanged(text: String) {
		val state = _uiState.value as? AlarmRingingUiState.TypingMission ?: return
		val capped = text.take(state.targetPhrase.length + MAX_TYPING_OVERFLOW)
		if (!isTypingMatch(input = capped, target = state.targetPhrase)) {
			if (capped != state.input) _uiState.value = state.copy(input = capped)
			return
		}
		val nextIndex = state.currentPhraseIndex + 1
		if (nextIndex >= typingPhrases.size) {
			dismissAlarm()
		} else {
			_uiState.value = state.copy(
				currentPhraseIndex = nextIndex,
				targetPhrase = typingPhrases[nextIndex],
				input = "",
			)
		}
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
		_uiState.value = AlarmRingingUiState.ShakeMission(message, currentShakes = 0, targetShakes = DEFAULT_SHAKES)
		val detector = ShakeDetector()
		shakeJob = viewModelScope.launch {
			samples.collect { sample ->
				if (!detector.onSample(sample)) return@collect
				val current = _uiState.value as? AlarmRingingUiState.ShakeMission ?: return@collect
				val nextCount = current.currentShakes + 1
				if (nextCount >= current.targetShakes) {
					dismissAlarm()
				} else {
					_uiState.value = current.copy(currentShakes = nextCount)
				}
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
			_uiState.value = AlarmRingingUiState.NormalRinging(message)
		}
	}

	private fun dismissAlarm() {
		loadJob?.cancel()
		shakeJob?.cancel()
		timeoutJob?.cancel()
		_uiState.value = AlarmRingingUiState.Dismissed
	}
}
