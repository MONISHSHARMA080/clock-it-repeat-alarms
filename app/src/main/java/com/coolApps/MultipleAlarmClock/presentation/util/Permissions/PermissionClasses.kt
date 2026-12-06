package com.coolApps.MultipleAlarmClock.presentation.util.Permissions

import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import com.coolApps.MultipleAlarmClock.R

sealed class PermissionStep(
	val id: String,
	@param:StringRes val titleRes: Int,
	@param:StringRes val rationaleRes: Int,
	val action: String? = null,
) {
	data object PostNotification : PermissionStep(
		id = "notifications",
		titleRes = R.string.perm_notifications_title,
		rationaleRes = R.string.perm_notifications_rationale,
	)

	data object ExactAlarm : PermissionStep(
		id = "exact_alarm",
		titleRes = R.string.perm_exact_alarm_title,
		rationaleRes = R.string.perm_exact_alarm_rationale,
		action = Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
	)

	data object FullScreenIntent : PermissionStep(
		id = "full_screen_intent",
		titleRes = R.string.perm_fsi_title,
		rationaleRes = R.string.perm_fsi_rationale,
		action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
			Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT
		} else {
			null
		},
	)

	override fun toString(): String = when (this) {
		ExactAlarm -> "ExactAlarm"
		PostNotification -> "PostNotification"
		FullScreenIntent -> "FullScreenIntent"
	}
}
