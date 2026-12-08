package com.coolApps.MultipleAlarmClock.presentation.util.Permissions

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.coolApps.MultipleAlarmClock.presentation.logD

object PermissionUtils {

	fun isPostNotificationsGranted(context: Context): Boolean =
		ContextCompat.checkSelfPermission(
			context,
			Manifest.permission.POST_NOTIFICATIONS,
		) == PackageManager.PERMISSION_GRANTED

	fun isExactAlarmGranted(context: Context): Boolean =
		context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() ?: false

	fun isFullScreenIntentGranted(context: Context): Boolean =
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
			context.getSystemService(NotificationManager::class.java)
				?.canUseFullScreenIntent() ?: false
		} else {
			true
		}

	fun isCameraGranted(context: Context): Boolean =
		ContextCompat.checkSelfPermission(
			context,
			Manifest.permission.CAMERA,
		) == PackageManager.PERMISSION_GRANTED

	fun allRequiredPermissionsGranted(
		context: Context,
		includeCamera: Boolean = false,
	): Boolean = isPostNotificationsGranted(context) &&
		isExactAlarmGranted(context) &&
		isFullScreenIntentGranted(context) &&
		(!includeCamera || isCameraGranted(context))

	fun getRequiredPermissionSteps(
		context: Context,
		includeCamera: Boolean = false,
	): List<PermissionStep> {
		val missingSteps = mutableListOf<PermissionStep>()

		if (!isPostNotificationsGranted(context)) {
			logD("Missing POST_NOTIFICATIONS permission")
			missingSteps.add(PermissionStep.PostNotification)
		}

		if (!isExactAlarmGranted(context)) {
			logD("Missing SCHEDULE_EXACT_ALARM permission")
			missingSteps.add(PermissionStep.ExactAlarm)
		}

		if (!isFullScreenIntentGranted(context)) {
			logD("Missing USE_FULL_SCREEN_INTENT permission")
			missingSteps.add(PermissionStep.FullScreenIntent)
		}

		if (includeCamera && !isCameraGranted(context)) {
			logD("Missing CAMERA permission")
			missingSteps.add(PermissionStep.Camera)
		}

		return missingSteps
	}
}
