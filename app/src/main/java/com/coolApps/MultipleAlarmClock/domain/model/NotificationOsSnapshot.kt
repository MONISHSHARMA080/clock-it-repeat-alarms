package com.coolApps.MultipleAlarmClock.domain.model

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.coolApps.MultipleAlarmClock.util.NotificationChannelType

data class NotificationOsSnapshot(
	val isPostNotificationsGranted: Boolean,
	val areAppNotificationsEnabled: Boolean,
	val mutedChannelIds: Set<String>,
)

fun NotificationOsSnapshot.isAlarmDeliveryBlocked(): Boolean =
	!isPostNotificationsGranted ||
		!areAppNotificationsEnabled ||
		NotificationChannelType.AlarmNotification.channelId in mutedChannelIds

fun NotificationOsSnapshot.heroWarning(
	canPromptRuntimePermission: Boolean,
): NotificationHeroWarning? = when {
	!isPostNotificationsGranted && canPromptRuntimePermission ->
		NotificationHeroWarning.PermissionRequired
	!isPostNotificationsGranted || !areAppNotificationsEnabled ->
		NotificationHeroWarning.BlockedInSystemSettings
	NotificationChannelType.AlarmNotification.channelId in mutedChannelIds ->
		NotificationHeroWarning.AlarmChannelMuted(NotificationChannelType.AlarmNotification.channelId)
	else -> null
}

fun NotificationOsSnapshot.mutedChannelIdIfAppAllowed(
	channelType: NotificationChannelType,
): String? = if (
	isPostNotificationsGranted &&
	areAppNotificationsEnabled &&
	channelType.channelId in mutedChannelIds
) {
	channelType.channelId
} else {
	null
}

fun readNotificationOsSnapshot(context: Context): NotificationOsSnapshot {
	val isGranted = ContextCompat.checkSelfPermission(
		context,
		Manifest.permission.POST_NOTIFICATIONS,
	) == PackageManager.PERMISSION_GRANTED
	val areAppEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
	val manager = context.getSystemService(NotificationManager::class.java)
	val mutedChannels = NotificationChannelType.entries
		.mapNotNull { channelType ->
			val channel = manager?.getNotificationChannel(channelType.channelId)
			if (channel?.importance == NotificationManager.IMPORTANCE_NONE) {
				channelType.channelId
			} else {
				null
			}
		}
		.toSet()

	return NotificationOsSnapshot(
		isPostNotificationsGranted = isGranted,
		areAppNotificationsEnabled = areAppEnabled,
		mutedChannelIds = mutedChannels,
	)
}
