package com.coolApps.MultipleAlarmClock.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import com.coolApps.MultipleAlarmClock.presentation.logD

fun getFirstInstallTimeMs(context: Context): Long = try {
	context.packageManager.getPackageInfo(
		context.packageName,
		PackageManager.PackageInfoFlags.of(0),
	).firstInstallTime
} catch (e: PackageManager.NameNotFoundException) {
	logD("Unable to read install time: ${e.message.orEmpty()}")
	0L
}

fun openPlayStore(context: Context) {
	val packageName = context.packageName
	try {
		val intent = Intent(Intent.ACTION_VIEW, "market://details?id=$packageName".toUri()).apply {
			addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
		}
		context.startActivity(intent)
	} catch (_: ActivityNotFoundException) {
		try {
			val webIntent = Intent(
				Intent.ACTION_VIEW,
				"https://play.google.com/store/apps/details?id=$packageName".toUri(),
			).apply {
				addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
			}
			context.startActivity(webIntent)
		} catch (e: ActivityNotFoundException) {
			logD("Unable to open Play Store: ${e.message.orEmpty()}")
		}
	}
}
