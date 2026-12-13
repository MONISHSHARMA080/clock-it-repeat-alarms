package com.coolApps.MultipleAlarmClock.data.mission

import android.media.Image
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.coolApps.MultipleAlarmClock.domain.mission.PoseFrame
import com.coolApps.MultipleAlarmClock.domain.mission.PoseJoint
import com.coolApps.MultipleAlarmClock.domain.mission.PosePoint
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseDetector
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.EnumMap
import java.util.concurrent.atomic.AtomicInteger

private const val MIN_POSE_ANALYSIS_INTERVAL_MS = 50L
private const val MAX_CONSECUTIVE_POSE_FAILURES = 5
private const val QUARTER_TURN_DEG = 90
private const val THREE_QUARTER_TURN_DEG = 270
private const val POSE_LOG_TAG = "PushUpPoseFrameAnalyzer"

private val LANDMARK_TO_JOINT: List<Pair<Int, PoseJoint>> = listOf(
	PoseLandmark.NOSE to PoseJoint.NOSE,
	PoseLandmark.LEFT_SHOULDER to PoseJoint.LEFT_SHOULDER,
	PoseLandmark.RIGHT_SHOULDER to PoseJoint.RIGHT_SHOULDER,
	PoseLandmark.LEFT_ELBOW to PoseJoint.LEFT_ELBOW,
	PoseLandmark.RIGHT_ELBOW to PoseJoint.RIGHT_ELBOW,
	PoseLandmark.LEFT_WRIST to PoseJoint.LEFT_WRIST,
	PoseLandmark.RIGHT_WRIST to PoseJoint.RIGHT_WRIST,
	PoseLandmark.LEFT_HIP to PoseJoint.LEFT_HIP,
	PoseLandmark.RIGHT_HIP to PoseJoint.RIGHT_HIP,
	PoseLandmark.LEFT_KNEE to PoseJoint.LEFT_KNEE,
	PoseLandmark.RIGHT_KNEE to PoseJoint.RIGHT_KNEE,
	PoseLandmark.LEFT_ANKLE to PoseJoint.LEFT_ANKLE,
	PoseLandmark.RIGHT_ANKLE to PoseJoint.RIGHT_ANKLE,
)

class PushUpPoseFrameAnalyzer(
	private val isFrontCamera: Boolean,
	private val onPoseDetected: (PoseFrame) -> Unit,
	private val onDetectorFailure: () -> Unit,
) : ImageAnalysis.Analyzer {

	private val detector: PoseDetector = createPoseDetector()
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
		var isHandedToDetector = false
		try {
			isHandedToDetector = processFrame(mediaImage = mediaImage, imageProxy = imageProxy)
		} catch (e: IllegalStateException) {
			Log.w(POSE_LOG_TAG, "PoseDetector rejected frame during analysis", e)
			handlePoseFailure()
		} catch (e: IllegalArgumentException) {
			Log.w(POSE_LOG_TAG, "PoseDetector received invalid image frame", e)
			handlePoseFailure()
		} catch (e: MlKitException) {
			Log.w(POSE_LOG_TAG, "PoseDetector failed during frame analysis", e)
			handlePoseFailure()
		} finally {
			if (!isHandedToDetector) {
				imageProxy.close()
			}
		}
	}

	private fun processFrame(
		mediaImage: Image,
		imageProxy: ImageProxy,
	): Boolean {
		val rotation = imageProxy.imageInfo.rotationDegrees
		val nowMs = SystemClock.elapsedRealtime()
		val task = synchronized(lock) {
			val isThrottled = lastAnalyzedElapsedMs != Long.MIN_VALUE &&
				nowMs - lastAnalyzedElapsedMs < MIN_POSE_ANALYSIS_INTERVAL_MS
			if (isReleased || isThrottled) {
				return@synchronized null
			}
			lastAnalyzedElapsedMs = nowMs
			detector.process(InputImage.fromMediaImage(mediaImage, rotation))
		} ?: return false

		val isRotated = rotation == QUARTER_TURN_DEG || rotation == THREE_QUARTER_TURN_DEG
		val uprightWidth = if (isRotated) imageProxy.height else imageProxy.width
		val uprightHeight = if (isRotated) imageProxy.width else imageProxy.height

		task
			.addOnSuccessListener { pose ->
				handlePoseSuccess(
					pose = pose,
					uprightWidth = uprightWidth,
					uprightHeight = uprightHeight,
					timestampMs = nowMs,
				)
			}
			.addOnFailureListener { error ->
				Log.w(POSE_LOG_TAG, "PoseDetector failed to process frame", error)
				handlePoseFailure()
			}
			.addOnCompleteListener { imageProxy.close() }
		return true
	}

	private fun handlePoseSuccess(
		pose: Pose,
		uprightWidth: Int,
		uprightHeight: Int,
		timestampMs: Long,
	) {
		consecutiveFailures.set(0)
		val isActive = synchronized(lock) { !isReleased }
		if (isActive) {
			onPoseDetected(
				pose.toPoseFrame(
					uprightWidth = uprightWidth,
					uprightHeight = uprightHeight,
					isFrontCamera = isFrontCamera,
					timestampMs = timestampMs,
				),
			)
		}
	}

	private fun handlePoseFailure() {
		val isActive = synchronized(lock) { !isReleased }
		if (isActive && consecutiveFailures.incrementAndGet() == MAX_CONSECUTIVE_POSE_FAILURES) {
			onDetectorFailure()
		}
	}

	fun release() {
		synchronized(lock) {
			if (!isReleased) {
				isReleased = true
				detector.close()
			}
		}
	}
}

private fun createPoseDetector(): PoseDetector = try {
	PoseDetection.getClient(
		PoseDetectorOptions.Builder()
			.setDetectorMode(PoseDetectorOptions.STREAM_MODE)
			.setPreferredHardwareConfigs(PoseDetectorOptions.CPU)
			.build(),
	)
} catch (e: MlKitException) {
	throw IllegalStateException("Failed to initialize PoseDetector", e)
}

private fun Pose.toPoseFrame(
	uprightWidth: Int,
	uprightHeight: Int,
	isFrontCamera: Boolean,
	timestampMs: Long,
): PoseFrame {
	val widthF = uprightWidth.coerceAtLeast(1).toFloat()
	val heightF = uprightHeight.coerceAtLeast(1).toFloat()
	val joints = EnumMap<PoseJoint, PosePoint>(PoseJoint::class.java)
	for ((landmarkType, joint) in LANDMARK_TO_JOINT) {
		val landmark = getPoseLandmark(landmarkType) ?: continue
		val rawX = landmark.position.x / widthF
		val normalizedX = if (isFrontCamera) 1f - rawX else rawX
		joints[joint] = PosePoint(
			x = normalizedX,
			y = landmark.position.y / heightF,
			inFrameLikelihood = landmark.inFrameLikelihood,
		)
	}
	return PoseFrame(
		joints = joints,
		imageWidth = uprightWidth,
		imageHeight = uprightHeight,
		timestampMs = timestampMs,
	)
}
