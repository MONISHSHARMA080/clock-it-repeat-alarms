package com.coolApps.MultipleAlarmClock.presentation.settings

data class NotificationsUiState(
	val isPushNotificationsEnabled: Boolean = true,
	val isTrialRemindersEnabled: Boolean = true,
	val areAppNotificationsEnabled: Boolean = true,
	val isAlarmChannelEnabled: Boolean = true,
	val isPushChannelEnabled: Boolean = true,
	val isTrialChannelEnabled: Boolean = true,
) {
	val isAlarmChannelMuted: Boolean
		get() = areAppNotificationsEnabled && !isAlarmChannelEnabled

	val isPushChannelMuted: Boolean
		get() = isPushNotificationsEnabled && areAppNotificationsEnabled && !isPushChannelEnabled

	val isTrialChannelMuted: Boolean
		get() = isTrialRemindersEnabled && areAppNotificationsEnabled && !isTrialChannelEnabled
}
