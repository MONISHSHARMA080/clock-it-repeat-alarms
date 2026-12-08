package com.coolApps.MultipleAlarmClock.data.mission

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.coolApps.MultipleAlarmClock.domain.mission.DetectedLabel
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeler
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

private const val MIN_ANALYSIS_INTERVAL_MS = 250L
private const val LABELER_CONFIDENCE_FLOOR = 0.45f
private const val MAX_CONSECUTIVE_FAILURES = 5

class ItemHuntFrameAnalyzer(
	private val onLabelsDetected: (List<DetectedLabel>) -> Unit,
	private val onLabelerFailure: () -> Unit,
) : ImageAnalysis.Analyzer {

	private val labeler: ImageLabeler = ImageLabeling.getClient(
		ImageLabelerOptions.Builder()
			.setConfidenceThreshold(LABELER_CONFIDENCE_FLOOR)
			.build(),
	)
	private val isReleased = AtomicBoolean(false)
	private val consecutiveFailures = AtomicInteger(0)
	private var lastAnalyzedElapsedMs: Long = 0L

	@OptIn(ExperimentalGetImage::class)
	override fun analyze(imageProxy: ImageProxy) {
		val nowMs = SystemClock.elapsedRealtime()
		if (isReleased.get() || nowMs - lastAnalyzedElapsedMs < MIN_ANALYSIS_INTERVAL_MS) {
			imageProxy.close()
			return
		}
		val mediaImage = imageProxy.image
		if (mediaImage == null) {
			imageProxy.close()
			return
		}
		lastAnalyzedElapsedMs = nowMs
		var isHandedToLabeler = false
		try {
			val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
			labeler.process(inputImage)
				.addOnSuccessListener { labels ->
					consecutiveFailures.set(0)
					if (!isReleased.get()) {
						onLabelsDetected(labels.map { label -> DetectedLabel(label.text, label.confidence) })
					}
				}
				.addOnFailureListener {
					if (!isReleased.get() && consecutiveFailures.incrementAndGet() == MAX_CONSECUTIVE_FAILURES) {
						onLabelerFailure()
					}
				}
				.addOnCompleteListener {
					imageProxy.close()
				}
			isHandedToLabeler = true
		} finally {
			if (!isHandedToLabeler) {
				imageProxy.close()
			}
		}
	}

	fun release() {
		if (isReleased.compareAndSet(false, true)) {
			labeler.close()
		}
	}
}
