package com.coolApps.MultipleAlarmClock.presentation.trigger

import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.mission.ItemHuntEnvironment
import com.coolApps.MultipleAlarmClock.data.mission.TypingPhraseProvider
import com.coolApps.MultipleAlarmClock.data.sensor.PushUpSensorSource
import com.coolApps.MultipleAlarmClock.data.sensor.ShakeSensorSource
import com.coolApps.MultipleAlarmClock.domain.mission.AccelSample
import com.coolApps.MultipleAlarmClock.domain.mission.ActiveMission
import com.coolApps.MultipleAlarmClock.domain.mission.DEFAULT_MATH_PROBLEMS
import com.coolApps.MultipleAlarmClock.domain.mission.DEFAULT_SHAKES
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType
import com.coolApps.MultipleAlarmClock.domain.mission.ShakeDetector
import com.coolApps.MultipleAlarmClock.domain.mission.generateMathProblems
import com.coolApps.MultipleAlarmClock.domain.mission.isTypingMatch
import com.coolApps.MultipleAlarmClock.domain.mission.resolveForRing
import com.coolApps.MultipleAlarmClock.domain.repository.AlarmRepository
import com.coolApps.MultipleAlarmClock.receiver.AlarmSessionManager
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class AlarmRingingViewModelTest {

	private val testDispatcher = StandardTestDispatcher()

	private val unavailableItemHunt = object : ItemHuntEnvironment {
		override fun isCameraHardwareAvailable(): Boolean = false
		override fun isCameraPermissionGranted(): Boolean = false
		override fun prepareModel() = Unit
	}

	private fun createViewModel(
		repo: AlarmRepository,
		shakeSensorSource: ShakeSensorSource = ShakeSensorSource { null },
		pushUpSensorSource: PushUpSensorSource = PushUpSensorSource { null },
		typingPhraseProvider: TypingPhraseProvider = TypingPhraseProvider { emptyList() },
		itemHuntEnvironment: ItemHuntEnvironment = unavailableItemHunt,
		sessionManager: AlarmSessionManager = AlarmSessionManager(),
	) = AlarmRingingViewModel(
		alarmRepository = repo,
		shakeSensorSource = shakeSensorSource,
		pushUpSensorSource = pushUpSensorSource,
		typingPhraseProvider = typingPhraseProvider,
		itemHuntEnvironment = itemHuntEnvironment,
		alarmSessionManager = sessionManager,
	)

	@Before
	fun setUp() {
		Dispatchers.setMain(testDispatcher)
	}

	@After
	fun tearDown() {
		Dispatchers.resetMain()
	}

	private fun sampleAlarm(
		id: Int = 7,
		mission: MissionType? = null,
		message: String = "Wake up",
		ringDurationInMin: Long = 2,
	) = AlarmData(
		id = id,
		startTime = 1_700_000_000_000L,
		endTime = 1_700_003_600_000L,
		message = message,
		frequencyInMin = 5,
		sound = null,
		isReadyToUse = true,
		ringDurationInMin = ringDurationInMin,
		mission = mission,
	)

	private fun sampleIntentData(
		alarmId: Int = 7,
		triggerTime: Long = 1_700_000_000_000L,
		message: String = "Wake up",
		ringDurationInMin: Long = 2L,
		hasMission: Boolean = false,
	) = AlarmActivityIntentData(
		alarmIdInDb = alarmId,
		startTimeForDb = triggerTime,
		alarmTriggerTime = triggerTime,
		endTime = triggerTime + 3_600_000L,
		message = message,
		ringDurationInMin = ringDurationInMin,
		hasMission = hasMission,
	)

	private fun solveExpression(expression: String): Int {
		val parts = expression.split(" ")
		val a = parts[0].toInt()
		val b = parts[2].toInt()
		return when (parts[1]) {
			"+" -> a + b
			"-" -> a - b
			"×" -> a * b
			else -> error("Unexpected operator ${parts[1]}")
		}
	}

	@Test
	fun shakeDetector_respectsThresholdAndDebounce() {
		val detector = ShakeDetector()
		assertThat(detector.onSample(AccelSample(0f, 9.8f, 0f, 1000L))).isFalse()
		assertThat(detector.onSample(AccelSample(25f, 0f, 0f, 1000L))).isTrue()
		assertThat(detector.onSample(AccelSample(25f, 0f, 0f, 1200L))).isFalse()
		assertThat(detector.onSample(AccelSample(25f, 0f, 0f, 1300L))).isTrue()
	}

	@Test
	fun generateMathProblems_producesValidAnswers() {
		val problems = generateMathProblems(10, Random(42))
		assertThat(problems).hasSize(10)
		problems.forEach { problem ->
			assertThat(problem.answer).isEqualTo(solveExpression(problem.expression))
		}
	}

	@Test
	fun isTypingMatch_trimsAndIgnoresCase() {
		assertThat(isTypingMatch("  rise and shine ", "Rise and shine")).isTrue()
		assertThat(isTypingMatch("Rise and", "Rise and shine")).isFalse()
	}

	@Test
	fun rollOverIfTimeIntervalPassed_preservesMission() {
		val alarm = sampleAlarm(mission = MissionType.SHAKE)
		val rolled = alarm.rollOverIfTimeIntervalPassed(alarm.endTime + 60_000L)
		assertThat(rolled.mission).isEqualTo(MissionType.SHAKE)
	}

	@Test
	fun shakeMission_dismissesAfterTargetShakes_andStartsFreshOnNextRingInSeries() = runTest(testDispatcher) {
		val repo: AlarmRepository = mockk {
			coEvery { getAlarmById(7) } returns sampleAlarm(id = 7, mission = MissionType.SHAKE)
		}
		val samples = MutableSharedFlow<AccelSample>()
		val viewModel = createViewModel(
			repo = repo,
			shakeSensorSource = ShakeSensorSource { samples },
		)

		viewModel.loadAlarm(alarmId = 7, triggerTime = 1_700_000_000_000L, fallbackMessage = "")
		runCurrent()

		assertThat(viewModel.uiState.value).isEqualTo(
			AlarmRingingUiState.ShakeMission("Wake up", currentShakes = 0, targetShakes = DEFAULT_SHAKES),
		)

		samples.emit(AccelSample(30f, 0f, 0f, 1_000L))
		runCurrent()
		val afterOne = viewModel.uiState.value as AlarmRingingUiState.ShakeMission
		assertThat(afterOne.currentShakes).isEqualTo(1)
		assertThat(afterOne.shakeTick).isEqualTo(1)

		viewModel.loadAlarm(alarmId = 7, triggerTime = 1_700_000_000_000L, fallbackMessage = "")
		runCurrent()
		assertThat((viewModel.uiState.value as AlarmRingingUiState.ShakeMission).currentShakes).isEqualTo(1)

		viewModel.loadAlarm(alarmId = 7, triggerTime = 1_700_000_300_000L, fallbackMessage = "")
		runCurrent()
		assertThat((viewModel.uiState.value as AlarmRingingUiState.ShakeMission).currentShakes).isEqualTo(0)

		for (i in 1..DEFAULT_SHAKES) {
			samples.emit(AccelSample(30f, 0f, 0f, 10_000L + i * 400L))
			runCurrent()
		}
		assertThat(viewModel.uiState.value).isEqualTo(AlarmRingingUiState.Dismissed)

		viewModel.loadAlarm(alarmId = 7, triggerTime = 1_700_000_300_000L, fallbackMessage = "")
		runCurrent()
		assertThat(viewModel.uiState.value).isEqualTo(AlarmRingingUiState.Dismissed)
	}

	@Test
	fun shakeMission_fallsBackToNormalRingingWhenSensorUnavailableOrClosesEarly() = runTest(testDispatcher) {
		val repo: AlarmRepository = mockk {
			coEvery { getAlarmById(7) } returns sampleAlarm(id = 7, mission = MissionType.SHAKE)
		}
		val unavailableVm = createViewModel(repo = repo)
		unavailableVm.loadAlarm(7, 1000L, "Fallback")
		runCurrent()
		assertThat(unavailableVm.uiState.value).isEqualTo(AlarmRingingUiState.NormalRinging("Wake up"))

		val earlyCloseVm = createViewModel(
			repo = repo,
			shakeSensorSource = ShakeSensorSource { emptyFlow() },
		)
		earlyCloseVm.loadAlarm(7, 2000L, "Fallback")
		runCurrent()
		assertThat(earlyCloseVm.uiState.value).isEqualTo(AlarmRingingUiState.NormalRinging("Wake up"))
	}

	@Test
	fun missingAlarmInDb_fallsBackToNormalRingingAndDismissesWhenSessionCleared() = runTest(testDispatcher) {
		val repo: AlarmRepository = mockk {
			coEvery { getAlarmById(99) } returns null
		}
		val sessionManager = AlarmSessionManager()
		val viewModel = createViewModel(repo = repo, sessionManager = sessionManager)
		val intentData = sampleIntentData(alarmId = 99, triggerTime = 1000L, message = "Fallback msg")
		sessionManager.enqueue(intentData, startedElapsedRealtimeMs = 0L, ringDurationMinutes = 1)
		runCurrent()

		assertThat(viewModel.uiState.value).isEqualTo(AlarmRingingUiState.NormalRinging("Fallback msg"))

		sessionManager.dismiss(intentData.ringKey, nowElapsedRealtimeMs = 60_000L)
		runCurrent()
		assertThat(viewModel.uiState.value).isEqualTo(AlarmRingingUiState.Dismissed)
	}

	@Test
	fun typingMission_capsOverflowAndDismissesWhenPhraseMatches() = runTest(testDispatcher) {
		val repo: AlarmRepository = mockk {
			coEvery { getAlarmById(7) } returns sampleAlarm(id = 7, mission = MissionType.TYPING)
		}
		val viewModel = createViewModel(
			repo = repo,
			typingPhraseProvider = TypingPhraseProvider { listOf("Rise and shine") },
		)

		viewModel.loadAlarm(7, 1000L, "")
		runCurrent()

		val state = viewModel.uiState.value as AlarmRingingUiState.TypingMission
		assertThat(state.targetPhrase).isEqualTo("Rise and shine")

		val hugeInput = "a".repeat(100)
		viewModel.onTypingInputChanged(hugeInput)
		val afterWrong = viewModel.uiState.value as AlarmRingingUiState.TypingMission
		assertThat(afterWrong.input.length).isLessThan(hugeInput.length)
		assertThat(afterWrong.errorAttemptCount).isEqualTo(1)

		viewModel.onTypingInputChanged("rise and shine")
		assertThat(viewModel.uiState.value).isEqualTo(AlarmRingingUiState.Dismissed)
	}

	@Test
	fun typingMission_emptyPhraseProviderFallsBackToNormalRinging() = runTest(testDispatcher) {
		val repo: AlarmRepository = mockk {
			coEvery { getAlarmById(7) } returns sampleAlarm(id = 7, mission = MissionType.TYPING, message = "Morning")
		}
		val viewModel = createViewModel(repo = repo)

		viewModel.loadAlarm(7, 1000L, "")
		runCurrent()

		assertThat(viewModel.uiState.value).isEqualTo(AlarmRingingUiState.NormalRinging("Morning"))
	}

	@Test
	fun mathMission_handlesWrongAnswerSanitizationMaxLengthEmptySubmitAndCompletesAllProblems() = runTest(testDispatcher) {
		val repo: AlarmRepository = mockk {
			coEvery { getAlarmById(7) } returns sampleAlarm(id = 7, mission = MissionType.MATH, ringDurationInMin = 2)
		}
		val viewModel = createViewModel(repo = repo)

		viewModel.loadAlarm(7, 1000L, "")
		runCurrent()

		val first = viewModel.uiState.value as AlarmRingingUiState.MathMission
		assertThat(first.totalProblems).isEqualTo(DEFAULT_MATH_PROBLEMS)

		viewModel.onMathSubmit()
		val afterEmptySubmit = viewModel.uiState.value as AlarmRingingUiState.MathMission
		assertThat(afterEmptySubmit.isWrongAnswer).isFalse()
		assertThat(afterEmptySubmit.errorAttemptCount).isEqualTo(0)

		viewModel.onMathInputChanged("a1b2c3d4e5f6g7h8")
		val afterSanitized = viewModel.uiState.value as AlarmRingingUiState.MathMission
		assertThat(afterSanitized.input).isEqualTo("123456")
		assertThat(afterSanitized.input.length).isEqualTo(MAX_MATH_INPUT_LENGTH)

		viewModel.onMathInputChanged("999999")
		viewModel.onMathSubmit()
		val afterWrong = viewModel.uiState.value as AlarmRingingUiState.MathMission
		assertThat(afterWrong.isWrongAnswer).isTrue()
		assertThat(afterWrong.input).isEmpty()
		assertThat(afterWrong.errorAttemptCount).isEqualTo(1)

		repeat(DEFAULT_MATH_PROBLEMS) {
			val current = viewModel.uiState.value as AlarmRingingUiState.MathMission
			viewModel.onMathInputChanged(solveExpression(current.expression).toString())
			viewModel.onMathSubmit()
		}
		assertThat(viewModel.uiState.value).isEqualTo(AlarmRingingUiState.Dismissed)
	}

	@Test
	fun onStopNormalAlarm_isIgnoredDuringActiveMissions() = runTest(testDispatcher) {
		val repo: AlarmRepository = mockk {
			coEvery { getAlarmById(1) } returns sampleAlarm(id = 1, mission = MissionType.SHAKE)
			coEvery { getAlarmById(2) } returns sampleAlarm(id = 2, mission = MissionType.MATH)
			coEvery { getAlarmById(3) } returns sampleAlarm(id = 3, mission = MissionType.TYPING)
		}
		val samples = MutableSharedFlow<AccelSample>()
		val viewModel = createViewModel(
			repo = repo,
			shakeSensorSource = ShakeSensorSource { samples },
			typingPhraseProvider = TypingPhraseProvider { listOf("Rise and shine") },
		)

		viewModel.loadAlarm(1, 1000L, "")
		runCurrent()
		viewModel.onStopNormalAlarm()
		assertThat(viewModel.uiState.value).isInstanceOf(AlarmRingingUiState.ShakeMission::class.java)

		viewModel.loadAlarm(2, 2000L, "")
		runCurrent()
		viewModel.onStopNormalAlarm()
		assertThat(viewModel.uiState.value).isInstanceOf(AlarmRingingUiState.MathMission::class.java)

		viewModel.loadAlarm(3, 3000L, "")
		runCurrent()
		viewModel.onStopNormalAlarm()
		assertThat(viewModel.uiState.value).isInstanceOf(AlarmRingingUiState.TypingMission::class.java)
	}

	@Test
	fun switchingActiveAlarms_transitionsDirectlyToQueuedAlarmAndCancelsPriorShakeJob() = runTest(testDispatcher) {
		val repo: AlarmRepository = mockk {
			coEvery { getAlarmById(1) } returns sampleAlarm(id = 1, mission = MissionType.SHAKE, message = "First")
			coEvery { getAlarmById(2) } returns sampleAlarm(id = 2, mission = null, message = "Second")
		}
		val samples = MutableSharedFlow<AccelSample>()
		val sessionManager = AlarmSessionManager()
		val viewModel = createViewModel(
			repo = repo,
			shakeSensorSource = ShakeSensorSource { samples },
			sessionManager = sessionManager,
		)

		val alarmA = sampleIntentData(alarmId = 1, triggerTime = 1000L, message = "First", hasMission = true)
		val alarmB = sampleIntentData(alarmId = 2, triggerTime = 2000L, message = "Second", hasMission = false)
		sessionManager.enqueue(alarmA, startedElapsedRealtimeMs = 0L, ringDurationMinutes = 2)
		sessionManager.enqueue(alarmB, startedElapsedRealtimeMs = 500L, ringDurationMinutes = 2)
		runCurrent()

		assertThat(viewModel.uiState.value).isInstanceOf(AlarmRingingUiState.ShakeMission::class.java)
		assertThat(samples.subscriptionCount.value).isEqualTo(1)

		viewModel.loadAlarm(2, 2000L, "Second")
		runCurrent()
		assertThat(viewModel.uiState.value).isInstanceOf(AlarmRingingUiState.ShakeMission::class.java)

		var requestedDismissal: AlarmActivityIntentData? = null
		val collectJob = launch { requestedDismissal = viewModel.dismissRequests.first() }

		sessionManager.dismiss(alarmA.ringKey, nowElapsedRealtimeMs = 1000L)
		runCurrent()

		assertThat(viewModel.uiState.value).isEqualTo(AlarmRingingUiState.NormalRinging("Second"))
		assertThat(samples.subscriptionCount.value).isEqualTo(0)

		viewModel.onStopNormalAlarm()
		runCurrent()
		assertThat(requestedDismissal).isEqualTo(alarmB)
		collectJob.cancel()
	}

	@Test
	fun randomMission_resolvesToConcreteMissionAndFallsBackWhenSensorUnavailable() = runTest(testDispatcher) {
		val repo: AlarmRepository = mockk {
			coEvery { getAlarmById(7) } returns sampleAlarm(id = 7, mission = MissionType.RANDOM)
		}
		val viewModel = createViewModel(
			repo = repo,
			typingPhraseProvider = TypingPhraseProvider { listOf("Rise and shine") },
		)
		viewModel.missionRandom = object : Random() {
			private val values = intArrayOf(0, 1)
			private var idx = 0
			override fun nextBits(bitCount: Int): Int = 0
			override fun nextInt(until: Int): Int = values.getOrElse(idx++) { 0 } % until
		}

		viewModel.loadAlarm(7, triggerTime = 1_000L, fallbackMessage = "")
		runCurrent()
		val firstRingState = viewModel.uiState.value
		assertThat(
			firstRingState is AlarmRingingUiState.MathMission ||
				firstRingState is AlarmRingingUiState.TypingMission,
		).isTrue()

		viewModel.loadAlarm(7, triggerTime = 1_000L, fallbackMessage = "")
		runCurrent()
		assertThat(viewModel.uiState.value).isEqualTo(firstRingState)
	}

	@Test
	fun randomMission_fallsBackWhenShakeStreamCompletesImmediately() = runTest(testDispatcher) {
		val repo: AlarmRepository = mockk {
			coEvery { getAlarmById(7) } returns sampleAlarm(id = 7, mission = MissionType.RANDOM)
		}
		val viewModel = createViewModel(
			repo = repo,
			shakeSensorSource = ShakeSensorSource { emptyFlow() },
			typingPhraseProvider = TypingPhraseProvider { listOf("Rise and shine") },
		)
		viewModel.missionRandom = object : Random() {
			private val values = intArrayOf(0, 0)
			private var idx = 0
			override fun nextBits(bitCount: Int): Int = 0
			override fun nextInt(until: Int): Int = values.getOrElse(idx++) { 0 } % until
		}

		viewModel.loadAlarm(7, triggerTime = 1_000L, fallbackMessage = "")
		runCurrent()
		assertThat(
			viewModel.uiState.value is AlarmRingingUiState.MathMission ||
				viewModel.uiState.value is AlarmRingingUiState.TypingMission,
		).isTrue()
	}

	@Test
	fun randomMission_picksConcreteMissionPerRingInSeries() = runTest(testDispatcher) {
		val repo: AlarmRepository = mockk {
			coEvery { getAlarmById(7) } returns sampleAlarm(id = 7, mission = MissionType.RANDOM)
		}
		val samples = MutableSharedFlow<AccelSample>()
		val viewModel = createViewModel(
			repo = repo,
			shakeSensorSource = ShakeSensorSource { samples },
			typingPhraseProvider = TypingPhraseProvider { listOf("Rise and shine") },
		)
		viewModel.missionRandom = object : Random() {
			private val picks = intArrayOf(0, 1, 2)
			private var idx = 0
			override fun nextBits(bitCount: Int): Int = 0
			override fun nextInt(until: Int): Int = picks.getOrElse(idx++) { 0 } % until
		}

		viewModel.loadAlarm(7, triggerTime = 1_000L, fallbackMessage = "")
		runCurrent()
		assertThat(viewModel.uiState.value).isInstanceOf(AlarmRingingUiState.ShakeMission::class.java)

		viewModel.loadAlarm(7, triggerTime = 301_000L, fallbackMessage = "")
		runCurrent()
		assertThat(viewModel.uiState.value).isInstanceOf(AlarmRingingUiState.MathMission::class.java)

		viewModel.loadAlarm(7, triggerTime = 601_000L, fallbackMessage = "")
		runCurrent()
		assertThat(viewModel.uiState.value).isInstanceOf(AlarmRingingUiState.TypingMission::class.java)
	}

	@Test
	fun resolveForRing_resolvesToActiveMissionAndRespectsExclusions() {
		repeat(25) { seed ->
			val resolved = MissionType.RANDOM.resolveForRing(Random(seed), exclude = setOf(ActiveMission.SHAKE))
			assertThat(resolved).isIn(ActiveMission.entries - ActiveMission.SHAKE)
		}
		assertThat(MissionType.SHAKE.resolveForRing(Random(0), exclude = setOf(ActiveMission.SHAKE)))
			.isEqualTo(ActiveMission.SHAKE)
		assertThat(MissionType.RANDOM.resolveForRing(Random(0), exclude = ActiveMission.entries.toSet()))
			.isIn(ActiveMission.entries)
	}
}
