package com.coolApps.MultipleAlarmClock.appfunctions

import androidx.appfunctions.AppFunctionSerializable
import java.time.LocalDate
import java.time.LocalTime

/** Summary of a saved alarm series in Clock It. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class ScheduledAlarm(
	/** Unique identifier of the alarm in Clock It. */
	val alarmId: Int,
	/** Time of day when the alarm series begins ringing. */
	val startTime: LocalTime,
	/** Time of day when the alarm series ends ringing. */
	val endTime: LocalTime,
	/** Scheduled date for the alarm series. */
	val scheduledDate: LocalDate,
	/** Interval in minutes between consecutive alarms in the series. */
	val frequencyMinutes: Int,
	/** Auto-dismiss ring duration per alarm in minutes. */
	val ringDurationMinutes: Int,
	/** Label or reminder message attached to the alarm. */
	val message: String,
	/** Repeating weekday names (MONDAY through SUNDAY), or empty for a one-time alarm. */
	val repeatWeekdays: List<String>,
	/** Whether the alarm series is currently enabled and scheduled. */
	val isEnabled: Boolean,
)
