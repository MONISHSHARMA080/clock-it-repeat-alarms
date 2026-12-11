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
private const val POSITIONING_LINE_ALPHA = 0.65f
private const val HALO_ALPHA = 0.45f
private val BONE_STROKE_WIDTH = 5.dp
private val BONE_HALO_WIDTH = 9.dp
private val JOINT_OUTER_RADIUS = 7.dp
private val JOINT_INNER_RADIUS = 4.dp
private val ELBOW_OUTER_RADIUS = 10.dp
private val ELBOW_INNER_RADIUS = 5.5.dp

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
	val jointAccentColor = when (phase) {
		PushUpPhase.DOWN -> MaterialTheme.colorScheme.primaryContainer
		PushUpPhase.READY -> MaterialTheme.colorScheme.tertiaryContainer
		PushUpPhase.POSITION_BODY -> Color.White
	}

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
			jointAccentColor = jointAccentColor,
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
	val haloPx = BONE_HALO_WIDTH.toPx()
	val haloColor = Color.Black.copy(alpha = HALO_ALPHA)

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
				color = haloColor,
				start = startOffset,
				end = endOffset,
				strokeWidth = haloPx,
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
	jointAccentColor: Color,
	toOffset: PosePoint.() -> Offset,
) {
	val outerRadiusPx = JOINT_OUTER_RADIUS.toPx()
	val innerRadiusPx = JOINT_INNER_RADIUS.toPx()
	val elbowOuterPx = ELBOW_OUTER_RADIUS.toPx()
	val elbowInnerPx = ELBOW_INNER_RADIUS.toPx()

	for ((joint, point) in joints) {
		if (point.inFrameLikelihood < SKELETON_MIN_LIKELIHOOD) continue
		val center = point.toOffset()
		val isElbow = joint == PoseJoint.LEFT_ELBOW || joint == PoseJoint.RIGHT_ELBOW
		drawCircle(
			color = boneColor,
			radius = if (isElbow) elbowOuterPx else outerRadiusPx,
			center = center,
		)
		drawCircle(
			color = jointAccentColor,
			radius = if (isElbow) elbowInnerPx else innerRadiusPx,
			center = center,
		)
	}
}
