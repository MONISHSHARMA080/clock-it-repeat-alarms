package com.coolApps.MultipleAlarmClock.data.mission

import android.media.Image
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.coolApps.MultipleAlarmClock.util.Result
import com.coolApps.MultipleAlarmClock.util.logD
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.atomic.AtomicInteger

private const val MAX_CONSECUTIVE_MLKIT_FAILURES = 5
private const val QUARTER_TURN_DEG = 90
private const val THREE_QUARTER_TURN_DEG = 270

internal class MlKitFrameAnalyzer<T>(
	private val logTag: String,
	private val minIntervalMs: Long,
	private val processImage: (InputImage) -> Task<T>,
	private val onResult: (T, FrameGeometry) -> Unit,
	private val onFailure: () -> Unit,
) : ImageAnalysis.Analyzer {

	data class FrameGeometry(
		val uprightWidth: Int,
		val uprightHeight: Int,
		val timestampMs: Long,
	)

	private val lock = Any()
	private var isReleased = false
	private val consecutiveFailures = AtomicInteger(0)
	private var lastAnalyzedElapsedMs: Long = Long.MIN_VALUE

	@OptIn(ExperimentalGetImage::class)
	override fun analyze(imageProxy: ImageProxy) {
		val mediaImage = imageProxy.image
		if (mediaImage == null) {
			imageProxy.close()
			return
		}
		var isHandedToClient = false
		try {
			submitFrame(mediaImage = mediaImage, imageProxy = imageProxy).fold(
				onSuccess = { handed -> isHandedToClient = handed },
				onError = { error ->
					when (error) {
						is MlKitFrameError.ClientRejected ->
							logD("[$logTag] ML Kit client rejected frame during analysis: ${error.cause}")
						is MlKitFrameError.InvalidImage ->
							logD("[$logTag] ML Kit client received invalid image frame: ${error.cause}")
						is MlKitFrameError.ProcessingFailed ->
							logD("[$logTag] ML Kit client failed during frame analysis: ${error.cause}")
					}
					recordFailure()
				},
			)
		} finally {
			if (!isHandedToClient) {
				imageProxy.close()
			}
		}
	}

	fun release(closeClient: () -> Unit) {
		synchronized(lock) {
			if (!isReleased) {
				isReleased = true
				closeClient()
			}
		}
	}

	private fun submitFrame(
		mediaImage: Image,
		imageProxy: ImageProxy,
	): Result<Boolean, MlKitFrameError> = try {
		Result.Success(processFrame(mediaImage = mediaImage, imageProxy = imageProxy))
	} catch (e: IllegalStateException) {
		Result.Failure(MlKitFrameError.ClientRejected(e))
	} catch (e: IllegalArgumentException) {
		Result.Failure(MlKitFrameError.InvalidImage(e))
	} catch (e: MlKitException) {
		Result.Failure(MlKitFrameError.ProcessingFailed(e))
	}

	private fun processFrame(
		mediaImage: Image,
		imageProxy: ImageProxy,
	): Boolean {
		val rotation = imageProxy.imageInfo.rotationDegrees
		val nowMs = SystemClock.elapsedRealtime()
		val task = synchronized(lock) {
			val isThrottled = lastAnalyzedElapsedMs != Long.MIN_VALUE &&
				nowMs - lastAnalyzedElapsedMs < minIntervalMs
			if (isReleased || isThrottled) {
				return@synchronized null
			}
			lastAnalyzedElapsedMs = nowMs
			processImage(InputImage.fromMediaImage(mediaImage, rotation))
		} ?: return false

		val isRotated = rotation == QUARTER_TURN_DEG || rotation == THREE_QUARTER_TURN_DEG
		val geometry = FrameGeometry(
			uprightWidth = if (isRotated) imageProxy.height else imageProxy.width,
			uprightHeight = if (isRotated) imageProxy.width else imageProxy.height,
			timestampMs = nowMs,
		)
		task
			.addOnSuccessListener { result ->
				consecutiveFailures.set(0)
				if (synchronized(lock) { !isReleased }) {
					onResult(result, geometry)
				}
			}
			.addOnFailureListener { error ->
				logD("[$logTag] ML Kit client failed to process frame: $error")
				recordFailure()
			}
			.addOnCompleteListener { imageProxy.close() }
		return true
	}

	private fun recordFailure() {
		val isActive = synchronized(lock) { !isReleased }
		if (isActive && consecutiveFailures.incrementAndGet() == MAX_CONSECUTIVE_MLKIT_FAILURES) {
			onFailure()
		}
	}
}
