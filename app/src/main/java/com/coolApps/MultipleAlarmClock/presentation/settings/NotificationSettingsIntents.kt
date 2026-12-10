package com.coolApps.MultipleAlarmClock.presentation.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.coolApps.MultipleAlarmClock.util.logD

internal fun openAppNotificationSettings(context: Context) {
	val appNotificationIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
		putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
	}
	try {
		context.startActivity(appNotificationIntent)
	} catch (e: ActivityNotFoundException) {
		logD("App notification settings unavailable, falling back to app details: ${e.message.orEmpty()}")
		openApplicationDetailsSettings(context)
	}
}

internal fun openChannelNotificationSettings(context: Context, channelId: String) {
	val channelIntent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
		putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
		putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
	}
	try {
		context.startActivity(channelIntent)
	} catch (e: ActivityNotFoundException) {
		logD("Channel settings unavailable, falling back to app notification settings: ${e.message.orEmpty()}")
		openAppNotificationSettings(context)
	}
}

private fun openApplicationDetailsSettings(context: Context) {
	val appDetailsIntent = Intent(
		Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
		Uri.fromParts("package", context.packageName, null),
	)
	try {
		context.startActivity(appDetailsIntent)
	} catch (e: ActivityNotFoundException) {
		logD("Application details settings unavailable: ${e.message.orEmpty()}")
	}
}
