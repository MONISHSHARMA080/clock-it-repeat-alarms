package com.coolApps.MultipleAlarmClock.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType
import com.coolApps.MultipleAlarmClock.util.UiText
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

@Serializable
@Entity(indices = [Index(value = ["startTime", "endTime"])])
data class AlarmData(
	@PrimaryKey(autoGenerate = true) val id: Int = 0,
	@ColumnInfo(name = "startTime") val startTime: Long,
	@ColumnInfo(name = "endTime") val endTime: Long,
	@ColumnInfo(name = "message") val message: String,
	@ColumnInfo(name = "freq_used_to_skip_start_alarm") val frequencyInMin: Long,
	val sound: String?,
	@ColumnInfo(name = "is_ready_to_use") val isReadyToUse: Boolean,
	@ColumnInfo(name = "repeat_days", defaultValue = "NULL") val repeatDays: RepeatDays? = null,
	@ColumnInfo(name = "alarm_volume", defaultValue = "NULL") val alarmVolume: Float? = null,
	@ColumnInfo(name = "ring_duration_in_min", defaultValue = "2") val ringDurationInMin: Long = 2,
	@ColumnInfo(name = "mission", defaultValue = "NULL") val mission: MissionType? = null,
) {
	/**
	 * SQLite on API 33 cannot drop columns, so the retired max-volume column stays mapped for
	 * Room's schema check. Nothing reads or writes it.
	 */
	@ColumnInfo(name = "is_force_loud_volume", defaultValue = "0")
	var legacyForceLoudVolume: Boolean = false

	override fun toString(): String {
		return "AlarmData: startTime:${getDateTimeFormatted(startTime)}, endTime:${getDateTimeFormatted(endTime)}, message:$message freqGottenAfterCallback:$frequencyInMin ringDurationInMin:$ringDurationInMin alarmSoundUri:$sound repeatDays:$repeatDays, id:$id, isREadyToUse:$isReadyToUse, alarmVolume:$alarmVolume, mission:${mission ?: "none"}"
	}

	val startTimeCalendar: Calendar get() = Calendar.getInstance().apply { timeInMillis = startTime }

	val endTimeCalendar: Calendar get() = Calendar.getInstance().apply { timeInMillis = endTime }

	@Suppress("DataClassContainsFunctions")
	fun withLocalDate(targetDate: LocalDate, zoneId: ZoneId = ZoneId.systemDefault()): AlarmData {
		val startLocalTime = Instant.ofEpochMilli(startTime).atZone(zoneId).toLocalTime()
		val rawEndLocalTime = Instant.ofEpochMilli(endTime).atZone(zoneId).toLocalTime()
		val endLocalTime = if (rawEndLocalTime.isBefore(startLocalTime)) END_OF_DAY_TIME else rawEndLocalTime
		val newStart = targetDate.atTime(startLocalTime).atZone(zoneId).toInstant().toEpochMilli()
		val newEnd = targetDate.atTime(endLocalTime).atZone(zoneId).toInstant().toEpochMilli()
		return copy(
			startTime = newStart,
			endTime = newEnd,
		)
	}

	@Suppress("DataClassContainsFunctions")
	fun rollOverIfTimeIntervalPassed(
		nowEpochMillis: Long = System.currentTimeMillis(),
		zoneId: ZoneId = ZoneId.systemDefault(),
	): AlarmData {
		if (frequencyInMin <= 0L || startTime >= endTime) return this

		val nowDate = Instant.ofEpochMilli(nowEpochMillis).atZone(zoneId).toLocalDate()
		var targetDate = Instant.ofEpochMilli(startTime).atZone(zoneId).toLocalDate()
		val isCurrentValid = repeatDays?.isSet(targetDate.dayOfWeek) != false &&
			getNextAlarmTriggerTime(nowEpochMillis) != null
		if (isCurrentValid) return this

		if (targetDate.isBefore(nowDate)) {
			targetDate = nowDate
		}

		repeat(MAX_ROLLOVER_SEARCH_DAYS) {
			val alignedDate = repeatDays?.nextRepeatDate(targetDate) ?: targetDate
			val candidate = withLocalDate(alignedDate, zoneId)
			if (candidate.startTime < candidate.endTime && candidate.getNextAlarmTriggerTime(nowEpochMillis) != null) {
				return candidate
			}
			targetDate = alignedDate.plusDays(1)
		}

		return this
	}

	@Suppress("DataClassContainsFunctions")
	fun alarmTimeSequence(): Sequence<Long> = sequence {
		val stepMillis = getFreqInMillisecond()
		if (stepMillis <= 0L) return@sequence
		var current = startTime
		while (current <= endTime) {
			yield(current)
			current += stepMillis
		}
	}

	@Suppress("DataClassContainsFunctions")
	fun getNextAlarmTriggerTime(nowEpochMillis: Long = System.currentTimeMillis()): Long? {
		return alarmTimeSequence().firstOrNull { it > nowEpochMillis }
	}

	@Suppress("DataClassContainsFunctions")
	fun getFreqInMillisecond(): Long {
		return this.frequencyInMin * MILLIS_PER_MINUTE
	}

	@Suppress("DataClassContainsFunctions")
	fun validate(
		nowEpochMillis: Long = System.currentTimeMillis(),
		zoneId: ZoneId = ZoneId.systemDefault(),
	): AlarmDataValidationResult {
		val rangeError = validateBasicRanges(this)
		if (rangeError != null) return rangeError

		val startZdt = Instant.ofEpochMilli(startTime).atZone(zoneId)
		val endZdt = Instant.ofEpochMilli(endTime).atZone(zoneId)

		if (startZdt.toLocalDate() != endZdt.toLocalDate()) {
			return AlarmDataValidationResult.DifferentDate(
				"StartTime:${timeFormatted(startTime, zoneId)} and endTime:${timeFormatted(endTime, zoneId)} must have same date"
			)
		}

		if (endTime < nowEpochMillis) {
			return AlarmDataValidationResult.IntervalNotInFuture(
				"StartTime:${timeFormatted(startTime, zoneId)} should be in future ahead of now:${timeFormatted(nowEpochMillis, zoneId)}."
			)
		}

		if (repeatDays != null) {
			val localDate = startZdt.toLocalDate()
			if (!repeatDays.isSet(localDate.dayOfWeek)) {
				return AlarmDataValidationResult.WeekdayMismatch(
					"Start date weekday (${localDate.dayOfWeek}) is not in configured repeatDays ($repeatDays)"
				)
			}
		}

		return AlarmDataValidationResult.Success
	}

	private companion object {
		const val MILLIS_PER_MINUTE = 60_000L
		const val MAX_ROLLOVER_SEARCH_DAYS = 366
		const val END_OF_DAY_HOUR = 23
		const val END_OF_DAY_MINUTE = 59
		val END_OF_DAY_TIME: LocalTime = LocalTime.of(END_OF_DAY_HOUR, END_OF_DAY_MINUTE)
	}
}

private const val MIN_FREQUENCY_MIN = 1L
private const val MAX_FREQUENCY_MIN = 700L
private const val MIN_RING_DURATION_MIN = 1L
private const val MAX_RING_DURATION_MIN = 30L

private fun validateBasicRanges(alarm: AlarmData): AlarmDataValidationResult? {
	if (alarm.startTime >= alarm.endTime) {
		return AlarmDataValidationResult.TimeIntervalError(
			errorMessage = "StartTime:${formatTimeForUserDisplay(alarm.startTime)} must be less than endTime:${formatTimeForUserDisplay(alarm.endTime)}.",
			errorMessageToDisplayToUser = UiText.StringResource(
				resId = R.string.alarm_error_fix_alarm_time,
				args = arrayOf(formatTimeForUserDisplay(alarm.startTime))
			)
		)
	}
	if (alarm.frequencyInMin !in MIN_FREQUENCY_MIN..MAX_FREQUENCY_MIN) {
		return AlarmDataValidationResult.Frequency("Expected a value between 1 to 700 minutes, but Got ${alarm.frequencyInMin}")
	}
	if (alarm.ringDurationInMin !in MIN_RING_DURATION_MIN..MAX_RING_DURATION_MIN) {
		return AlarmDataValidationResult.RingDuration("Expected a value between 1 to 30 minutes, but Got ${alarm.ringDurationInMin}")
	}
	return null
}

private fun getDateTimeFormatted(time: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
	val formatter = DateTimeFormatter.ofPattern("hh:mm a dd/MM/yyyy", Locale.getDefault())
	return Instant.ofEpochMilli(time).atZone(zoneId).format(formatter)
}

private fun formatTimeForUserDisplay(x: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
	val formatter = DateTimeFormatter.ofPattern("h:mm:ss a", Locale.getDefault())
	return Instant.ofEpochMilli(x).atZone(zoneId).format(formatter)
}

private fun timeFormatted(x: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
	val formatter = DateTimeFormatter.ofPattern("h:mm:ss a yyyy-MM-dd", Locale.getDefault())
	return Instant.ofEpochMilli(x).atZone(zoneId).format(formatter)
}

/**[IntervalNotInFuture]-increment the date to fix that*/
sealed class AlarmDataValidationResult(
	private val errorMessage: String? = null,
) {
	data object Success : AlarmDataValidationResult()

	/** startTime must be less than end time*/
	data class TimeIntervalError(
		val errorMessage: String,
		val errorMessageToDisplayToUser: UiText.StringResource,
	) : AlarmDataValidationResult(errorMessage)

	data class IntervalNotInFuture(val errorMessage: String) : AlarmDataValidationResult(errorMessage)
	data class DifferentDate(val errorMessage: String) : AlarmDataValidationResult(errorMessage)
	data class Frequency(val errorMessage: String) : AlarmDataValidationResult(errorMessage)
	data class RingDuration(val errorMessage: String) : AlarmDataValidationResult(errorMessage)
	data class WeekdayMismatch(val errorMessage: String) : AlarmDataValidationResult(errorMessage)

	override fun toString(): String {
		val err = if (errorMessage.isNullOrEmpty()) {
			""
		} else {
			"ErrorMessage: $errorMessage"
		}
		val className = when (this) {
			Success -> "Success"
			is TimeIntervalError -> "TimeIntervalError"
			is IntervalNotInFuture -> "IntervalNotInFuture"
			is DifferentDate -> "DifferentDate"
			is Frequency -> "Frequency"
			is RingDuration -> "RingDuration"
			is WeekdayMismatch -> "WeekdayMismatch"
		}
		return "$className, $err "
	}

	fun isFailure(): Boolean {
		return this !is Success
	}

	fun errorMessage(): String {
		return when (this) {
			Success -> ""
			is TimeIntervalError -> this.errorMessage
			is IntervalNotInFuture -> this.errorMessage
			is DifferentDate -> this.errorMessage
			is Frequency -> this.errorMessage
			is RingDuration -> this.errorMessage
			is WeekdayMismatch -> this.errorMessage
		}
	}
}
