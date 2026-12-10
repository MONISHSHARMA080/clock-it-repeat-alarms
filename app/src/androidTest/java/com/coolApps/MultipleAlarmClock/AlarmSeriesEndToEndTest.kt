package com.coolApps.MultipleAlarmClock

import android.app.Notification
import android.media.AudioManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.local.RepeatDays
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType
import com.coolApps.MultipleAlarmClock.receiver.PlayAlarm
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneId
import kotlin.math.ceil
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val LEAD_TIME_SECONDS = 8L
private const val ONE_MINUTE_FREQ = 1L
private const val TWO_RINGS = 2
private const val SINGLE_RING = 1
private const val CUSTOM_ALARM_VOLUME = 0.5f
private const val ONE_MINUTE_RING_DURATION = 1L
private const val TWO_MINUTE_RING_DURATION = 2L
private const val UI_WAIT_TIMEOUT_MS = 10_000L
private val SETUP_TIMEOUT = 30.seconds
private val FIRST_RING_TIMEOUT = 30.seconds
private val CHAINED_RING_TIMEOUT = 90.seconds
private val STATE_SETTLE_TIMEOUT = 15.seconds
private val SERIES_TEST_TIMEOUT = 3.minutes
private val SINGLE_RING_TEST_TIMEOUT = 2.minutes

@RunWith(AndroidJUnit4::class)
@LargeTest
class AlarmSeriesEndToEndTest {

	@get:Rule
	val composeTestRule = createEmptyComposeRule()

	private val harness = AlarmInstrumentationHarness()

	@Before
	fun setUp() = runTest(timeout = SETUP_TIMEOUT) {
		harness.grantAlarmPermissions()
		harness.cleanupAllAlarms()
	}

	@After
	fun tearDown() = runTest(timeout = SETUP_TIMEOUT) {
		harness.cleanupAllAlarms()
	}

	@Test
	fun repeatingSeriesWithRandomSoundAndCustomVolumeRingsUntilEndTime() = runTest(timeout = SERIES_TEST_TIMEOUT) {
		val (startTime, endTime) = harness.buildSeriesWindow(
			leadSeconds = LEAD_TIME_SECONDS,
			frequencyInMin = ONE_MINUTE_FREQ,
			totalRings = TWO_RINGS,
		)
		val initialVolume = harness.audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
		val maxVolume = harness.audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
		val minAudibleVolume = harness.audioManager
			.getStreamMinVolume(AudioManager.STREAM_ALARM)
			.coerceIn(minimumValue = 1, maximumValue = maxVolume)
		val targetVolume = ceil(CUSTOM_ALARM_VOLUME * maxVolume)
			.toInt()
			.coerceIn(minimumValue = minAudibleVolume, maximumValue = maxVolume)
		val expectedRingingVolume = maxOf(a = initialVolume, b = targetVolume)
		val alarmMessage = "Random sound E2E series"
		val scheduled = harness.startSeries(
			AlarmData(
				startTime = startTime,
				endTime = endTime,
				message = alarmMessage,
				frequencyInMin = ONE_MINUTE_FREQ,
				sound = null,
				isReadyToUse = true,
				repeatDays = null,
				alarmVolume = CUSTOM_ALARM_VOLUME,
				ringDurationInMin = ONE_MINUTE_RING_DURATION,
				mission = null,
			)
		)

		val (_, firstNotification) = harness.awaitRingAndVerify(
			alarmId = scheduled.id,
			expectedTriggerTime = startTime,
			expectMission = false,
			expectedSoundUri = null,
			timeout = FIRST_RING_TIMEOUT,
		)
		assertThat(harness.audioManager.getStreamVolume(AudioManager.STREAM_ALARM)).isEqualTo(expectedRingingVolume)
		harness.awaitCondition(STATE_SETTLE_TIMEOUT) {
			harness.alarmManager.nextAlarmClock?.triggerTime == endTime
		}

		dismissViaAlarmActivityUi(firstNotification, alarmMessage)
		assertThat(harness.audioManager.getStreamVolume(AudioManager.STREAM_ALARM)).isEqualTo(initialVolume)

		val (_, endNotification) = harness.awaitRingAndVerify(
			alarmId = scheduled.id,
			expectedTriggerTime = endTime,
			expectMission = false,
			expectedSoundUri = null,
			timeout = CHAINED_RING_TIMEOUT,
		)
		harness.awaitCondition(STATE_SETTLE_TIMEOUT) {
			harness.graph.alarmRepository.getAlarmById(scheduled.id)?.isReadyToUse == false
		}
		harness.dismissViaNotificationAction(endNotification)
		assertThat(harness.graph.alarmRepository.getAlarmById(scheduled.id)?.isReadyToUse).isFalse()
	}

	@Test
	fun repeatingSeriesWithSpecificSoundAndRepeatDaysRingsUntilEndTimeAndRollsOver() =
		runTest(timeout = SERIES_TEST_TIMEOUT) {
			val (startTime, endTime) = harness.buildSeriesWindow(
				leadSeconds = LEAD_TIME_SECONDS,
				frequencyInMin = ONE_MINUTE_FREQ,
				totalRings = TWO_RINGS,
			)
			val zoneId = ZoneId.systemDefault()
			val today = Instant.ofEpochMilli(startTime).atZone(zoneId).toLocalDate()
			val tomorrow = today.plusDays(1)
			val repeatDays = checkNotNull(RepeatDays.of(setOf(today.dayOfWeek, tomorrow.dayOfWeek)))
			val specificSoundUri = harness.resolveFirstDeviceAlarmSoundUri()

			val scheduled = harness.startSeries(
				AlarmData(
					startTime = startTime,
					endTime = endTime,
					message = "Specific sound repeat-days series",
					frequencyInMin = ONE_MINUTE_FREQ,
					sound = specificSoundUri,
					isReadyToUse = true,
					repeatDays = repeatDays,
					alarmVolume = null,
					ringDurationInMin = TWO_MINUTE_RING_DURATION,
					mission = null,
				)
			)

			val (_, firstNotification) = harness.awaitRingAndVerify(
				alarmId = scheduled.id,
				expectedTriggerTime = startTime,
				expectMission = false,
				expectedSoundUri = specificSoundUri,
				timeout = FIRST_RING_TIMEOUT,
			)
			harness.awaitCondition(STATE_SETTLE_TIMEOUT) {
				harness.alarmManager.nextAlarmClock?.triggerTime == endTime
			}
			harness.dismissViaNotificationAction(firstNotification)

			val (_, endNotification) = harness.awaitRingAndVerify(
				alarmId = scheduled.id,
				expectedTriggerTime = endTime,
				expectMission = false,
				expectedSoundUri = specificSoundUri,
				timeout = CHAINED_RING_TIMEOUT,
			)
			harness.awaitCondition(STATE_SETTLE_TIMEOUT) {
				val updated = harness.graph.alarmRepository.getAlarmById(scheduled.id)
				updated != null && updated.startTime > endTime && updated.isReadyToUse
			}
			harness.dismissViaNotificationAction(endNotification)

			val rolledOver = checkNotNull(harness.graph.alarmRepository.getAlarmById(scheduled.id))
			val rolledOverDate = Instant.ofEpochMilli(rolledOver.startTime).atZone(zoneId).toLocalDate()
			assertThat(rolledOver.isReadyToUse).isTrue()
			assertThat(rolledOverDate).isEqualTo(tomorrow)
			assertThat(harness.alarmManager.nextAlarmClock?.triggerTime).isEqualTo(rolledOver.startTime)
		}

	@Test
	fun mathMissionSeriesRingsUntilEndTimeWithOngoingNotification() = runTest(timeout = SERIES_TEST_TIMEOUT) {
		val (startTime, endTime) = harness.buildSeriesWindow(
			leadSeconds = LEAD_TIME_SECONDS,
			frequencyInMin = ONE_MINUTE_FREQ,
			totalRings = TWO_RINGS,
		)
		val specificSoundUri = harness.resolveFirstDeviceAlarmSoundUri()
		val scheduled = harness.startSeries(
			AlarmData(
				startTime = startTime,
				endTime = endTime,
				message = "Math mission E2E series",
				frequencyInMin = ONE_MINUTE_FREQ,
				sound = specificSoundUri,
				isReadyToUse = true,
				repeatDays = null,
				alarmVolume = null,
				ringDurationInMin = ONE_MINUTE_RING_DURATION,
				mission = MissionType.MATH,
			)
		)

		val (firstSession, firstNotification) = harness.awaitRingAndVerify(
			alarmId = scheduled.id,
			expectedTriggerTime = startTime,
			expectMission = true,
			expectedSoundUri = specificSoundUri,
			timeout = FIRST_RING_TIMEOUT,
		)
		harness.verifyMissionSwipeReposts(firstNotification, firstSession.ringKey)
		harness.awaitCondition(STATE_SETTLE_TIMEOUT) {
			harness.alarmManager.nextAlarmClock?.triggerTime == endTime
		}
		harness.dismissActiveAlarm(firstSession.intentData)

		val (endSession, _) = harness.awaitRingAndVerify(
			alarmId = scheduled.id,
			expectedTriggerTime = endTime,
			expectMission = true,
			expectedSoundUri = specificSoundUri,
			timeout = CHAINED_RING_TIMEOUT,
		)
		harness.awaitCondition(STATE_SETTLE_TIMEOUT) {
			harness.graph.alarmRepository.getAlarmById(scheduled.id)?.isReadyToUse == false
		}
		harness.dismissActiveAlarm(endSession.intentData)

		val finalAlarm = harness.graph.alarmRepository.getAlarmById(scheduled.id)
		assertThat(finalAlarm?.isReadyToUse).isFalse()
	}

	@Test
	fun typingMissionAlarmWithRandomSoundRingsWithOngoingNotification() =
		runTest(timeout = SINGLE_RING_TEST_TIMEOUT) {
			val (startTime, endTime) = harness.buildSeriesWindow(
				leadSeconds = LEAD_TIME_SECONDS,
				frequencyInMin = ONE_MINUTE_FREQ,
				totalRings = SINGLE_RING,
			)
			val scheduled = harness.startSeries(
				AlarmData(
					startTime = startTime,
					endTime = endTime,
					message = "Typing mission random sound",
					frequencyInMin = ONE_MINUTE_FREQ,
					sound = null,
					isReadyToUse = true,
					repeatDays = null,
					alarmVolume = CUSTOM_ALARM_VOLUME,
					ringDurationInMin = ONE_MINUTE_RING_DURATION,
					mission = MissionType.TYPING,
				)
			)

			val (session, notification) = harness.awaitRingAndVerify(
				alarmId = scheduled.id,
				expectedTriggerTime = startTime,
				expectMission = true,
				expectedSoundUri = null,
				timeout = FIRST_RING_TIMEOUT,
			)
			harness.verifyMissionSwipeReposts(notification, session.ringKey)
			harness.awaitCondition(STATE_SETTLE_TIMEOUT) {
				harness.graph.alarmRepository.getAlarmById(scheduled.id)?.isReadyToUse == false
			}
			harness.dismissActiveAlarm(session.intentData)

			val finalAlarm = harness.graph.alarmRepository.getAlarmById(scheduled.id)
			assertThat(finalAlarm?.isReadyToUse).isFalse()
		}

	private suspend fun dismissViaAlarmActivityUi(
		notification: Notification,
		expectedMessage: String,
	) {
		checkNotNull(notification.fullScreenIntent).send()
		val stopLabel = harness.context.getString(R.string.stop_button)
		composeTestRule.waitUntil(UI_WAIT_TIMEOUT_MS) {
			composeTestRule.onAllNodesWithText(stopLabel).fetchSemanticsNodes().isNotEmpty()
		}
		composeTestRule.onNodeWithText(expectedMessage).assertIsDisplayed()
		composeTestRule.onNodeWithText(stopLabel).performClick()
		harness.awaitCondition(STATE_SETTLE_TIMEOUT) {
			harness.graph.alarmSessionManager.activeAlarm.value == null &&
				harness.graph.alarmSessionManager.playbackState.value is PlayAlarm.PlaybackState.Idle
		}
	}
}
