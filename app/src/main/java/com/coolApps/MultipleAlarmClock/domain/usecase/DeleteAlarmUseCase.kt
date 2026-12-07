package com.coolApps.MultipleAlarmClock.domain.usecase

import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.domain.model.AlarmControllerErrorSet
import com.coolApps.MultipleAlarmClock.domain.model.DeleteAlarmHandlerError
import com.coolApps.MultipleAlarmClock.domain.repository.AlarmRepository
import com.coolApps.MultipleAlarmClock.domain.scheduler.AlarmScheduler
import com.coolApps.MultipleAlarmClock.util.Result
import dev.zacsweers.metro.Inject

@Inject
class DeleteAlarmUseCase(
	private val alarmRepository: AlarmRepository,
	private val alarmScheduler: AlarmScheduler,
	private val mutationSerializer: AlarmMutationSerializer,
) {
	suspend operator fun invoke(alarm: AlarmData): Result<Unit, DeleteAlarmHandlerError> =
		mutationSerializer.runExclusive(
			mapException = { exception -> AlarmControllerErrorSet.Unknown(internalErrorMessage = exception.toString()) },
		) {
			val currentAlarm = alarmRepository.getAlarmById(alarm.id)
				?: return@runExclusive Result.Failure(
					AlarmControllerErrorSet.DatabaseOperationFailed(
						internalErrorMessage = "No such alarm in the Db to delete, alarmData:$alarm, rowsAffected:0"
					)
				)
			val rowsAffected = alarmRepository.deleteAlarm(currentAlarm)
			if (rowsAffected == 0) {
				return@runExclusive Result.Failure(
					AlarmControllerErrorSet.DatabaseOperationFailed(
						internalErrorMessage = "No such alarm in the Db to delete, alarmData:$currentAlarm, rowsAffected:$rowsAffected"
					)
				)
			}
			alarmScheduler.cancel(currentAlarm).fold(
				onSuccess = { Result.Success(Unit) },
				onError = { failure ->
					if (failure is AlarmControllerErrorSet.Unknown) {
						alarmRepository.upsertAlarm(currentAlarm.copy(isReadyToUse = false))
					}
					Result.Failure(failure)
				}
			)
		}
}
