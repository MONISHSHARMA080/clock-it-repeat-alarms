package com.coolApps.MultipleAlarmClock.presentation.home

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.util.AppUpdateChecker
import com.coolApps.MultipleAlarmClock.util.InAppReviewError
import com.coolApps.MultipleAlarmClock.util.Result
import com.coolApps.MultipleAlarmClock.util.launchReviewResult
import com.coolApps.MultipleAlarmClock.util.logD
import com.coolApps.MultipleAlarmClock.util.requestReviewResult
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.install.model.ActivityResult
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.ktx.AppUpdateResult
import com.google.android.play.core.ktx.clientVersionStalenessDays
import com.google.android.play.core.ktx.installStatus
import com.google.android.play.core.ktx.isFlexibleUpdateAllowed
import com.google.android.play.core.ktx.isImmediateUpdateAllowed
import com.google.android.play.core.ktx.updatePriority
import com.google.android.play.core.review.ReviewInfo
import com.google.android.play.core.review.ReviewManager
import kotlinx.coroutines.flow.map

private const val UNKNOWN_STALENESS_DAYS = -1

@Composable
internal fun InAppReviewEffect(
	shouldShowReview: Boolean,
	reviewManager: ReviewManager,
	consumePrefetchedReviewInfo: () -> ReviewInfo?,
	onDismiss: () -> Unit,
	onReviewComplete: (Result<Unit, InAppReviewError>) -> Unit,
) {
	val activity = LocalActivity.current
	val lifecycleOwner = LocalLifecycleOwner.current
	val latestConsumePrefetched by rememberUpdatedState(consumePrefetchedReviewInfo)
	val latestOnDismiss by rememberUpdatedState(onDismiss)
	val latestOnReviewComplete by rememberUpdatedState(onReviewComplete)

	LaunchedEffect(shouldShowReview) {
		if (!shouldShowReview) return@LaunchedEffect
		logD("asking for review shouldShowReview:$shouldShowReview")
		if (activity == null || !isActivityResumed(activity, lifecycleOwner)) {
			latestOnDismiss()
			return@LaunchedEffect
		}
		runInAppReviewFlow(
			activity = activity,
			lifecycleOwner = lifecycleOwner,
			reviewManager = reviewManager,
			consumePrefetched = latestConsumePrefetched,
			onDismiss = latestOnDismiss,
			onComplete = latestOnReviewComplete,
		)
	}
}

private suspend fun runInAppReviewFlow(
	activity: Activity,
	lifecycleOwner: LifecycleOwner,
	reviewManager: ReviewManager,
	consumePrefetched: () -> ReviewInfo?,
	onDismiss: () -> Unit,
	onComplete: (Result<Unit, InAppReviewError>) -> Unit,
) {
	var isResolved = false
	var hasLaunched = false
	try {
		val reviewInfoResult = consumePrefetched()?.let { Result.Success(it) }
			?: reviewManager.requestReviewResult()
		val reviewInfo = when (reviewInfoResult) {
			is Result.Success -> reviewInfoResult.value
			is Result.Failure -> {
				logD("review unSuccessful, ${reviewInfoResult.errorClass.cause}")
				isResolved = true
				onComplete(reviewInfoResult)
				return
			}
		}
		if (!isActivityResumed(activity, lifecycleOwner)) {
			isResolved = true
			onDismiss()
			return
		}
		hasLaunched = true
		val launchResult = reviewManager.launchReviewResult(activity, reviewInfo)
		launchResult.fold(
			onSuccess = { logD("review flow completed") },
			onError = { error -> logD("review unSuccessful, ${error.cause}") },
		)
		isResolved = true
		onComplete(launchResult)
	} finally {
		if (!isResolved) {
			if (hasLaunched) onComplete(Result.Success(Unit)) else onDismiss()
		}
	}
}

private fun isActivityResumed(activity: Activity, lifecycleOwner: LifecycleOwner): Boolean {
	if (activity.isFinishing || activity.isDestroyed) return false
	return lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
}

@Composable
internal fun AppUpdateEffect(
	snackBarHostState: SnackbarHostState,
	onEvent: (String, Map<String, Any>) -> Unit,
) {
	val appContext = LocalContext.current.applicationContext
	val appUpdateChecker = remember(appContext) { AppUpdateChecker(appContext) }
	val latestOnEvent by rememberUpdatedState(onEvent)
	val updateStateFlow = remember(appUpdateChecker) {
		appUpdateChecker.updateState.map { it.toAppUpdateState() }
	}
	val updateState by updateStateFlow.collectAsStateWithLifecycle(initialValue = AppUpdateState.Idle)
	val updateLauncher = rememberLauncherForActivityResult(
		ActivityResultContracts.StartIntentSenderForResult(),
	) { result ->
		latestOnEvent("app_update_flow_result", mapOf("outcome" to mapUpdateFlowOutcome(result.resultCode)))
	}
	var hasLoggedUpdateAvailable by rememberSaveable { mutableStateOf(false) }
	var hasStartedUpdateFlow by rememberSaveable { mutableStateOf(false) }

	SideEffect {
		val available = updateState as? AppUpdateState.Available ?: return@SideEffect
		if (!hasLoggedUpdateAvailable) {
			hasLoggedUpdateAvailable = true
			latestOnEvent("app_update_available", updateEventProps(available))
		}
		if (!hasStartedUpdateFlow && (available.shouldPromptFlexible || available.shouldPromptImmediate)) {
			hasStartedUpdateFlow = launchAvailableUpdate(appUpdateChecker, available, updateLauncher, latestOnEvent)
		}
	}

	AppUpdateReadySnackbarEffect(
		isReadyToInstall = updateState is AppUpdateState.ReadyToInstall,
		snackBarHostState = snackBarHostState,
		appUpdateChecker = appUpdateChecker,
		onEvent = onEvent,
	)
}

private fun launchAvailableUpdate(
	appUpdateChecker: AppUpdateChecker,
	available: AppUpdateState.Available,
	updateLauncher: ActivityResultLauncher<IntentSenderRequest>,
	onEvent: (String, Map<String, Any>) -> Unit,
): Boolean {
	val isImmediate = available.shouldPromptImmediate
	val startResult = if (isImmediate) {
		appUpdateChecker.startImmediateUpdate(available.info, updateLauncher)
	} else {
		appUpdateChecker.startFlexibleUpdate(available.info, updateLauncher)
	}
	val isStarted = startResult.isOk()
	onEvent(
		"app_update_prompt_started",
		updateEventProps(available) + mapOf(
			"type" to if (isImmediate) "immediate" else "flexible",
			"started" to isStarted,
		),
	)
	return isStarted
}

private fun updateEventProps(available: AppUpdateState.Available): Map<String, Any> = mapOf(
	"staleness_days" to (available.stalenessDays ?: UNKNOWN_STALENESS_DAYS),
	"update_priority" to available.updatePriority,
)

@Composable
private fun AppUpdateReadySnackbarEffect(
	isReadyToInstall: Boolean,
	snackBarHostState: SnackbarHostState,
	appUpdateChecker: AppUpdateChecker,
	onEvent: (String, Map<String, Any>) -> Unit,
) {
	val latestOnEvent by rememberUpdatedState(onEvent)
	val updateDownloadedMessage = stringResource(R.string.update_downloaded_restart)
	val updateRestartActionLabel = stringResource(R.string.update_restart_action)

	LaunchedEffect(
		key1 = isReadyToInstall,
		key2 = updateDownloadedMessage,
		key3 = updateRestartActionLabel,
	) {
		if (!isReadyToInstall) return@LaunchedEffect
		val snackBarResult = snackBarHostState.showSnackbar(
			message = updateDownloadedMessage,
			actionLabel = updateRestartActionLabel,
			duration = SnackbarDuration.Indefinite,
		)
		if (snackBarResult == SnackbarResult.ActionPerformed) {
			val isCompleted = appUpdateChecker.completeUpdate().isOk()
			latestOnEvent("app_update_completed", mapOf("success" to isCompleted))
		}
	}
}

private fun mapUpdateFlowOutcome(resultCode: Int): String = when (resultCode) {
	Activity.RESULT_OK -> "accepted"
	Activity.RESULT_CANCELED -> "dismissed"
	ActivityResult.RESULT_IN_APP_UPDATE_FAILED -> "failed"
	else -> "unknown_$resultCode"
}

private fun AppUpdateResult.toAppUpdateState(): AppUpdateState = when (this) {
	is AppUpdateResult.Available -> mapAvailableUpdate(updateInfo)
	is AppUpdateResult.InProgress -> AppUpdateState.Downloading()
	is AppUpdateResult.Downloaded -> AppUpdateState.ReadyToInstall
	AppUpdateResult.NotAvailable -> AppUpdateState.Idle
}

private fun mapAvailableUpdate(info: AppUpdateInfo): AppUpdateState {
	val stalenessDays = info.clientVersionStalenessDays
	val priority = info.updatePriority
	if (info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
		return AppUpdateState.Available(
			info = info,
			stalenessDays = stalenessDays,
			updatePriority = priority,
			shouldPromptFlexible = false,
			shouldPromptImmediate = true,
		)
	}
	return when (info.installStatus) {
		InstallStatus.DOWNLOADED -> AppUpdateState.ReadyToInstall
		InstallStatus.DOWNLOADING -> AppUpdateState.Downloading()
		else -> AppUpdateState.Available(
			info = info,
			stalenessDays = stalenessDays,
			updatePriority = priority,
			shouldPromptFlexible = info.isFlexibleUpdateAllowed &&
				(stalenessDays ?: UNKNOWN_STALENESS_DAYS) >= AppUpdateChecker.MIN_STALENESS_DAYS_FOR_FLEXIBLE_PROMPT,
			shouldPromptImmediate = info.isImmediateUpdateAllowed &&
				priority >= AppUpdateChecker.IMMEDIATE_PRIORITY_THRESHOLD,
		)
	}
}
