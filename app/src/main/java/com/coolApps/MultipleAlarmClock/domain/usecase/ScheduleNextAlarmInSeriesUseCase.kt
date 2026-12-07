package com.coolApps.MultipleAlarmClock.domain.usecase

import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.local.AlarmDataValidationResult
import com.coolApps.MultipleAlarmClock.domain.model.AlarmControllerError
import com.coolApps.MultipleAlarmClock.domain.model.AlarmControllerErrorSet
import com.coolApps.MultipleAlarmClock.domain.repository.AlarmRepository
import com.coolApps.MultipleAlarmClock.domain.scheduler.AlarmScheduler
import com.coolApps.MultipleAlarmClock.util.Result
import dev.zacsweers.metro.Inject

@Inject
class ScheduleNextAlarmInSeriesUseCase(
	private val alarmRepository: AlarmRepository,
	private val alarmScheduler: AlarmScheduler,
	private val lifecycleLock: AlarmLifecycleLock,
) {
	suspend operator fun invoke(
		alarmId: Int,
		alarmTriggerTime: Long,
		nowEpochMillis: Long? = null,
	): Result<Unit, AlarmControllerError> = lifecycleLock.withLock {
		scheduleNextLocked(
			alarmId = alarmId,
			alarmTriggerTime = alarmTriggerTime,
			nowEpochMillis = nowEpochMillis ?: System.currentTimeMillis(),
		)
	}

	private suspend fun scheduleNextLocked(
		alarmId: Int,
		alarmTriggerTime: Long,
		nowEpochMillis: Long,
	): Result<Unit, AlarmControllerError> {
		return Result.runCatching(
			{ exception -> AlarmControllerErrorSet.Unknown(internalErrorMessage = exception.toString()) }
		) {
			val alarmData = alarmRepository.getAlarmById(alarmId)
				?: return Result.Failure(
					AlarmControllerErrorSet.DatabaseOperationFailed(
						internalErrorMessage = "AlarmData not found for ID: $alarmId"
					)
				)

			if (alarmData.isReadyToUse) {
				val nextAlarmTime = alarmData.getNextAlarmTriggerTime(maxOf(a = nowEpochMillis, b = alarmTriggerTime))
				val error = when {
					nextAlarmTime != null -> scheduleWithinWindow(alarmData, nextAlarmTime)
					alarmData.repeatDays != null -> rollOverToNextRepeatDay(alarmData, nowEpochMillis)
					else -> markSeriesFinished(alarmData)
				}
				if (error != null) return Result.Failure(error)
			}
		}
	}

	private suspend fun scheduleWithinWindow(
		alarmData: AlarmData,
		nextAlarmTime: Long,
	): AlarmControllerError? {
		return alarmScheduler.schedule(alarmData, nextAlarmTime).fold(
			onSuccess = { null },
			onError = { error ->
				alarmRepository.updateAlarm(alarmData.copy(isReadyToUse = false))
				alarmScheduler.cancel(alarmData)
				error
			}
		)
	}

	private suspend fun rollOverToNextRepeatDay(
		alarmData: AlarmData,
		nowEpochMillis: Long,
	): AlarmControllerError? {
		val newAlarm = alarmData.rollOverIfTimeIntervalPassed(
			maxOf(a = nowEpochMillis, b = alarmData.endTime + 1)
		).copy(isReadyToUse = true)
		val nextTriggerTime = newAlarm.getNextAlarmTriggerTime(nowEpochMillis)
		val validationError = validateRollover(newAlarm, nextTriggerTime, nowEpochMillis)
		if (validationError != null) {
			alarmRepository.updateAlarm(alarmData.copy(isReadyToUse = false))
			alarmScheduler.cancel(alarmData)
			return validationError
		}

		val rowsAffected = alarmRepository.updateAlarm(newAlarm)
		if (rowsAffected == 0) {
			return AlarmControllerErrorSet.DatabaseOperationFailed(
				internalErrorMessage = "No rows affected for alarmData:$newAlarm"
			)
		}

		return alarmScheduler.schedule(newAlarm, checkNotNull(nextTriggerTime)).fold(
			onSuccess = { null },
			onError = { failure ->
				alarmRepository.updateAlarm(newAlarm.copy(isReadyToUse = false))
				alarmScheduler.cancel(newAlarm)
				failure
			}
		)
	}

	private fun validateRollover(
		newAlarm: AlarmData,
		nextTriggerTime: Long?,
		nowEpochMillis: Long,
	): AlarmControllerError? {
		val validationResult = newAlarm.validate(nowEpochMillis)
		return when {
			validationResult != AlarmDataValidationResult.Success -> AlarmControllerErrorSet.ValidationFailed(
				internalErrorMessage = validationResult.errorMessage()
			)
			nextTriggerTime == null -> AlarmControllerErrorSet.ValidationFailed(
				internalErrorMessage = "Can't get next trigger after rollover: $newAlarm"
			)
			else -> null
		}
	}

	private suspend fun markSeriesFinished(alarmData: AlarmData): AlarmControllerError? {
		val rowsAffected = alarmRepository.updateAlarm(alarmData.copy(isReadyToUse = false))
		alarmScheduler.cancel(alarmData)
		return if (rowsAffected == 0) {
			AlarmControllerErrorSet.DatabaseOperationFailed(
				internalErrorMessage = "No rows affected for alarmData:$alarmData"
			)
		} else {
			null
		}
	}
}
