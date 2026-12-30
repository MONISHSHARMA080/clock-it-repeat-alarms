package com.coolApps.MultipleAlarmClock.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.di.ApplicationContext
import com.coolApps.MultipleAlarmClock.presentation.MainActivity
import com.coolApps.MultipleAlarmClock.presentation.navigation.Screen
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.random.Random

enum class NotificationChannelType(
	val channelId: String,
	val channelName: String,
	val importance: Int,
	val description: String,
) {
	AlarmNotification(
		channelId = "alarm_channel_v2",
		channelName = "Alarms",
		importance = NotificationManager.IMPORTANCE_HIGH,
		description = "Alarm notification channel",
	),
	ErrorChannel(
		channelId = "reminder_channel",
		channelName = "Alarm alerts",
		importance = NotificationManager.IMPORTANCE_HIGH,
		description = "Alarm error channel",
	),
	GeneralNotification(
		channelId = "general_channel",
		channelName = "General",
		importance = NotificationManager.IMPORTANCE_DEFAULT,
		description = "General app notification channel",
	),
	PushNotification(
		channelId = "push_notification",
		channelName = "Push notifications",
		importance = NotificationManager.IMPORTANCE_DEFAULT,
		description = "Re-engagement and app updates",
	),
	TrialReminder(
		channelId = "trial_reminder_channel",
		channelName = "Trial reminders",
		importance = NotificationManager.IMPORTANCE_HIGH,
		description = "Reminders before your free trial ends",
	);

	companion object {
		fun fromChannelId(id: String?): NotificationChannelType =
			entries.firstOrNull { it.channelId == id } ?: PushNotification
	}
}

@SingleIn(AppScope::class)
@Inject
class NotificationHandler(@ApplicationContext val context: Context) {

	private val notificationManager: NotificationManager =
		context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

	private val largeIconBitmap: Bitmap? by lazy {
		BitmapFactory.decodeResource(context.resources, R.mipmap.app_icon)
	}

	fun build(
		notificationChannel: NotificationChannelType,
		notificationTitle: String,
		notificationText: String,
		targetScreen: Screen = Screen.AlarmContainer,
		extras: Map<String, String> = emptyMap(),
	): Notification {
		val deepLinkUri = getDeepLinkUriForScreen(targetScreen)
		val contentIntent = createPendingIntent(deepLinkUri, extras)

		return NotificationCompat.Builder(context, notificationChannel.channelId)
			.setSmallIcon(R.drawable.ic_notification)
			.setLargeIcon(largeIconBitmap)
			.setColor(ContextCompat.getColor(context, R.color.notification_accent))
			.setContentTitle(notificationTitle)
			.setContentText(notificationText)
			.setPriority(NotificationCompat.PRIORITY_DEFAULT)
			.setAutoCancel(true)
			.setContentIntent(contentIntent)
			.build()
	}

	private fun getDeepLinkUriForScreen(screen: Screen): Uri {
		return when (screen) {
			is Screen.AlarmContainer -> "alarmapp://home".toUri()
			is Screen.SettingsScreen -> "alarmapp://settings".toUri()
			is Screen.NotificationSettings -> "alarmapp://notifications".toUri()
			is Screen.AlarmEditRoute, is Screen.AlarmCreateRoute -> "alarmapp://create".toUri()
			is Screen.Onboarding -> "alarmapp://onboarding".toUri()
			is Screen.CustomerCenter -> "alarmapp://customercenter".toUri()
			is Screen.Paywall -> "alarmapp://paywall".toUri()
		}
	}

	private fun createPendingIntent(
		uri: Uri,
		extras: Map<String, String> = emptyMap(),
	): PendingIntent {
		val intent = Intent(Intent.ACTION_VIEW, uri, context, MainActivity::class.java).apply {
			flags = Intent.FLAG_ACTIVITY_NEW_TASK or
				Intent.FLAG_ACTIVITY_CLEAR_TOP or
				Intent.FLAG_ACTIVITY_SINGLE_TOP
			extras.forEach { (key, value) -> putExtra(key, value) }
		}

		val requestCode = if (extras.isEmpty()) {
			uri.hashCode()
		} else {
			Random.nextInt(from = 1, until = MAX_NOTIFICATION_ID)
		}

		return PendingIntent.getActivity(
			context,
			requestCode,
			intent,
			PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
		)
	}

	private fun buildNotificationChannel(notificationChannelDetail: NotificationChannelType): NotificationChannel =
		NotificationChannel(
			notificationChannelDetail.channelId,
			notificationChannelDetail.channelName,
			notificationChannelDetail.importance,
		).apply {
			description = notificationChannelDetail.description
			if (notificationChannelDetail == NotificationChannelType.AlarmNotification) {
				lockscreenVisibility = Notification.VISIBILITY_PUBLIC
				enableVibration(true)
				setSound(null, null)
				setBypassDnd(true)
			}
		}

	fun createNotificationChannel(notificationChannelDetail: NotificationChannelType) {
		notificationManager.createNotificationChannel(buildNotificationChannel(notificationChannelDetail))
	}

	fun createNotificationChannels() {
		notificationManager.createNotificationChannels(
			NotificationChannelType.entries.map(::buildNotificationChannel),
		)
		notificationManager.deleteNotificationChannel(RETIRED_ENGAGEMENT_CHANNEL_ID)
	}

	fun show(notification: Notification) {
		notificationManager.notify(Random.nextInt(from = 1, until = MAX_NOTIFICATION_ID), notification)
	}

	private companion object {
		const val MAX_NOTIFICATION_ID = 100_000_000
		const val RETIRED_ENGAGEMENT_CHANNEL_ID = "engagement_channel"
	}
}
