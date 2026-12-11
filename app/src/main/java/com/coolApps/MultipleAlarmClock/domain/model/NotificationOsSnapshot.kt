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
) {
	sealed interface HeroWarning {
		data object PermissionRequired : HeroWarning
		data object BlockedInSystemSettings : HeroWarning
		data class AlarmChannelMuted(val channelId: String) : HeroWarning
	}
}

fun NotificationOsSnapshot.isAlarmDeliveryBlocked(): Boolean =
	!isPostNotificationsGranted ||
		!areAppNotificationsEnabled ||
		NotificationChannelType.AlarmNotification.channelId in mutedChannelIds

fun NotificationOsSnapshot.heroWarning(
	canPromptRuntimePermission: Boolean,
): NotificationOsSnapshot.HeroWarning? = when {
	!isPostNotificationsGranted && canPromptRuntimePermission ->
		NotificationOsSnapshot.HeroWarning.PermissionRequired
	!isPostNotificationsGranted || !areAppNotificationsEnabled ->
		NotificationOsSnapshot.HeroWarning.BlockedInSystemSettings
	NotificationChannelType.AlarmNotification.channelId in mutedChannelIds ->
		NotificationOsSnapshot.HeroWarning.AlarmChannelMuted(NotificationChannelType.AlarmNotification.channelId)
	else -> null
}

fun NotificationOsSnapshot.mutedChannelIdIfAppAllowed(
	channelType: NotificationChannelType,
): String? = channelType.channelId.takeIf {
	isPostNotificationsGranted && areAppNotificationsEnabled && it in mutedChannelIds
}

fun readNotificationOsSnapshot(context: Context): NotificationOsSnapshot {
	val isGranted = ContextCompat.checkSelfPermission(
		context,
		Manifest.permission.POST_NOTIFICATIONS,
	) == PackageManager.PERMISSION_GRANTED
	val areAppEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
	val manager = context.getSystemService(NotificationManager::class.java)
	val mutedChannels = NotificationChannelType.entries
		.filter { manager?.getNotificationChannel(it.channelId)?.importance == NotificationManager.IMPORTANCE_NONE }
		.mapTo(mutableSetOf()) { it.channelId }

	return NotificationOsSnapshot(
		isPostNotificationsGranted = isGranted,
		areAppNotificationsEnabled = areAppEnabled,
		mutedChannelIds = mutedChannels,
	)
}
