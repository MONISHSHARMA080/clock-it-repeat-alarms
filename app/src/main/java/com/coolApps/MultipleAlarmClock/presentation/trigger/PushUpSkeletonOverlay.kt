package com.coolApps.MultipleAlarmClock.presentation.trigger

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.domain.mission.POSE_SKELETON_BONES
import com.coolApps.MultipleAlarmClock.domain.mission.PoseFrame
import com.coolApps.MultipleAlarmClock.domain.mission.PoseJoint
import com.coolApps.MultipleAlarmClock.domain.mission.PosePoint
import com.coolApps.MultipleAlarmClock.domain.mission.PushUpPhase

private const val SKELETON_MIN_LIKELIHOOD = 0.5f
private const val POSITIONING_LINE_ALPHA = 0.62f
private const val CONTRAST_LINE_ALPHA = 0.28f
private val BONE_STROKE_WIDTH = 3.5.dp
private val BONE_CONTRAST_WIDTH = 5.5.dp
private val JOINT_RADIUS = 4.5.dp
private val ELBOW_OUTER_RADIUS = 6.5.dp
private val ELBOW_INNER_RADIUS = 3.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PushUpSkeletonOverlay(
	poseFrame: PoseFrame?,
	phase: PushUpPhase,
	modifier: Modifier = Modifier,
) {
	val boneColor by animateColorAsState(
		targetValue = when (phase) {
			PushUpPhase.DOWN -> MaterialTheme.colorScheme.primary
			PushUpPhase.READY -> MaterialTheme.colorScheme.tertiary
			PushUpPhase.POSITION_BODY -> Color.White.copy(alpha = POSITIONING_LINE_ALPHA)
		},
		animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
		label = "pushUpSkeletonColor",
	)
	val jointCoreColor by animateColorAsState(
		targetValue = when (phase) {
			PushUpPhase.DOWN -> MaterialTheme.colorScheme.onPrimary
			PushUpPhase.READY -> MaterialTheme.colorScheme.onTertiary
			PushUpPhase.POSITION_BODY -> Color.White
		},
		animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
		label = "pushUpSkeletonJointCoreColor",
	)

	Canvas(modifier = modifier) {
		val frame = poseFrame ?: return@Canvas
		if (frame.imageWidth <= 0 || frame.imageHeight <= 0) return@Canvas
		val scale = maxOf(a = size.width / frame.imageWidth, b = size.height / frame.imageHeight)
		val scaledWidth = frame.imageWidth * scale
		val scaledHeight = frame.imageHeight * scale
		val offsetX = (size.width - scaledWidth) / 2f
		val offsetY = (size.height - scaledHeight) / 2f

		fun PosePoint.toCanvasOffset(): Offset = Offset(
			x = offsetX + x * scaledWidth,
			y = offsetY + y * scaledHeight,
		)

		drawSkeletonBones(
			joints = frame.joints,
			boneColor = boneColor,
			toOffset = PosePoint::toCanvasOffset,
		)
		drawSkeletonJoints(
			joints = frame.joints,
			boneColor = boneColor,
			jointCoreColor = jointCoreColor,
			toOffset = PosePoint::toCanvasOffset,
		)
	}
}

private fun DrawScope.drawSkeletonBones(
	joints: Map<PoseJoint, PosePoint>,
	boneColor: Color,
	toOffset: PosePoint.() -> Offset,
) {
	val strokePx = BONE_STROKE_WIDTH.toPx()
	val contrastPx = BONE_CONTRAST_WIDTH.toPx()
	val contrastColor = Color.Black.copy(alpha = CONTRAST_LINE_ALPHA)

	for ((startJoint, endJoint) in POSE_SKELETON_BONES) {
		val start = joints[startJoint]
		val end = joints[endJoint]
		val isBoneVisible = start != null &&
			end != null &&
			start.inFrameLikelihood >= SKELETON_MIN_LIKELIHOOD &&
			end.inFrameLikelihood >= SKELETON_MIN_LIKELIHOOD
		if (isBoneVisible) {
			val startOffset = start.toOffset()
			val endOffset = end.toOffset()
			drawLine(
				color = contrastColor,
				start = startOffset,
				end = endOffset,
				strokeWidth = contrastPx,
				cap = StrokeCap.Round,
			)
			drawLine(
				color = boneColor,
				start = startOffset,
				end = endOffset,
				strokeWidth = strokePx,
				cap = StrokeCap.Round,
			)
		}
	}
}

private fun DrawScope.drawSkeletonJoints(
	joints: Map<PoseJoint, PosePoint>,
	boneColor: Color,
	jointCoreColor: Color,
	toOffset: PosePoint.() -> Offset,
) {
	val jointRadiusPx = JOINT_RADIUS.toPx()
	val elbowOuterPx = ELBOW_OUTER_RADIUS.toPx()
	val elbowInnerPx = ELBOW_INNER_RADIUS.toPx()

	for ((joint, point) in joints) {
		if (point.inFrameLikelihood < SKELETON_MIN_LIKELIHOOD) continue
		val center = point.toOffset()
		val isElbow = joint == PoseJoint.LEFT_ELBOW || joint == PoseJoint.RIGHT_ELBOW
		drawCircle(
			color = boneColor,
			radius = if (isElbow) elbowOuterPx else jointRadiusPx,
			center = center,
		)
		if (isElbow) {
			drawCircle(
				color = jointCoreColor,
				radius = elbowInnerPx,
				center = center,
			)
		}
	}
}
