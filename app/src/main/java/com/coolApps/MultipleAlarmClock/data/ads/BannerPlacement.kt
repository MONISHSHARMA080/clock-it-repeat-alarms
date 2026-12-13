package com.coolApps.MultipleAlarmClock.data.ads

import com.coolApps.MultipleAlarmClock.BuildConfig

enum class BannerPlacement(
	val placementName: String,
	val adUnitId: String,
) {
	HOME_LIST(
		placementName = "home_alarm_list_banner",
		adUnitId = BuildConfig.ADMOB_BANNER_HOME_AD_UNIT_ID,
	),
	ALARM_RING(
		placementName = "alarm_ring_banner",
		adUnitId = BuildConfig.ADMOB_BANNER_ALARM_AD_UNIT_ID,
	),
	ALARM_PICKER(
		placementName = "alarm_picker_banner",
		adUnitId = BuildConfig.ADMOB_BANNER_PICKER_AD_UNIT_ID,
	),
	SOUND_LIST(
		placementName = "sound_list_banner",
		adUnitId = BuildConfig.ADMOB_BANNER_SOUND_LIST_AD_UNIT_ID,
	),
	MISSION_LIST(
		placementName = "mission_list_banner",
		adUnitId = BuildConfig.ADMOB_BANNER_MISSION_LIST_AD_UNIT_ID,
	),
	SETTINGS(
		placementName = "settings_banner",
		adUnitId = BuildConfig.ADMOB_BANNER_SETTINGS_AD_UNIT_ID,
	),
}
