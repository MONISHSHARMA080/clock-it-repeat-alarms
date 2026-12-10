package com.coolApps.MultipleAlarmClock.util

import android.content.Context
import android.os.Build
import com.coolApps.MultipleAlarmClock.BuildConfig
import com.coolApps.MultipleAlarmClock.di.ApplicationContext
import com.coolApps.MultipleAlarmClock.di.ApplicationScope
import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.google.firebase.FirebaseApp
import com.posthog.PersonProfiles
import com.posthog.PostHog
import com.posthog.PostHogFeatureFlagsCallback
import com.posthog.android.PostHogAndroid
import com.posthog.android.PostHogAndroidConfig
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

@Inject
@SingleIn(AppScope::class)
class Analytics(
	@ApplicationContext val context: Context,
	@ApplicationScope private val coroutineScope: CoroutineScope,
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
	private val featureFlagLoader: PostHogFeatureFlagLoader,
	private val anonymousUserIdentifier: AnonymousUserIdentifier,
) {
	companion object {
		const val POSTHOG_HOST = "https://us.i.posthog.com"

		internal const val PROP_PUSH_NOTIFICATIONS_OPTED_OUT = "push_notifications_opted_out"
		internal const val PROP_TRIAL_REMINDERS_OPTED_OUT = "trial_reminders_opted_out"

		private const val EVENT_NOTIFICATION_PREFERENCES_UPDATED = "notification_preferences_updated"
		private const val EVENT_TRIAL_STATE_SYNCED = "trial_state_synced"
		private const val EVENT_TRIAL_STARTED = "trial_started"
		private const val PROP_IS_TRIAL_ACTIVE = "is_trial_active"
		private const val PROP_TRIAL_WILL_RENEW = "trial_will_renew"
		private const val PROP_TRIAL_EXPIRATION_AT = "trial_expiration_at"
		private const val PROP_PRODUCT_ID = "product_id"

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

	private val isInitialized = AtomicBoolean(false)

	private val _featureFlagsData = MutableStateFlow<FeatureFlagsData?>(null)
	val featureFlagsData: StateFlow<FeatureFlagsData?> = _featureFlagsData.asStateFlow()

	init {
		logD(
			"Analytics isEnabled=$isEnabled (debug=${BuildConfig.DEBUG}, " +
				"skipPostHog=${BuildConfig.SKIP_POSTHOG}, " +
				"keyPresent=${BuildConfig.POSTHOG_API_KEY.isNotBlank()}, " +
				"emulator=${isRunningOnEmulator()})",
		)
		if (!isEnabled) {
			_featureFlagsData.value = featureFlagLoader.disabledDefaults()
		}
	}

	fun initialize() {
		if (!isEnabled || !isInitialized.compareAndSet(false, true)) return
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
	}

	private fun loadFeatureFlagsFromPostHog() {
		val flags = featureFlagLoader.loadFeatureFlags(
			isEnabled = isEnabled,
			captureEvent = ::captureEvent,
		) ?: return
		logD("loading feature flags from PostHog: $flags")
		_featureFlagsData.value = flags
	}

	fun captureEvent(event: String, properties: Map<String, Any>) {
		if (!isEnabled) return
		PostHog.capture(
			event = event,
			properties = properties,
		)
	}

	fun registerPushToken(installationId: String) {
		if (!isEnabled || installationId.isBlank()) return
		val appId = try {
			FirebaseApp.getInstance().options.projectId?.takeIf { it.isNotBlank() }
		} catch (e: IllegalStateException) {
			logD("FirebaseApp not initialized, skipping push token registration: ${e.message.orEmpty()}")
			null
		} ?: return
		PostHog.registerPushNotificationToken(
			deviceToken = installationId,
			appId = appId,
		)
	}

	fun syncNotificationPreferences(
		isPushNotificationsOptedOut: Boolean,
		isTrialRemindersOptedOut: Boolean,
	) {
		if (!isEnabled) return
		val properties = mapOf(
			PROP_PUSH_NOTIFICATIONS_OPTED_OUT to isPushNotificationsOptedOut,
			PROP_TRIAL_REMINDERS_OPTED_OUT to isTrialRemindersOptedOut,
		)
		PostHog.capture(
			event = EVENT_NOTIFICATION_PREFERENCES_UPDATED,
			properties = properties,
			userProperties = properties,
		)
	}

	fun syncTrialProperties(
		isTrialActive: Boolean,
		isTrialWillRenew: Boolean,
		trialExpirationAt: String,
	) {
		if (!isEnabled) return
		val userProperties = mapOf(
			PROP_IS_TRIAL_ACTIVE to isTrialActive,
			PROP_TRIAL_WILL_RENEW to isTrialWillRenew,
			PROP_TRIAL_EXPIRATION_AT to trialExpirationAt,
		)
		PostHog.capture(
			event = EVENT_TRIAL_STATE_SYNCED,
			properties = userProperties,
			userProperties = userProperties,
		)
	}

	fun captureTrialStarted(
		trialExpirationAt: String,
		isTrialWillRenew: Boolean,
		productIdentifier: String,
	) {
		if (!isEnabled) return
		val userProperties = mapOf(
			PROP_IS_TRIAL_ACTIVE to true,
			PROP_TRIAL_WILL_RENEW to isTrialWillRenew,
			PROP_TRIAL_EXPIRATION_AT to trialExpirationAt,
		)
		PostHog.capture(
			event = EVENT_TRIAL_STARTED,
			properties = userProperties + mapOf(PROP_PRODUCT_ID to productIdentifier),
			userProperties = userProperties,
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
		anonymousUserIdentifier.identify()
	}
}
