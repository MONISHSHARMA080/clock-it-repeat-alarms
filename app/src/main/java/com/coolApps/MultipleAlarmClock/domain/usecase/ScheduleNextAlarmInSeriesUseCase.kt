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
	private val mutationSerializer: AlarmMutationSerializer,
) {
	suspend operator fun invoke(
		alarmId: Int,
		alarmTriggerTime: Long,
		nowEpochMillis: Long? = null,
	): Result<Unit, AlarmControllerError> = mutationSerializer.runExclusive(
		mapException = { exception -> AlarmControllerErrorSet.Unknown(internalErrorMessage = exception.toString()) },
	) {
		val alarmData = alarmRepository.getAlarmById(alarmId)
			?: return@runExclusive Result.Failure(
				AlarmControllerErrorSet.DatabaseOperationFailed(
					internalErrorMessage = "AlarmData not found for ID: $alarmId"
				)
			)

		if (!alarmData.isReadyToUse) {
			return@runExclusive Result.Success(Unit)
		}
		val error = scheduleForEnabledAlarm(
			alarmData = alarmData,
			alarmTriggerTime = alarmTriggerTime,
			overrideNow = nowEpochMillis,
		)
		if (error != null) Result.Failure(error) else Result.Success(Unit)
	}

	private suspend fun scheduleForEnabledAlarm(
		alarmData: AlarmData,
		alarmTriggerTime: Long,
		overrideNow: Long?,
	): AlarmControllerError? {
		val effectiveNow = overrideNow ?: System.currentTimeMillis()
		val nextAlarmTime = alarmData.getNextAlarmTriggerTime(maxOf(a = effectiveNow, b = alarmTriggerTime))
		return when {
			nextAlarmTime != null -> scheduleWithinWindow(
				alarmData = alarmData,
				nextAlarmTime = nextAlarmTime,
				overrideNow = overrideNow,
			)
			alarmData.repeatDays != null -> rollOverToNextRepeatDay(
				alarmData = alarmData,
				effectiveNow = effectiveNow,
				overrideNow = overrideNow,
			)
			else -> markSeriesFinished(alarmData)
		}
	}

	private suspend fun scheduleWithinWindow(
		alarmData: AlarmData,
		nextAlarmTime: Long,
		overrideNow: Long?,
	): AlarmControllerError? {
		return alarmScheduler.schedule(
			alarm = alarmData,
			triggerTimeMillis = nextAlarmTime,
			nowEpochMillis = overrideNow,
		).fold(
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
		effectiveNow: Long,
		overrideNow: Long?,
	): AlarmControllerError? {
		val newAlarm = alarmData.rollOverIfTimeIntervalPassed(
			maxOf(a = effectiveNow, b = alarmData.endTime + 1)
		).copy(isReadyToUse = true)
		val validationResult = newAlarm.validate(effectiveNow)
		if (validationResult != AlarmDataValidationResult.Success) {
			alarmRepository.updateAlarm(alarmData.copy(isReadyToUse = false))
			return AlarmControllerErrorSet.ValidationFailed(
				internalErrorMessage = validationResult.errorMessage()
			)
		}

		val rowsAffected = alarmRepository.updateAlarm(newAlarm)
		if (rowsAffected == 0) {
			return AlarmControllerErrorSet.DatabaseOperationFailed(
				internalErrorMessage = "No rows affected for alarmData:$newAlarm"
			)
		}

		return alarmScheduler.schedule(
			alarm = newAlarm,
			triggerTimeMillis = newAlarm.startTime,
			nowEpochMillis = overrideNow,
		).fold(
			onSuccess = { null },
			onError = { failure ->
				alarmRepository.updateAlarm(newAlarm.copy(isReadyToUse = false))
				alarmScheduler.cancel(newAlarm)
				failure
			}
		)
	}

	private suspend fun markSeriesFinished(alarmData: AlarmData): AlarmControllerError? {
		val rowsAffected = alarmRepository.updateAlarm(alarmData.copy(isReadyToUse = false))
		return if (rowsAffected == 0) {
			AlarmControllerErrorSet.DatabaseOperationFailed(
				internalErrorMessage = "No rows affected for alarmData:$alarmData"
			)
		} else {
			null
		}
	}
}
