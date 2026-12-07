package com.coolApps.MultipleAlarmClock.domain.usecase

import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.local.AlarmDataValidationResult
import com.coolApps.MultipleAlarmClock.domain.model.AlarmControllerErrorSet
import com.coolApps.MultipleAlarmClock.domain.model.ResetAlarmError
import com.coolApps.MultipleAlarmClock.domain.repository.AlarmRepository
import com.coolApps.MultipleAlarmClock.domain.scheduler.AlarmScheduler
import com.coolApps.MultipleAlarmClock.util.Result
import dev.zacsweers.metro.Inject

@Inject
class RescheduleAlarmUseCase(
	private val alarmRepository: AlarmRepository,
	private val alarmScheduler: AlarmScheduler,
	private val lifecycleLock: AlarmLifecycleLock,
) {
	suspend operator fun invoke(
		alarm: AlarmData,
		nowEpochMillis: Long? = null,
		disableOnFailure: Boolean = true,
		requireCurrentlyEnabled: Boolean = false,
	): Result<Unit, ResetAlarmError> = lifecycleLock.withLock {
		rescheduleLocked(
			alarm = alarm,
			nowEpochMillis = nowEpochMillis ?: System.currentTimeMillis(),
			disableOnFailure = disableOnFailure,
			requireCurrentlyEnabled = requireCurrentlyEnabled,
		)
	}

	private suspend fun rescheduleLocked(
		alarm: AlarmData,
		nowEpochMillis: Long,
		disableOnFailure: Boolean,
		requireCurrentlyEnabled: Boolean,
	): Result<Unit, ResetAlarmError> = Result.runCatching(
		{ exception -> AlarmControllerErrorSet.Unknown(internalErrorMessage = exception.toString()) }
	) {
		val liveAlarm = alarmRepository.getAlarmById(alarm.id)
		if (liveAlarm == null) {
			if (!requireCurrentlyEnabled) {
				return Result.Failure(
					AlarmControllerErrorSet.DatabaseOperationFailed(
						internalErrorMessage = "AlarmData not found for ID: ${alarm.id}"
					)
				)
			}
		} else if (!requireCurrentlyEnabled || liveAlarm.isReadyToUse) {
			val error = rescheduleLiveAlarm(
				liveAlarm = liveAlarm,
				nowEpochMillis = nowEpochMillis,
				disableOnFailure = disableOnFailure,
			)
			if (error != null) return Result.Failure(error)
		}
	}

	private suspend fun rescheduleLiveAlarm(
		liveAlarm: AlarmData,
		nowEpochMillis: Long,
		disableOnFailure: Boolean,
	): ResetAlarmError? {
		val newAlarm = liveAlarm.rollOverIfTimeIntervalPassed(nowEpochMillis).copy(isReadyToUse = true)
		val newTriggerTime = newAlarm.getNextAlarmTriggerTime(nowEpochMillis)
		val validationResult = newAlarm.validate(nowEpochMillis)
		val preScheduleError = when {
			newTriggerTime == null -> AlarmControllerErrorSet.ValidationFailed(
				internalErrorMessage = "Can't get first alarm to start the series: $newAlarm"
			)
			validationResult != AlarmDataValidationResult.Success -> AlarmControllerErrorSet.ValidationFailed(
				internalErrorMessage = validationResult.errorMessage()
			)
			else -> null
		}
		if (preScheduleError != null) {
			disableIfNeeded(liveAlarm, disableOnFailure)
			return preScheduleError
		}
		return persistAndSchedule(newAlarm, checkNotNull(newTriggerTime), disableOnFailure)
	}

	private suspend fun persistAndSchedule(
		newAlarm: AlarmData,
		newTriggerTime: Long,
		disableOnFailure: Boolean,
	): ResetAlarmError? {
		val rowsAffected = alarmRepository.updateAlarm(newAlarm)
		if (rowsAffected == 0) {
			return AlarmControllerErrorSet.DatabaseOperationFailed(
				internalErrorMessage = "No rows affected for alarmData:$newAlarm"
			)
		}
		return alarmScheduler.schedule(newAlarm, newTriggerTime).fold(
			onSuccess = { null },
			onError = { failure ->
				if (disableOnFailure) {
					alarmRepository.updateAlarm(newAlarm.copy(isReadyToUse = false))
					alarmScheduler.cancel(newAlarm)
				}
				failure
			}
		)
	}

	private suspend fun disableIfNeeded(
		sourceAlarm: AlarmData,
		disableOnFailure: Boolean,
	) {
		if (disableOnFailure && sourceAlarm.isReadyToUse) {
			alarmRepository.updateAlarm(sourceAlarm.copy(isReadyToUse = false))
			alarmScheduler.cancel(sourceAlarm)
		}
	}
}
