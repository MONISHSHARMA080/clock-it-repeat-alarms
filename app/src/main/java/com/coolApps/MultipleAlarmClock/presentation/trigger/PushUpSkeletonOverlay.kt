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

private data class SkeletonPalette(
	val bone: Color,
	val jointCore: Color,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PushUpSkeletonOverlay(
	poseFrame: PoseFrame?,
	phase: PushUpPhase,
	modifier: Modifier = Modifier,
) {
	val colors = MaterialTheme.colorScheme
	val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
	val palette = when (phase) {
		PushUpPhase.DOWN -> SkeletonPalette(bone = colors.primary, jointCore = colors.onPrimary)
		PushUpPhase.READY -> SkeletonPalette(bone = colors.tertiary, jointCore = colors.onTertiary)
		PushUpPhase.POSITION_BODY -> SkeletonPalette(
			bone = Color.White.copy(alpha = POSITIONING_LINE_ALPHA),
			jointCore = Color.White,
		)
	}
	val boneColor by animateColorAsState(
		targetValue = palette.bone,
		animationSpec = colorSpec,
		label = "pushUpSkeletonColor",
	)
	val jointCoreColor by animateColorAsState(
		targetValue = palette.jointCore,
		animationSpec = colorSpec,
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
		val start = joints[startJoint]?.takeIf { it.inFrameLikelihood >= SKELETON_MIN_LIKELIHOOD }
		val end = joints[endJoint]?.takeIf { it.inFrameLikelihood >= SKELETON_MIN_LIKELIHOOD }
		if (start == null || end == null) continue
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
