package com.coolApps.MultipleAlarmClock.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.presentation.navigation.Screen
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.NotificationChannelType
import com.coolApps.MultipleAlarmClock.util.NotificationHandler
import com.coolApps.MultipleAlarmClock.util.logD
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.android.BroadcastReceiverKey

@Inject
@ContributesIntoMap(AppScope::class)
@BroadcastReceiverKey
class ScheduledNotificationReceiver(
	private val notificationHandler: NotificationHandler,
	private val analytics: Analytics,
) : BroadcastReceiver() {

	override fun onReceive(context: Context, intent: Intent) {
		if (intent.action == ACTION_TRIAL_REMINDER) {
			handleTrialReminder(context)
		}
	}

	private fun handleTrialReminder(context: Context) {
		val title = context.getString(R.string.trial_reminder_title)
		val message = context.getString(R.string.trial_reminder_message)

		val notification = notificationHandler.build(
			notificationChannel = NotificationChannelType.Engagement,
			notificationTitle = title,
			notificationText = message,
			targetScreen = Screen.AlarmContainer,
		)
		notificationHandler.show(notification)
		logD("in ScheduledNotificationReceiver (Trial Reminder)")

		analytics.captureEvent(
			"trial_reminder_notification_shown",
			mapOf("source" to "ScheduledNotificationReceiver"),
		)
	}

	companion object {
		const val ACTION_TRIAL_REMINDER = "com.coolApps.MultipleAlarmClock.ACTION_TRIAL_REMINDER"
	}
}
