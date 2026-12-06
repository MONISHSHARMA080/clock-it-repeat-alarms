package com.coolApps.MultipleAlarmClock.util

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import androidx.datastore.core.DataStore
import com.coolApps.MultipleAlarmClock.BuildConfig
import com.coolApps.MultipleAlarmClock.data.preferences.Settings
import com.coolApps.MultipleAlarmClock.di.ApplicationContext
import com.coolApps.MultipleAlarmClock.di.ApplicationScope
import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.coolApps.MultipleAlarmClock.presentation.logD
import com.google.android.gms.appset.AppSet
import com.google.android.gms.appset.AppSetIdInfo
import com.posthog.PersonProfiles
import com.posthog.PostHog
import com.posthog.PostHogFeatureFlagsCallback
import com.posthog.android.PostHogAndroid
import com.posthog.android.PostHogAndroidConfig
import com.posthog.logs.PostHogLogSeverity
import com.revenuecat.purchases.Purchases
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Instant
import java.util.UUID

object FeatureFlagKeys {
	const val IN_APP_REVIEW_ENABLED = "in_app_review_enabled"
	const val HARD_PAYWALL_ENABLED = "hard_paywall_enabled"
	const val MIN_ALARMS_CREATED = "min_alarms_created"
	const val COOLDOWN_DAYS = "cooldown_days"
	const val MIN_DAYS_SINCE_INSTALL = "min_days_since_install"
	const val IN_APP_FEEDBACK_ENABLED = "feedback_enabled"
	const val IN_APP_FEEDBACK_START_DAY = "feedback_start_day"
	const val IN_APP_FEEDBACK_COOLDOWN_DAYS = "feedback_cooldown_days"

	const val WEEKLY_REPEAT_PREMIUM_ENABLED = "weekly_repeat_premium_enabled"
	const val SNOOZE_PREMIUM_ENABLED = "snooze_premium_enabled"
	const val SOUND_PICKER_PREMIUM_ENABLED = "sound_picker_premium_enabled"
	const val ALARM_VOLUME_PREMIUM_ENABLED = "alarm_volume_premium_enabled"
	const val MISSION_PAYWALL_TIER = "mission_paywall_tier"
	const val BANNER_ADS_ENABLED = "banner_ads_enabled"
	const val INTERSTITIAL_ADS_ENABLED = "interstitial_ads_enabled"

	const val PUSH_NOTIFICATION_ENABLED = "push_notification_enabled"
	const val PUSH_NOTIFICATION_INACTIVE_DAYS = "push_notification_inactive_days"
	const val PUSH_NOTIFICATION_COOLDOWN_DAYS = "push_notification_cooldown_days"
	const val PUSH_NOTIFICATION_INTERVAL_HOURS = "push_notification_check_interval_hours"
	const val PUSH_NOTIFICATION_TIME_SLOT = "push_notification_time_slot"
}

@Inject
@SingleIn(AppScope::class)
class Analytics(
	@ApplicationContext val context: Context,
	private val settingsDataStore: DataStore<Settings>,
	@ApplicationScope private val coroutineScope: CoroutineScope,
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
	private var isFeatureFlagsLoaded = false

	companion object {
		const val POSTHOG_HOST = "https://us.i.posthog.com"

		fun isRunningOnEmulator(): Boolean {
			return (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic"))
				|| Build.FINGERPRINT.startsWith("generic")
				|| Build.FINGERPRINT.startsWith("unknown")
				|| Build.HARDWARE.contains("goldfish")
				|| Build.HARDWARE.contains("ranchu")
				|| Build.MODEL.contains("google_sdk")
				|| Build.MODEL.contains("Emulator")
				|| Build.MODEL.contains("Android SDK built for x86")
				|| Build.MANUFACTURER.contains("Genymotion")
				|| Build.PRODUCT.contains("sdk_google")
				|| Build.PRODUCT.contains("google_sdk")
				|| Build.PRODUCT.contains("sdk")
				|| Build.PRODUCT.contains("sdk_x86")
				|| Build.PRODUCT.contains("sdk_gphone")
				|| Build.PRODUCT.contains("vbox86p")
				|| Build.PRODUCT.contains("emulator")
				|| Build.PRODUCT.contains("simulator")
		}
	}

	val isEnabled: Boolean = !BuildConfig.DEBUG &&
		!BuildConfig.SKIP_POSTHOG &&
		BuildConfig.POSTHOG_API_KEY.isNotBlank() &&
		!isRunningOnEmulator()

	private val _featureFlagsData = MutableStateFlow<FeatureFlagsData?>(null)
	val featureFlagsData: StateFlow<FeatureFlagsData?> = _featureFlagsData.asStateFlow()

	var config: PostHogAndroidConfig? = null

	init {
		logD("Analytics isEnabled=$isEnabled (debug=${BuildConfig.DEBUG}, skipPostHog=${BuildConfig.SKIP_POSTHOG}, keyPresent=${BuildConfig.POSTHOG_API_KEY.isNotBlank()}, emulator=${isRunningOnEmulator()})")
		if (isEnabled) {
			val postHogConfig = PostHogAndroidConfig(
				projectToken = BuildConfig.POSTHOG_API_KEY,
				host = POSTHOG_HOST,
			).apply {
				captureScreenViews = true
				personProfiles = PersonProfiles.ALWAYS
				errorTrackingConfig.autoCapture = true
				sessionReplayConfig.maskAllTextInputs = true
				sessionReplayConfig.maskAllImages = false
				sessionReplayConfig.captureLogcat = BuildConfig.DEBUG
				sessionReplay = true
			}
			PostHogAndroid.setup(context, postHogConfig)
			PostHog.optIn()
			config = postHogConfig
			PostHog.onFeatureFlags(
				PostHogFeatureFlagsCallback {
					isFeatureFlagsLoaded = true
					coroutineScope.launch(ioDispatcher) {
						loadFeatureFlagsFromPostHog()
					}
				},
			)
			coroutineScope.launch(ioDispatcher) {
				identifyAnonymousUser()
			}
		} else {
			_featureFlagsData.value = FeatureFlagsData(
				inAppReviewEnabled = false,
				minAlarmsCreated = 3,
				cooldownDays = 7,
				minDaysSinceInstall = 3,
				feedbackPromptConfig = FeedbackPromptConfig(
					startDay = 0,
					cooldownDays = 0,
				),
				isHardPaywallEnabled = false,
				isBannerAdsEnabled = BuildConfig.DEBUG,
				isInterstitialAdsEnabled = BuildConfig.DEBUG,
			)
		}
	}

	private fun getIntFeatureFlag(key: String): Int? {
		if (!isEnabled) return null
		val value = PostHog.getFeatureFlagResult(key, sendFeatureFlagEvent = isEnabled) ?: return null
		return when (val payload = value.payload) {
			is Number -> payload.toInt()
			is String -> payload.toIntOrNull()
			else -> null
		}
	}

	private fun getMissionPaywallTier(): MissionPaywallTier {
		if (!isEnabled) return MissionPaywallTier.ALL_FREE
		val result = PostHog.getFeatureFlagResult(
			FeatureFlagKeys.MISSION_PAYWALL_TIER,
			sendFeatureFlagEvent = isEnabled,
		)
		if (result == null || !result.enabled) return MissionPaywallTier.ALL_FREE
		return MissionPaywallTier.fromVariant(result.variant)
	}

	private fun loadFeatureFlagsFromPostHog() {
		if (!isEnabled) return
		val isInAppReviewEnabled = PostHog.isFeatureEnabled(FeatureFlagKeys.IN_APP_REVIEW_ENABLED, defaultValue = true)
		val isHardPaywall = PostHog.isFeatureEnabled(FeatureFlagKeys.HARD_PAYWALL_ENABLED, defaultValue = false)
		val minAlarms = getIntFeatureFlag(FeatureFlagKeys.MIN_ALARMS_CREATED)
		val cooldownDays = getIntFeatureFlag(FeatureFlagKeys.COOLDOWN_DAYS)
		val minDaysSinceInstall = getIntFeatureFlag(FeatureFlagKeys.MIN_DAYS_SINCE_INSTALL)
		val feedbackEnabled = PostHog.isFeatureEnabled(FeatureFlagKeys.IN_APP_FEEDBACK_ENABLED, defaultValue = false)
		val feedbackStartDay = getIntFeatureFlag(FeatureFlagKeys.IN_APP_FEEDBACK_START_DAY)
			?.takeIf { it >= 0 } ?: 14
		val feedbackCooldownDays = getIntFeatureFlag(FeatureFlagKeys.IN_APP_FEEDBACK_COOLDOWN_DAYS)
			?.takeIf { it > 0 } ?: 14
		val isWeeklyRepeatPremium = PostHog.isFeatureEnabled(FeatureFlagKeys.WEEKLY_REPEAT_PREMIUM_ENABLED, defaultValue = true)
		val isSnoozePremium = PostHog.isFeatureEnabled(FeatureFlagKeys.SNOOZE_PREMIUM_ENABLED, defaultValue = false)
		val isSoundPickerPremium = PostHog.isFeatureEnabled(FeatureFlagKeys.SOUND_PICKER_PREMIUM_ENABLED, defaultValue = false)
		val isCustomAlarmVolumePremium = PostHog.isFeatureEnabled(FeatureFlagKeys.ALARM_VOLUME_PREMIUM_ENABLED, defaultValue = false)
		val missionPaywallTier = getMissionPaywallTier()
		val isBannerAdsEnabled = PostHog.isFeatureEnabled(FeatureFlagKeys.BANNER_ADS_ENABLED, defaultValue = false)
		val isInterstitialAdsEnabled = PostHog.isFeatureEnabled(FeatureFlagKeys.INTERSTITIAL_ADS_ENABLED, defaultValue = false)

		logD("loading feature flags from PostHog: reviewEnabled=$isInAppReviewEnabled, minAlarms=$minAlarms, reviewCooldownDays=$cooldownDays, minDaysSinceInstall=$minDaysSinceInstall, feedbackEnabled=$feedbackEnabled, feedbackStartDay=$feedbackStartDay, feedbackCooldownDays=$feedbackCooldownDays, hardPaywall=$isHardPaywall, weeklyRepeatPremium=$isWeeklyRepeatPremium, snoozePremium=$isSnoozePremium, soundPickerPremium=$isSoundPickerPremium, customAlarmVolumePremium=$isCustomAlarmVolumePremium, missionPaywallTier=$missionPaywallTier, bannerAdsEnabled=$isBannerAdsEnabled, interstitialAdsEnabled=$isInterstitialAdsEnabled")
		if (minAlarms == null || cooldownDays == null || minDaysSinceInstall == null) {
			this.captureEvent(
				"loading_featureFlags_failed",
				mapOf(
					"minAlarms" to minAlarms.toString(),
					"coolDownDays" to cooldownDays.toString(),
					"minDaysSinceInstall" to minDaysSinceInstall.toString(),
				),
			)
		}
		_featureFlagsData.value = FeatureFlagsData(
			inAppReviewEnabled = isInAppReviewEnabled,
			minAlarmsCreated = minAlarms?.takeIf { it > 0 } ?: 1,
			cooldownDays = cooldownDays?.takeIf { it > 0 } ?: 30,
			minDaysSinceInstall = minDaysSinceInstall?.takeIf { it >= 0 } ?: 3,
			feedbackPromptConfig = FeedbackPromptConfig(
				enabled = feedbackEnabled,
				startDay = feedbackStartDay,
				cooldownDays = feedbackCooldownDays,
			),
			isHardPaywallEnabled = isHardPaywall,
			isWeeklyRepeatPremium = isWeeklyRepeatPremium,
			isSnoozePremium = isSnoozePremium,
			isSoundPickerPremium = isSoundPickerPremium,
			isCustomAlarmVolumePremium = isCustomAlarmVolumePremium,
			missionPaywallTier = missionPaywallTier,
			isBannerAdsEnabled = isBannerAdsEnabled,
			isInterstitialAdsEnabled = isInterstitialAdsEnabled,
		)
	}

	fun getEngagementConfig(): EngagementConfig {
		if (!isEnabled) {
			return EngagementConfig(
				enabled = false,
				inactiveDays = 3L,
				checkIntervalHours = 12L,
				notificationTimeSlot = OfflineNotificationTimeSlot.Night,
			)
		}

		val isPushEnabled = PostHog.isFeatureEnabled(
			FeatureFlagKeys.PUSH_NOTIFICATION_ENABLED,
			defaultValue = false,
		)
		val inactiveDays = getIntFeatureFlag(FeatureFlagKeys.PUSH_NOTIFICATION_INACTIVE_DAYS)?.toLong() ?: 3L
		val checkIntervalHours = getIntFeatureFlag(FeatureFlagKeys.PUSH_NOTIFICATION_INTERVAL_HOURS)?.toLong() ?: 12L
		val slot = getIntFeatureFlag(FeatureFlagKeys.PUSH_NOTIFICATION_TIME_SLOT) ?: 3

		val timeSlot = when (slot) {
			1 -> OfflineNotificationTimeSlot.Morning
			2 -> OfflineNotificationTimeSlot.Evening
			else -> OfflineNotificationTimeSlot.Night
		}

		return EngagementConfig(
			enabled = isPushEnabled,
			inactiveDays = inactiveDays,
			checkIntervalHours = checkIntervalHours,
			notificationTimeSlot = timeSlot,
		)
	}

	fun captureEvent(event: String, properties: Map<String, Any>) {
		if (!isEnabled) return
		PostHog.capture(
			event = event,
			properties = properties,
		)
	}

	fun captureLog(message: String, severity: PostHogLogSeverity = PostHogLogSeverity.DEBUG) {
		if (!isEnabled) return
		when (severity) {
			PostHogLogSeverity.TRACE -> PostHog.logger.trace(message)
			PostHogLogSeverity.DEBUG -> PostHog.logger.debug(message)
			PostHogLogSeverity.INFO -> PostHog.logger.info(message)
			PostHogLogSeverity.WARN -> PostHog.logger.warn(message)
			PostHogLogSeverity.ERROR -> PostHog.logger.error(message)
			PostHogLogSeverity.FATAL -> PostHog.logger.fatal(message)
		}
	}

	fun setFcmToken(fid: String) {
		if (!isEnabled) return
		PostHog.capture(
			event = "fcm_token_updated",
			properties = mapOf("fcm_token" to fid),
			userProperties = mapOf("fcm_token" to fid),
		)
	}

	fun screen(screenName: String, properties: Map<String, Any>? = null) {
		if (!isEnabled) {
			logD("PostHog disabled: skipping screen($screenName)")
			return
		}
		PostHog.screen(screenName, properties)
	}

	fun identifyAnonymousUser() {
		if (!isEnabled) return

		val prefs = context.getSharedPreferences("alarm_app_prefs", Context.MODE_PRIVATE)

		AppSet.getClient(context).appSetIdInfo.addOnCompleteListener { task ->
			val info = if (task.isSuccessful) task.result else null

			val id: String = info?.id
				?: prefs.getString("anonymous_user_id", null)
				?: UUID.randomUUID().toString().also { newId ->
					prefs.edit { putString("anonymous_user_id", newId) }
				}

			coroutineScope.launch(ioDispatcher) {
				val storedInstallMs = try {
					settingsDataStore.data.first().installEpochTimeMs
				} catch (e: IOException) {
					logD("Failed to read installEpochTimeMs: ${e.message.orEmpty()}")
					0L
				}
				val installEpochMs = if (storedInstallMs > 0L) storedInstallMs else getFirstInstallTimeMs(context)
				val installedAtIso = if (installEpochMs > 0L) {
					Instant.ofEpochMilli(installEpochMs).toString()
				} else {
					Instant.now().toString()
				}

				PostHog.identify(
					distinctId = id,
					userProperties = if (info != null) {
						mapOf(
							"app_set_id_scope" to if (info.scope == AppSetIdInfo.SCOPE_APP) "app" else "developer",
							"id_source" to "app_set_id",
						)
					} else {
						mapOf("id_source" to "uuid_fallback")
					},
					userPropertiesSetOnce = mapOf(
						"installed_at" to installedAtIso,
					),
				)
				if (Purchases.isConfigured) {
					val purchases = Purchases.sharedInstance

					purchases.setPostHogUserId(id)

					val rcId = purchases.appUserID
					val aliasKey = "rc_aliased_$rcId"
					if (!prefs.getBoolean(aliasKey, false)) {
						PostHog.alias(rcId)
						prefs.edit { putBoolean(aliasKey, true) }
					}
				} else {
					logD("RevenueCat not configured, skipping link")
				}
			}
		}
	}
}
