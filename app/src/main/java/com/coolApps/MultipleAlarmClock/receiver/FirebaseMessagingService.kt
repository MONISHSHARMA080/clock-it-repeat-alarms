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
import java.io.IOException

@SuppressLint("MissingFirebaseInstanceTokenRefresh")
@Inject
@ContributesIntoMap(AppScope::class, binding = binding<Service>())
@ServiceKey(FirebaseMessagingService::class)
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
		analytics.setFcmToken(firebaseID)
	}

	override fun onMessageReceived(remoteMessage: RemoteMessage) {
		super.onMessageReceived(remoteMessage)

		val title = remoteMessage.notification?.title ?: remoteMessage.data["title"] ?: return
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

		applicationScope.launch(ioDispatcher) {
			val isAllowed = try {
				userPreferencesRepository.getSettings()
					.toNotificationPreferences()
					.isChannelAllowedInApp(channel)
			} catch (e: IOException) {
				logD("Failed reading notification prefs for FCM guard: ${e.message.orEmpty()}")
				true
			}
			if (!isAllowed) {
				logD("Suppressing FCM message on opted-out channel ${channel.channelId}")
				return@launch
			}
			val notification = notificationHandler.build(
				notificationChannel = channel,
				notificationTitle = title,
				notificationText = message,
				targetScreen = targetScreen,
				extras = extras,
			)
			notificationHandler.show(notification)
			analytics.captureEvent(
				"fcm_message_received",
				mapOf(
					"title" to title,
					"message" to message,
					"channel_id" to channel.channelId,
					"remoteMessage" to remoteMessage.toString(),
				),
			)
		}
	}

	private companion object {
		const val EXTRA_GOOGLE_MESSAGE_ID = "google.message_id"
	}
}
