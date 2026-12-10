package com.coolApps.MultipleAlarmClock.receiver

import android.annotation.SuppressLint
import android.app.Service
import com.coolApps.MultipleAlarmClock.data.preferences.Settings
import com.coolApps.MultipleAlarmClock.di.ApplicationScope
import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.coolApps.MultipleAlarmClock.domain.repository.UserPreferencesRepository
import com.coolApps.MultipleAlarmClock.presentation.navigation.Screen
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.DeepLinkParser
import com.coolApps.MultipleAlarmClock.util.NotificationChannelType
import com.coolApps.MultipleAlarmClock.util.NotificationHandler
import com.coolApps.MultipleAlarmClock.util.logD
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
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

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
		analytics.registerPushToken(firebaseID)
	}

	override fun onMessageReceived(remoteMessage: RemoteMessage) {
		super.onMessageReceived(remoteMessage)

		val title = remoteMessage.notification?.title
			?: remoteMessage.data[KEY_TITLE]
			?: return

		val message = remoteMessage.notification?.body
			?: remoteMessage.data[KEY_BODY]
			?: remoteMessage.data[KEY_MESSAGE]
			?: return

		val channelType = resolveChannelType(remoteMessage)
		val targetScreen = resolveTargetScreen(remoteMessage)
		val pushMessageId = remoteMessage.messageId

		logD("title:$title, message: $message, channel=${channelType.channelId}, target=$targetScreen")

		val settings = readSettingsWithTimeout()
		if (isOptedOut(channelType, settings)) {
			logD("Suppressing foreground push on ${channelType.channelId} due to user opt-out")
			return
		}

		val notification = notificationHandler.build(
			notificationChannel = channelType,
			notificationTitle = title,
			notificationText = message,
			targetScreen = targetScreen,
			pushMessageId = pushMessageId,
		)
		notificationHandler.show(notification)
		analytics.captureEvent(
			EVENT_FCM_MESSAGE_RECEIVED,
			mapOf(
				KEY_TITLE to title,
				KEY_MESSAGE to message,
				KEY_CHANNEL_ID to channelType.channelId,
			),
		)
	}

	private fun readSettingsWithTimeout(): Settings? {
		val future = CompletableFuture<Settings?>()
		applicationScope.launch(ioDispatcher) {
			try {
				future.complete(userPreferencesRepository.getSettings())
			} catch (e: IOException) {
				logD("Failed to read notification preferences: ${e.message.orEmpty()}")
				future.complete(null)
			} finally {
				if (!future.isDone) {
					future.complete(null)
				}
			}
		}
		return try {
			future.get(SETTINGS_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
		} catch (e: TimeoutException) {
			logD("Timed out reading notification preferences: ${e.message.orEmpty()}")
			null
		} catch (e: InterruptedException) {
			Thread.currentThread().interrupt()
			logD("Interrupted reading notification preferences: ${e.message.orEmpty()}")
			null
		} catch (e: ExecutionException) {
			logD("Execution error reading notification preferences: ${e.message.orEmpty()}")
			null
		}
	}

	private fun isOptedOut(channelType: NotificationChannelType, settings: Settings?): Boolean {
		if (settings == null) return false
		return if (channelType == NotificationChannelType.TrialReminder) {
			settings.trialRemindersOptedOut
		} else {
			settings.pushNotificationsOptedOut
		}
	}

	private fun resolveChannelType(remoteMessage: RemoteMessage): NotificationChannelType {
		val channelId = remoteMessage.notification?.channelId
			?: remoteMessage.data[KEY_CHANNEL_ID]
			?: remoteMessage.data[KEY_ANDROID_CHANNEL_ID]
		val category = remoteMessage.data[KEY_CATEGORY] ?: remoteMessage.data[KEY_CAMPAIGN_TYPE]
		return if (
			channelId == NotificationChannelType.TrialReminder.channelId ||
			category == CATEGORY_TRIAL_REMINDER
		) {
			NotificationChannelType.TrialReminder
		} else {
			NotificationChannelType.PushNotification
		}
	}

	private fun resolveTargetScreen(remoteMessage: RemoteMessage): Screen {
		return DeepLinkParser.parseUriString(remoteMessage.data[KEY_LINK])
			?: DeepLinkParser.parseTargetScreen(remoteMessage.data[KEY_TARGET_SCREEN])
			?: Screen.AlarmContainer
	}

	private companion object {
		const val SETTINGS_READ_TIMEOUT_SECONDS = 3L
		const val EVENT_FCM_MESSAGE_RECEIVED = "fcm_message_received"
		const val KEY_TITLE = "title"
		const val KEY_BODY = "body"
		const val KEY_MESSAGE = "message"
		const val KEY_CHANNEL_ID = "channel_id"
		const val KEY_ANDROID_CHANNEL_ID = "android_channel_id"
		const val KEY_CATEGORY = "category"
		const val KEY_CAMPAIGN_TYPE = "campaign_type"
		const val KEY_LINK = "link"
		const val KEY_TARGET_SCREEN = "target_screen"
		const val CATEGORY_TRIAL_REMINDER = "trial_reminder"
	}
}
