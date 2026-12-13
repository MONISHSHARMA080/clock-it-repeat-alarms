package com.coolApps.MultipleAlarmClock.receiver

internal sealed interface AudioStartError {
	val message: String

	data class IllegalState(
		override val message: String,
		val cause: Throwable,
	) : AudioStartError
}
