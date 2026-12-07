package com.coolApps.MultipleAlarmClock.receiver

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.presentation.trigger.AlarmActivity
import com.coolApps.MultipleAlarmClock.presentation.trigger.AlarmActivityIntentData
import com.coolApps.MultipleAlarmClock.util.NotificationChannelType
import kotlin.random.Random

private const val REPOST_REQUEST_CODE = 1002
internal const val EXTRA_ALARM_INTENT_DATA = "intentData"

internal fun buildFallbackAlarmNotification(context: Context): Notification {
	val channelId = NotificationChannelType.AlarmNotification.channelId
	return NotificationCompat.Builder(context, channelId)
		.setSmallIcon(R.drawable.ic_notification)
		.setContentTitle("Alarm")
		.setPriority(NotificationCompat.PRIORITY_LOW)
		.setCategory(NotificationCompat.CATEGORY_ALARM)
		.setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
		.setSilent(true)
		.build()
}

internal fun buildAlarmNotification(
	context: Context,
	intentData: AlarmActivityIntentData,
	largeIcon: Bitmap?,
): Notification {
	val channelId = NotificationChannelType.AlarmNotification.channelId

	val fullScreenIntent = Intent(context, AlarmActivity::class.java).apply {
		putExtra(EXTRA_ALARM_INTENT_DATA, intentData)
		flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION
	}
	val fullScreenPendingIntent = PendingIntent.getActivity(
		context,
		intentData.alarmIdInDb,
		fullScreenIntent,
		PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
	)

	val builder = NotificationCompat.Builder(context, channelId)
		.setSmallIcon(R.drawable.ic_notification)
		.setColor(ContextCompat.getColor(context, R.color.notification_accent))
		.setContentTitle("Alarm")
		.setContentText(intentData.message.ifEmpty { "Alarm is ringing" })
		.setPriority(NotificationCompat.PRIORITY_HIGH)
		.setCategory(NotificationCompat.CATEGORY_ALARM)
		.setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
		.setContentIntent(fullScreenPendingIntent)
		.setFullScreenIntent(fullScreenPendingIntent, true)
		.setOngoing(intentData.hasMission)
		.setAutoCancel(false)
		.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
		.setDefaults(0)
		.setSound(null)

	largeIcon?.let(builder::setLargeIcon)
	attachAlarmNotificationActions(context, builder, intentData)
	return builder.build()
}

private fun attachAlarmNotificationActions(
	context: Context,
	builder: NotificationCompat.Builder,
	intentData: AlarmActivityIntentData,
) {
	if (intentData.hasMission) {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
			val repostIntent = Intent(context, AlarmService::class.java).apply {
				action = AlarmService.ACTION_REPOST_MISSION_NOTIFICATION
			}
			val repostPendingIntent = PendingIntent.getService(
				context,
				REPOST_REQUEST_CODE,
				repostIntent,
				PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
			)
			builder.setDeleteIntent(repostPendingIntent)
		}
		return
	}
	val dismissIntent = Intent(context, AlarmService::class.java).apply {
		action = AlarmService.ACTION_DISMISS_ALARM
		putExtra(EXTRA_ALARM_INTENT_DATA, intentData)
	}
	val dismissPendingIntent = PendingIntent.getService(
		context,
		intentData.alarmIdInDb,
		dismissIntent,
		PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
	)
	builder.addAction(android.R.drawable.ic_delete, "Dismiss", dismissPendingIntent)
	builder.setDeleteIntent(dismissPendingIntent)
}

internal fun getRandomAlarmUri(context: Context): Uri {
	val ringtoneManager = RingtoneManager(context).apply {
		setType(RingtoneManager.TYPE_ALARM)
	}
	val randomUri = ringtoneManager.cursor?.use { cursor ->
		if (cursor.count > 0) ringtoneManager.getRingtoneUri(Random.nextInt(cursor.count)) else null
	}
	return randomUri ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
}
