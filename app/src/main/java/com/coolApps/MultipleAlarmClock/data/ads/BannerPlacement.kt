package com.coolApps.MultipleAlarmClock.data.ads

import com.coolApps.MultipleAlarmClock.BuildConfig

enum class BannerPlacement(
	val placementName: String,
	val adUnitId: String,
) {
	HOME_LIST(
		placementName = AdManager.PLACEMENT_HOME_LIST,
		adUnitId = BuildConfig.ADMOB_BANNER_HOME_AD_UNIT_ID,
	),
	ALARM_RING(
		placementName = AdManager.PLACEMENT_ALARM_RING,
		adUnitId = BuildConfig.ADMOB_BANNER_ALARM_AD_UNIT_ID,
	),
	ALARM_PICKER(
		placementName = AdManager.PLACEMENT_ALARM_PICKER,
		adUnitId = BuildConfig.ADMOB_BANNER_PICKER_AD_UNIT_ID,
	),
	SOUND_LIST(
		placementName = AdManager.PLACEMENT_SOUND_LIST,
		adUnitId = BuildConfig.ADMOB_BANNER_SOUND_LIST_AD_UNIT_ID,
	),
	MISSION_LIST(
		placementName = AdManager.PLACEMENT_MISSION_LIST,
		adUnitId = BuildConfig.ADMOB_BANNER_MISSION_LIST_AD_UNIT_ID,
	),
	SETTINGS(
		placementName = AdManager.PLACEMENT_SETTINGS,
		adUnitId = BuildConfig.ADMOB_BANNER_SETTINGS_AD_UNIT_ID,
	),
}
