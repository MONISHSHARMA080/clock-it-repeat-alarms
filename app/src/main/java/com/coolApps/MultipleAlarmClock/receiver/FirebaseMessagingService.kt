package com.coolApps.MultipleAlarmClock.receiver

import android.annotation.SuppressLint
import android.app.Service
import androidx.core.net.toUri
import com.coolApps.MultipleAlarmClock.di.ApplicationScope
import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.coolApps.MultipleAlarmClock.domain.model.isChannelAllowedInApp
import com.coolApps.MultipleAlarmClock.domain.model.toNotificationPreferences
import com.coolApps.MultipleAlarmClock.domain.repository.UserPreferencesRepository
import com.coolApps.MultipleAlarmClock.presentation.navigation.Screen
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.NotificationChannelType
import com.coolApps.MultipleAlarmClock.util.NotificationHandler
import com.coolApps.MultipleAlarmClock.util.logD
import com.coolApps.MultipleAlarmClock.util.parseAlarmAppDeepLink
import com.coolApps.MultipleAlarmClock.util.parseAlarmAppTargetScreen
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.android.ServiceKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@SuppressLint("MissingFirebaseInstanceTokenRefresh")
@Inject
@ContributesIntoMap(AppScope::class, binding<Service>())
@ServiceKey
class FirebaseMessagingService(
	private val analytics: Analytics,
	private val notificationHandler: NotificationHandler,
	private val userPreferencesRepository: UserPreferencesRepository,
	@ApplicationScope private val applicationScope: CoroutineScope,
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : FirebaseMessagingService() {

	override fun onRegistered(firebaseID: String) {
		super.onRegistered(firebaseID)
		logD("got new token $firebaseID")
		sendRegistrationToPostHog(firebaseID)
	}

	override fun onMessageReceived(remoteMessage: RemoteMessage) {
		super.onMessageReceived(remoteMessage)

		val title = remoteMessage.notification?.title
			?: remoteMessage.data["title"]
			?: return

		val message = remoteMessage.notification?.body
			?: remoteMessage.data["body"]
			?: remoteMessage.data["message"]
			?: return

		val channel = NotificationChannelType.fromChannelId(
			remoteMessage.notification?.channelId ?: remoteMessage.data["channel_id"],
		)
		val targetScreen = parseAlarmAppDeepLink(remoteMessage.data["link"]?.toUri())
			?: parseAlarmAppTargetScreen(remoteMessage.data["target_screen"])
			?: Screen.AlarmContainer
		val extras = buildMap {
			putAll(remoteMessage.data)
			remoteMessage.messageId?.let { this[EXTRA_GOOGLE_MESSAGE_ID] = it }
		}

		logD("title:$title, message: $message, channel: ${channel.channelId}")

		val latch = CountDownLatch(1)
		applicationScope.launch(ioDispatcher) {
			try {
				handleIncomingMessage(
					channel = channel,
					title = title,
					message = message,
					targetScreen = targetScreen,
					extras = extras,
					remoteMessageText = remoteMessage.toString(),
				)
			} finally {
				latch.countDown()
			}
		}
		awaitCompletion(latch)
	}

	private suspend fun handleIncomingMessage(
		channel: NotificationChannelType,
		title: String,
		message: String,
		targetScreen: Screen,
		extras: Map<String, String>,
		remoteMessageText: String,
	) {
		if (!isChannelAllowed(channel)) {
			logD("Suppressing FCM message on opted-out channel ${channel.channelId}")
			return
		}
		showNotification(
			channel = channel,
			title = title,
			message = message,
			targetScreen = targetScreen,
			extras = extras,
		)
		analytics.captureEvent(
			"fcm_message_received",
			mapOf(
				"title" to title,
				"message" to message,
				"channel_id" to channel.channelId,
				"remoteMessage" to remoteMessageText,
			),
		)
	}

	private fun awaitCompletion(latch: CountDownLatch) {
		try {
			latch.await(PREFS_READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
		} catch (e: InterruptedException) {
			logD("Interrupted waiting for FCM handling: ${e.message.orEmpty()}")
			Thread.currentThread().interrupt()
		}
	}

	private suspend fun isChannelAllowed(channel: NotificationChannelType): Boolean {
		val settings = try {
			withTimeoutOrNull(PREFS_READ_TIMEOUT_MS) {
				userPreferencesRepository.getSettings()
			}
		} catch (e: IOException) {
			logD("Failed reading notification prefs for FCM guard: ${e.message.orEmpty()}")
			null
		}
		return settings?.toNotificationPreferences()?.isChannelAllowedInApp(channel) ?: true
	}

	private fun showNotification(
		channel: NotificationChannelType,
		title: String,
		message: String,
		targetScreen: Screen,
		extras: Map<String, String>,
	) {
		val notification = notificationHandler.build(
			notificationChannel = channel,
			notificationTitle = title,
			notificationText = message,
			targetScreen = targetScreen,
			extras = extras,
		)
		notificationHandler.show(notification)
	}

	private fun sendRegistrationToPostHog(fid: String) {
		logD("[FirebaseMessagingService] in sendRegistrationToPostHog and fid: $fid")
		analytics.setFcmToken(fid)
	}

	private companion object {
		const val PREFS_READ_TIMEOUT_MS = 2_000L
		const val EXTRA_GOOGLE_MESSAGE_ID = "google.message_id"
	}
}
