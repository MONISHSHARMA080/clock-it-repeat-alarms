package com.coolApps.MultipleAlarmClock.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

fun openAppNotificationSettings(context: Context) {
	val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
		putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
		if (context !is Activity) {
			addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
		}
	}
	try {
		context.startActivity(intent)
	} catch (e: ActivityNotFoundException) {
		logD("Failed to open app notification settings: ${e.message.orEmpty()}")
		openApplicationDetailsSettings(context)
	}
}

fun openChannelNotificationSettings(context: Context, channelId: String) {
	val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
		putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
		putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
		if (context !is Activity) {
			addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
		}
	}
	try {
		context.startActivity(intent)
	} catch (e: ActivityNotFoundException) {
		logD("Failed to open channel notification settings for $channelId: ${e.message.orEmpty()}")
		openAppNotificationSettings(context)
	}
}

private fun openApplicationDetailsSettings(context: Context) {
	val fallbackIntent = Intent(
		Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
		Uri.fromParts("package", context.packageName, null),
	).apply {
		if (context !is Activity) {
			addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
		}
	}
	try {
		context.startActivity(fallbackIntent)
	} catch (e: ActivityNotFoundException) {
		logD("Failed to open application details settings: ${e.message.orEmpty()}")
	}
}
