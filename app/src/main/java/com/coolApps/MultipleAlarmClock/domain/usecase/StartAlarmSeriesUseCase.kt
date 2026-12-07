package com.coolApps.MultipleAlarmClock.domain.usecase

import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.local.AlarmDataValidationResult
import com.coolApps.MultipleAlarmClock.domain.model.AlarmControllerErrorSet
import com.coolApps.MultipleAlarmClock.domain.model.StartAlarmSeriesHandlerError
import com.coolApps.MultipleAlarmClock.domain.repository.AlarmRepository
import com.coolApps.MultipleAlarmClock.domain.scheduler.AlarmScheduler
import com.coolApps.MultipleAlarmClock.util.Result
import dev.zacsweers.metro.Inject

@Inject
class StartAlarmSeriesUseCase(
	private val alarmRepository: AlarmRepository,
	private val alarmScheduler: AlarmScheduler,
	private val mutationSerializer: AlarmMutationSerializer,
) {
	suspend operator fun invoke(
		alarm: AlarmData,
		nowEpochMillis: Long? = null,
	): Result<AlarmData, StartAlarmSeriesHandlerError> = mutationSerializer.withExclusiveAccess {
		Result.runCatching(
			{ exception -> AlarmControllerErrorSet.Unknown(internalErrorMessage = exception.toString()) }
		) {
			val effectiveNow = nowEpochMillis ?: System.currentTimeMillis()
			val readyAlarm = alarm.copy(isReadyToUse = true)
			val validation = readyAlarm.validate(effectiveNow)
			if (validation != AlarmDataValidationResult.Success) {
				return@withExclusiveAccess Result.Failure(
					AlarmControllerErrorSet.ValidationFailed(
						internalErrorMessage = "AlarmData validation failed, and res:$validation"
					)
				)
			}

			val triggerTime = readyAlarm.getNextAlarmTriggerTime(effectiveNow)
				?: return@withExclusiveAccess Result.Failure(
					AlarmControllerErrorSet.ValidationFailed(
						internalErrorMessage = "Can't get first alarm to start the series: $readyAlarm"
					)
				)

			return@withExclusiveAccess persistAndSchedule(readyAlarm, triggerTime, effectiveNow)
		}
	}

	private suspend fun persistAndSchedule(
		readyAlarm: AlarmData,
		triggerTime: Long,
		effectiveNow: Long,
	): Result<AlarmData, StartAlarmSeriesHandlerError> {
		val previousAlarm = if (readyAlarm.id != 0) alarmRepository.getAlarmById(readyAlarm.id) else null
		val upsertResult = alarmRepository.upsertAlarm(readyAlarm)
		val insertedAlarm = if (upsertResult == -1L) {
			readyAlarm
		} else {
			readyAlarm.copy(id = upsertResult.toInt())
		}

		return alarmScheduler.schedule(
			alarm = insertedAlarm,
			triggerTimeMillis = triggerTime,
			nowEpochMillis = effectiveNow,
		).fold(
			onSuccess = { Result.Success(insertedAlarm) },
			onError = { failure ->
				rollbackFailedStart(
					upsertResult = upsertResult,
					insertedAlarm = insertedAlarm,
					previousAlarm = previousAlarm,
					failure = failure,
					nowEpochMillis = effectiveNow,
				)
				Result.Failure(failure)
			}
		)
	}

	private suspend fun rollbackFailedStart(
		upsertResult: Long,
		insertedAlarm: AlarmData,
		previousAlarm: AlarmData?,
		failure: StartAlarmSeriesHandlerError,
		nowEpochMillis: Long,
	) {
		when {
			upsertResult != -1L && failure is AlarmControllerErrorSet.ValidationFailed -> {
				alarmRepository.deleteAlarm(insertedAlarm)
				alarmScheduler.cancel(insertedAlarm)
			}
			previousAlarm != null -> restorePreviousAlarm(previousAlarm, nowEpochMillis)
			else -> {
				alarmRepository.updateAlarm(insertedAlarm.copy(isReadyToUse = false))
				alarmScheduler.cancel(insertedAlarm)
			}
		}
	}

	private suspend fun restorePreviousAlarm(
		previousAlarm: AlarmData,
		nowEpochMillis: Long,
	) {
		if (!previousAlarm.isReadyToUse) {
			alarmRepository.updateAlarm(previousAlarm)
			alarmScheduler.cancel(previousAlarm)
			return
		}
		val previousTriggerTime = previousAlarm.getNextAlarmTriggerTime(nowEpochMillis)
		val isRescheduled = previousTriggerTime != null &&
			alarmScheduler.schedule(
				alarm = previousAlarm,
				triggerTimeMillis = previousTriggerTime,
				nowEpochMillis = nowEpochMillis,
			).isOk()
		if (isRescheduled) {
			alarmRepository.updateAlarm(previousAlarm)
		} else {
			alarmRepository.updateAlarm(previousAlarm.copy(isReadyToUse = false))
			alarmScheduler.cancel(previousAlarm)
		}
	}
}
