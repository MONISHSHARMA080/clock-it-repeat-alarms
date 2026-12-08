package com.coolApps.MultipleAlarmClock.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.net.toUri

private const val LOG_TAG = "AppUtils"

fun getFirstInstallTimeMs(context: Context): Long = try {
	context.packageManager.getPackageInfo(
		context.packageName,
		PackageManager.PackageInfoFlags.of(0),
	).firstInstallTime
} catch (e: PackageManager.NameNotFoundException) {
	Log.w(LOG_TAG, "Failed to read package info for ${context.packageName}", e)
	0L
}

fun openPlayStore(context: Context) {
	val packageName = context.packageName
	try {
		val intent = Intent(Intent.ACTION_VIEW, "market://details?id=$packageName".toUri()).apply {
			addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
		}
		context.startActivity(intent)
	} catch (e: ActivityNotFoundException) {
		Log.d(LOG_TAG, "Play Store app unavailable, falling back to browser", e)
		try {
			val webIntent = Intent(
				Intent.ACTION_VIEW,
				"https://play.google.com/store/apps/details?id=$packageName".toUri(),
			).apply {
				addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
			}
			context.startActivity(webIntent)
		} catch (browserError: ActivityNotFoundException) {
			Log.w(LOG_TAG, "No activity available to open Play Store listing", browserError)
		}
	}
}
