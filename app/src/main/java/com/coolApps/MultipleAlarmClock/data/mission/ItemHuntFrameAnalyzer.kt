package com.coolApps.MultipleAlarmClock.data.mission

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.coolApps.MultipleAlarmClock.domain.mission.DetectedLabel
import com.google.mlkit.vision.label.ImageLabeler
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions

private const val MIN_ANALYSIS_INTERVAL_MS = 250L
private const val LABELER_CONFIDENCE_FLOOR = 0.45f
private const val LOG_TAG = "ItemHuntFrameAnalyzer"

class ItemHuntFrameAnalyzer(
	onLabelsDetected: (List<DetectedLabel>) -> Unit,
	onLabelerFailure: () -> Unit,
) : ImageAnalysis.Analyzer {

	private val labeler: ImageLabeler = ImageLabeling.getClient(
		ImageLabelerOptions.Builder()
			.setConfidenceThreshold(LABELER_CONFIDENCE_FLOOR)
			.build(),
	)

	private val delegate = MlKitFrameAnalyzer(
		logTag = LOG_TAG,
		minIntervalMs = MIN_ANALYSIS_INTERVAL_MS,
		processImage = labeler::process,
		onResult = { labels, _ ->
			onLabelsDetected(labels.map { label -> DetectedLabel(label.text, label.confidence) })
		},
		onFailure = onLabelerFailure,
	)

	override fun analyze(imageProxy: ImageProxy) = delegate.analyze(imageProxy)

	fun release() = delegate.release(labeler::close)
}
