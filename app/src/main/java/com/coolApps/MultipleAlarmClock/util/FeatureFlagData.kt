package com.coolApps.MultipleAlarmClock.util

import com.coolApps.MultipleAlarmClock.domain.mission.MissionType

data class FeatureFlagsData(
	val minDaysSinceInstall: Int = 3,
	val minAlarmsCreated: Int = 1,
	val cooldownDays: Int = 30,
	val inAppReviewEnabled: Boolean = true,
	val feedbackPromptConfig: FeedbackPromptConfig = FeedbackPromptConfig(),
	val isHardPaywallEnabled: Boolean = false,
	val isWeeklyRepeatPremium: Boolean = false,
	val isSnoozePremium: Boolean = false,
	val isSoundPickerPremium: Boolean = true,
	val isCustomAlarmVolumePremium: Boolean = false,
	val missionPaywallTier: MissionPaywallTier = MissionPaywallTier.ALL_FREE,
	val isBannerAdsEnabled: Boolean = false,
	val isInterstitialAdsEnabled: Boolean = false,
	val isSelectionInterstitialAdsEnabled: Boolean = false,
)

fun FeatureFlagsData.isMissionPremium(mission: MissionType): Boolean =
	missionPaywallTier.isMissionPremium(mission)

fun FeatureFlagsData.hasAnyAdsEnabled(): Boolean =
	isBannerAdsEnabled || isInterstitialAdsEnabled

data class FeedbackPromptConfig(
	val enabled: Boolean = true,
	val startDay: Int = 14,
	val cooldownDays: Int = 14,
)
