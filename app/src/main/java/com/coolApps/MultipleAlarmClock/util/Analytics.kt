package com.coolApps.MultipleAlarmClock.util

import android.content.Context
import android.content.Intent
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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

	private val postHogIdentified = CompletableDeferred<Unit>()

	private val _featureFlagsData = MutableStateFlow<FeatureFlagsData?>(null)
	val featureFlagsData: StateFlow<FeatureFlagsData?> = _featureFlagsData.asStateFlow()

	init {
		logD(
			"Analytics isEnabled=$isEnabled (debug=${BuildConfig.DEBUG}, " +
				"skipPostHog=${BuildConfig.SKIP_POSTHOG}, " +
				"keyPresent=${BuildConfig.POSTHOG_API_KEY.isNotBlank()}, " +
				"emulator=${isRunningOnEmulator()})",
		)
		if (isEnabled) {
			coroutineScope.launch(ioDispatcher) {
				initializePostHog()
			}
		} else {
			_featureFlagsData.value = featureFlagLoader.disabledDefaults()
		}
	}

	private fun initializePostHog() {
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
		identifyAnonymousUser()
	}

	private fun loadFeatureFlagsFromPostHog() {
		val flags = featureFlagLoader.loadFeatureFlags(
			isEnabled = isEnabled,
			captureEvent = { event, properties -> captureEvent(event, properties) },
		) ?: return
		logD("loading feature flags from PostHog: $flags")
		_featureFlagsData.value = flags
	}

	suspend fun awaitIdentified(): Boolean {
		if (!isEnabled) return false
		postHogIdentified.await()
		return true
	}

	fun captureEvent(
		event: String,
		properties: Map<String, Any> = emptyMap(),
		userProperties: Map<String, Any>? = null,
	) {
		if (!isEnabled) return
		if (postHogIdentified.isCompleted) {
			PostHog.capture(
				event = event,
				properties = properties,
				userProperties = userProperties,
			)
		} else {
			coroutineScope.launch(ioDispatcher) {
				postHogIdentified.await()
				PostHog.capture(
					event = event,
					properties = properties,
					userProperties = userProperties,
				)
			}
		}
	}

	fun syncUserProperties(
		userProperties: Map<String, Any>,
		unsetProperties: List<String> = emptyList(),
	) {
		if (!isEnabled) return
		val props = if (unsetProperties.isEmpty()) null else mapOf("\$unset" to unsetProperties)
		if (postHogIdentified.isCompleted) {
			PostHog.capture(
				event = "\$set",
				properties = props,
				userProperties = userProperties,
			)
		} else {
			coroutineScope.launch(ioDispatcher) {
				postHogIdentified.await()
				PostHog.capture(
					event = "\$set",
					properties = props,
					userProperties = userProperties,
				)
			}
		}
	}

	fun setFcmToken(fid: String) {
		if (!isEnabled) return
		coroutineScope.launch(ioDispatcher) {
			postHogIdentified.await()
			FirebaseApp.getInstance().options.projectId
				?.takeIf { it.isNotBlank() }
				?.let { projectId ->
					PostHog.registerPushNotificationToken(deviceToken = fid, appId = projectId)
				}
			PostHog.capture(
				event = "fcm_token_updated",
				properties = mapOf("fcm_token" to fid),
				userProperties = mapOf("fcm_token" to fid),
			)
		}
	}

	fun capturePushNotificationOpened(intent: Intent?) {
		if (!isEnabled || intent == null) return
		coroutineScope.launch(ioDispatcher) {
			postHogIdentified.await()
			PostHogAndroid.capturePushNotificationOpened(intent)
		}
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
		anonymousUserIdentifier.identify {
			postHogIdentified.complete(Unit)
		}
	}
}
