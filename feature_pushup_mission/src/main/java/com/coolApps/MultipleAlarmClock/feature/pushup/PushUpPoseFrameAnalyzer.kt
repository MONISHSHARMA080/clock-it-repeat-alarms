package com.coolApps.MultipleAlarmClock.feature.pushup

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.coolApps.MultipleAlarmClock.data.mission.MlKitFrameAnalyzer
import com.coolApps.MultipleAlarmClock.data.mission.PoseAnalyzerHandle
import com.coolApps.MultipleAlarmClock.domain.mission.PoseFrame
import com.coolApps.MultipleAlarmClock.domain.mission.PoseJoint
import com.coolApps.MultipleAlarmClock.domain.mission.PosePoint
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseDetector
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.EnumMap

private const val MIN_POSE_ANALYSIS_INTERVAL_MS = 50L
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
	isFrontCamera: Boolean,
	onPoseDetected: (PoseFrame) -> Unit,
	onDetectorFailure: () -> Unit,
) : ImageAnalysis.Analyzer, PoseAnalyzerHandle {

	override val analyzer: ImageAnalysis.Analyzer
		get() = this

	private val detector: PoseDetector = PoseDetection.getClient(
		PoseDetectorOptions.Builder()
			.setDetectorMode(PoseDetectorOptions.STREAM_MODE)
			.setPreferredHardwareConfigs(PoseDetectorOptions.CPU)
			.build(),
	)

	private val delegate = MlKitFrameAnalyzer(
		logTag = POSE_LOG_TAG,
		minIntervalMs = MIN_POSE_ANALYSIS_INTERVAL_MS,
		processImage = detector::process,
		onResult = { pose, geometry ->
			onPoseDetected(pose.toPoseFrame(geometry = geometry, isFrontCamera = isFrontCamera))
		},
		onFailure = onDetectorFailure,
	)

	override fun analyze(imageProxy: ImageProxy) = delegate.analyze(imageProxy)

	override fun release() = delegate.release(detector::close)
}

private fun Pose.toPoseFrame(
	geometry: MlKitFrameAnalyzer.FrameGeometry,
	isFrontCamera: Boolean,
): PoseFrame {
	val widthF = geometry.uprightWidth.coerceAtLeast(1).toFloat()
	val heightF = geometry.uprightHeight.coerceAtLeast(1).toFloat()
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
		imageWidth = geometry.uprightWidth,
		imageHeight = geometry.uprightHeight,
		timestampMs = geometry.timestampMs,
	)
}
