package com.coolApps.MultipleAlarmClock.domain.model

data class NotificationPreferences(
	val isPushNotificationsEnabled: Boolean = true,
	val isTrialRemindersEnabled: Boolean = true,
)
