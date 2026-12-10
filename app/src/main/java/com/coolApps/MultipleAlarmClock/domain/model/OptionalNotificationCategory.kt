package com.coolApps.MultipleAlarmClock.domain.model

import com.coolApps.MultipleAlarmClock.util.NotificationChannelType

enum class OptionalNotificationCategory(
	val channelType: NotificationChannelType,
) {
	PushNotifications(
		channelType = NotificationChannelType.PushNotification,
	),
	TrialEndingReminder(
		channelType = NotificationChannelType.TrialReminder,
	),
}
