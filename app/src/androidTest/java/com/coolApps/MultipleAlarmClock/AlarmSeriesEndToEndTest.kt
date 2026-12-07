package com.coolApps.MultipleAlarmClock

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.local.RepeatDays
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneId
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val LEAD_TIME_SECONDS = 8L
private const val ONE_MINUTE_FREQ = 1L
private const val TWO_RINGS = 2
private const val SINGLE_RING = 1
private const val CUSTOM_ALARM_VOLUME = 0.5f
private const val ONE_MINUTE_RING_DURATION = 1L
private const val TWO_MINUTE_RING_DURATION = 2L
private val SETUP_TIMEOUT = 30.seconds
private val FIRST_RING_TIMEOUT = 30.seconds
private val CHAINED_RING_TIMEOUT = 90.seconds
private val STATE_SETTLE_TIMEOUT = 15.seconds
private val SERIES_TEST_TIMEOUT = 3.minutes
private val SINGLE_RING_TEST_TIMEOUT = 2.minutes

@RunWith(AndroidJUnit4::class)
@LargeTest
class AlarmSeriesEndToEndTest {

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
		val scheduled = harness.startSeries(
			AlarmData(
				startTime = startTime,
				endTime = endTime,
				message = "Random sound E2E series",
				frequencyInMin = ONE_MINUTE_FREQ,
				sound = null,
				isReadyToUse = true,
				repeatDays = null,
				alarmVolume = CUSTOM_ALARM_VOLUME,
				ringDurationInMin = ONE_MINUTE_RING_DURATION,
				mission = null,
			)
		)

		val firstSession = harness.awaitRingAndVerify(
			alarmId = scheduled.id,
			expectedTriggerTime = startTime,
			expectMission = false,
			timeout = FIRST_RING_TIMEOUT,
		)
		harness.awaitCondition(STATE_SETTLE_TIMEOUT) {
			harness.alarmManager.nextAlarmClock?.triggerTime == endTime
		}
		harness.dismissActiveAlarm(firstSession.intentData)

		val endSession = harness.awaitRingAndVerify(
			alarmId = scheduled.id,
			expectedTriggerTime = endTime,
			expectMission = false,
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

			val firstSession = harness.awaitRingAndVerify(
				alarmId = scheduled.id,
				expectedTriggerTime = startTime,
				expectMission = false,
				timeout = FIRST_RING_TIMEOUT,
			)
			harness.awaitCondition(STATE_SETTLE_TIMEOUT) {
				harness.alarmManager.nextAlarmClock?.triggerTime == endTime
			}
			harness.dismissActiveAlarm(firstSession.intentData)

			val endSession = harness.awaitRingAndVerify(
				alarmId = scheduled.id,
				expectedTriggerTime = endTime,
				expectMission = false,
				timeout = CHAINED_RING_TIMEOUT,
			)
			harness.awaitCondition(STATE_SETTLE_TIMEOUT) {
				val updated = harness.graph.alarmRepository.getAlarmById(scheduled.id)
				updated != null && updated.startTime > endTime && updated.isReadyToUse
			}
			harness.dismissActiveAlarm(endSession.intentData)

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

		val firstSession = harness.awaitRingAndVerify(
			alarmId = scheduled.id,
			expectedTriggerTime = startTime,
			expectMission = true,
			timeout = FIRST_RING_TIMEOUT,
		)
		harness.awaitCondition(STATE_SETTLE_TIMEOUT) {
			harness.alarmManager.nextAlarmClock?.triggerTime == endTime
		}
		harness.dismissActiveAlarm(firstSession.intentData)

		val endSession = harness.awaitRingAndVerify(
			alarmId = scheduled.id,
			expectedTriggerTime = endTime,
			expectMission = true,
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

			val session = harness.awaitRingAndVerify(
				alarmId = scheduled.id,
				expectedTriggerTime = startTime,
				expectMission = true,
				timeout = FIRST_RING_TIMEOUT,
			)
			harness.awaitCondition(STATE_SETTLE_TIMEOUT) {
				harness.graph.alarmRepository.getAlarmById(scheduled.id)?.isReadyToUse == false
			}
			harness.dismissActiveAlarm(session.intentData)

			val finalAlarm = harness.graph.alarmRepository.getAlarmById(scheduled.id)
			assertThat(finalAlarm?.isReadyToUse).isFalse()
		}
}
