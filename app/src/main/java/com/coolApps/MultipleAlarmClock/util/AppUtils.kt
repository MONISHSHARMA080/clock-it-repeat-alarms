package com.coolApps.MultipleAlarmClock.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.net.toUri

private const val LOG_TAG = "AppUtils"

fun getFirstInstallTimeMs(context: Context): Result<Long, PackageInfoError> = try {
	val installTime = context.packageManager.getPackageInfo(
		context.packageName,
		PackageManager.PackageInfoFlags.of(0),
	).firstInstallTime
	Result.Success(installTime)
} catch (e: PackageManager.NameNotFoundException) {
	Log.w(LOG_TAG, "Failed to read package info for ${context.packageName}", e)
	Result.Failure(PackageInfoError.NameNotFound(packageName = context.packageName, cause = e))
}

fun openPlayStore(context: Context): Result<Unit, PlayStoreOpenError> {
	val packageName = context.packageName
	val marketIntent = Intent(Intent.ACTION_VIEW, "market://details?id=$packageName".toUri()).apply {
		addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
	}
	return startActivitySafely(context, marketIntent).fold(
		onSuccess = { Result.Success(Unit) },
		onError = { marketError ->
			Log.d(LOG_TAG, "Play Store app unavailable, falling back to browser", marketError)
			val webIntent = Intent(
				Intent.ACTION_VIEW,
				"https://play.google.com/store/apps/details?id=$packageName".toUri(),
			).apply {
				addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
			}
			startActivitySafely(context, webIntent).mapError { browserError ->
				Log.w(LOG_TAG, "No activity available to open Play Store listing", browserError)
				PlayStoreOpenError.NoActivityAvailable(packageName = packageName, cause = browserError)
			}
		},
	)
}

private fun startActivitySafely(context: Context, intent: Intent): Result<Unit, ActivityNotFoundException> = try {
	context.startActivity(intent)
	Result.Success(Unit)
} catch (e: ActivityNotFoundException) {
	Result.Failure(e)
}
