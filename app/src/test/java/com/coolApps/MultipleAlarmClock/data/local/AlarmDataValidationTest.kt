package com.coolApps.MultipleAlarmClock.data.local

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmDataValidationTest {

	private fun epochMillis(date: LocalDate, hour: Int, minute: Int): Long =
		ZonedDateTime.of(date, LocalTime.of(hour, minute), ZoneId.systemDefault())
			.toInstant()
			.toEpochMilli()

	private fun validTomorrowAlarm(
		frequencyInMin: Long = 15,
		ringDurationInMin: Long = 2,
		repeatDays: RepeatDays? = null,
	): AlarmData {
		val tomorrow = LocalDate.now().plusDays(1)
		return AlarmData(
			startTime = epochMillis(tomorrow, 8, 0),
			endTime = epochMillis(tomorrow, 9, 0),
			message = "Validation test",
			frequencyInMin = frequencyInMin,
			sound = null,
			isReadyToUse = true,
			repeatDays = repeatDays,
			ringDurationInMin = ringDurationInMin,
		)
	}

	@Test
	fun validate_returnsSuccessForValidFutureAlarm() {
		val tomorrow = LocalDate.now().plusDays(1)
		val alarm = validTomorrowAlarm(
			repeatDays = RepeatDays.of(setOf(tomorrow.dayOfWeek)),
		)

		assertThat(alarm.validate()).isEqualTo(AlarmDataValidationResult.Success)
	}

	@Test
	fun validate_returnsTimeIntervalErrorWhenStartEqualsOrExceedsEnd() {
		val tomorrow = LocalDate.now().plusDays(1)
		val startMillis = epochMillis(tomorrow, 8, 0)
		val equalBounds = validTomorrowAlarm().copy(startTime = startMillis, endTime = startMillis)
		val invertedBounds = validTomorrowAlarm().copy(
			startTime = epochMillis(tomorrow, 9, 0),
			endTime = epochMillis(tomorrow, 8, 0),
		)

		assertThat(equalBounds.validate()).isInstanceOf(AlarmDataValidationResult.TimeIntervalError::class.java)
		assertThat(invertedBounds.validate()).isInstanceOf(AlarmDataValidationResult.TimeIntervalError::class.java)
	}

	@Test
	fun validate_returnsFrequencyErrorOutsideAllowedBounds() {
		assertThat(validTomorrowAlarm(frequencyInMin = 0).validate())
			.isInstanceOf(AlarmDataValidationResult.Frequency::class.java)
		assertThat(validTomorrowAlarm(frequencyInMin = 701).validate())
			.isInstanceOf(AlarmDataValidationResult.Frequency::class.java)
		assertThat(validTomorrowAlarm(frequencyInMin = 1).validate())
			.isEqualTo(AlarmDataValidationResult.Success)
		assertThat(validTomorrowAlarm(frequencyInMin = 700).validate())
			.isEqualTo(AlarmDataValidationResult.Success)
	}

	@Test
	fun validate_returnsRingDurationErrorOutsideAllowedBounds() {
		assertThat(validTomorrowAlarm(ringDurationInMin = 0).validate())
			.isInstanceOf(AlarmDataValidationResult.RingDuration::class.java)
		assertThat(validTomorrowAlarm(ringDurationInMin = 31).validate())
			.isInstanceOf(AlarmDataValidationResult.RingDuration::class.java)
		assertThat(validTomorrowAlarm(ringDurationInMin = 1).validate())
			.isEqualTo(AlarmDataValidationResult.Success)
		assertThat(validTomorrowAlarm(ringDurationInMin = 30).validate())
			.isEqualTo(AlarmDataValidationResult.Success)
	}

	@Test
	fun validate_returnsDifferentDateWhenIntervalCrossesMidnight() {
		val tomorrow = LocalDate.now().plusDays(1)
		val crossingMidnight = validTomorrowAlarm().copy(
			startTime = epochMillis(tomorrow, 23, 30),
			endTime = epochMillis(tomorrow.plusDays(1), 0, 30),
		)

		assertThat(crossingMidnight.validate()).isInstanceOf(AlarmDataValidationResult.DifferentDate::class.java)
	}

	@Test
	fun validate_returnsIntervalNotInFutureWhenEndTimeIsInPast() {
		val yesterday = LocalDate.now().minusDays(1)
		val pastAlarm = validTomorrowAlarm().copy(
			startTime = epochMillis(yesterday, 8, 0),
			endTime = epochMillis(yesterday, 9, 0),
		)

		assertThat(pastAlarm.validate()).isInstanceOf(AlarmDataValidationResult.IntervalNotInFuture::class.java)
	}

	@Test
	fun validate_returnsWeekdayMismatchWhenStartDateNotInRepeatDays() {
		val tomorrow = LocalDate.now().plusDays(1)
		val otherDay = tomorrow.dayOfWeek.plus(1)
		val mismatchedAlarm = validTomorrowAlarm(
			repeatDays = RepeatDays.of(setOf(otherDay)),
		)

		assertThat(mismatchedAlarm.validate()).isInstanceOf(AlarmDataValidationResult.WeekdayMismatch::class.java)
	}
}
