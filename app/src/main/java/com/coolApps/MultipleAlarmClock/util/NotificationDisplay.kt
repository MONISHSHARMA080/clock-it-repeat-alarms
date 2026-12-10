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
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.di.ApplicationContext
import com.coolApps.MultipleAlarmClock.presentation.MainActivity
import com.coolApps.MultipleAlarmClock.presentation.navigation.Screen
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.util.Objects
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
		channelName = "Reminders",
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
		channelName = "Updates & Reminders",
		importance = NotificationManager.IMPORTANCE_DEFAULT,
		description = "Updates related to the app",
	),
	TrialReminder(
		channelId = "trial_reminder_channel",
		channelName = "Trial Reminders",
		importance = NotificationManager.IMPORTANCE_HIGH,
		description = "Reminders before your free trial ends",
	);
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
		pushMessageId: String? = null,
	): Notification {
		val deepLinkUri = DeepLinkParser.toUri(targetScreen)
		val contentIntent = createPendingIntent(deepLinkUri, pushMessageId)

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

	fun areAppNotificationsEnabled(): Boolean = notificationManager.areNotificationsEnabled()

	fun isChannelEnabled(channelId: String): Boolean {
		if (!notificationManager.areNotificationsEnabled()) return false
		val channel = notificationManager.getNotificationChannel(channelId) ?: return true
		return channel.importance != NotificationManager.IMPORTANCE_NONE
	}

	private fun createPendingIntent(uri: Uri, pushMessageId: String?): PendingIntent {
		val intent = Intent(Intent.ACTION_VIEW, uri, context, MainActivity::class.java).apply {
			flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
			if (!pushMessageId.isNullOrBlank()) {
				putExtra(EXTRA_GOOGLE_MESSAGE_ID, pushMessageId)
			}
		}

		val requestCode = if (!pushMessageId.isNullOrBlank()) {
			Objects.hash(uri, pushMessageId)
		} else {
			uri.hashCode()
		}

		return PendingIntent.getActivity(
			context,
			requestCode,
			intent,
			PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
		)
	}

	fun createNotificationChannel(notificationChannelDetail: NotificationChannelType) {
		val channel = NotificationChannel(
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
		notificationManager.createNotificationChannel(channel)
	}

	fun createNotificationChannels() {
		NotificationChannelType.entries.forEach {
			createNotificationChannel(it)
		}
	}

	fun show(notification: Notification) {
		notificationManager.notify(Random.nextInt(from = 1, until = MAX_NOTIFICATION_ID), notification)
	}

	private companion object {
		const val MAX_NOTIFICATION_ID = 100_000_000
		const val EXTRA_GOOGLE_MESSAGE_ID = "google.message_id"
	}
}
