package com.coolApps.MultipleAlarmClock.presentation.picker

import androidx.compose.runtime.Immutable
import java.time.DayOfWeek
import java.time.LocalDate

@Immutable
sealed interface AlarmPickerEvent {
	data class StartTimeChanged(val hour: Int, val minute: Int) : AlarmPickerEvent
	data class EndTimeChanged(val hour: Int, val minute: Int) : AlarmPickerEvent
	data class DateSelected(val date: LocalDate) : AlarmPickerEvent
	data class FrequencyChanged(val frequencyInMin: Long) : AlarmPickerEvent
	data class RingDurationChanged(val durationInMin: Long) : AlarmPickerEvent
	data class MessageChanged(val message: String) : AlarmPickerEvent
	data class AlarmVolumeChanged(val volume: Float?) : AlarmPickerEvent
	data class RepeatDayClicked(val day: DayOfWeek) : AlarmPickerEvent
	data object ShowCalendar : AlarmPickerEvent
	data object NavigateToSoundList : AlarmPickerEvent
	data object NavigateToMissionList : AlarmPickerEvent
}
