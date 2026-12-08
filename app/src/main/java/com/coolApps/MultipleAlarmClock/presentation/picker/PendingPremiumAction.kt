package com.coolApps.MultipleAlarmClock.presentation.picker

import com.coolApps.MultipleAlarmClock.data.model.AlarmSound
import com.coolApps.MultipleAlarmClock.domain.mission.HuntItem
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType
import java.time.DayOfWeek

sealed interface PendingPremiumAction {
	data class RepeatDay(val day: DayOfWeek) : PendingPremiumAction
	data class Sound(val sound: AlarmSound) : PendingPremiumAction
	data class RingDuration(val durationInMin: Long) : PendingPremiumAction
	data class Mission(
		val mission: MissionType,
		val itemHuntTarget: HuntItem? = null,
	) : PendingPremiumAction
}
