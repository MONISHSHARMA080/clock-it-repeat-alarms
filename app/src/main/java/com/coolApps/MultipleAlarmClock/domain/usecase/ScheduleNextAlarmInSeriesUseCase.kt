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
	): Result<Unit, AlarmControllerError> = mutationSerializer.withExclusiveAccess {
		Result.runCatching(
			{ exception -> AlarmControllerErrorSet.Unknown(internalErrorMessage = exception.toString()) }
		) {
			val effectiveNow = nowEpochMillis ?: System.currentTimeMillis()
			val alarmData = alarmRepository.getAlarmById(alarmId)
				?: return@withExclusiveAccess Result.Failure(
					AlarmControllerErrorSet.DatabaseOperationFailed(
						internalErrorMessage = "AlarmData not found for ID: $alarmId"
					)
				)

			if (alarmData.isReadyToUse) {
				val error = scheduleForEnabledAlarm(alarmData, alarmTriggerTime, effectiveNow)
				if (error != null) return@withExclusiveAccess Result.Failure(error)
			}
		}
	}

	private suspend fun scheduleForEnabledAlarm(
		alarmData: AlarmData,
		alarmTriggerTime: Long,
		effectiveNow: Long,
	): AlarmControllerError? {
		val nextAlarmTime = alarmData.getNextAlarmTriggerTime(maxOf(a = effectiveNow, b = alarmTriggerTime))
		return when {
			nextAlarmTime != null -> scheduleWithinWindow(alarmData, nextAlarmTime, effectiveNow)
			alarmData.repeatDays != null -> rollOverToNextRepeatDay(alarmData, effectiveNow)
			else -> markSeriesFinished(alarmData)
		}
	}

	private suspend fun scheduleWithinWindow(
		alarmData: AlarmData,
		nextAlarmTime: Long,
		nowEpochMillis: Long,
	): AlarmControllerError? {
		return alarmScheduler.schedule(
			alarm = alarmData,
			triggerTimeMillis = nextAlarmTime,
			nowEpochMillis = nowEpochMillis,
		).fold(
			onSuccess = { null },
			onError = { error ->
				if (error is AlarmControllerErrorSet.ValidationFailed) {
					alarmRepository.updateAlarm(alarmData.copy(isReadyToUse = false))
				}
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
		val validationResult = newAlarm.validate(nowEpochMillis)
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
			nowEpochMillis = nowEpochMillis,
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
