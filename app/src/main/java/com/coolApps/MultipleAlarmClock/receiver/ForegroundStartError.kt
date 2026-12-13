package com.coolApps.MultipleAlarmClock.receiver

import android.app.ForegroundServiceStartNotAllowedException

internal sealed interface ForegroundStartError {
	val cause: Throwable

	data class NotAllowed(override val cause: ForegroundServiceStartNotAllowedException) : ForegroundStartError
	data class SecurityDenied(override val cause: SecurityException) : ForegroundStartError
}
