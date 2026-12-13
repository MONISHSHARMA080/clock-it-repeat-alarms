package com.coolApps.MultipleAlarmClock.data.ads

sealed interface MobileAdsInitError {
	data class InvalidState(val message: String, val cause: Throwable) : MobileAdsInitError
	data class SecurityDenied(val message: String, val cause: Throwable) : MobileAdsInitError
}
