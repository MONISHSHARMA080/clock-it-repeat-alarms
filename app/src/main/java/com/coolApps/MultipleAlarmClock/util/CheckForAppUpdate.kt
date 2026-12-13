package com.coolApps.MultipleAlarmClock.util

import android.content.Context
import android.content.IntentSender
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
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

	fun startFlexibleUpdate(
		info: AppUpdateInfo,
		launcher: ActivityResultLauncher<IntentSenderRequest>,
	): Result<Unit, AppUpdateError> = startUpdate(info, launcher, AppUpdateType.FLEXIBLE)

	fun startImmediateUpdate(
		info: AppUpdateInfo,
		launcher: ActivityResultLauncher<IntentSenderRequest>,
	): Result<Unit, AppUpdateError> = startUpdate(info, launcher, AppUpdateType.IMMEDIATE)

	suspend fun completeUpdate(): Result<Unit, AppUpdateError> = try {
		appUpdateManager.requestCompleteUpdate()
		Result.Success(Unit)
	} catch (e: CancellationException) {
		throw e
	} catch (e: InstallException) {
		val message = e.message.orEmpty()
		logD("completeUpdate failed: $message")
		Result.Failure(AppUpdateError.CompleteFailed(message = message, cause = e))
	}

	private fun startUpdate(
		info: AppUpdateInfo,
		launcher: ActivityResultLauncher<IntentSenderRequest>,
		updateType: Int,
	): Result<Unit, AppUpdateError> = try {
		val isStarted = appUpdateManager.startUpdateFlowForResult(
			info,
			launcher,
			AppUpdateOptions.newBuilder(updateType).build(),
		)
		if (isStarted) Result.Success(Unit) else Result.Failure(AppUpdateError.FlowNotStarted)
	} catch (e: IntentSender.SendIntentException) {
		val message = e.message.orEmpty()
		logD("startUpdate failed (SendIntentException): $message")
		Result.Failure(AppUpdateError.SendIntentFailed(message = message, cause = e))
	} catch (e: IllegalStateException) {
		val message = e.message.orEmpty()
		logD("startUpdate failed (IllegalStateException): $message")
		Result.Failure(AppUpdateError.InvalidState(message = message, cause = e))
	}

	companion object {
		const val MIN_STALENESS_DAYS_FOR_FLEXIBLE_PROMPT = 3
		const val IMMEDIATE_PRIORITY_THRESHOLD = 4
	}
}
