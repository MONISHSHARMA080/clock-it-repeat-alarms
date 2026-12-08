package com.coolApps.MultipleAlarmClock.domain.mission

import java.util.Locale

private const val DEFAULT_CONFIDENCE_THRESHOLD = 0.55f
private const val DEFAULT_HIGH_CONFIDENCE_THRESHOLD = 0.72f
private const val DEFAULT_REQUIRED_CONSECUTIVE_HITS = 2

class ItemHuntMatcher(
	private val target: HuntItem,
	private val confidenceThreshold: Float = DEFAULT_CONFIDENCE_THRESHOLD,
	private val highConfidenceThreshold: Float = DEFAULT_HIGH_CONFIDENCE_THRESHOLD,
	private val requiredConsecutiveHits: Int = DEFAULT_REQUIRED_CONSECUTIVE_HITS,
) {
	data class FrameEvaluation(
		val isMatched: Boolean,
		val bestMatchConfidence: Float,
		val topDetectedLabel: String?,
	)

	private var consecutiveHits: Int = 0

	fun evaluate(labels: List<DetectedLabel>): FrameEvaluation {
		val topLabel = labels.maxByOrNull(DetectedLabel::confidence)?.text
		val bestMatchConfidence = labels
			.asSequence()
			.filter { label -> label.text.trim().lowercase(Locale.ROOT) in target.acceptedLabels }
			.maxOfOrNull(DetectedLabel::confidence)
			?: 0f

		val isMatched = when {
			bestMatchConfidence >= highConfidenceThreshold -> true
			bestMatchConfidence >= confidenceThreshold -> {
				consecutiveHits++
				consecutiveHits >= requiredConsecutiveHits
			}
			else -> {
				consecutiveHits = 0
				false
			}
		}

		return FrameEvaluation(
			isMatched = isMatched,
			bestMatchConfidence = bestMatchConfidence,
			topDetectedLabel = topLabel,
		)
	}
}
