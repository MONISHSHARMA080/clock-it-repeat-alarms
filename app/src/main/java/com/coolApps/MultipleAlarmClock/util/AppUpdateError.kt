package com.coolApps.MultipleAlarmClock.util

sealed interface AppUpdateError {
	data class CompleteFailed(val message: String, val cause: Throwable) : AppUpdateError
	data class SendIntentFailed(val message: String, val cause: Throwable) : AppUpdateError
	data class InvalidState(val message: String, val cause: Throwable) : AppUpdateError
	data object FlowNotStarted : AppUpdateError
}
