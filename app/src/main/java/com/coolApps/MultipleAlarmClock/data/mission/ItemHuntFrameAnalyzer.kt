package com.coolApps.MultipleAlarmClock.data.mission

import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.coolApps.MultipleAlarmClock.domain.mission.DetectedLabel
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeler
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import java.util.concurrent.atomic.AtomicInteger

private const val MIN_ANALYSIS_INTERVAL_MS = 250L
private const val LABELER_CONFIDENCE_FLOOR = 0.45f
private const val MAX_CONSECUTIVE_FAILURES = 5
private const val LOG_TAG = "ItemHuntFrameAnalyzer"

class ItemHuntFrameAnalyzer(
	private val onLabelsDetected: (List<DetectedLabel>) -> Unit,
	private val onLabelerFailure: () -> Unit,
) : ImageAnalysis.Analyzer {

	private val labeler: ImageLabeler = ImageLabeling.getClient(
		ImageLabelerOptions.Builder()
			.setConfidenceThreshold(LABELER_CONFIDENCE_FLOOR)
			.build(),
	)
	private val lock = Any()
	private var isReleased = false
	private val consecutiveFailures = AtomicInteger(0)
	private var lastAnalyzedElapsedMs: Long = 0L

	@OptIn(ExperimentalGetImage::class)
	override fun analyze(imageProxy: ImageProxy) {
		val mediaImage = imageProxy.image
		if (mediaImage == null) {
			imageProxy.close()
			return
		}
		var isHandedToLabeler = false
		try {
			val task = synchronized(lock) {
				val nowMs = SystemClock.elapsedRealtime()
				if (isReleased || nowMs - lastAnalyzedElapsedMs < MIN_ANALYSIS_INTERVAL_MS) {
					return@synchronized null
				}
				lastAnalyzedElapsedMs = nowMs
				val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
				labeler.process(inputImage)
			} ?: return
			task
				.addOnSuccessListener { labels ->
					consecutiveFailures.set(0)
					val isActive = synchronized(lock) { !isReleased }
					if (isActive) {
						onLabelsDetected(labels.map { label -> DetectedLabel(label.text, label.confidence) })
					}
				}
				.addOnFailureListener {
					val isActive = synchronized(lock) { !isReleased }
					if (isActive && consecutiveFailures.incrementAndGet() == MAX_CONSECUTIVE_FAILURES) {
						onLabelerFailure()
					}
				}
				.addOnCompleteListener {
					imageProxy.close()
				}
			isHandedToLabeler = true
		} catch (e: IllegalStateException) {
			Log.w(LOG_TAG, "ImageLabeler rejected frame during analysis", e)
		} finally {
			if (!isHandedToLabeler) {
				imageProxy.close()
			}
		}
	}

	fun release() {
		synchronized(lock) {
			if (!isReleased) {
				isReleased = true
				labeler.close()
			}
		}
	}
}
