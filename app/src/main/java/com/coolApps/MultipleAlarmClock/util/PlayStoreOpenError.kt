package com.coolApps.MultipleAlarmClock.util

sealed interface PlayStoreOpenError {
	data class NoActivityAvailable(val packageName: String, val cause: Throwable) : PlayStoreOpenError
}
