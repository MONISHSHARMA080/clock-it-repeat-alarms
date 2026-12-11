package com.coolApps.MultipleAlarmClock.domain.model

import com.coolApps.MultipleAlarmClock.data.preferences.Settings
import com.coolApps.MultipleAlarmClock.util.NotificationChannelType

data class NotificationPreferences(
	val isPushNotificationsEnabled: Boolean = true,
	val isTrialRemindersEnabled: Boolean = true,
) {
	companion object {
		const val PROP_PUSH_OPTED_OUT = "push_notifications_opted_out"
		const val PROP_TRIAL_REMINDERS_OPTED_OUT = "trial_reminders_opted_out"
		const val PROP_IS_TRIAL_ACTIVE = "is_trial_active"
		const val PROP_TRIAL_WILL_RENEW = "trial_will_renew"
		const val PROP_TRIAL_EXPIRATION_AT = "trial_expiration_at"
		const val EVENT_TRIAL_STARTED = "trial_started"
	}
}

fun Settings.toNotificationPreferences(): NotificationPreferences = NotificationPreferences(
	isPushNotificationsEnabled = !pushNotificationsOptedOut,
	isTrialRemindersEnabled = !trialRemindersOptedOut,
)

fun NotificationPreferences.toPostHogUserProperties(): Map<String, Any> = mapOf(
	NotificationPreferences.PROP_PUSH_OPTED_OUT to !isPushNotificationsEnabled,
	NotificationPreferences.PROP_TRIAL_REMINDERS_OPTED_OUT to !isTrialRemindersEnabled,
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
