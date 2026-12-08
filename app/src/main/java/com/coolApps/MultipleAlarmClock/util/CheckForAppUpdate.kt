package com.coolApps.MultipleAlarmClock.util

import android.content.Context
import android.content.IntentSender
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.coolApps.MultipleAlarmClock.presentation.logD
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallException
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.ktx.AppUpdateResult
import com.google.android.play.core.ktx.requestCompleteUpdate
import com.google.android.play.core.ktx.requestUpdateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

class AppUpdateChecker(context: Context) {

	private val appUpdateManager = AppUpdateManagerFactory.create(context.applicationContext)

	val updateState: Flow<AppUpdateResult> =
		appUpdateManager.requestUpdateFlow().catch { emit(AppUpdateResult.NotAvailable) }

	fun startFlexibleUpdate(info: AppUpdateInfo, launcher: ActivityResultLauncher<IntentSenderRequest>): Boolean =
		startUpdate(info, launcher, AppUpdateType.FLEXIBLE)

	fun startImmediateUpdate(info: AppUpdateInfo, launcher: ActivityResultLauncher<IntentSenderRequest>): Boolean =
		startUpdate(info, launcher, AppUpdateType.IMMEDIATE)

	suspend fun completeUpdate(): Boolean = try {
		appUpdateManager.requestCompleteUpdate()
		true
	} catch (e: CancellationException) {
		throw e
	} catch (e: InstallException) {
		logD("completeUpdate failed: ${e.message.orEmpty()}")
		false
	}

	private fun startUpdate(
		info: AppUpdateInfo,
		launcher: ActivityResultLauncher<IntentSenderRequest>,
		updateType: Int,
	): Boolean = try {
		appUpdateManager.startUpdateFlowForResult(
			info,
			launcher,
			AppUpdateOptions.newBuilder(updateType).build(),
		)
	} catch (e: IntentSender.SendIntentException) {
		logD("startUpdate failed (SendIntentException): ${e.message.orEmpty()}")
		false
	} catch (e: IllegalStateException) {
		logD("startUpdate failed (IllegalStateException): ${e.message.orEmpty()}")
		false
	}

	companion object {
		const val MIN_STALENESS_DAYS_FOR_FLEXIBLE_PROMPT = 3
		const val IMMEDIATE_PRIORITY_THRESHOLD = 4
	}
}
