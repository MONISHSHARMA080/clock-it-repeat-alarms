package com.coolApps.MultipleAlarmClock.domain.mission

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot

private const val DEFAULT_UP_ANGLE_DEG = 145f
private const val DEFAULT_DOWN_ANGLE_DEG = 105f
private const val DEFAULT_MIN_DOWN_HOLD_MS = 120L
private const val DEFAULT_MIN_REP_INTERVAL_MS = 500L
private const val DEFAULT_BODY_LOST_TIMEOUT_MS = 500L
private const val MIN_ARM_CONFIDENCE = 0.55f
private const val MIN_HIP_CONFIDENCE = 0.45f
private const val ARM_CONFIDENCE_BLEND_DELTA = 0.15f
private const val WRIST_ABOVE_ELBOW_TOLERANCE = 0.05f
private const val UPRIGHT_TORSO_SLOPE_RATIO = 1.4f
private const val UPRIGHT_TORSO_TO_ARM_RATIO = 1.15f
private const val ANGLE_SMOOTHING_ALPHA = 0.4f
private const val RAD_TO_DEG = 180.0 / Math.PI
private const val MIN_VECTOR_MAGNITUDE = 1e-4f

class PushUpDetector(
	private val upAngleThresholdDeg: Float = DEFAULT_UP_ANGLE_DEG,
	private val downAngleThresholdDeg: Float = DEFAULT_DOWN_ANGLE_DEG,
	private val minDownHoldMs: Long = DEFAULT_MIN_DOWN_HOLD_MS,
	private val minRepIntervalMs: Long = DEFAULT_MIN_REP_INTERVAL_MS,
	private val bodyLostTimeoutMs: Long = DEFAULT_BODY_LOST_TIMEOUT_MS,
) {
	data class Update(
		val phase: PushUpPhase,
		val isRepCounted: Boolean,
	)

	private data class ArmMeasurement(
		val elbowAngleDeg: Float,
		val confidence: Float,
	)

	private var hasReachedReady: Boolean = false
	private var downStartedAtMs: Long = Long.MIN_VALUE
	private var lastRepTimestampMs: Long = Long.MIN_VALUE
	private var lastValidPoseMs: Long = Long.MIN_VALUE
	private var lastSeenTimestampMs: Long = Long.MIN_VALUE
	private var smoothedElbowAngle: Float? = null

	fun reset() {
		hasReachedReady = false
		downStartedAtMs = Long.MIN_VALUE
		lastValidPoseMs = Long.MIN_VALUE
		smoothedElbowAngle = null
	}

	fun onFrame(frame: PoseFrame): Update {
		if (lastSeenTimestampMs != Long.MIN_VALUE && frame.timestampMs < lastSeenTimestampMs) {
			return Update(phase = currentPhase(), isRepCounted = false)
		}
		lastSeenTimestampMs = frame.timestampMs
		val aspectRatio = frame.imageWidth.coerceAtLeast(1).toFloat() / frame.imageHeight.coerceAtLeast(1).toFloat()
		val measurement = extractArmMeasurement(joints = frame.joints, aspectRatio = aspectRatio)
		if (measurement == null) {
			return handleMissingPose(frame.timestampMs)
		}
		lastValidPoseMs = frame.timestampMs
		val angle = smoothElbowAngle(previous = smoothedElbowAngle, rawAngle = measurement.elbowAngleDeg)
		smoothedElbowAngle = angle
		return evaluatePhase(angle = angle, timestampMs = frame.timestampMs)
	}

	private fun handleMissingPose(timestampMs: Long): Update {
		val isTimedOut = lastValidPoseMs == Long.MIN_VALUE ||
			timestampMs - lastValidPoseMs >= bodyLostTimeoutMs
		if (isTimedOut) {
			hasReachedReady = false
			downStartedAtMs = Long.MIN_VALUE
			smoothedElbowAngle = null
			return Update(phase = PushUpPhase.POSITION_BODY, isRepCounted = false)
		}
		return Update(phase = currentPhase(), isRepCounted = false)
	}

	private fun evaluatePhase(
		angle: Float,
		timestampMs: Long,
	): Update {
		if (angle >= upAngleThresholdDeg) {
			return handleUpAngle(timestampMs)
		}
		if (angle <= downAngleThresholdDeg && hasReachedReady) {
			if (downStartedAtMs == Long.MIN_VALUE) {
				downStartedAtMs = timestampMs
			}
			return Update(phase = PushUpPhase.DOWN, isRepCounted = false)
		}
		return Update(phase = currentPhase(), isRepCounted = false)
	}

	private fun handleUpAngle(timestampMs: Long): Update {
		hasReachedReady = true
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

	private fun currentPhase(): PushUpPhase = when {
		downStartedAtMs != Long.MIN_VALUE -> PushUpPhase.DOWN
		hasReachedReady -> PushUpPhase.READY
		else -> PushUpPhase.POSITION_BODY
	}

	private fun extractArmMeasurement(
		joints: Map<PoseJoint, PosePoint>,
		aspectRatio: Float,
	): ArmMeasurement? {
		val leftHip = joints[PoseJoint.LEFT_HIP]?.takeIf { isVisible(it, MIN_HIP_CONFIDENCE) }
		val rightHip = joints[PoseJoint.RIGHT_HIP]?.takeIf { isVisible(it, MIN_HIP_CONFIDENCE) }
		if (leftHip == null && rightHip == null) return null

		val left = measureArm(
			shoulder = joints[PoseJoint.LEFT_SHOULDER],
			elbow = joints[PoseJoint.LEFT_ELBOW],
			wrist = joints[PoseJoint.LEFT_WRIST],
			hip = leftHip ?: rightHip,
			aspectRatio = aspectRatio,
		)
		val right = measureArm(
			shoulder = joints[PoseJoint.RIGHT_SHOULDER],
			elbow = joints[PoseJoint.RIGHT_ELBOW],
			wrist = joints[PoseJoint.RIGHT_WRIST],
			hip = rightHip ?: leftHip,
			aspectRatio = aspectRatio,
		)
		return combineArmMeasurements(left = left, right = right)
	}

	private fun combineArmMeasurements(
		left: ArmMeasurement?,
		right: ArmMeasurement?,
	): ArmMeasurement? = when {
		left == null -> right
		right == null -> left
		abs(left.confidence - right.confidence) <= ARM_CONFIDENCE_BLEND_DELTA -> ArmMeasurement(
			elbowAngleDeg = (left.elbowAngleDeg + right.elbowAngleDeg) / 2f,
			confidence = (left.confidence + right.confidence) / 2f,
		)
		left.confidence >= right.confidence -> left
		else -> right
	}

	private fun measureArm(
		shoulder: PosePoint?,
		elbow: PosePoint?,
		wrist: PosePoint?,
		hip: PosePoint?,
		aspectRatio: Float,
	): ArmMeasurement? {
		val s = shoulder?.takeIf { isVisible(it, MIN_ARM_CONFIDENCE) } ?: return null
		val e = elbow?.takeIf { isVisible(it, MIN_ARM_CONFIDENCE) } ?: return null
		val w = wrist?.takeIf { isVisible(it, MIN_ARM_CONFIDENCE) } ?: return null
		val h = hip ?: return null
		val isPlanted = w.y >= e.y - WRIST_ABOVE_ELBOW_TOLERANCE && w.y > s.y
		if (!isPlanted || isStandingUpright(shoulder = s, elbow = e, hip = h, aspectRatio = aspectRatio)) {
			return null
		}
		val angle = computeJointAngleDegrees(first = s, vertex = e, third = w, aspectRatio = aspectRatio) ?: return null
		val confidence = minOf(a = s.inFrameLikelihood, b = e.inFrameLikelihood, c = w.inFrameLikelihood)
		return ArmMeasurement(elbowAngleDeg = angle, confidence = confidence)
	}
}

private fun smoothElbowAngle(
	previous: Float?,
	rawAngle: Float,
): Float = if (previous == null) {
	rawAngle
} else {
	previous * (1f - ANGLE_SMOOTHING_ALPHA) + rawAngle * ANGLE_SMOOTHING_ALPHA
}

private fun isStandingUpright(
	shoulder: PosePoint,
	elbow: PosePoint,
	hip: PosePoint,
	aspectRatio: Float,
): Boolean {
	val torsoDx = abs((hip.x - shoulder.x) * aspectRatio)
	val torsoDy = hip.y - shoulder.y
	if (torsoDy <= 0f) return false
	val upperArmLen = hypot(
		x = (elbow.x - shoulder.x) * aspectRatio,
		y = elbow.y - shoulder.y,
	)
	return torsoDy > torsoDx * UPRIGHT_TORSO_SLOPE_RATIO &&
		torsoDy > upperArmLen * UPRIGHT_TORSO_TO_ARM_RATIO
}

private fun isVisible(point: PosePoint?, minConfidence: Float): Boolean =
	point != null && point.inFrameLikelihood >= minConfidence

private fun computeJointAngleDegrees(
	first: PosePoint,
	vertex: PosePoint,
	third: PosePoint,
	aspectRatio: Float,
): Float? {
	val v1x = (first.x - vertex.x) * aspectRatio
	val v1y = first.y - vertex.y
	val v2x = (third.x - vertex.x) * aspectRatio
	val v2y = third.y - vertex.y
	val mag1 = hypot(x = v1x, y = v1y)
	val mag2 = hypot(x = v2x, y = v2y)
	if (mag1 < MIN_VECTOR_MAGNITUDE || mag2 < MIN_VECTOR_MAGNITUDE) return null
	val cosAngle = ((v1x * v2x + v1y * v2y) / (mag1 * mag2)).coerceIn(minimumValue = -1f, maximumValue = 1f)
	return (acos(cosAngle.toDouble()) * RAD_TO_DEG).toFloat()
}
