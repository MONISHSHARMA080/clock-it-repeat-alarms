package com.coolApps.MultipleAlarmClock.domain.model

sealed interface TrialStatus {
	data object Inactive : TrialStatus

	data class Active(
		val isAutoRenewing: Boolean,
		val expirationAtIso: String,
		val expirationTimeMs: Long,
	) : TrialStatus
}
