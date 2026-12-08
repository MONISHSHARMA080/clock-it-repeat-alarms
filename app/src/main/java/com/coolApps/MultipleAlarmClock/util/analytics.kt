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
	companion object {
		const val POSTHOG_HOST = "https://us.i.posthog.com"

		private val EMULATOR_FINGERPRINT_PREFIXES = listOf("generic", "unknown")
		private val EMULATOR_HARDWARE_MARKERS = listOf("goldfish", "ranchu")
		private val EMULATOR_MODEL_MARKERS = listOf("google_sdk", "Emulator", "Android SDK built for x86")
		private val EMULATOR_PRODUCT_MARKERS = listOf("sdk", "vbox86p", "emulator", "simulator")

		fun isRunningOnEmulator(): Boolean = listOf(
			Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic"),
			Build.MANUFACTURER.contains("Genymotion"),
			EMULATOR_FINGERPRINT_PREFIXES.any { Build.FINGERPRINT.startsWith(it) },
			EMULATOR_HARDWARE_MARKERS.any { Build.HARDWARE.contains(it) },
			EMULATOR_MODEL_MARKERS.any { Build.MODEL.contains(it) },
			EMULATOR_PRODUCT_MARKERS.any { Build.PRODUCT.contains(it) },
		).any { it }
	}

	val isEnabled: Boolean = !BuildConfig.DEBUG &&
		!BuildConfig.SKIP_POSTHOG &&
		BuildConfig.POSTHOG_API_KEY.isNotBlank() &&
		!isRunningOnEmulator()

	private val _featureFlagsData = MutableStateFlow<FeatureFlagsData?>(null)
	val featureFlagsData: StateFlow<FeatureFlagsData?> = _featureFlagsData.asStateFlow()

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
				sessionReplayConfig.maskAllTextInputs = false
				sessionReplayConfig.maskAllImages = false
				sessionReplayConfig.captureLogcat = BuildConfig.DEBUG
				sessionReplay = true
			}
			PostHogAndroid.setup(context, postHogConfig)
			PostHog.optIn()
			PostHog.onFeatureFlags(
				PostHogFeatureFlagsCallback {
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
		val defaults = FeatureFlagsData()
		val feedbackDefaults = defaults.feedbackPromptConfig
		val minAlarms = getIntFeatureFlag(FeatureFlagKeys.MIN_ALARMS_CREATED)
		val cooldownDays = getIntFeatureFlag(FeatureFlagKeys.COOLDOWN_DAYS)
		val minDaysSinceInstall = getIntFeatureFlag(FeatureFlagKeys.MIN_DAYS_SINCE_INSTALL)

		if (minAlarms == null || cooldownDays == null || minDaysSinceInstall == null) {
			captureEvent(
				"loading_featureFlags_failed",
				mapOf(
					"minAlarms" to minAlarms.toString(),
					"coolDownDays" to cooldownDays.toString(),
					"minDaysSinceInstall" to minDaysSinceInstall.toString(),
				),
			)
		}

		val flags = FeatureFlagsData(
			inAppReviewEnabled = PostHog.isFeatureEnabled(FeatureFlagKeys.IN_APP_REVIEW_ENABLED, defaultValue = defaults.inAppReviewEnabled),
			minAlarmsCreated = minAlarms?.takeIf { it > 0 } ?: defaults.minAlarmsCreated,
			cooldownDays = cooldownDays?.takeIf { it > 0 } ?: defaults.cooldownDays,
			minDaysSinceInstall = minDaysSinceInstall?.takeIf { it >= 0 } ?: defaults.minDaysSinceInstall,
			feedbackPromptConfig = FeedbackPromptConfig(
				enabled = PostHog.isFeatureEnabled(FeatureFlagKeys.IN_APP_FEEDBACK_ENABLED, defaultValue = false),
				startDay = getIntFeatureFlag(FeatureFlagKeys.IN_APP_FEEDBACK_START_DAY)?.takeIf { it >= 0 } ?: feedbackDefaults.startDay,
				cooldownDays = getIntFeatureFlag(FeatureFlagKeys.IN_APP_FEEDBACK_COOLDOWN_DAYS)?.takeIf { it > 0 } ?: feedbackDefaults.cooldownDays,
			),
			isHardPaywallEnabled = PostHog.isFeatureEnabled(FeatureFlagKeys.HARD_PAYWALL_ENABLED, defaultValue = defaults.isHardPaywallEnabled),
			isWeeklyRepeatPremium = PostHog.isFeatureEnabled(FeatureFlagKeys.WEEKLY_REPEAT_PREMIUM_ENABLED, defaultValue = defaults.isWeeklyRepeatPremium),
			isSnoozePremium = PostHog.isFeatureEnabled(FeatureFlagKeys.SNOOZE_PREMIUM_ENABLED, defaultValue = defaults.isSnoozePremium),
			isSoundPickerPremium = PostHog.isFeatureEnabled(FeatureFlagKeys.SOUND_PICKER_PREMIUM_ENABLED, defaultValue = false),
			isCustomAlarmVolumePremium = PostHog.isFeatureEnabled(FeatureFlagKeys.ALARM_VOLUME_PREMIUM_ENABLED, defaultValue = defaults.isCustomAlarmVolumePremium),
			missionPaywallTier = getMissionPaywallTier(),
			isBannerAdsEnabled = PostHog.isFeatureEnabled(FeatureFlagKeys.BANNER_ADS_ENABLED, defaultValue = defaults.isBannerAdsEnabled),
			isInterstitialAdsEnabled = PostHog.isFeatureEnabled(FeatureFlagKeys.INTERSTITIAL_ADS_ENABLED, defaultValue = defaults.isInterstitialAdsEnabled),
		)
		logD("loading feature flags from PostHog: $flags")
		_featureFlagsData.value = flags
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
