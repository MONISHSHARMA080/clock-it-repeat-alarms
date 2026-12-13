package com.coolApps.MultipleAlarmClock.presentation.picker.missions

import androidx.compose.runtime.Immutable
import com.coolApps.MultipleAlarmClock.domain.mission.HuntItem
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType

@Immutable
data class MissionPickerConfig(
	val initialMission: MissionType? = null,
	val initialItemHuntTarget: HuntItem? = null,
	val shouldShowTopBar: Boolean = true,
	val premiumMissions: Set<MissionType> = emptySet(),
	val shouldShowBannerAd: Boolean = false,
)
