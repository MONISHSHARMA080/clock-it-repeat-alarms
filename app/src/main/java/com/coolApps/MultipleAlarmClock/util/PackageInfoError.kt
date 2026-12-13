package com.coolApps.MultipleAlarmClock.util

sealed interface PackageInfoError {
	data class NameNotFound(val packageName: String, val cause: Throwable) : PackageInfoError
}
