package com.coolApps.MultipleAlarmClock.appfunctions

import androidx.appfunctions.AppFunctionSerializable
import java.time.LocalDate
import java.time.LocalTime

/** Parameters for scheduling a repeating alarm series in Clock It. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class ScheduleAlarmParams(
	/** Time of day when the alarm series begins ringing (must be before 23:59). */
	val startTime: LocalTime,
	/** Optional time of day when the alarm series stops ringing (same day, after startTime). Defaults to 45 minutes after startTime, capped at 23:59. */
	val endTime: LocalTime? = null,
	/** Optional interval in minutes between alarms in the series (1 to 700). Omit or pass 0 to default to 5 minutes. */
	val frequencyMinutes: Int = 0,
	/** Optional auto-dismiss ring duration per alarm in minutes (1 to 30). Omit or pass 0 to default to 2 minutes. */
	val ringDurationMinutes: Int = 0,
	/** Optional label or reminder message shown when the alarm rings. */
	val message: String? = null,
	/** Optional specific date for the alarm. Omit to schedule today if still in the future, otherwise on the next valid date. */
	val date: LocalDate? = null,
	/** Optional repeating weekday names (MONDAY through SUNDAY). Omit or pass an empty list for a one-time alarm. */
	val repeatWeekdays: List<String> = emptyList(),
)
