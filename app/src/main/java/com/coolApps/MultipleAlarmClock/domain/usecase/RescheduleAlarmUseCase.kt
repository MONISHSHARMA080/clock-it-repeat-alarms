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
) {
	suspend operator fun invoke(
		alarm: AlarmData,
		nowEpochMillis: Long = System.currentTimeMillis(),
		disableOnFailure: Boolean = true,
	): Result<Unit, ResetAlarmError> = Result.runCatching(
		{ exception -> AlarmControllerErrorSet.Unknown(internalErrorMessage = exception.toString()) }
	) {
		val newAlarm = alarm.rollOverIfTimeIntervalPassed(nowEpochMillis).copy(isReadyToUse = true)
		val newTriggerTime = newAlarm.getNextAlarmTriggerTime(nowEpochMillis)
			?: return Result.Failure(
				AlarmControllerErrorSet.ValidationFailed(
					internalErrorMessage = "Can't get first alarm to start the series: $newAlarm"
				)
			)

		val validationResult = newAlarm.validate(nowEpochMillis)
		if (validationResult != AlarmDataValidationResult.Success) {
			return Result.Failure(
				AlarmControllerErrorSet.ValidationFailed(
					internalErrorMessage = validationResult.errorMessage()
				)
			)
		}

		alarmRepository.updateAlarm(newAlarm)
		alarmScheduler.schedule(newAlarm, newTriggerTime).fold(
			onSuccess = {},
			onError = { failure ->
				if (disableOnFailure) {
					alarmRepository.updateAlarm(newAlarm.copy(isReadyToUse = false))
					alarmScheduler.cancel(newAlarm)
				}
				return Result.Failure(failure)
			}
		)
	}
}
