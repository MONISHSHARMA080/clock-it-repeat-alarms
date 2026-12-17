package com.coolApps.MultipleAlarmClock.data.ads

import com.coolApps.MultipleAlarmClock.BuildConfig

enum class InterstitialPlacement(
	val placementName: String,
	val adUnitId: String,
) {
	SET_ALARM(
		placementName = "set_alarm_interstitial",
		adUnitId = BuildConfig.ADMOB_INTERSTITIAL_SET_ALARM_AD_UNIT_ID,
	),
	SOUND_SELECT(
		placementName = "sound_select_interstitial",
		adUnitId = BuildConfig.ADMOB_INTERSTITIAL_SOUND_SELECT_AD_UNIT_ID,
	),
	MISSION_SELECT(
		placementName = "mission_select_interstitial",
		adUnitId = BuildConfig.ADMOB_INTERSTITIAL_MISSION_SELECT_AD_UNIT_ID,
	),
}
