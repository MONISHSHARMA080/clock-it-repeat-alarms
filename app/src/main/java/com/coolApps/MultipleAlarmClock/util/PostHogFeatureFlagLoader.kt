package com.coolApps.MultipleAlarmClock.util

import com.coolApps.MultipleAlarmClock.BuildConfig
import com.posthog.PostHog
import dev.zacsweers.metro.Inject
import java.util.Locale

@Inject
class PostHogFeatureFlagLoader {

	fun getIntFeatureFlag(key: String, isEnabled: Boolean): Int? {
		if (!isEnabled) return null
		val value = PostHog.getFeatureFlagResult(key, sendFeatureFlagEvent = isEnabled) ?: return null
		return when (val payload = value.payload) {
			is Number -> payload.toInt()
			is String -> payload.toIntOrNull()
			else -> null
		}
	}

	fun getMissionPaywallTier(isEnabled: Boolean): MissionPaywallTier {
		if (!isEnabled) return MissionPaywallTier.ALL_FREE
		val result = PostHog.getFeatureFlagResult(
			FeatureFlagKeys.MISSION_PAYWALL_TIER,
			sendFeatureFlagEvent = isEnabled,
		)
		if (result == null || !result.enabled) return MissionPaywallTier.ALL_FREE
		return MissionPaywallTier.fromVariant(result.variant)
	}

	fun isSoundPickerPremium(isEnabled: Boolean): Boolean {
		if (!isEnabled) return false
		val experimentResult = PostHog.getFeatureFlagResult(
			FeatureFlagKeys.SOUND_PICKER_FREE_EXPERIMENT,
			sendFeatureFlagEvent = isEnabled,
		)
		val variant = experimentResult?.takeIf { it.enabled }?.variant?.trim()?.lowercase(Locale.ROOT)
		return when (variant) {
			SOUND_PICKER_VARIANT_FREE -> false
			SOUND_PICKER_VARIANT_PREMIUM -> true
			else -> PostHog.isFeatureEnabled(
				FeatureFlagKeys.SOUND_PICKER_PREMIUM_ENABLED,
				defaultValue = false,
			)
		}
	}

	fun isSelectionInterstitialAdsEnabled(isEnabled: Boolean): Boolean {
		if (!isEnabled) return false
		val result = PostHog.getFeatureFlagResult(
			FeatureFlagKeys.SELECTION_INTERSTITIAL_ADS_EXPERIMENT,
			sendFeatureFlagEvent = isEnabled,
		)
		if (result == null || !result.enabled) return false
		val variant = result.variant?.trim()?.lowercase(Locale.ROOT)
		return variant.isNullOrEmpty() ||
			variant == SELECTION_INTERSTITIAL_VARIANT_TEST ||
			variant == SELECTION_INTERSTITIAL_VARIANT_ENABLED
	}

	fun loadFeatureFlags(
		isEnabled: Boolean,
		captureEvent: (String, Map<String, Any>) -> Unit,
	): FeatureFlagsData? {
		if (!isEnabled) return null
		val defaults = FeatureFlagsData()
		val minAlarms = getIntFeatureFlag(FeatureFlagKeys.MIN_ALARMS_CREATED, isEnabled)
		val cooldownDays = getIntFeatureFlag(FeatureFlagKeys.COOLDOWN_DAYS, isEnabled)
		val minDaysSinceInstall = getIntFeatureFlag(FeatureFlagKeys.MIN_DAYS_SINCE_INSTALL, isEnabled)

		if (minAlarms == null || cooldownDays == null || minDaysSinceInstall == null) {
			captureEvent(
				EVENT_FEATURE_FLAGS_FAILED,
				mapOf(
					"minAlarms" to (minAlarms?.toString() ?: NULL_VALUE),
					"coolDownDays" to (cooldownDays?.toString() ?: NULL_VALUE),
					"minDaysSinceInstall" to (minDaysSinceInstall?.toString() ?: NULL_VALUE),
				),
			)
		}

		return FeatureFlagsData(
			inAppReviewEnabled = PostHog.isFeatureEnabled(FeatureFlagKeys.IN_APP_REVIEW_ENABLED, defaultValue = defaults.inAppReviewEnabled),
			minAlarmsCreated = minAlarms.positiveOrDefault(defaults.minAlarmsCreated),
			cooldownDays = cooldownDays.positiveOrDefault(defaults.cooldownDays),
			minDaysSinceInstall = minDaysSinceInstall.nonNegativeOrDefault(defaults.minDaysSinceInstall),
			feedbackPromptConfig = buildFeedbackPromptConfig(isEnabled, defaults.feedbackPromptConfig),
			isHardPaywallEnabled = PostHog.isFeatureEnabled(FeatureFlagKeys.HARD_PAYWALL_ENABLED, defaultValue = defaults.isHardPaywallEnabled),
			isWeeklyRepeatPremium = PostHog.isFeatureEnabled(FeatureFlagKeys.WEEKLY_REPEAT_PREMIUM_ENABLED, defaultValue = defaults.isWeeklyRepeatPremium),
			isSnoozePremium = PostHog.isFeatureEnabled(FeatureFlagKeys.SNOOZE_PREMIUM_ENABLED, defaultValue = defaults.isSnoozePremium),
			isSoundPickerPremium = isSoundPickerPremium(isEnabled),
			isCustomAlarmVolumePremium = PostHog.isFeatureEnabled(FeatureFlagKeys.ALARM_VOLUME_PREMIUM_ENABLED, defaultValue = defaults.isCustomAlarmVolumePremium),
			missionPaywallTier = getMissionPaywallTier(isEnabled),
			isBannerAdsEnabled = PostHog.isFeatureEnabled(FeatureFlagKeys.BANNER_ADS_ENABLED, defaultValue = defaults.isBannerAdsEnabled),
			isInterstitialAdsEnabled = PostHog.isFeatureEnabled(FeatureFlagKeys.INTERSTITIAL_ADS_ENABLED, defaultValue = defaults.isInterstitialAdsEnabled),
			isSelectionInterstitialAdsEnabled = isSelectionInterstitialAdsEnabled(isEnabled),
		)
	}

	fun disabledDefaults(): FeatureFlagsData = FeatureFlagsData(
		inAppReviewEnabled = false,
		minAlarmsCreated = DISABLED_MIN_ALARMS_CREATED,
		cooldownDays = DISABLED_COOLDOWN_DAYS,
		minDaysSinceInstall = DISABLED_MIN_DAYS_SINCE_INSTALL,
		feedbackPromptConfig = FeedbackPromptConfig(
			startDay = 0,
			cooldownDays = 0,
		),
		isHardPaywallEnabled = false,
		isBannerAdsEnabled = BuildConfig.DEBUG,
		isInterstitialAdsEnabled = BuildConfig.DEBUG,
		isSelectionInterstitialAdsEnabled = BuildConfig.DEBUG,
	)

	private fun buildFeedbackPromptConfig(
		isEnabled: Boolean,
		defaults: FeedbackPromptConfig,
	): FeedbackPromptConfig = FeedbackPromptConfig(
		enabled = PostHog.isFeatureEnabled(FeatureFlagKeys.IN_APP_FEEDBACK_ENABLED, defaultValue = false),
		startDay = getIntFeatureFlag(FeatureFlagKeys.IN_APP_FEEDBACK_START_DAY, isEnabled)
			.nonNegativeOrDefault(defaults.startDay),
		cooldownDays = getIntFeatureFlag(FeatureFlagKeys.IN_APP_FEEDBACK_COOLDOWN_DAYS, isEnabled)
			.positiveOrDefault(defaults.cooldownDays),
	)

	private fun Int?.positiveOrDefault(default: Int): Int =
		this?.takeIf { it > 0 } ?: default

	private fun Int?.nonNegativeOrDefault(default: Int): Int =
		this?.takeIf { it >= 0 } ?: default

	private companion object {
		const val EVENT_FEATURE_FLAGS_FAILED = "loading_featureFlags_failed"
		const val NULL_VALUE = "null"
		const val SOUND_PICKER_VARIANT_FREE = "free"
		const val SOUND_PICKER_VARIANT_PREMIUM = "premium"
		const val SELECTION_INTERSTITIAL_VARIANT_TEST = "test"
		const val SELECTION_INTERSTITIAL_VARIANT_ENABLED = "enabled"
		const val DISABLED_MIN_ALARMS_CREATED = 3
		const val DISABLED_COOLDOWN_DAYS = 7
		const val DISABLED_MIN_DAYS_SINCE_INSTALL = 3
	}
}
