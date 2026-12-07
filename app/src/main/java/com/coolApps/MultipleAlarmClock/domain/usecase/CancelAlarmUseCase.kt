package com.coolApps.MultipleAlarmClock.domain.usecase

import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.domain.model.AlarmControllerErrorSet
import com.coolApps.MultipleAlarmClock.domain.model.CancelAlarmHandlerError
import com.coolApps.MultipleAlarmClock.domain.repository.AlarmRepository
import com.coolApps.MultipleAlarmClock.domain.scheduler.AlarmScheduler
import com.coolApps.MultipleAlarmClock.util.Result
import dev.zacsweers.metro.Inject

@Inject
class CancelAlarmUseCase(
	private val alarmRepository: AlarmRepository,
	private val alarmScheduler: AlarmScheduler,
	private val lifecycleLock: AlarmLifecycleLock,
) {
	suspend operator fun invoke(alarm: AlarmData): Result<Unit, CancelAlarmHandlerError> =
		lifecycleLock.withLock {
			cancelLocked(alarm)
		}

	private suspend fun cancelLocked(alarm: AlarmData): Result<Unit, CancelAlarmHandlerError> {
		return Result.runCatching(
			{ exception -> AlarmControllerErrorSet.Unknown(internalErrorMessage = exception.toString()) }
		) {
			val previousAlarm = disableInRepository(alarm)
				?: return Result.Failure(
					AlarmControllerErrorSet.DatabaseOperationFailed(
						internalErrorMessage = "No rows affected for alarmData:$alarm"
					)
				)
			alarmScheduler.cancel(previousAlarm).fold(
				onSuccess = {},
				onError = { failure ->
					alarmRepository.updateAlarm(previousAlarm)
					return Result.Failure(failure)
				}
			)
		}
	}

	private suspend fun disableInRepository(alarm: AlarmData): AlarmData? {
		val currentAlarm = alarmRepository.getAlarmById(alarm.id) ?: return null
		val rowsAffected = alarmRepository.updateAlarm(currentAlarm.copy(isReadyToUse = false))
		return currentAlarm.takeIf { rowsAffected > 0 }
	}
}
