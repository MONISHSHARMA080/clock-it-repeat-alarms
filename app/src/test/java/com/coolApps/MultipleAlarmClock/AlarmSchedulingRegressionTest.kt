package com.coolApps.MultipleAlarmClock

import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.local.AlarmDataValidationResult
import com.coolApps.MultipleAlarmClock.data.local.RepeatDays
import com.coolApps.MultipleAlarmClock.domain.model.AlarmControllerErrorSet
import com.coolApps.MultipleAlarmClock.domain.model.CancelAlarmError
import com.coolApps.MultipleAlarmClock.domain.model.ScheduleAlarmError
import com.coolApps.MultipleAlarmClock.domain.scheduler.AlarmScheduler
import com.coolApps.MultipleAlarmClock.domain.usecase.AlarmLifecycleLock
import com.coolApps.MultipleAlarmClock.domain.usecase.RescheduleAlarmUseCase
import com.coolApps.MultipleAlarmClock.domain.usecase.ScheduleNextAlarmInSeriesUseCase
import com.coolApps.MultipleAlarmClock.domain.usecase.StartAlarmSeriesUseCase
import com.coolApps.MultipleAlarmClock.util.Result
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class AlarmSchedulingRegressionTest {

	private class RecordingAlarmScheduler(
		private val shouldFailSchedule: Boolean = false,
		private val currentTimeProvider: (() -> Long)? = null,
	) : AlarmScheduler {
		val scheduled = mutableListOf<Pair<AlarmData, Long>>()
		val cancelled = mutableListOf<AlarmData>()

		override fun schedule(alarm: AlarmData, triggerTimeMillis: Long): Result<Unit, ScheduleAlarmError> {
			if (shouldFailSchedule) {
				return Result.Failure(AlarmControllerErrorSet.Unknown(internalErrorMessage = "schedule failed"))
			}
			val nowMs = currentTimeProvider?.invoke()
			if (nowMs != null && triggerTimeMillis <= nowMs) {
				return Result.Failure(
					AlarmControllerErrorSet.ValidationFailed(
						internalErrorMessage = "triggerTimeMillis ($triggerTimeMillis) must be > now ($nowMs)",
					)
				)
			}
			scheduled.add(alarm to triggerTimeMillis)
			return Result.Success(Unit)
		}

		override fun cancel(alarm: AlarmData): Result<Unit, CancelAlarmError> {
			cancelled.add(alarm)
			return Result.Success(Unit)
		}
	}

	@Test
	fun dstRolloverPreservesWallClockStartAndEndTime() {
		val nyZone = ZoneId.of("America/New_York")
		val beforeSpringForward = LocalDate.of(2026, 3, 7)
		val springForwardDay = LocalDate.of(2026, 3, 8)
		val startWall = LocalTime.of(1, 0)
		val endWall = LocalTime.of(4, 0)

		val alarm = AlarmData(
			id = 1,
			startTime = beforeSpringForward.atTime(startWall).atZone(nyZone).toInstant().toEpochMilli(),
			endTime = beforeSpringForward.atTime(endWall).atZone(nyZone).toInstant().toEpochMilli(),
			message = "DST test",
			frequencyInMin = 30,
			sound = null,
			isReadyToUse = true,
		)

		val nowAfterSaturdayWindow = beforeSpringForward.atTime(LocalTime.of(5, 0))
			.atZone(nyZone).toInstant().toEpochMilli()
		val rolled = alarm.rollOverIfTimeIntervalPassed(nowAfterSaturdayWindow, nyZone)

		val rolledStartZdt = Instant.ofEpochMilli(rolled.startTime).atZone(nyZone)
		val rolledEndZdt = Instant.ofEpochMilli(rolled.endTime).atZone(nyZone)
		assertThat(rolledStartZdt.toLocalDate()).isEqualTo(springForwardDay)
		assertThat(rolledStartZdt.toLocalTime()).isEqualTo(startWall)
		assertThat(rolledEndZdt.toLocalDate()).isEqualTo(springForwardDay)
		assertThat(rolledEndZdt.toLocalTime()).isEqualTo(endWall)
	}

	@Test
	fun tailWindowRolloverAdvancesDayWhenNoFutureTickRemains() {
		val utc = ZoneId.of("UTC")
		val day = LocalDate.of(2026, 5, 10)
		val alarm = AlarmData(
			id = 2,
			startTime = day.atTime(LocalTime.of(7, 0)).atZone(utc).toInstant().toEpochMilli(),
			endTime = day.atTime(LocalTime.of(7, 10)).atZone(utc).toInstant().toEpochMilli(),
			message = "Tail window",
			frequencyInMin = 7,
			sound = null,
			isReadyToUse = true,
		)

		val nowInTail = day.atTime(LocalTime.of(7, 8)).atZone(utc).toInstant().toEpochMilli()
		assertThat(alarm.getNextAlarmTriggerTime(nowInTail)).isNull()

		val rolled = alarm.rollOverIfTimeIntervalPassed(nowInTail, utc)
		val expectedNextDay = day.plusDays(1)
		assertThat(Instant.ofEpochMilli(rolled.startTime).atZone(utc).toLocalDate()).isEqualTo(expectedNextDay)
		assertThat(rolled.getNextAlarmTriggerTime(nowInTail)).isEqualTo(rolled.startTime)
	}

	@Test
	fun scheduleNextAlarmInSeriesSkipsDisabledAlarmAndHandlesDelayedTick() = runTest {
		val repo = FakeAlarmRepository()
		val scheduler = RecordingAlarmScheduler()
		val useCase = ScheduleNextAlarmInSeriesUseCase(repo, scheduler, AlarmLifecycleLock(StandardTestDispatcher(testScheduler)))

		val zone = ZoneId.systemDefault()
		val tomorrow = LocalDate.now(zone).plusDays(1)
		val startMs = tomorrow.atTime(LocalTime.of(7, 0)).atZone(zone).toInstant().toEpochMilli()
		val endMs = tomorrow.atTime(LocalTime.of(7, 30)).atZone(zone).toInstant().toEpochMilli()

		val disabledId = repo.saveAlarm(
			AlarmData(
				startTime = startMs,
				endTime = endMs,
				message = "Disabled",
				frequencyInMin = 5,
				sound = null,
				isReadyToUse = false,
			)
		).toInt()
		val disabledResult = useCase(disabledId, startMs, nowEpochMillis = startMs)
		assertThat(disabledResult).isInstanceOf(Result.Success::class.java)
		assertThat(scheduler.scheduled).isEmpty()

		val enabledId = repo.saveAlarm(
			AlarmData(
				startTime = startMs,
				endTime = endMs,
				message = "Delayed",
				frequencyInMin = 5,
				sound = null,
				isReadyToUse = true,
			)
		).toInt()
		val delayedNow = tomorrow.atTime(LocalTime.of(7, 12)).atZone(zone).toInstant().toEpochMilli()
		val expectedNext = tomorrow.atTime(LocalTime.of(7, 15)).atZone(zone).toInstant().toEpochMilli()

		val delayedResult = useCase(enabledId, startMs, nowEpochMillis = delayedNow)
		assertThat(delayedResult).isInstanceOf(Result.Success::class.java)
		assertThat(scheduler.scheduled).hasSize(1)
		assertThat(scheduler.scheduled.single().second).isEqualTo(expectedNext)
	}

	@Test
	fun rescheduleAlarmWithDisableOnFailureFalsePreservesIsReadyToUse() = runTest {
		val repo = FakeAlarmRepository()
		val failingScheduler = RecordingAlarmScheduler(shouldFailSchedule = true)
		val useCase = RescheduleAlarmUseCase(repo, failingScheduler, AlarmLifecycleLock(StandardTestDispatcher(testScheduler)))

		val zone = ZoneId.systemDefault()
		val tomorrow = LocalDate.now(zone).plusDays(1)
		val startMs = tomorrow.atTime(LocalTime.of(8, 0)).atZone(zone).toInstant().toEpochMilli()
		val endMs = tomorrow.atTime(LocalTime.of(9, 0)).atZone(zone).toInstant().toEpochMilli()
		val nowMs = tomorrow.atTime(LocalTime.of(7, 0)).atZone(zone).toInstant().toEpochMilli()

		val alarmId = repo.saveAlarm(
			AlarmData(
				startTime = startMs,
				endTime = endMs,
				message = "Boot reschedule",
				frequencyInMin = 15,
				sound = null,
				isReadyToUse = true,
			)
		).toInt()
		val saved = repo.getAlarmById(alarmId)!!

		val result = useCase(saved, nowEpochMillis = nowMs, disableOnFailure = false)
		assertThat(result).isInstanceOf(Result.Failure::class.java)
		assertThat(repo.getAlarmById(alarmId)?.isReadyToUse).isTrue()
	}

	@Test
	fun startAlarmSeriesPreservesExistingAlarmOnEditFailure() = runTest {
		val repo = FakeAlarmRepository()
		val failingScheduler = RecordingAlarmScheduler(shouldFailSchedule = true)
		val useCase = StartAlarmSeriesUseCase(repo, failingScheduler, AlarmLifecycleLock(StandardTestDispatcher(testScheduler)))

		val zone = ZoneId.systemDefault()
		val tomorrow = LocalDate.now(zone).plusDays(1)
		val startMs = tomorrow.atTime(LocalTime.of(9, 0)).atZone(zone).toInstant().toEpochMilli()
		val endMs = tomorrow.atTime(LocalTime.of(10, 0)).atZone(zone).toInstant().toEpochMilli()
		val nowMs = tomorrow.atTime(LocalTime.of(8, 0)).atZone(zone).toInstant().toEpochMilli()

		val existingId = repo.saveAlarm(
			AlarmData(
				startTime = startMs,
				endTime = endMs,
				message = "Original label",
				frequencyInMin = 10,
				sound = null,
				isReadyToUse = true,
			)
		).toInt()
		val original = repo.getAlarmById(existingId)!!
		val edited = original.copy(message = "Edited label", frequencyInMin = 20)

		val result = useCase(edited, nowEpochMillis = nowMs)
		assertThat(result).isInstanceOf(Result.Failure::class.java)

		val restored = repo.getAlarmById(existingId)
		assertThat(restored).isEqualTo(original.copy(isReadyToUse = false))
	}

	@Test
	fun rollOverSkipsDstSpringForwardGapDayWithAndWithoutRepeatDays() {
		val nyZone = ZoneId.of("America/New_York")
		val saturday = LocalDate.of(2026, 3, 7)
		val monday = LocalDate.of(2026, 3, 9)
		val nextSunday = LocalDate.of(2026, 3, 15)
		val startWall = LocalTime.of(2, 30)
		val endWall = LocalTime.of(3, 0)
		val nowAfterSaturdayWindow = saturday.atTime(LocalTime.of(5, 0))
			.atZone(nyZone).toInstant().toEpochMilli()

		val oneShotAlarm = AlarmData(
			id = 10,
			startTime = saturday.atTime(startWall).atZone(nyZone).toInstant().toEpochMilli(),
			endTime = saturday.atTime(endWall).atZone(nyZone).toInstant().toEpochMilli(),
			message = "DST gap one-shot",
			frequencyInMin = 10,
			sound = null,
			isReadyToUse = true,
		)
		val rolledOneShot = oneShotAlarm.rollOverIfTimeIntervalPassed(nowAfterSaturdayWindow, nyZone)
		assertThat(rolledOneShot.startTime).isLessThan(rolledOneShot.endTime)
		assertThat(Instant.ofEpochMilli(rolledOneShot.startTime).atZone(nyZone).toLocalDate()).isEqualTo(monday)
		assertThat(rolledOneShot.validate(nowAfterSaturdayWindow, nyZone)).isEqualTo(AlarmDataValidationResult.Success)

		val sundayRepeatAlarm = oneShotAlarm.copy(
			id = 11,
			repeatDays = RepeatDays.of(setOf(DayOfWeek.SUNDAY)),
		)
		val rolledSunday = sundayRepeatAlarm.rollOverIfTimeIntervalPassed(nowAfterSaturdayWindow, nyZone)
		assertThat(rolledSunday.startTime).isLessThan(rolledSunday.endTime)
		assertThat(Instant.ofEpochMilli(rolledSunday.startTime).atZone(nyZone).toLocalDate()).isEqualTo(nextSunday)
		assertThat(rolledSunday.validate(nowAfterSaturdayWindow, nyZone)).isEqualTo(AlarmDataValidationResult.Success)
	}

	@Test
	fun withLocalDatePreservesSameDayInvariantAfterTimezoneShiftAcrossMidnight() {
		val utc = ZoneId.of("UTC")
		val plusTwo = ZoneId.of("UTC+2")
		val createdDay = LocalDate.of(2026, 6, 1)
		val targetDay = LocalDate.of(2026, 6, 10)

		val alarm = AlarmData(
			id = 12,
			startTime = createdDay.atTime(LocalTime.of(21, 0)).atZone(utc).toInstant().toEpochMilli(),
			endTime = createdDay.atTime(LocalTime.of(22, 30)).atZone(utc).toInstant().toEpochMilli(),
			message = "TZ shift",
			frequencyInMin = 15,
			sound = null,
			isReadyToUse = true,
		)

		val rebased = alarm.withLocalDate(targetDay, plusTwo)
		val startZdt = Instant.ofEpochMilli(rebased.startTime).atZone(plusTwo)
		val endZdt = Instant.ofEpochMilli(rebased.endTime).atZone(plusTwo)
		assertThat(startZdt.toLocalDate()).isEqualTo(targetDay)
		assertThat(endZdt.toLocalDate()).isEqualTo(targetDay)
		assertThat(endZdt.toLocalTime()).isEqualTo(LocalTime.of(23, 59))

		val nowBeforeTarget = targetDay.atTime(LocalTime.of(12, 0)).atZone(plusTwo).toInstant().toEpochMilli()
		assertThat(rebased.validate(nowBeforeTarget, plusTwo)).isEqualTo(AlarmDataValidationResult.Success)
	}

	@Test
	fun overdueRepeatingAlarmRolloverSchedulesNextFutureTickInNextWindow() = runTest {
		val zone = ZoneId.systemDefault()
		val day1 = LocalDate.now(zone).plusDays(1)
		val day2 = day1.plusDays(1)
		val repeatDays = RepeatDays.of(setOf(day1.dayOfWeek, day2.dayOfWeek))

		val day1StartMs = day1.atTime(LocalTime.of(8, 0)).atZone(zone).toInstant().toEpochMilli()
		val day1EndMs = day1.atTime(LocalTime.of(9, 0)).atZone(zone).toInstant().toEpochMilli()
		val day2StartMs = day2.atTime(LocalTime.of(8, 0)).atZone(zone).toInstant().toEpochMilli()
		val day2EndMs = day2.atTime(LocalTime.of(9, 0)).atZone(zone).toInstant().toEpochMilli()
		val midWindowNowMs = day2.atTime(LocalTime.of(8, 15)).atZone(zone).toInstant().toEpochMilli()
		val expectedMidWindowTickMs = day2.atTime(LocalTime.of(8, 20)).atZone(zone).toInstant().toEpochMilli()
		val exactTickNowMs = expectedMidWindowTickMs
		val expectedAfterExactTickMs = day2.atTime(LocalTime.of(8, 30)).atZone(zone).toInstant().toEpochMilli()

		val repo = FakeAlarmRepository()
		var currentNowMs = midWindowNowMs
		val scheduler = RecordingAlarmScheduler(currentTimeProvider = { currentNowMs })
		val useCase = ScheduleNextAlarmInSeriesUseCase(repo, scheduler, AlarmLifecycleLock(StandardTestDispatcher(testScheduler)))

		val templateAlarm = AlarmData(
			startTime = day1StartMs,
			endTime = day1EndMs,
			message = "Overdue repeating rollover",
			frequencyInMin = 10L,
			sound = null,
			isReadyToUse = true,
			repeatDays = repeatDays,
		)
		val midWindowId = repo.saveAlarm(templateAlarm).toInt()
		val exactTickId = repo.saveAlarm(templateAlarm).toInt()

		val midWindowResult = useCase(
			alarmId = midWindowId,
			alarmTriggerTime = day1EndMs,
			nowEpochMillis = midWindowNowMs,
		)
		assertThat(midWindowResult).isEqualTo(Result.Success(Unit))
		val updatedMidWindow = repo.getAlarmById(midWindowId)
		assertThat(updatedMidWindow).isNotNull()
		assertThat(updatedMidWindow!!.isReadyToUse).isTrue()
		assertThat(updatedMidWindow.startTime).isEqualTo(day2StartMs)
		assertThat(updatedMidWindow.endTime).isEqualTo(day2EndMs)
		assertThat(scheduler.scheduled).hasSize(1)
		assertThat(scheduler.scheduled[0].second).isEqualTo(expectedMidWindowTickMs)
		assertThat(scheduler.cancelled).isEmpty()

		currentNowMs = exactTickNowMs
		val exactTickResult = useCase(
			alarmId = exactTickId,
			alarmTriggerTime = day1EndMs,
			nowEpochMillis = exactTickNowMs,
		)
		assertThat(exactTickResult).isEqualTo(Result.Success(Unit))
		val updatedExactTick = repo.getAlarmById(exactTickId)
		assertThat(updatedExactTick).isNotNull()
		assertThat(updatedExactTick!!.isReadyToUse).isTrue()
		assertThat(updatedExactTick.startTime).isEqualTo(day2StartMs)
		assertThat(updatedExactTick.endTime).isEqualTo(day2EndMs)
		assertThat(scheduler.scheduled).hasSize(2)
		assertThat(scheduler.scheduled[1].second).isEqualTo(expectedAfterExactTickMs)
		assertThat(scheduler.cancelled).isEmpty()
	}
}
