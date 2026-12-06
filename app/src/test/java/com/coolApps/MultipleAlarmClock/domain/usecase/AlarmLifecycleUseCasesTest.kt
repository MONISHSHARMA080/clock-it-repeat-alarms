package com.coolApps.MultipleAlarmClock.domain.usecase

import com.coolApps.MultipleAlarmClock.FakeAlarmRepository
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.domain.model.AlarmControllerErrorSet
import com.coolApps.MultipleAlarmClock.domain.model.CancelAlarmError
import com.coolApps.MultipleAlarmClock.domain.model.ScheduleAlarmError
import com.coolApps.MultipleAlarmClock.domain.scheduler.AlarmScheduler
import com.coolApps.MultipleAlarmClock.util.Result
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

private fun epochMillis(date: LocalDate, hour: Int, minute: Int): Long =
	ZonedDateTime.of(date, LocalTime.of(hour, minute), ZoneId.systemDefault())
		.toInstant()
		.toEpochMilli()

private fun sampleAlarm(
	date: LocalDate = LocalDate.of(2026, 12, 10),
	startHour: Int = 8,
	endHour: Int = 9,
	isReadyToUse: Boolean = true,
): AlarmData = AlarmData(
	startTime = epochMillis(date, startHour, 0),
	endTime = epochMillis(date, endHour, 0),
	message = "Morning alarm",
	frequencyInMin = 15,
	sound = null,
	isReadyToUse = isReadyToUse,
)

class AlarmLifecycleUseCasesTest {

	private class FakeAlarmScheduler(
		private val scheduleResult: Result<Unit, ScheduleAlarmError> = Result.Success(Unit),
		private val cancelResult: Result<Unit, CancelAlarmError> = Result.Success(Unit),
	) : AlarmScheduler {
		val scheduled = mutableListOf<Pair<AlarmData, Long>>()
		val cancelled = mutableListOf<AlarmData>()

		override fun schedule(alarm: AlarmData, triggerTimeMillis: Long): Result<Unit, ScheduleAlarmError> {
			scheduled.add(alarm to triggerTimeMillis)
			return scheduleResult
		}

		override fun cancel(alarm: AlarmData): Result<Unit, CancelAlarmError> {
			cancelled.add(alarm)
			return cancelResult
		}
	}

	@Test
	fun startAlarmSeries_persistsEnabledAlarmAndSchedulesFirstTrigger() = runTest {
		val repo = FakeAlarmRepository()
		val scheduler = FakeAlarmScheduler()
		val cancelUseCase = CancelAlarmUseCase(repo, scheduler)
		val startUseCase = StartAlarmSeriesUseCase(repo, scheduler, cancelUseCase)
		val draftAlarm = sampleAlarm(isReadyToUse = false)

		val result = startUseCase(
			alarm = draftAlarm,
			nowEpochMillis = draftAlarm.startTime - 60_000L,
		)

		assertThat(result).isInstanceOf(Result.Success::class.java)
		val saved = (result as Result.Success).value
		assertThat(saved.id).isGreaterThan(0)
		assertThat(saved.isReadyToUse).isTrue()
		assertThat(repo.getAlarmById(saved.id)).isEqualTo(saved)
		assertThat(scheduler.scheduled).containsExactly(saved to draftAlarm.startTime)
	}

	@Test
	fun startAlarmSeries_rejectsInvalidAlarmWithoutPersistingOrScheduling() = runTest {
		val repo = FakeAlarmRepository()
		val scheduler = FakeAlarmScheduler()
		val cancelUseCase = CancelAlarmUseCase(repo, scheduler)
		val startUseCase = StartAlarmSeriesUseCase(repo, scheduler, cancelUseCase)
		val date = LocalDate.of(2026, 12, 10)
		val invalidAlarm = sampleAlarm(date = date, startHour = 9, endHour = 8)

		val result = startUseCase(
			alarm = invalidAlarm,
			nowEpochMillis = epochMillis(date, 7, 0),
		)

		assertThat(result).isInstanceOf(Result.Failure::class.java)
		assertThat((result as Result.Failure).errorClass)
			.isInstanceOf(AlarmControllerErrorSet.ValidationFailed::class.java)
		assertThat(repo.all()).isEmpty()
		assertThat(scheduler.scheduled).isEmpty()
	}

	@Test
	fun startAlarmSeries_deletesInsertedAlarmWhenSchedulerFailsValidation() = runTest {
		val repo = FakeAlarmRepository()
		val failure = AlarmControllerErrorSet.ValidationFailed(internalErrorMessage = "invalid trigger")
		val scheduler = FakeAlarmScheduler(scheduleResult = Result.Failure(failure))
		val cancelUseCase = CancelAlarmUseCase(repo, scheduler)
		val startUseCase = StartAlarmSeriesUseCase(repo, scheduler, cancelUseCase)
		val alarm = sampleAlarm()

		val result = startUseCase(
			alarm = alarm,
			nowEpochMillis = alarm.startTime - 60_000L,
		)

		assertThat(result).isEqualTo(Result.Failure(failure))
		assertThat(repo.all()).isEmpty()
	}

	@Test
	fun startAlarmSeries_disablesAndCancelsAlarmWhenSchedulerFailsUnexpectedly() = runTest {
		val repo = FakeAlarmRepository()
		val failure = AlarmControllerErrorSet.PendingIntentNotFound(internalErrorMessage = "missing pending intent")
		val scheduler = FakeAlarmScheduler(scheduleResult = Result.Failure(failure))
		val cancelUseCase = CancelAlarmUseCase(repo, scheduler)
		val startUseCase = StartAlarmSeriesUseCase(repo, scheduler, cancelUseCase)
		val alarm = sampleAlarm()

		val result = startUseCase(
			alarm = alarm,
			nowEpochMillis = alarm.startTime - 60_000L,
		)

		assertThat(result).isEqualTo(Result.Failure(failure))
		assertThat(repo.all()).hasSize(1)
		assertThat(repo.all().first().isReadyToUse).isFalse()
		assertThat(scheduler.cancelled).hasSize(1)
	}

	@Test
	fun cancelAlarm_disablesAlarmInRepositoryAndCancelsInScheduler() = runTest {
		val repo = FakeAlarmRepository()
		val scheduler = FakeAlarmScheduler()
		val cancelUseCase = CancelAlarmUseCase(repo, scheduler)
		val savedId = repo.saveAlarm(sampleAlarm(isReadyToUse = true)).toInt()
		val storedAlarm = checkNotNull(repo.getAlarmById(savedId))

		val result = cancelUseCase(storedAlarm)

		assertThat(result).isEqualTo(Result.Success(Unit))
		assertThat(repo.getAlarmById(savedId)?.isReadyToUse).isFalse()
		assertThat(scheduler.cancelled).containsExactly(storedAlarm)
	}

	@Test
	fun cancelAlarm_returnsDatabaseFailureWhenAlarmDoesNotExist() = runTest {
		val repo = FakeAlarmRepository()
		val scheduler = FakeAlarmScheduler()
		val cancelUseCase = CancelAlarmUseCase(repo, scheduler)
		val missingAlarm = sampleAlarm().copy(id = 999)

		val result = cancelUseCase(missingAlarm)

		assertThat(result).isInstanceOf(Result.Failure::class.java)
		assertThat((result as Result.Failure).errorClass)
			.isInstanceOf(AlarmControllerErrorSet.DatabaseOperationFailed::class.java)
		assertThat(scheduler.cancelled).isEmpty()
	}

	@Test
	fun cancelAlarm_restoresOriginalEnabledStateWhenSchedulerCancelFails() = runTest {
		val repo = FakeAlarmRepository()
		val failure = AlarmControllerErrorSet.CancellingAlarmError(internalErrorMessage = "cancel failed")
		val scheduler = FakeAlarmScheduler(cancelResult = Result.Failure(failure))
		val cancelUseCase = CancelAlarmUseCase(repo, scheduler)
		val savedId = repo.saveAlarm(sampleAlarm(isReadyToUse = true)).toInt()
		val storedAlarm = checkNotNull(repo.getAlarmById(savedId))

		val result = cancelUseCase(storedAlarm)

		assertThat(result).isEqualTo(Result.Failure(failure))
		assertThat(repo.getAlarmById(savedId)?.isReadyToUse).isTrue()
	}

	@Test
	fun deleteAlarm_removesAlarmFromRepositoryAndCancelsInScheduler() = runTest {
		val repo = FakeAlarmRepository()
		val scheduler = FakeAlarmScheduler()
		val deleteUseCase = DeleteAlarmUseCase(repo, scheduler, StandardTestDispatcher(testScheduler))
		val savedId = repo.saveAlarm(sampleAlarm(isReadyToUse = true)).toInt()
		val storedAlarm = checkNotNull(repo.getAlarmById(savedId))

		val result = deleteUseCase(storedAlarm)

		assertThat(result).isEqualTo(Result.Success(Unit))
		assertThat(repo.getAlarmById(savedId)).isNull()
		assertThat(scheduler.cancelled).containsExactly(storedAlarm)
	}

	@Test
	fun deleteAlarm_restoresDisabledAlarmWhenSchedulerReturnsUnknownFailure() = runTest {
		val repo = FakeAlarmRepository()
		val failure = AlarmControllerErrorSet.Unknown(internalErrorMessage = "alarm manager failed")
		val scheduler = FakeAlarmScheduler(cancelResult = Result.Failure(failure))
		val deleteUseCase = DeleteAlarmUseCase(repo, scheduler, StandardTestDispatcher(testScheduler))
		val savedId = repo.saveAlarm(sampleAlarm(isReadyToUse = true)).toInt()
		val storedAlarm = checkNotNull(repo.getAlarmById(savedId))

		val result = deleteUseCase(storedAlarm)

		assertThat(result).isEqualTo(Result.Failure(failure))
		assertThat(repo.getAlarmById(savedId)?.isReadyToUse).isFalse()
	}
}
