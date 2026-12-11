package com.coolApps.MultipleAlarmClock.domain.mission

val POSE_SKELETON_BONES: List<Pair<PoseJoint, PoseJoint>> = listOf(
	PoseJoint.LEFT_SHOULDER to PoseJoint.RIGHT_SHOULDER,
	PoseJoint.LEFT_SHOULDER to PoseJoint.LEFT_HIP,
	PoseJoint.RIGHT_SHOULDER to PoseJoint.RIGHT_HIP,
	PoseJoint.LEFT_HIP to PoseJoint.RIGHT_HIP,
	PoseJoint.LEFT_SHOULDER to PoseJoint.LEFT_ELBOW,
	PoseJoint.LEFT_ELBOW to PoseJoint.LEFT_WRIST,
	PoseJoint.RIGHT_SHOULDER to PoseJoint.RIGHT_ELBOW,
	PoseJoint.RIGHT_ELBOW to PoseJoint.RIGHT_WRIST,
	PoseJoint.LEFT_HIP to PoseJoint.LEFT_KNEE,
	PoseJoint.LEFT_KNEE to PoseJoint.LEFT_ANKLE,
	PoseJoint.RIGHT_HIP to PoseJoint.RIGHT_KNEE,
	PoseJoint.RIGHT_KNEE to PoseJoint.RIGHT_ANKLE,
)

data class PoseFrame(
	val joints: Map<PoseJoint, PosePoint>,
	val imageWidth: Int,
	val imageHeight: Int,
	val timestampMs: Long,
)
