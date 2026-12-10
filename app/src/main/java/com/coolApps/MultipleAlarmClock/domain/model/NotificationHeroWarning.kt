package com.coolApps.MultipleAlarmClock.domain.model

sealed interface NotificationHeroWarning {
	data object PermissionRequired : NotificationHeroWarning
	data object BlockedInSystemSettings : NotificationHeroWarning
	data class AlarmChannelMuted(val channelId: String) : NotificationHeroWarning
}
