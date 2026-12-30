package com.coolApps.MultipleAlarmClock.appfunctions

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionAppUnknownException
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionElementNotFoundException
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import com.coolApps.MultipleAlarmClock.AlarmApp
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.di.AppGraph
import kotlinx.coroutines.withContext
import java.time.ZoneId

/**
 * Exposes Clock It alarm management capabilities to Android AI agents such as Gemini
 * via Jetpack AppFunctions.
 */
@RequiresApi(Build.VERSION_CODES.BAKLAVA)
@AppFunctionServiceEntryPoint(
	serviceName = "ClockItAppFunctionService",
	appFunctionXmlFileName = "clockit_app_function_service",
)
abstract class BaseClockItAppFunctionService : AppFunctionService() {

	private val appGraph: AppGraph
		get() = (applicationContext as? AlarmApp)?.graph
			?: throw AppFunctionAppUnknownException("Clock It application graph is unavailable.")

	/**
	 * Schedules a new repeating alarm series in Clock It.
	 *
	 * @param params Alarm start time, optional end time window, repeat interval, ring duration,
	 * message, date, and repeating weekdays.
	 * @return The scheduled alarm summary including its generated alarm ID.
	 */
	@AppFunctionDeclaration(isDescribedByKDoc = true)
	suspend fun scheduleAlarm(
		params: ScheduleAlarmParams,
	): ScheduledAlarm = withContext(appGraph.ioDispatcher) {
		val nowEpochMillis = System.currentTimeMillis()
		val zoneId = ZoneId.systemDefault()
		val alarmData = params.toAlarmData(
			nowEpochMillis = nowEpochMillis,
			zoneId = zoneId,
		)
		startAndMap(
			alarm = alarmData,
			nowEpochMillis = nowEpochMillis,
			zoneId = zoneId,
		)
	}

	/**
	 * Lists saved repeating alarm series in Clock It.
	 *
	 * @param onlyEnabled When true, returns only currently enabled alarms; when false, returns all
	 * saved alarms.
	 * @return The matching list of alarms ordered as stored in Clock It.
	 */
	@AppFunctionDeclaration(isDescribedByKDoc = true)
	suspend fun listAlarms(
		onlyEnabled: Boolean = false,
	): List<ScheduledAlarm> = withContext(appGraph.ioDispatcher) {
		val zoneId = ZoneId.systemDefault()
		val alarms = appGraph.alarmRepository.getAllAlarms()
		val filtered = if (onlyEnabled) alarms.filter { it.isReadyToUse } else alarms
		filtered.map { it.toScheduledAlarm(zoneId = zoneId) }
	}

	/**
	 * Enables or disables an existing alarm series in Clock It by its ID.
	 *
	 * @param alarmId The unique ID of the alarm to toggle (obtainable via listAlarms).
	 * @param isEnabled True to enable and schedule the alarm, or false to turn it off.
	 * @return The updated alarm summary reflecting its new enabled state.
	 */
	@AppFunctionDeclaration(isDescribedByKDoc = true)
	suspend fun setAlarmEnabled(
		alarmId: Int,
		isEnabled: Boolean,
	): ScheduledAlarm = withContext(appGraph.ioDispatcher) {
		if (alarmId <= 0) {
			throw AppFunctionInvalidArgumentException("alarmId must be a positive integer.")
		}
		val zoneId = ZoneId.systemDefault()
		val existing = appGraph.alarmRepository.getAlarmById(alarmId)
			?: throw AppFunctionElementNotFoundException("No alarm found with ID $alarmId.")

		if (isEnabled) {
			val nowEpochMillis = System.currentTimeMillis()
			val rolledAlarm = existing.rollOverIfTimeIntervalPassed(
				nowEpochMillis = nowEpochMillis,
				zoneId = zoneId,
			)
			startAndMap(
				alarm = rolledAlarm,
				nowEpochMillis = nowEpochMillis,
				zoneId = zoneId,
			)
		} else {
			appGraph.cancelAlarmUseCase(existing).fold(
				onSuccess = { existing.copy(isReadyToUse = false).toScheduledAlarm(zoneId = zoneId) },
				onError = { error -> throw error.toAppFunctionException() },
			)
		}
	}

	private suspend fun startAndMap(
		alarm: AlarmData,
		nowEpochMillis: Long,
		zoneId: ZoneId,
	): ScheduledAlarm = appGraph.startAlarmSeriesUseCase(
		alarm = alarm,
		nowEpochMillis = nowEpochMillis,
	).fold(
		onSuccess = { saved -> saved.toScheduledAlarm(zoneId = zoneId) },
		onError = { error -> throw error.toAppFunctionException() },
	)
}
