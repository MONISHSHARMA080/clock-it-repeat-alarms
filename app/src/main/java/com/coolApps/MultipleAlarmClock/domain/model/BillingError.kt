package com.coolApps.MultipleAlarmClock.domain.model

sealed interface BillingError {
	data object NotConfigured : BillingError

	data class FetchFailed(
		val placementId: String,
		val message: String,
		val cause: Throwable? = null,
	) : BillingError
}
