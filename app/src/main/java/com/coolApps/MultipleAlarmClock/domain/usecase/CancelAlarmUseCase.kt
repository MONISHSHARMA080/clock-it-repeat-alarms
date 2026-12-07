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
	private val mutationSerializer: AlarmMutationSerializer,
) {
	suspend operator fun invoke(alarm: AlarmData): Result<Unit, CancelAlarmHandlerError> =
		mutationSerializer.runExclusive(
			mapException = { exception -> AlarmControllerErrorSet.Unknown(internalErrorMessage = exception.toString()) },
		) {
			val currentAlarm = alarmRepository.getAlarmById(alarm.id)
				?: return@runExclusive Result.Failure(
					AlarmControllerErrorSet.DatabaseOperationFailed(
						internalErrorMessage = "No rows affected for alarmData:$alarm"
					)
				)
			val rowsAffected = alarmRepository.updateAlarm(currentAlarm.copy(isReadyToUse = false))
			if (rowsAffected == 0) {
				return@runExclusive Result.Failure(
					AlarmControllerErrorSet.DatabaseOperationFailed(
						internalErrorMessage = "No rows affected for alarmData:$currentAlarm"
					)
				)
			}
			alarmScheduler.cancel(currentAlarm).fold(
				onSuccess = { Result.Success(Unit) },
				onError = { failure ->
					alarmRepository.updateAlarm(currentAlarm)
					Result.Failure(failure)
				}
			)
		}
}
