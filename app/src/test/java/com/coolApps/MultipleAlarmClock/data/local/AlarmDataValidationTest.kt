package com.coolApps.MultipleAlarmClock.data.local

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

private val baseDate: LocalDate = LocalDate.of(2026, 12, 10)

private fun epochMillis(date: LocalDate, hour: Int, minute: Int): Long =
	ZonedDateTime.of(date, LocalTime.of(hour, minute), ZoneId.systemDefault())
		.toInstant()
		.toEpochMilli()

private fun validAlarm(
	frequencyInMin: Long = 15,
	ringDurationInMin: Long = 2,
	repeatDays: RepeatDays? = null,
): AlarmData = AlarmData(
	startTime = epochMillis(baseDate, 8, 0),
	endTime = epochMillis(baseDate, 9, 0),
	message = "Validation test",
	frequencyInMin = frequencyInMin,
	sound = null,
	isReadyToUse = true,
	repeatDays = repeatDays,
	ringDurationInMin = ringDurationInMin,
)

class AlarmDataValidationTest {

	private val nowMillis: Long = epochMillis(baseDate, 7, 0)

	@Test
	fun validate_returnsSuccessForValidFutureAlarm() {
		val alarm = validAlarm(
			repeatDays = RepeatDays.of(setOf(baseDate.dayOfWeek)),
		)

		assertThat(alarm.validate(nowMillis)).isEqualTo(AlarmDataValidationResult.Success)
	}

	@Test
	fun validate_returnsTimeIntervalErrorWhenStartEqualsOrExceedsEnd() {
		val startMillis = epochMillis(baseDate, 8, 0)
		val equalBounds = validAlarm().copy(startTime = startMillis, endTime = startMillis)
		val invertedBounds = validAlarm().copy(
			startTime = epochMillis(baseDate, 9, 0),
			endTime = epochMillis(baseDate, 8, 0),
		)

		assertThat(equalBounds.validate(nowMillis))
			.isInstanceOf(AlarmDataValidationResult.TimeIntervalError::class.java)
		assertThat(invertedBounds.validate(nowMillis))
			.isInstanceOf(AlarmDataValidationResult.TimeIntervalError::class.java)
	}

	@Test
	fun validate_returnsFrequencyErrorOutsideAllowedBounds() {
		assertThat(validAlarm(frequencyInMin = 0).validate(nowMillis))
			.isInstanceOf(AlarmDataValidationResult.Frequency::class.java)
		assertThat(validAlarm(frequencyInMin = 701).validate(nowMillis))
			.isInstanceOf(AlarmDataValidationResult.Frequency::class.java)
		assertThat(validAlarm(frequencyInMin = 1).validate(nowMillis))
			.isEqualTo(AlarmDataValidationResult.Success)
		assertThat(validAlarm(frequencyInMin = 700).validate(nowMillis))
			.isEqualTo(AlarmDataValidationResult.Success)
	}

	@Test
	fun validate_returnsRingDurationErrorOutsideAllowedBounds() {
		assertThat(validAlarm(ringDurationInMin = 0).validate(nowMillis))
			.isInstanceOf(AlarmDataValidationResult.RingDuration::class.java)
		assertThat(validAlarm(ringDurationInMin = 31).validate(nowMillis))
			.isInstanceOf(AlarmDataValidationResult.RingDuration::class.java)
		assertThat(validAlarm(ringDurationInMin = 1).validate(nowMillis))
			.isEqualTo(AlarmDataValidationResult.Success)
		assertThat(validAlarm(ringDurationInMin = 30).validate(nowMillis))
			.isEqualTo(AlarmDataValidationResult.Success)
	}

	@Test
	fun validate_returnsDifferentDateWhenIntervalCrossesMidnight() {
		val crossingMidnight = validAlarm().copy(
			startTime = epochMillis(baseDate, 23, 30),
			endTime = epochMillis(baseDate.plusDays(1), 0, 30),
		)

		assertThat(crossingMidnight.validate(nowMillis))
			.isInstanceOf(AlarmDataValidationResult.DifferentDate::class.java)
	}

	@Test
	fun validate_returnsIntervalNotInFutureWhenEndTimeIsInPast() {
		val pastNowMillis = epochMillis(baseDate, 9, 1)

		assertThat(validAlarm().validate(pastNowMillis))
			.isInstanceOf(AlarmDataValidationResult.IntervalNotInFuture::class.java)
	}

	@Test
	fun validate_returnsWeekdayMismatchWhenStartDateNotInRepeatDays() {
		val otherDay = baseDate.dayOfWeek.plus(1)
		val mismatchedAlarm = validAlarm(
			repeatDays = RepeatDays.of(setOf(otherDay)),
		)

		assertThat(mismatchedAlarm.validate(nowMillis))
			.isInstanceOf(AlarmDataValidationResult.WeekdayMismatch::class.java)
	}
}
