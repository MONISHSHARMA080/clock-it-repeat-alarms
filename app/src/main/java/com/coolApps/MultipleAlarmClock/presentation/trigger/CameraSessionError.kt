package com.coolApps.MultipleAlarmClock.presentation.trigger

import androidx.camera.core.CameraUnavailableException
import androidx.camera.core.InitializationException
import com.google.mlkit.common.MlKitException
import java.util.concurrent.ExecutionException

internal sealed interface CameraSessionError {
	val cause: Throwable?

	data object NoCameraAvailable : CameraSessionError {
		override val cause: Throwable? = null
	}

	data class PermissionDenied(override val cause: SecurityException) : CameraSessionError
	data class CameraUnavailable(override val cause: CameraUnavailableException) : CameraSessionError
	data class InitializationFailed(override val cause: InitializationException) : CameraSessionError
	data class ExecutionFailed(override val cause: ExecutionException) : CameraSessionError
	data class InvalidState(override val cause: IllegalStateException) : CameraSessionError
	data class InvalidArgument(override val cause: IllegalArgumentException) : CameraSessionError
	data class MlKitFailed(override val cause: MlKitException) : CameraSessionError
	data class NativeLibraryMissing(override val cause: UnsatisfiedLinkError) : CameraSessionError
}
