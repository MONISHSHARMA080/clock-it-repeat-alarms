package com.coolApps.MultipleAlarmClock.domain.mission

private const val DEFAULT_MIN_DOWN_HOLD_MS = 120L
private const val DEFAULT_MIN_REP_INTERVAL_MS = 450L

class PushUpDetector(
	private val minDownHoldMs: Long = DEFAULT_MIN_DOWN_HOLD_MS,
	private val minRepIntervalMs: Long = DEFAULT_MIN_REP_INTERVAL_MS,
) {
	data class Update(
		val phase: PushUpPhase,
		val isRepCounted: Boolean,
	)

	private var hasSeenFlatFar: Boolean = false
	private var downStartedAtMs: Long = Long.MIN_VALUE
	private var lastRepTimestampMs: Long = Long.MIN_VALUE

	fun onSample(sample: PushUpSample): Update {
		if (!sample.isPhoneFlatFaceUp) {
			hasSeenFlatFar = false
			downStartedAtMs = Long.MIN_VALUE
			return Update(phase = PushUpPhase.PLACE_FLAT, isRepCounted = false)
		}
		if (sample.isNear) {
			return handleNearSample(sample.timestampMs)
		}
		return handleFarSample(sample.timestampMs)
	}

	private fun handleNearSample(timestampMs: Long): Update {
		if (!hasSeenFlatFar) {
			return Update(phase = PushUpPhase.READY, isRepCounted = false)
		}
		if (downStartedAtMs == Long.MIN_VALUE) {
			downStartedAtMs = timestampMs
		}
		return Update(phase = PushUpPhase.DOWN, isRepCounted = false)
	}

	private fun handleFarSample(timestampMs: Long): Update {
		hasSeenFlatFar = true
		val downStart = downStartedAtMs
		if (downStart == Long.MIN_VALUE) {
			return Update(phase = PushUpPhase.READY, isRepCounted = false)
		}
		downStartedAtMs = Long.MIN_VALUE
		val isHeldLongEnough = timestampMs - downStart >= minDownHoldMs
		val isOutsideCooldown = lastRepTimestampMs == Long.MIN_VALUE ||
			timestampMs - lastRepTimestampMs >= minRepIntervalMs
		val isCounted = isHeldLongEnough && isOutsideCooldown
		if (isCounted) {
			lastRepTimestampMs = timestampMs
		}
		return Update(phase = PushUpPhase.READY, isRepCounted = isCounted)
	}
}
