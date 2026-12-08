package com.coolApps.MultipleAlarmClock.presentation.trigger

import com.coolApps.MultipleAlarmClock.data.mission.ItemHuntEnvironment
import com.coolApps.MultipleAlarmClock.data.mission.TypingPhraseProvider
import com.coolApps.MultipleAlarmClock.data.sensor.PushUpSensorSource
import com.coolApps.MultipleAlarmClock.data.sensor.ShakeSensorSource
import com.coolApps.MultipleAlarmClock.domain.mission.ActiveMission
import com.coolApps.MultipleAlarmClock.domain.mission.DEFAULT_ITEM_HUNT_RESHUFFLES
import com.coolApps.MultipleAlarmClock.domain.mission.DEFAULT_MATH_PROBLEMS
import com.coolApps.MultipleAlarmClock.domain.mission.DEFAULT_PUSH_UPS
import com.coolApps.MultipleAlarmClock.domain.mission.DEFAULT_SHAKES
import com.coolApps.MultipleAlarmClock.domain.mission.DEFAULT_TYPING_PHRASES
import com.coolApps.MultipleAlarmClock.domain.mission.HuntItem
import com.coolApps.MultipleAlarmClock.domain.mission.ItemHuntMatcher
import com.coolApps.MultipleAlarmClock.domain.mission.MathProblem
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType
import com.coolApps.MultipleAlarmClock.domain.mission.PushUpDetector
import com.coolApps.MultipleAlarmClock.domain.mission.ShakeDetector
import com.coolApps.MultipleAlarmClock.domain.mission.forMission
import com.coolApps.MultipleAlarmClock.domain.mission.generateMathProblems
import com.coolApps.MultipleAlarmClock.domain.mission.isTypingMatch
import com.coolApps.MultipleAlarmClock.domain.mission.resolveForRing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

private const val MAX_TYPING_OVERFLOW = 12
private const val ITEM_HUNT_MATCH_DWELL_MS = 450L

internal class MissionSessionRunner(
	private val scope: CoroutineScope,
	private val uiState: MutableStateFlow<AlarmRingingUiState>,
	private val shakeSensorSource: ShakeSensorSource,
	private val pushUpSensorSource: PushUpSensorSource,
	private val typingPhraseProvider: TypingPhraseProvider,
	private val itemHuntEnvironment: ItemHuntEnvironment,
	private val onMissionCompleted: () -> Unit,
) {
	private var activeMissionJob: Job? = null
	private var activeRandom: Random = Random.Default
	private var isRandomMode: Boolean = false
	private var activeMessage: String = ""
	private val unavailableMissions: MutableSet<ActiveMission> = mutableSetOf()
	private var mathProblems: List<MathProblem> = emptyList()
	private var typingPhrases: List<String> = emptyList()
	private var itemHuntMatcher: ItemHuntMatcher? = null
	private var activeItemHuntTarget: HuntItem? = null
	private val seenHuntItems: MutableSet<HuntItem> = mutableSetOf()

	fun start(
		mission: MissionType,
		message: String,
		random: Random,
		itemHuntTarget: HuntItem? = null,
	) {
		cancel()
		activeRandom = random
		isRandomMode = mission == MissionType.RANDOM
		activeMessage = message
		activeItemHuntTarget = itemHuntTarget.forMission(mission)
		unavailableMissions.clear()
		val isItemHuntReady = itemHuntEnvironment.isCameraHardwareAvailable() &&
			itemHuntEnvironment.isCameraPermissionGranted()
		if (isRandomMode && !isItemHuntReady) {
			unavailableMissions.add(ActiveMission.ITEM_HUNT)
		}
		startConcrete(mission.resolveForRing(random = random, exclude = unavailableMissions))
	}

	fun cancel() {
		activeMissionJob?.cancel()
		activeMissionJob = null
		itemHuntMatcher = null
		activeItemHuntTarget = null
		seenHuntItems.clear()
	}

	fun onMathInputChanged(rawInput: String) {
		val sanitized = rawInput.filter(Char::isDigit).take(MAX_MATH_INPUT_LENGTH)
		uiState.update { state ->
			if (state !is AlarmRingingUiState.MathMission || sanitized == state.input) {
				state
			} else {
				state.copy(input = sanitized, isWrongAnswer = false)
			}
		}
	}

	fun onMathSubmit() {
		var isCompleted = false
		uiState.update { state ->
			if (state !is AlarmRingingUiState.MathMission || state.input.isEmpty()) return@update state
			val expected = mathProblems.getOrNull(state.currentProblemIndex)?.answer ?: return@update state
			if (state.input.toIntOrNull() != expected) {
				return@update state.copy(input = "", isWrongAnswer = true, errorAttemptCount = state.errorAttemptCount + 1)
			}
			val nextIndex = state.currentProblemIndex + 1
			if (nextIndex >= mathProblems.size) {
				isCompleted = true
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
		if (isCompleted) onMissionCompleted()
	}

	fun onTypingInputChanged(text: String) {
		var isCompleted = false
		uiState.update { state ->
			if (state !is AlarmRingingUiState.TypingMission) return@update state
			val capped = text.take(state.targetPhrase.length + MAX_TYPING_OVERFLOW)
			if (!isTypingMatch(input = capped, target = state.targetPhrase)) {
				return@update state.withUpdatedTypingInput(capped)
			}
			val nextPhrase = typingPhrases.getOrNull(state.currentPhraseIndex + 1)
			if (nextPhrase == null) {
				isCompleted = true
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
		if (isCompleted) onMissionCompleted()
	}

	fun onItemHuntEvent(event: ItemHuntEvent) {
		when (event) {
			is ItemHuntEvent.LabelsDetected -> handleItemHuntLabels(event)
			ItemHuntEvent.Reshuffle -> uiState.update { state ->
				val hunt = state as? AlarmRingingUiState.ItemHuntMission ?: return@update state
				if (hunt.isMatched || hunt.reshufflesRemaining <= 0) return@update hunt
				val nextItem = HuntItem.pickRandom(random = activeRandom, exclude = seenHuntItems)
				seenHuntItems.add(nextItem)
				itemHuntMatcher = ItemHuntMatcher(nextItem)
				hunt.copy(
					targetItem = nextItem,
					reshufflesRemaining = hunt.reshufflesRemaining - 1,
					detectedLabel = null,
					matchConfidence = 0f,
				)
			}
			ItemHuntEvent.FallbackRequested -> {
				if (uiState.value !is AlarmRingingUiState.ItemHuntMission) return
				handleUnavailableMission(
					failedMission = ActiveMission.ITEM_HUNT,
					fallbackWhenDirect = ActiveMission.MATH,
				)
			}
		}
	}

	private fun handleItemHuntLabels(event: ItemHuntEvent.LabelsDetected) {
		val currentHunt = uiState.value as? AlarmRingingUiState.ItemHuntMission ?: return
		if (currentHunt.isMatched) return
		val matcher = itemHuntMatcher ?: return
		val evaluation = matcher.evaluate(event.labels)
		val previous = uiState.getAndUpdate { state ->
			val hunt = state as? AlarmRingingUiState.ItemHuntMission ?: return@getAndUpdate state
			if (hunt.isMatched) return@getAndUpdate hunt
			hunt.copy(
				detectedLabel = evaluation.topDetectedLabel,
				matchConfidence = evaluation.bestMatchConfidence,
				isMatched = evaluation.isMatched,
			)
		}
		val shouldCelebrateAndDismiss = previous is AlarmRingingUiState.ItemHuntMission &&
			!previous.isMatched &&
			evaluation.isMatched
		if (shouldCelebrateAndDismiss) {
			activeMissionJob?.cancel()
			activeMissionJob = scope.launch {
				delay(ITEM_HUNT_MATCH_DWELL_MS)
				activeMissionJob = null
				onMissionCompleted()
			}
		}
	}

	private fun startConcrete(mission: ActiveMission) {
		activeMissionJob?.cancel()
		activeMissionJob = null
		when (mission) {
			ActiveMission.SHAKE -> {
				val detector = ShakeDetector()
				launchSensorMission(
					mission = ActiveMission.SHAKE,
					samples = shakeSensorSource.accelerometerSamples(),
					initialState = AlarmRingingUiState.ShakeMission(activeMessage, currentShakes = 0, targetShakes = DEFAULT_SHAKES),
					isStillActive = { it is AlarmRingingUiState.ShakeMission },
					onSample = { sample -> detector.onSample(sample) && uiState.incrementShakeCount() },
				)
			}
			ActiveMission.PUSH_UPS -> {
				val detector = PushUpDetector()
				launchSensorMission(
					mission = ActiveMission.PUSH_UPS,
					samples = pushUpSensorSource.pushUpSamples(),
					initialState = AlarmRingingUiState.PushUpMission(activeMessage, currentReps = 0, targetReps = DEFAULT_PUSH_UPS),
					isStillActive = { it is AlarmRingingUiState.PushUpMission },
					onSample = { sample -> uiState.applyPushUpUpdate(detector.onSample(sample)) },
				)
			}
			ActiveMission.ITEM_HUNT -> {
				if (!itemHuntEnvironment.isCameraHardwareAvailable()) {
					handleUnavailableMission(ActiveMission.ITEM_HUNT, fallbackWhenDirect = ActiveMission.MATH)
				} else {
					seenHuntItems.clear()
					val pinnedTarget = activeItemHuntTarget
					val target = (pinnedTarget ?: HuntItem.pickRandom(random = activeRandom)).also(seenHuntItems::add)
					val reshuffles = if (pinnedTarget != null) 0 else DEFAULT_ITEM_HUNT_RESHUFFLES
					itemHuntMatcher = ItemHuntMatcher(target)
					uiState.updateIfActive(
						AlarmRingingUiState.ItemHuntMission(activeMessage, target, reshufflesRemaining = reshuffles),
					)
				}
			}
			ActiveMission.MATH -> {
				mathProblems = generateMathProblems(DEFAULT_MATH_PROBLEMS)
				uiState.updateIfActive(
					AlarmRingingUiState.MathMission(activeMessage, currentProblemIndex = 0, mathProblems.size, mathProblems.first().expression),
				)
			}
			ActiveMission.TYPING -> {
				typingPhrases = typingPhraseProvider.phrases().shuffled(activeRandom).take(DEFAULT_TYPING_PHRASES)
				val next = typingPhrases.firstOrNull()?.let { phrase ->
					AlarmRingingUiState.TypingMission(activeMessage, currentPhraseIndex = 0, typingPhrases.size, targetPhrase = phrase)
				} ?: AlarmRingingUiState.NormalRinging(activeMessage)
				uiState.updateIfActive(next)
			}
		}
	}

	private fun <T> launchSensorMission(
		mission: ActiveMission,
		samples: Flow<T>?,
		initialState: AlarmRingingUiState,
		isStillActive: (AlarmRingingUiState) -> Boolean,
		onSample: (T) -> Boolean,
	) {
		if (samples == null) {
			handleUnavailableMission(mission)
			return
		}
		uiState.updateIfActive(initialState)
		activeMissionJob = scope.launch {
			samples.collect { sample ->
				if (onSample(sample)) {
					onMissionCompleted()
				}
			}
			if (isStillActive(uiState.value)) {
				activeMissionJob = null
				handleUnavailableMission(mission)
			}
		}
	}

	private fun handleUnavailableMission(
		failedMission: ActiveMission,
		fallbackWhenDirect: ActiveMission? = null,
	) {
		unavailableMissions.add(failedMission)
		when {
			isRandomMode && unavailableMissions.size < ActiveMission.entries.size -> {
				startConcrete(MissionType.RANDOM.resolveForRing(random = activeRandom, exclude = unavailableMissions))
			}
			!isRandomMode && fallbackWhenDirect != null -> startConcrete(fallbackWhenDirect)
			else -> uiState.updateIfActive(AlarmRingingUiState.NormalRinging(activeMessage))
		}
	}
}

private fun MutableStateFlow<AlarmRingingUiState>.updateIfActive(nextState: AlarmRingingUiState) {
	update { current ->
		if (current is AlarmRingingUiState.Dismissed) current else nextState
	}
}

private fun MutableStateFlow<AlarmRingingUiState>.incrementShakeCount(): Boolean {
	var isCompleted = false
	update { current ->
		val shake = current as? AlarmRingingUiState.ShakeMission ?: return@update current
		val nextCount = shake.currentShakes + 1
		isCompleted = nextCount >= shake.targetShakes
		shake.takeIf { isCompleted } ?: shake.copy(currentShakes = nextCount, shakeTick = shake.shakeTick + 1)
	}
	return isCompleted
}

private fun MutableStateFlow<AlarmRingingUiState>.applyPushUpUpdate(
	update: PushUpDetector.Update,
): Boolean {
	var isCompleted = false
	update { current ->
		val pushUp = current as? AlarmRingingUiState.PushUpMission ?: return@update current
		val nextReps = pushUp.currentReps + if (update.isRepCounted) 1 else 0
		isCompleted = nextReps >= pushUp.targetReps
		if (isCompleted) {
			pushUp
		} else {
			pushUp.copy(
				currentReps = nextReps,
				phase = update.phase,
				repTick = pushUp.repTick + if (update.isRepCounted) 1 else 0,
			)
		}
	}
	return isCompleted
}
