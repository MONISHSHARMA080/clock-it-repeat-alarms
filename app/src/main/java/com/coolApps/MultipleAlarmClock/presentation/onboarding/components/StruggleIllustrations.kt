@file:Suppress("MagicNumber")

package com.coolApps.MultipleAlarmClock.presentation.onboarding.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser

private val LightCoralSpark = Color(0xFFE05242)
private val DarkCoralSpark = Color(0xFFFF6E5E)

private const val ARTBOARD_WIDTH = 120f
private const val ARTBOARD_HEIGHT = 96f

private object SketchbookScenes {
	enum class StrokeRole(
		val style: DrawStyle,
		val isAccent: Boolean = false,
	) {
		PRIMARY(style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)),
		DETAIL(style = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)),
		FINE(style = Stroke(width = 1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)),
		ACCENT_PRIMARY(
			style = Stroke(width = 2.3f, cap = StrokeCap.Round, join = StrokeJoin.Round),
			isAccent = true,
		),
		ACCENT_FINE(
			style = Stroke(width = 1.55f, cap = StrokeCap.Round, join = StrokeJoin.Round),
			isAccent = true,
		),
		ACCENT_FILL(style = Fill, isAccent = true),
	}

	data class SketchStroke(
		val path: Path,
		val role: StrokeRole,
	)

	data class SketchDot(
		val center: Offset,
		val radius: Float,
		val isAccent: Boolean = false,
	)

	data class SketchScene(
		val strokes: List<SketchStroke>,
		val dots: List<SketchDot> = emptyList(),
	)

	private val cached: Map<UserStruggle, SketchScene> by lazy {
		mapOf(
			UserStruggle.WAKING_UP to wakingUp(),
			UserStruggle.BEING_ON_TIME to beingOnTime(),
			UserStruggle.HEAVY_SLEEPER to heavySleeper(),
			UserStruggle.IGNORING_ALARMS to ignoringAlarms(),
			UserStruggle.FORGETTING_THINGS to forgettingThings(),
		)
	}

	operator fun get(struggle: UserStruggle): SketchScene = cached.getValue(struggle)

	private fun wakingUp(): SketchScene = SketchScene(
		strokes = listOf(
			stroke("M 21 71 C 18 60 20 48 25 45 C 33 43 40 44 46 47", StrokeRole.PRIMARY),
			stroke("M 74 47 C 81 44 88 43 95 45 C 100 48 102 60 99 71", StrokeRole.PRIMARY),
			stroke("M 23 50 L 30 53 M 97 50 L 90 53", StrokeRole.FINE),
			stroke("M 41 62 C 40 46 49 38 60 38 C 71 38 80 46 79 62", StrokeRole.PRIMARY),
			stroke("M 49 54 C 52 57 55 57 57 54 M 63 54 C 66 57 69 57 71 54", StrokeRole.DETAIL),
			stroke("M 14 78 C 30 66 46 61 60 61 C 74 61 90 66 106 78", StrokeRole.PRIMARY),
			stroke("M 22 83 C 34 78 46 76 58 76 M 74 77 C 84 78 93 81 100 84", StrokeRole.FINE),
			stroke(
				"M 27 69 C 26 63 30 62 31 67 C 32 62 36 62 37 67 C 38 63 42 64 41 69",
				StrokeRole.DETAIL,
			),
			stroke(
				"M 79 69 C 78 64 82 63 83 67 C 84 62 88 62 89 67 C 90 62 94 63 93 69",
				StrokeRole.DETAIL,
			),
			stroke("M 79 34 C 80 25 86 21 92 21 C 98 21 104 25 105 34 Z", StrokeRole.ACCENT_FILL),
			stroke("M 74 34 L 109 34", StrokeRole.ACCENT_PRIMARY),
			stroke(
				"M 92 10 L 92 16 M 80 14 L 84 18 M 104 14 L 100 18 M 73 23 L 78 25 M 111 23 L 106 25",
				StrokeRole.ACCENT_FINE,
			),
		),
	)

	private fun beingOnTime(): SketchScene = SketchScene(
		strokes = listOf(
			stroke(
				"M 30 38 C 30 22 42 14 54 16 C 66 18 73 28 71 42 C 69 53 59 59 48 57 C 37 55 30 48 30 38 Z",
				StrokeRole.PRIMARY,
			),
			stroke("M 44 30 C 47 28 50 28 52 30 M 58 31 C 61 29 64 30 66 32", StrokeRole.DETAIL),
			stroke("M 51 47 C 54 45 57 45 59 47", StrokeRole.DETAIL),
			stroke("M 35 56 C 26 62 21 72 20 84", StrokeRole.PRIMARY),
			stroke("M 41 57 L 43 65 M 56 58 L 55 64", StrokeRole.DETAIL),
			stroke("M 24 81 C 36 73 50 68 70 67", StrokeRole.PRIMARY),
			stroke("M 36 86 C 48 80 60 77 71 76", StrokeRole.PRIMARY),
			stroke("M 77 61 L 78 56 M 85 61 L 84 56", StrokeRole.DETAIL),
			stroke("M 77 80 L 78 85 M 85 80 L 84 85", StrokeRole.DETAIL),
			stroke(
				"M 81 60 C 87 60 91 64 91 70 C 91 76 87 80 81 80 C 75 80 71 76 71 70 C 71 64 75 60 81 60 Z",
				StrokeRole.PRIMARY,
			),
			stroke("M 91 68 L 94 68 L 94 72 L 91 72", StrokeRole.FINE),
			stroke("M 81 70 L 81 64 M 81 70 L 86 72", StrokeRole.DETAIL),
			stroke("M 91 66 C 96 65 99 68 97 72 C 95 75 92 76 90 75", StrokeRole.DETAIL),
			stroke("M 97 58 L 102 55 M 99 77 L 104 79", StrokeRole.FINE),
			stroke("M 92 16 L 88 34", StrokeRole.ACCENT_PRIMARY),
		),
		dots = listOf(
			SketchDot(center = Offset(x = 50f, y = 37f), radius = 1.9f),
			SketchDot(center = Offset(x = 61f, y = 38f), radius = 1.9f),
			SketchDot(center = Offset(x = 86.5f, y = 40.5f), radius = 2.0f, isAccent = true),
		),
	)

	private fun heavySleeper(): SketchScene = SketchScene(
		strokes = listOf(
			stroke(
				"M 26 70 C 20 62 24 53 34 51 M 78 52 C 88 53 96 58 95 66 C 94 74 80 84 68 85 C 58 86 48 81 42 76",
				StrokeRole.PRIMARY,
			),
			stroke(
				"M 43 44 C 52 34 67 35 74 45 C 80 54 76 68 65 73 C 54 78 41 72 38 61 C 36 55 38 48 43 44 Z",
				StrokeRole.PRIMARY,
			),
			stroke("M 49 54 C 51 57 54 57 56 54 M 61 58 C 63 61 66 61 68 58", StrokeRole.DETAIL),
			stroke("M 51 64 C 53 66 56 66 58 64", StrokeRole.FINE),
			stroke("M 18 65 C 25 60 33 61 38 66 C 42 71 42 79 48 84", StrokeRole.PRIMARY),
			stroke("M 27 72 C 33 73 37 78 39 84", StrokeRole.DETAIL),
			stroke("M 78 36 L 86 33 L 80 41 L 88 38", StrokeRole.DETAIL),
			stroke("M 88 26 L 97 23 L 90 32 L 99 29", StrokeRole.DETAIL),
			stroke("M 97 16 L 107 13 L 99 22 L 109 19", StrokeRole.DETAIL),
			stroke(
				"M 31 35 C 28 27 30 20 35 18 C 40 16 46 21 48 29 L 29 36",
				StrokeRole.ACCENT_PRIMARY,
			),
			stroke("M 33 15 L 34 18 M 38 35 C 39 38 42 37 43 34", StrokeRole.ACCENT_FINE),
			stroke("M 24 24 C 23 27 23 30 25 32 M 48 15 C 51 17 52 20 52 23", StrokeRole.ACCENT_FINE),
		),
	)

	private fun ignoringAlarms(): SketchScene = SketchScene(
		strokes = listOf(
			stroke(
				"M 27 42 C 27 28 38 19 51 20 C 63 21 71 31 70 44 C 69 55 58 61 46 60 C 34 59 27 52 27 42 Z",
				StrokeRole.PRIMARY,
			),
			stroke("M 38 38 C 41 40 44 40 46 38 M 52 39 C 55 41 58 41 60 39", StrokeRole.DETAIL),
			stroke("M 45 49 C 48 48 51 48 53 49", StrokeRole.FINE),
			stroke("M 12 52 C 18 48 24 49 29 53 M 14 66 C 23 63 32 64 41 68", StrokeRole.PRIMARY),
			stroke("M 20 62 C 25 60 30 60 35 62", StrokeRole.FINE),
			stroke("M 60 56 C 69 60 77 65 85 71", StrokeRole.PRIMARY),
			stroke("M 49 62 C 60 66 71 71 80 76", StrokeRole.PRIMARY),
			stroke("M 84 70 C 89 72 91 76 87 78 C 84 79 81 78 79 76", StrokeRole.DETAIL),
			stroke("M 74 78 L 93 69 L 109 77 L 90 87 Z", StrokeRole.PRIMARY),
			stroke("M 74 81 L 90 90 L 109 80", StrokeRole.DETAIL),
			stroke("M 92 61 L 92 66 M 98 63 L 96 67 M 104 67 L 100 70", StrokeRole.ACCENT_FINE),
		),
		dots = listOf(
			SketchDot(center = Offset(x = 92f, y = 78f), radius = 2.8f, isAccent = true),
		),
	)

	private fun forgettingThings(): SketchScene = SketchScene(
		strokes = listOf(
			stroke(
				"M 34 45 C 33 30 43 20 56 21 C 69 22 77 32 76 46 C 75 59 64 66 53 65 C 41 64 34 56 34 45 Z",
				StrokeRole.PRIMARY,
			),
			stroke("M 45 34 C 48 31 52 31 54 33 M 60 32 C 63 31 66 33 68 35", StrokeRole.DETAIL),
			stroke("M 53 53 C 56 51 59 52 61 54", StrokeRole.DETAIL),
			stroke("M 41 64 C 35 70 31 78 30 87", StrokeRole.PRIMARY),
			stroke("M 45 65 L 44 75", StrokeRole.DETAIL),
			stroke("M 66 86 C 68 78 72 72 73 66 C 74 62 71 60 68 62 C 66 64 65 67 64 70", StrokeRole.PRIMARY),
			stroke("M 62 65 C 63 60 66 60 67 64", StrokeRole.DETAIL),
			stroke("M 73 71 C 76 75 78 80 79 86", StrokeRole.PRIMARY),
			stroke("M 85 20 C 86 13 96 12 97 19 C 98 24 91 25 90 30", StrokeRole.ACCENT_PRIMARY),
		),
		dots = listOf(
			SketchDot(center = Offset(x = 50f, y = 42f), radius = 1.8f),
			SketchDot(center = Offset(x = 62f, y = 43f), radius = 1.8f),
			SketchDot(center = Offset(x = 89.5f, y = 36f), radius = 2.0f, isAccent = true),
		),
	)

	private fun stroke(
		data: String,
		role: StrokeRole,
	): SketchStroke = SketchStroke(
		path = PathParser().parsePathString(data).toPath(),
		role = role,
	)
}

@Composable
internal fun StruggleIllustration(
	struggle: UserStruggle,
	modifier: Modifier = Modifier,
) {
	val colorScheme = MaterialTheme.colorScheme
	val inkColor = colorScheme.onSurface
	val accentColor = if (colorScheme.surface.luminance() < 0.5f) DarkCoralSpark else LightCoralSpark
	val scene = SketchbookScenes[struggle]

	Canvas(modifier = modifier) {
		val scale = minOf(a = size.width / ARTBOARD_WIDTH, b = size.height / ARTBOARD_HEIGHT)
		val offsetX = (size.width - ARTBOARD_WIDTH * scale) / 2f
		val offsetY = (size.height - ARTBOARD_HEIGHT * scale) / 2f

		withTransform({
			translate(left = offsetX, top = offsetY)
			scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
		}) {
			drawSketchScene(scene = scene, inkColor = inkColor, accentColor = accentColor)
		}
	}
}

private fun DrawScope.drawSketchScene(
	scene: SketchbookScenes.SketchScene,
	inkColor: Color,
	accentColor: Color,
) {
	scene.strokes.forEach { stroke ->
		drawPath(
			path = stroke.path,
			color = if (stroke.role.isAccent) accentColor else inkColor,
			style = stroke.role.style,
		)
	}
	scene.dots.forEach { dot ->
		drawCircle(
			color = if (dot.isAccent) accentColor else inkColor,
			radius = dot.radius,
			center = dot.center,
		)
	}
}
