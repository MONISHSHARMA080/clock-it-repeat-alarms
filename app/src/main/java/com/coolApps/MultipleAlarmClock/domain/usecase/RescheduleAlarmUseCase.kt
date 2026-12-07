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
	private val mutationSerializer: AlarmMutationSerializer,
) {
	suspend operator fun invoke(
		alarm: AlarmData,
		nowEpochMillis: Long? = null,
		disableOnFailure: Boolean = true,
		requireCurrentlyEnabled: Boolean = false,
	): Result<Unit, ResetAlarmError> = mutationSerializer.withExclusiveAccess {
		Result.runCatching(
			{ exception -> AlarmControllerErrorSet.Unknown(internalErrorMessage = exception.toString()) }
		) {
			val effectiveNow = nowEpochMillis ?: System.currentTimeMillis()
			return@withExclusiveAccess resolveAndReschedule(
				alarmId = alarm.id,
				effectiveNow = effectiveNow,
				disableOnFailure = disableOnFailure,
				requireCurrentlyEnabled = requireCurrentlyEnabled,
			)
		}
	}

	private suspend fun resolveAndReschedule(
		alarmId: Int,
		effectiveNow: Long,
		disableOnFailure: Boolean,
		requireCurrentlyEnabled: Boolean,
	): Result<Unit, ResetAlarmError> {
		val currentAlarm = alarmRepository.getAlarmById(alarmId)
		return when {
			currentAlarm == null && requireCurrentlyEnabled -> Result.Success(Unit)
			currentAlarm == null -> Result.Failure(
				AlarmControllerErrorSet.DatabaseOperationFailed(
					internalErrorMessage = "AlarmData not found for ID: $alarmId"
				)
			)
			requireCurrentlyEnabled && !currentAlarm.isReadyToUse -> Result.Success(Unit)
			else -> rescheduleStoredAlarm(currentAlarm, effectiveNow, disableOnFailure)
		}
	}

	private suspend fun rescheduleStoredAlarm(
		currentAlarm: AlarmData,
		effectiveNow: Long,
		disableOnFailure: Boolean,
	): Result<Unit, ResetAlarmError> {
		val newAlarm = currentAlarm.rollOverIfTimeIntervalPassed(effectiveNow).copy(isReadyToUse = true)
		val newTriggerTime = newAlarm.getNextAlarmTriggerTime(effectiveNow)
			?: return Result.Failure(
				AlarmControllerErrorSet.ValidationFailed(
					internalErrorMessage = "Can't get first alarm to start the series: $newAlarm"
				)
			)

		val validationResult = newAlarm.validate(effectiveNow)
		if (validationResult != AlarmDataValidationResult.Success) {
			return Result.Failure(
				AlarmControllerErrorSet.ValidationFailed(
					internalErrorMessage = validationResult.errorMessage()
				)
			)
		}

		alarmRepository.updateAlarm(newAlarm)
		return alarmScheduler.schedule(
			alarm = newAlarm,
			triggerTimeMillis = newTriggerTime,
			nowEpochMillis = effectiveNow,
		).fold(
			onSuccess = { Result.Success(Unit) },
			onError = { failure ->
				if (disableOnFailure) {
					alarmRepository.updateAlarm(newAlarm.copy(isReadyToUse = false))
					alarmScheduler.cancel(newAlarm)
				}
				Result.Failure(failure)
			}
		)
	}
}
