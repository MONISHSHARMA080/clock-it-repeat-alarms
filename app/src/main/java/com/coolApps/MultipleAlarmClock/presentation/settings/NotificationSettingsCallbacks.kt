package com.coolApps.MultipleAlarmClock.presentation.settings

import com.coolApps.MultipleAlarmClock.domain.model.OptionalNotificationCategory

internal data class NotificationSettingsCallbacks(
	val onToggleCategory: (OptionalNotificationCategory, Boolean) -> Unit,
	val onRequestPermission: () -> Unit,
	val onOpenAppSettings: () -> Unit,
	val onOpenChannelSettings: (String) -> Unit,
)
