package com.coolApps.MultipleAlarmClock.receiver

private const val UNKNOWN_AUDIO_ERROR = "unknown"

internal sealed interface AudioPrepareError {
	data class IoFailure(val message: String, val cause: Throwable) : AudioPrepareError
	data class InvalidState(val message: String, val cause: Throwable) : AudioPrepareError
	data class InvalidArgument(val message: String, val cause: Throwable) : AudioPrepareError
	data class SecurityDenied(val message: String, val cause: Throwable) : AudioPrepareError
	data object Cancelled : AudioPrepareError
}

internal fun Throwable.audioErrorMessage(): String = message ?: UNKNOWN_AUDIO_ERROR

internal fun AudioPrepareError.failureMessage(): String = when (this) {
	is AudioPrepareError.IoFailure -> message
	is AudioPrepareError.InvalidState -> message
	is AudioPrepareError.InvalidArgument -> message
	is AudioPrepareError.SecurityDenied -> message
	AudioPrepareError.Cancelled -> "cancelled"
}
