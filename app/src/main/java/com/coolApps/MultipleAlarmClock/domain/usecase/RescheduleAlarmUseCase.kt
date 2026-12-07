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
	): Result<Unit, ResetAlarmError> = mutationSerializer.runExclusive(
		mapException = { exception -> AlarmControllerErrorSet.Unknown(internalErrorMessage = exception.toString()) },
	) {
		resolveAndReschedule(
			alarmId = alarm.id,
			overrideNow = nowEpochMillis,
			disableOnFailure = disableOnFailure,
			requireCurrentlyEnabled = requireCurrentlyEnabled,
		)
	}

	private suspend fun resolveAndReschedule(
		alarmId: Int,
		overrideNow: Long?,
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
			else -> rescheduleStoredAlarm(currentAlarm, overrideNow, disableOnFailure)
		}
	}

	private suspend fun rescheduleStoredAlarm(
		currentAlarm: AlarmData,
		overrideNow: Long?,
		disableOnFailure: Boolean,
	): Result<Unit, ResetAlarmError> {
		val effectiveNow = overrideNow ?: System.currentTimeMillis()
		val newAlarm = currentAlarm.rollOverIfTimeIntervalPassed(effectiveNow).copy(isReadyToUse = true)
		val newTriggerTime = newAlarm.getNextAlarmTriggerTime(effectiveNow)
		val validationFailure = validateReschedule(newAlarm, newTriggerTime, effectiveNow)
		if (validationFailure != null) {
			disableIfRequired(currentAlarm, disableOnFailure)
			return Result.Failure(validationFailure)
		}

		alarmRepository.updateAlarm(newAlarm)
		return alarmScheduler.schedule(
			alarm = newAlarm,
			triggerTimeMillis = checkNotNull(newTriggerTime),
			nowEpochMillis = overrideNow,
		).fold(
			onSuccess = { Result.Success(Unit) },
			onError = { failure ->
				disableIfRequired(newAlarm, disableOnFailure)
				Result.Failure(failure)
			}
		)
	}

	private fun validateReschedule(
		newAlarm: AlarmData,
		newTriggerTime: Long?,
		effectiveNow: Long,
	): ResetAlarmError? {
		val validationResult = newAlarm.validate(effectiveNow)
		val errorMessage = when {
			newTriggerTime == null -> "Can't get first alarm to start the series: $newAlarm"
			validationResult != AlarmDataValidationResult.Success -> validationResult.errorMessage()
			else -> null
		}
		return errorMessage?.let { AlarmControllerErrorSet.ValidationFailed(internalErrorMessage = it) }
	}

	private suspend fun disableIfRequired(
		alarm: AlarmData,
		disableOnFailure: Boolean,
	) {
		if (disableOnFailure) {
			alarmRepository.updateAlarm(alarm.copy(isReadyToUse = false))
			alarmScheduler.cancel(alarm)
		}
	}
}
