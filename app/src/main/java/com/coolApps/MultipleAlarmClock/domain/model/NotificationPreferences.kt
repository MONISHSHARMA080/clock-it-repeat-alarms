package com.coolApps.MultipleAlarmClock.domain.model

import com.coolApps.MultipleAlarmClock.data.preferences.Settings
import com.coolApps.MultipleAlarmClock.util.NotificationChannelType

data class NotificationPreferences(
	val isPushNotificationsEnabled: Boolean = true,
	val isTrialRemindersEnabled: Boolean = true,
)

fun Settings.toNotificationPreferences(): NotificationPreferences = NotificationPreferences(
	isPushNotificationsEnabled = !pushNotificationsOptedOut,
	isTrialRemindersEnabled = !trialRemindersOptedOut,
)

fun NotificationPreferences.toPostHogUserProperties(): Map<String, Any> = mapOf(
	PostHogNotificationProps.PUSH_OPTED_OUT to !isPushNotificationsEnabled,
	PostHogNotificationProps.TRIAL_REMINDERS_OPTED_OUT to !isTrialRemindersEnabled,
)

fun NotificationPreferences.isChannelAllowedInApp(channelType: NotificationChannelType): Boolean =
	when (channelType) {
		NotificationChannelType.PushNotification -> isPushNotificationsEnabled
		NotificationChannelType.TrialReminder -> isTrialRemindersEnabled
		NotificationChannelType.AlarmNotification,
		NotificationChannelType.ErrorChannel,
		NotificationChannelType.GeneralNotification,
		-> true
	}
