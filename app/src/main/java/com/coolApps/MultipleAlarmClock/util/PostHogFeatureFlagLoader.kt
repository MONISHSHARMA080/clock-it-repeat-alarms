package com.coolApps.MultipleAlarmClock.util

import com.coolApps.MultipleAlarmClock.BuildConfig
import com.posthog.PostHog
import dev.zacsweers.metro.Inject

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
			isSoundPickerPremium = PostHog.isFeatureEnabled(FeatureFlagKeys.SOUND_PICKER_PREMIUM_ENABLED, defaultValue = false),
			isCustomAlarmVolumePremium = PostHog.isFeatureEnabled(FeatureFlagKeys.ALARM_VOLUME_PREMIUM_ENABLED, defaultValue = defaults.isCustomAlarmVolumePremium),
			missionPaywallTier = getMissionPaywallTier(isEnabled),
			isBannerAdsEnabled = PostHog.isFeatureEnabled(FeatureFlagKeys.BANNER_ADS_ENABLED, defaultValue = defaults.isBannerAdsEnabled),
			isInterstitialAdsEnabled = PostHog.isFeatureEnabled(FeatureFlagKeys.INTERSTITIAL_ADS_ENABLED, defaultValue = defaults.isInterstitialAdsEnabled),
		)
	}

	fun getEngagementConfig(isEnabled: Boolean): EngagementConfig {
		if (!isEnabled) {
			return EngagementConfig(
				enabled = false,
				inactiveDays = DEFAULT_INACTIVE_DAYS,
				checkIntervalHours = DEFAULT_CHECK_INTERVAL_HOURS,
				notificationTimeSlot = OfflineNotificationTimeSlot.Night,
			)
		}

		val isPushEnabled = PostHog.isFeatureEnabled(
			FeatureFlagKeys.PUSH_NOTIFICATION_ENABLED,
			defaultValue = false,
		)
		val inactiveDays = getIntFeatureFlag(FeatureFlagKeys.PUSH_NOTIFICATION_INACTIVE_DAYS, isEnabled)?.toLong()
			?: DEFAULT_INACTIVE_DAYS
		val checkIntervalHours = getIntFeatureFlag(FeatureFlagKeys.PUSH_NOTIFICATION_INTERVAL_HOURS, isEnabled)?.toLong()
			?: DEFAULT_CHECK_INTERVAL_HOURS
		val slot = getIntFeatureFlag(FeatureFlagKeys.PUSH_NOTIFICATION_TIME_SLOT, isEnabled) ?: SLOT_NIGHT

		val timeSlot = when (slot) {
			SLOT_MORNING -> OfflineNotificationTimeSlot.Morning
			SLOT_EVENING -> OfflineNotificationTimeSlot.Evening
			else -> OfflineNotificationTimeSlot.Night
		}

		return EngagementConfig(
			enabled = isPushEnabled,
			inactiveDays = inactiveDays,
			checkIntervalHours = checkIntervalHours,
			notificationTimeSlot = timeSlot,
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
		const val DEFAULT_INACTIVE_DAYS = 3L
		const val DEFAULT_CHECK_INTERVAL_HOURS = 12L
		const val SLOT_MORNING = 1
		const val SLOT_EVENING = 2
		const val SLOT_NIGHT = 3
		const val DISABLED_MIN_ALARMS_CREATED = 3
		const val DISABLED_COOLDOWN_DAYS = 7
		const val DISABLED_MIN_DAYS_SINCE_INSTALL = 3
	}
}
