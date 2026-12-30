package com.coolApps.MultipleAlarmClock.appfunctions

import androidx.appfunctions.AppFunctionAppUnknownException
import androidx.appfunctions.AppFunctionException
import androidx.appfunctions.AppFunctionInvalidArgumentException
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.local.RepeatDays
import com.coolApps.MultipleAlarmClock.domain.model.AlarmControllerError
import com.coolApps.MultipleAlarmClock.domain.model.AlarmControllerErrorSet
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

private const val MINUTES_PER_HOUR = 60
private const val DEFAULT_WINDOW_MINUTES = 45
private const val MAX_MINUTE_OF_DAY = 23 * MINUTES_PER_HOUR + 59
private const val DEFAULT_FREQUENCY_MINUTES = 5L
private const val MIN_FREQUENCY_MINUTES = 1L
private const val MAX_FREQUENCY_MINUTES = 700L
private const val DEFAULT_RING_DURATION_MINUTES = 2L
private const val MIN_RING_DURATION_MINUTES = 1L
private const val MAX_RING_DURATION_MINUTES = 30L

internal fun ScheduleAlarmParams.toAlarmData(
	nowEpochMillis: Long,
	zoneId: ZoneId,
): AlarmData {
	val normalizedStart = startTime.withSecond(0).withNano(0)
	val resolvedEndTime = resolveEndTime(startTime = normalizedStart, requestedEndTime = endTime)
	val resolvedFrequency = resolveBoundedMinutes(
		rawValue = frequencyMinutes,
		defaultValue = DEFAULT_FREQUENCY_MINUTES,
		minValue = MIN_FREQUENCY_MINUTES,
		maxValue = MAX_FREQUENCY_MINUTES,
		fieldName = "frequencyMinutes",
	)
	val resolvedRingDuration = resolveBoundedMinutes(
		rawValue = ringDurationMinutes,
		defaultValue = DEFAULT_RING_DURATION_MINUTES,
		minValue = MIN_RING_DURATION_MINUTES,
		maxValue = MAX_RING_DURATION_MINUTES,
		fieldName = "ringDurationMinutes",
	)
	val resolvedRepeatDays = parseRepeatDays(repeatWeekdays)
	val targetDate = date ?: Instant.ofEpochMilli(nowEpochMillis).atZone(zoneId).toLocalDate()

	val startMillis = targetDate.atTime(normalizedStart).atZone(zoneId).toInstant().toEpochMilli()
	val endMillis = targetDate.atTime(resolvedEndTime).atZone(zoneId).toInstant().toEpochMilli()

	val candidate = AlarmData(
		startTime = startMillis,
		endTime = endMillis,
		message = message.orEmpty().trim(),
		frequencyInMin = resolvedFrequency,
		sound = null,
		isReadyToUse = true,
		repeatDays = resolvedRepeatDays,
		ringDurationInMin = resolvedRingDuration,
	)

	return if (date == null) {
		candidate.rollOverIfTimeIntervalPassed(nowEpochMillis = nowEpochMillis, zoneId = zoneId)
	} else {
		candidate
	}
}

internal fun AlarmData.toScheduledAlarm(zoneId: ZoneId): ScheduledAlarm {
	val startZoned = Instant.ofEpochMilli(startTime).atZone(zoneId)
	val endZoned = Instant.ofEpochMilli(endTime).atZone(zoneId)
	return ScheduledAlarm(
		alarmId = id,
		startTime = startZoned.toLocalTime(),
		endTime = endZoned.toLocalTime(),
		scheduledDate = startZoned.toLocalDate(),
		frequencyMinutes = frequencyInMin.toInt(),
		ringDurationMinutes = ringDurationInMin.toInt(),
		message = message,
		repeatWeekdays = repeatDays?.toSet()?.sortedBy { it.value }?.map { it.name }.orEmpty(),
		isEnabled = isReadyToUse,
	)
}

internal fun AlarmControllerError.toAppFunctionException(): AppFunctionException {
	val detail = internalErrorMessage.ifBlank { "Unable to update alarm." }
	return when (this) {
		is AlarmControllerErrorSet.ValidationFailed -> AppFunctionInvalidArgumentException(detail)
		is AlarmControllerErrorSet.DatabaseOperationFailed,
		is AlarmControllerErrorSet.PendingIntentNotFound,
		is AlarmControllerErrorSet.Unknown -> AppFunctionAppUnknownException(detail)
	}
}

private fun resolveEndTime(startTime: LocalTime, requestedEndTime: LocalTime?): LocalTime {
	if (requestedEndTime != null) {
		val normalizedEnd = requestedEndTime.withSecond(0).withNano(0)
		if (!normalizedEnd.isAfter(startTime)) {
			throw AppFunctionInvalidArgumentException("endTime must be after startTime on the same day.")
		}
		return normalizedEnd
	}
	val startMinutes = startTime.hour * MINUTES_PER_HOUR + startTime.minute
	val endMinutes = (startMinutes + DEFAULT_WINDOW_MINUTES).coerceAtMost(MAX_MINUTE_OF_DAY)
	if (endMinutes <= startMinutes) {
		throw AppFunctionInvalidArgumentException("startTime must be before 23:59.")
	}
	return LocalTime.of(endMinutes / MINUTES_PER_HOUR, endMinutes % MINUTES_PER_HOUR)
}

private fun resolveBoundedMinutes(
	rawValue: Int,
	defaultValue: Long,
	minValue: Long,
	maxValue: Long,
	fieldName: String,
): Long {
	if (rawValue == 0) return defaultValue
	val value = rawValue.toLong()
	if (value !in minValue..maxValue) {
		throw AppFunctionInvalidArgumentException("$fieldName must be between $minValue and $maxValue minutes.")
	}
	return value
}

private fun parseRepeatDays(weekdayNames: List<String>): RepeatDays? {
	val parsed = weekdayNames
		.asSequence()
		.map { it.trim().uppercase(Locale.ROOT) }
		.filter { it.isNotEmpty() }
		.map { raw ->
			DayOfWeek.entries.firstOrNull { it.name == raw }
				?: throw AppFunctionInvalidArgumentException(
					"Invalid weekday '$raw'. Use MONDAY through SUNDAY."
				)
		}
		.toSet()
	return RepeatDays.of(parsed)
}
