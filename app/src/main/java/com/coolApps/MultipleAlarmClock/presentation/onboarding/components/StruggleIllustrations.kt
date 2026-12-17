@file:Suppress("MagicNumber")

package com.coolApps.MultipleAlarmClock.presentation.onboarding.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser

private val LightInk = Color(0xFF1B1F33)
private val DarkInk = Color(0xFFE8ECF7)
private val PeachAmber = Color(0xFFFF9A76)
private val SoftAmber = Color(0xFFFFC285)
private val LavenderIndigo = Color(0xFF8C9EFF)

private const val ARTBOARD_SIZE = 120f
private const val PRIMARY_STROKE = 2.0f
private const val SECONDARY_STROKE = 1.25f

private object StruggleIllustrations {
	data class MonolineColors(
		val ink: Color,
		val warmAccent: Color,
		val warmMid: Color,
		val coolAccent: Color,
		val isDark: Boolean,
	)

	sealed interface ScenePaths

	class WakingUpPaths : ScenePaths {
		val sleepingProfile = parseSvgPath(
			"M 18 78 C 23 68 31 63 39 64 C 44 65 47 68 49 72 C 51 74 52 76 50 78 C 52 80 51 83 47 84 C 44 86 44 89 48 91",
		)
		val closedEyeCurve = parseSvgPath("M 35 74 C 38 76 41 76 44 74")
		val duvetWave = parseSvgPath(
			"M 12 92 C 26 88 38 94 50 86 C 60 76 74 72 88 76 C 97 79 103 85 108 90",
		)
		val lowerPillowWave = parseSvgPath(
			"M 16 101 C 36 96 58 100 82 98 C 93 97 100 96 106 98",
		)
		val risingSunArc = parseSvgPath("M 46 58 C 46 47 55 39 66 39 C 77 39 86 47 86 58")
		val alarmPulseArc1 = parseSvgPath("M 38 56 C 38 40 50 29 66 29 C 82 29 94 40 94 56")
		val alarmPulseArc2 = parseSvgPath("M 46 25 C 52 21 59 19 66 19 C 73 19 80 21 86 25")
		val sunRays = parseSvgPath(
			"M 66 12 L 66 17 M 42 20 L 46 25 M 90 20 L 86 25 M 29 36 L 35 39 M 103 36 L 97 39",
		)
	}

	class BeingOnTimePaths : ScenePaths {
		val headAndNeck = parseSvgPath(
			"M 27 48 C 25 36 31 26 42 25 C 51 24 57 30 58 38 C 60 41 61 44 59 46 C 59 50 56 54 51 56 C 48 59 47 63 48 67",
		)
		val glanceEyeAndBrow = parseSvgPath(
			"M 46 37 C 49 36 52 37 54 39 M 48 42 C 50 43 52 43 54 42",
		)
		val backShoulder = parseSvgPath("M 35 58 C 25 65 18 76 16 98")
		val chestAndRaisedArm = parseSvgPath(
			"M 48 67 C 54 71 60 76 64 82 M 30 98 C 36 86 44 79 54 76 L 68 72",
		)
		val forearmUnderWatch = parseSvgPath("M 46 98 C 56 90 65 84 76 80 L 88 76")
		val watchStrapTop = parseSvgPath("M 73 43 L 76 47 M 86 45 L 85 49")
		val watchStrapBottom = parseSvgPath("M 71 76 L 74 72 M 84 78 L 83 74")
		val watchDialRing = parseSvgPath(
			"M 79 46 C 87 46 93 52 93 60 C 93 68 87 74 79 74 C 71 74 65 68 65 60 C 65 52 71 46 79 46 Z",
		)
		val watchCrown = parseSvgPath("M 93 58 L 96 58 L 96 62 L 93 62")
		val watchTicksAndHands = parseSvgPath(
			"M 79 49 L 79 51 M 90 60 L 88 60 M 79 71 L 79 69 M 68 60 L 70 60 M 79 60 L 79 52 M 79 60 L 86 63",
		)
		val urgencyArc1 = parseSvgPath("M 97 46 C 102 52 103 61 99 69")
		val urgencyArc2 = parseSvgPath("M 103 41 C 109 49 110 62 105 73")
		val glanceLine = parseSvgPath("M 58 46 L 66 51")
	}

	class HeavySleeperPaths : ScenePaths {
		val sleepingProfile = parseSvgPath(
			"M 16 74 C 24 66 33 61 42 62 C 47 63 50 66 52 70 C 55 72 56 74 54 76 C 56 78 55 81 51 82 C 48 84 48 88 53 89 C 60 90 68 88 76 85",
		)
		val closedEyeCurve = parseSvgPath("M 38 72 C 41 74 44 74 47 72")
		val waveLine1 = parseSvgPath("M 12 88 C 26 83 42 93 58 92 C 74 91 88 86 102 90")
		val waveLine2 = parseSvgPath("M 18 100 C 36 95 56 103 76 100 C 88 98 96 96 106 99")
		val bellContour = parseSvgPath(
			"M 74 41 C 74 30 78 23 85 23 C 92 23 96 30 96 41 M 70 41 L 94 41 M 85 18 L 85 22",
		)
		val bellClapper = parseSvgPath("M 82 44 C 83 47 87 47 88 44")
		val ripple1 = parseSvgPath("M 66 28 C 61 35 61 44 67 51 M 102 27 C 106 33 106 41 102 47")
		val ripple2 = parseSvgPath("M 59 22 C 51 33 52 48 61 58 M 108 22 C 111 29 111 38 108 46")
		val ripple3 = parseSvgPath("M 52 17 C 43 31 44 50 55 64")
	}

	class IgnoringAlarmsPaths : ScenePaths {
		val phoneContour = parseSvgPath(
			"M 49 58 L 75 58 C 80 58 83 61 83 66 L 83 98 C 83 103 80 106 75 106 L 49 106 C 44 106 41 103 41 98 L 41 68",
		)
		val phoneTopBar = parseSvgPath("M 56 63 L 68 63 M 58 101 L 66 101")
		val screenBell = parseSvgPath(
			"M 55 86 C 55 78 58 74 62 74 C 66 74 69 78 69 86 M 53 86 L 71 86 M 62 71 L 62 74 M 60 88 C 61 90 63 90 64 88",
		)
		val screenBellWaves = parseSvgPath(
			"M 50 77 C 49 80 49 83 51 85 M 74 77 C 75 80 75 83 73 85",
		)
		val pulseRing1 = parseSvgPath("M 32 82 C 32 67 43 55 58 53 M 92 82 C 92 67 81 55 66 53")
		val pulseRing2 = parseSvgPath("M 24 84 C 24 66 36 52 52 49 M 100 84 C 100 66 88 52 72 49")
		val handGesture = parseSvgPath(
			"M 16 32 C 25 28 34 27 44 29 L 65 32 C 69 33 69 38 64 38 L 47 38 C 49 41 47 46 42 46 L 34 44 C 27 43 22 44 16 46",
		)
		val swipeArrow = parseSvgPath("M 76 35 L 106 35 M 99 29 L 106 35 L 99 41")
	}

	class ForgettingThingsPaths : ScenePaths {
		val headAndShoulders = parseSvgPath(
			"M 24 106 C 26 93 35 86 46 84 C 48 81 47 77 45 73 C 43 64 49 56 58 56 C 67 56 73 64 71 73 C 69 77 68 81 70 84 C 81 86 90 93 92 106",
		)
		val thoughtArc = parseSvgPath("M 18 52 C 14 36 24 20 44 16 C 58 13 72 16 82 24")
		val thoughtArcBottom = parseSvgPath("M 24 56 C 36 51 58 49 78 52")
		val miniClockRing = parseSvgPath(
			"M 24 39 C 24 34 28 30 33 30 C 38 30 42 34 42 39 C 42 44 38 48 33 48 C 28 48 24 44 24 39 Z",
		)
		val miniClockHands = parseSvgPath("M 33 34 L 33 39 L 37 41")
		val miniPill = parseSvgPath(
			"M 52 30 C 49 27 49 23 52 21 L 59 16 C 62 14 66 15 68 18 C 70 21 69 25 66 27 L 59 32 C 56 34 54 32 52 30 Z",
		)
		val miniPillDivider = parseSvgPath("M 56 20 L 63 28")
		val driftingCheckBox = parseSvgPath(
			"M 87 18 C 87 15 89 13 92 13 L 101 13 C 104 13 106 15 106 18 L 106 27 C 106 30 104 32 101 32 L 92 32 C 89 32 87 30 87 27 Z",
		)
		val driftingCheckMark = parseSvgPath("M 92 23 L 95 26 L 101 19")
		val driftTrajectory = parseSvgPath("M 72 34 C 78 31 82 29 85 26")
	}

	private fun parseSvgPath(data: String): Path =
		PathParser().parsePathString(data).toPath()
}

@Composable
internal fun StruggleIllustration(
	struggle: UserStruggle,
	isSelected: Boolean,
	modifier: Modifier = Modifier,
) {
	val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
	val colors = remember(isDark) {
		StruggleIllustrations.MonolineColors(
			ink = if (isDark) DarkInk else LightInk,
			warmAccent = PeachAmber,
			warmMid = SoftAmber,
			coolAccent = LavenderIndigo,
			isDark = isDark,
		)
	}
	val paths: StruggleIllustrations.ScenePaths = remember(struggle) {
		when (struggle) {
			UserStruggle.WAKING_UP -> StruggleIllustrations.WakingUpPaths()
			UserStruggle.BEING_ON_TIME -> StruggleIllustrations.BeingOnTimePaths()
			UserStruggle.HEAVY_SLEEPER -> StruggleIllustrations.HeavySleeperPaths()
			UserStruggle.IGNORING_ALARMS -> StruggleIllustrations.IgnoringAlarmsPaths()
			UserStruggle.FORGETTING_THINGS -> StruggleIllustrations.ForgettingThingsPaths()
		}
	}

	Canvas(modifier = modifier) {
		withTransform({
			scale(
				scaleX = size.width / ARTBOARD_SIZE,
				scaleY = size.height / ARTBOARD_SIZE,
				pivot = Offset.Zero,
			)
		}) {
			when (paths) {
				is StruggleIllustrations.WakingUpPaths -> drawWakingUp(paths, colors, isSelected)
				is StruggleIllustrations.BeingOnTimePaths -> drawBeingOnTime(paths, colors, isSelected)
				is StruggleIllustrations.HeavySleeperPaths -> drawHeavySleeper(paths, colors, isSelected)
				is StruggleIllustrations.IgnoringAlarmsPaths -> drawIgnoringAlarms(paths, colors, isSelected)
				is StruggleIllustrations.ForgettingThingsPaths -> drawForgettingThings(paths, colors, isSelected)
			}
		}
	}
}

private fun DrawScope.drawWakingUp(
	paths: StruggleIllustrations.WakingUpPaths,
	colors: StruggleIllustrations.MonolineColors,
	isSelected: Boolean,
) {
	drawLuminousAura(
		primaryCenter = Offset(x = 66f, y = 48f),
		primaryRadius = 40f,
		secondaryCenter = Offset(x = 38f, y = 74f),
		secondaryRadius = 34f,
		colors = colors,
		isSelected = isSelected,
	)
	drawMonoline(paths.alarmPulseArc1, colors.ink.copy(alpha = 0.72f), SECONDARY_STROKE)
	drawMonoline(paths.alarmPulseArc2, colors.ink.copy(alpha = 0.65f), SECONDARY_STROKE)
	drawMonoline(paths.risingSunArc, colors.ink)
	drawMonoline(paths.sunRays, colors.ink.copy(alpha = 0.78f), 1.5f)
	drawMonoline(paths.sleepingProfile, colors.ink)
	drawMonoline(paths.closedEyeCurve, colors.ink.copy(alpha = 0.88f), 1.6f)
	drawMonoline(paths.duvetWave, colors.ink)
	drawMonoline(paths.lowerPillowWave, colors.ink.copy(alpha = 0.68f), SECONDARY_STROKE)
	drawCrosshairNode(Offset(x = 20f, y = 26f), colors.ink)
	drawCrosshairNode(Offset(x = 100f, y = 24f), colors.ink)
}

private fun DrawScope.drawBeingOnTime(
	paths: StruggleIllustrations.BeingOnTimePaths,
	colors: StruggleIllustrations.MonolineColors,
	isSelected: Boolean,
) {
	drawLuminousAura(
		primaryCenter = Offset(x = 79f, y = 60f),
		primaryRadius = 34f,
		secondaryCenter = Offset(x = 40f, y = 54f),
		secondaryRadius = 36f,
		colors = colors,
		isSelected = isSelected,
	)
	val glanceDash = PathEffect.dashPathEffect(floatArrayOf(2.5f, 3.0f), 0f)
	drawMonoline(paths.glanceLine, colors.warmAccent.copy(alpha = 0.85f), 1.4f, glanceDash)
	drawMonoline(paths.urgencyArc1, colors.ink.copy(alpha = 0.72f), SECONDARY_STROKE)
	drawMonoline(paths.urgencyArc2, colors.ink.copy(alpha = 0.62f), SECONDARY_STROKE)
	drawMonoline(paths.headAndNeck, colors.ink)
	drawMonoline(paths.glanceEyeAndBrow, colors.ink.copy(alpha = 0.88f), 1.6f)
	drawMonoline(paths.backShoulder, colors.ink)
	drawMonoline(paths.chestAndRaisedArm, colors.ink)
	drawMonoline(paths.forearmUnderWatch, colors.ink)
	drawMonoline(paths.watchStrapTop, colors.ink.copy(alpha = 0.75f), 1.6f)
	drawMonoline(paths.watchStrapBottom, colors.ink.copy(alpha = 0.75f), 1.6f)
	drawMonoline(paths.watchDialRing, colors.ink)
	drawMonoline(paths.watchCrown, colors.ink, 1.5f)
	drawMonoline(paths.watchTicksAndHands, colors.ink, 1.6f)
	drawCircle(colors.warmAccent, radius = 2.2f, center = Offset(x = 79f, y = 60f))
	drawCrosshairNode(Offset(x = 20f, y = 26f), colors.ink)
	drawCrosshairNode(Offset(x = 96f, y = 24f), colors.ink)
}

private fun DrawScope.drawHeavySleeper(
	paths: StruggleIllustrations.HeavySleeperPaths,
	colors: StruggleIllustrations.MonolineColors,
	isSelected: Boolean,
) {
	drawLuminousAura(
		primaryCenter = Offset(x = 46f, y = 74f),
		primaryRadius = 38f,
		secondaryCenter = Offset(x = 84f, y = 34f),
		secondaryRadius = 30f,
		colors = colors,
		isSelected = isSelected,
		swapWarmCool = true,
	)
	drawMonoline(paths.ripple1, colors.ink.copy(alpha = 0.75f), SECONDARY_STROKE)
	drawMonoline(paths.ripple2, colors.ink.copy(alpha = 0.68f), SECONDARY_STROKE)
	drawMonoline(paths.ripple3, colors.ink.copy(alpha = 0.62f), SECONDARY_STROKE)
	drawMonoline(paths.sleepingProfile, colors.ink)
	drawMonoline(paths.closedEyeCurve, colors.ink.copy(alpha = 0.90f), 1.6f)
	drawMonoline(paths.waveLine1, colors.ink.copy(alpha = 0.72f), SECONDARY_STROKE)
	drawMonoline(paths.waveLine2, colors.ink.copy(alpha = 0.65f), SECONDARY_STROKE)
	drawMonoline(paths.bellContour, colors.ink)
	drawMonoline(paths.bellClapper, colors.ink, 1.7f)
	drawCrosshairNode(Offset(x = 26f, y = 40f), colors.ink)
	drawCrosshairNode(Offset(x = 102f, y = 64f), colors.ink)
}

private fun DrawScope.drawIgnoringAlarms(
	paths: StruggleIllustrations.IgnoringAlarmsPaths,
	colors: StruggleIllustrations.MonolineColors,
	isSelected: Boolean,
) {
	drawLuminousAura(
		primaryCenter = Offset(x = 62f, y = 78f),
		primaryRadius = 36f,
		secondaryCenter = Offset(x = 74f, y = 46f),
		secondaryRadius = 32f,
		colors = colors,
		isSelected = isSelected,
	)
	drawMonoline(paths.pulseRing1, colors.ink.copy(alpha = 0.70f), SECONDARY_STROKE)
	drawMonoline(paths.pulseRing2, colors.ink.copy(alpha = 0.62f), SECONDARY_STROKE)
	drawMonoline(paths.phoneContour, colors.ink)
	drawMonoline(paths.phoneTopBar, colors.ink.copy(alpha = 0.68f), 1.3f)
	drawMonoline(paths.screenBell, colors.ink, 1.6f)
	drawMonoline(paths.screenBellWaves, colors.warmAccent, 1.4f)
	drawMonoline(paths.handGesture, colors.ink)
	drawMonoline(paths.swipeArrow, colors.ink, 1.9f)
	drawCircle(colors.warmAccent, radius = 2.4f, center = Offset(x = 76f, y = 35f))
	drawCrosshairNode(Offset(x = 20f, y = 90f), colors.ink)
	drawCrosshairNode(Offset(x = 98f, y = 18f), colors.ink)
}

private fun DrawScope.drawForgettingThings(
	paths: StruggleIllustrations.ForgettingThingsPaths,
	colors: StruggleIllustrations.MonolineColors,
	isSelected: Boolean,
) {
	drawLuminousAura(
		primaryCenter = Offset(x = 96f, y = 22f),
		primaryRadius = 26f,
		secondaryCenter = Offset(x = 52f, y = 40f),
		secondaryRadius = 40f,
		colors = colors,
		isSelected = isSelected,
	)
	drawMonoline(paths.thoughtArc, colors.ink.copy(alpha = 0.68f), SECONDARY_STROKE)
	drawMonoline(paths.thoughtArcBottom, colors.ink.copy(alpha = 0.65f), SECONDARY_STROKE)
	val dashedTrajectory = PathEffect.dashPathEffect(floatArrayOf(3.0f, 3.2f), 0f)
	drawMonoline(paths.driftTrajectory, colors.warmAccent, 1.6f, dashedTrajectory)
	drawMonoline(paths.headAndShoulders, colors.ink)
	drawMonoline(paths.miniClockRing, colors.ink, 1.6f)
	drawMonoline(paths.miniClockHands, colors.ink, 1.5f)
	drawMonoline(paths.miniPill, colors.ink, 1.6f)
	drawMonoline(paths.miniPillDivider, colors.ink, 1.4f)
	drawPath(paths.driftingCheckBox, colors.warmAccent.copy(alpha = 0.25f), style = Fill)
	drawMonoline(paths.driftingCheckBox, colors.ink, 1.6f)
	drawMonoline(paths.driftingCheckMark, colors.ink, 1.8f)
	drawCrosshairNode(Offset(x = 16f, y = 66f), colors.ink)
	drawCrosshairNode(Offset(x = 102f, y = 54f), colors.ink)
}

private fun DrawScope.drawLuminousAura(
	primaryCenter: Offset,
	primaryRadius: Float,
	secondaryCenter: Offset,
	secondaryRadius: Float,
	colors: StruggleIllustrations.MonolineColors,
	isSelected: Boolean,
	swapWarmCool: Boolean = false,
) {
	val selectionBoost = if (isSelected) 1.22f else 1.0f
	val darkDampen = if (colors.isDark) 0.72f else 1.0f
	val boost = selectionBoost * darkDampen

	val c1 = if (swapWarmCool) colors.coolAccent else colors.warmAccent
	val c1Mid = if (swapWarmCool) {
		colors.coolAccent.copy(alpha = (0.24f * boost).coerceAtMost(0.38f))
	} else {
		colors.warmMid.copy(alpha = (0.30f * boost).coerceAtMost(0.45f))
	}
	val c2 = if (swapWarmCool) colors.warmAccent else colors.coolAccent

	drawCircle(
		brush = Brush.radialGradient(
			0.0f to c2.copy(alpha = (0.40f * boost).coerceAtMost(0.58f)),
			0.45f to c2.copy(alpha = (0.20f * boost).coerceAtMost(0.34f)),
			0.78f to c2.copy(alpha = 0.06f * darkDampen),
			1.0f to Color.Transparent,
			center = secondaryCenter,
			radius = secondaryRadius,
		),
		radius = secondaryRadius,
		center = secondaryCenter,
	)

	drawCircle(
		brush = Brush.radialGradient(
			0.0f to c1.copy(alpha = (0.55f * boost).coerceAtMost(0.75f)),
			0.42f to c1Mid,
			0.76f to c1.copy(alpha = 0.07f * darkDampen),
			1.0f to Color.Transparent,
			center = primaryCenter,
			radius = primaryRadius,
		),
		radius = primaryRadius,
		center = primaryCenter,
	)
}

private fun DrawScope.drawMonoline(
	path: Path,
	color: Color,
	strokeWidth: Float = PRIMARY_STROKE,
	pathEffect: PathEffect? = null,
) {
	drawPath(
		path = path,
		color = color,
		style = Stroke(
			width = strokeWidth,
			cap = StrokeCap.Round,
			join = StrokeJoin.Round,
			pathEffect = pathEffect,
		),
	)
}

private fun DrawScope.drawCrosshairNode(
	center: Offset,
	ink: Color,
	armLength: Float = 3.2f,
) {
	val stroke = Stroke(width = 1.15f, cap = StrokeCap.Round)
	val path = Path().apply {
		moveTo(x = center.x - armLength, y = center.y)
		lineTo(x = center.x + armLength, y = center.y)
		moveTo(x = center.x, y = center.y - armLength)
		lineTo(x = center.x, y = center.y + armLength)
	}
	drawPath(path = path, color = ink.copy(alpha = 0.70f), style = stroke)
}
