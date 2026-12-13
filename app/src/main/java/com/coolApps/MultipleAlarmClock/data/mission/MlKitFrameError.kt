package com.coolApps.MultipleAlarmClock.data.mission

import com.google.mlkit.common.MlKitException

internal sealed interface MlKitFrameError {
	data class ClientRejected(val cause: IllegalStateException) : MlKitFrameError
	data class InvalidImage(val cause: IllegalArgumentException) : MlKitFrameError
	data class ProcessingFailed(val cause: MlKitException) : MlKitFrameError
}
