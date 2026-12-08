package com.coolApps.MultipleAlarmClock.presentation.trigger

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.window.core.layout.WindowSizeClass
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

private val COUNTER_EMBLEM_SIZE = 216.dp
private val COUNTER_EMBLEM_SIZE_COMPACT = 152.dp
private val COUNTER_RING_SIZE = 248.dp
private val COUNTER_RING_SIZE_COMPACT = 176.dp
private val COUNTER_FONT_SIZE = 76.sp
private val COUNTER_FONT_SIZE_COMPACT = 54.sp
private val COUNTER_COMPACT_SPACING = 12.dp
private const val RING_EXPANSION_FACTOR = 0.22f
private const val RING_MAX_ALPHA = 0.45f
private const val RING_MIN_PULSE = 0.01f
private const val RING_STROKE_DP = 4f

internal const val COUNTER_PULSE_SCALE = 0.12f
internal const val COUNTER_TOP_FILL_THRESHOLD = 0.78f

@Composable
internal fun isCompactMissionHeight(): Boolean =
	!currentWindowAdaptiveInfoV2().windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)

internal fun counterVerticalArrangement(isCompactHeight: Boolean): Arrangement.Vertical = if (isCompactHeight) {
	Arrangement.spacedBy(COUNTER_COMPACT_SPACING, Alignment.CenterVertically)
} else {
	Arrangement.SpaceBetween
}

@Immutable
internal data class CounterHeroStyle(
	val ringSize: Dp,
	val emblemSize: Dp,
	val counterFontSize: TextUnit,
	val emblemColor: Color,
	val contentColor: Color,
	val emblemShape: Shape,
)

internal fun counterHeroStyle(
	isCompactHeight: Boolean,
	emblemColor: Color,
	contentColor: Color,
	emblemShape: Shape,
): CounterHeroStyle = CounterHeroStyle(
	ringSize = if (isCompactHeight) COUNTER_RING_SIZE_COMPACT else COUNTER_RING_SIZE,
	emblemSize = if (isCompactHeight) COUNTER_EMBLEM_SIZE_COMPACT else COUNTER_EMBLEM_SIZE,
	counterFontSize = if (isCompactHeight) COUNTER_FONT_SIZE_COMPACT else COUNTER_FONT_SIZE,
	emblemColor = emblemColor,
	contentColor = contentColor,
	emblemShape = emblemShape,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MissionHeroCounter(
	remaining: Int,
	remainingContentDescription: String,
	style: CounterHeroStyle,
	pulse: () -> Float,
	emblemTransform: GraphicsLayerScope.() -> Unit,
	modifier: Modifier = Modifier,
) {
	val slideSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
	val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

	Box(
		modifier = modifier
			.size(style.ringSize)
			.semantics(mergeDescendants = true) {
				contentDescription = remainingContentDescription
				liveRegion = LiveRegionMode.Polite
			},
		contentAlignment = Alignment.Center,
	) {
		MissionRippleRing(
			emblemSize = style.emblemSize,
			ringColor = style.emblemColor,
			pulse = pulse,
			modifier = Modifier.fillMaxSize(),
		)
		Box(
			modifier = Modifier
				.size(style.emblemSize)
				.graphicsLayer(emblemTransform)
				.background(color = style.emblemColor, shape = style.emblemShape),
		)
		AnimatedContent(
			targetState = remaining,
			transitionSpec = {
				(slideInVertically(animationSpec = slideSpec) { h -> h / 2 } + fadeIn(fadeSpec))
					.togetherWith(slideOutVertically(animationSpec = slideSpec) { h -> -h / 2 } + fadeOut(fadeSpec))
			},
			label = "missionRemainingCount",
		) { count ->
			Text(
				text = count.toString(),
				style = MaterialTheme.typography.displayLarge.copy(
					fontSize = style.counterFontSize,
					lineHeight = style.counterFontSize,
					fontWeight = FontWeight.Black,
					fontFeatureSettings = "tnum",
				),
				color = style.contentColor,
			)
		}
	}
}

@Composable
private fun MissionRippleRing(
	emblemSize: Dp,
	ringColor: Color,
	pulse: () -> Float,
	modifier: Modifier = Modifier,
) {
	Canvas(modifier = modifier) {
		val currentPulse = pulse()
		if (currentPulse > RING_MIN_PULSE) {
			val expand = 1f - currentPulse
			val baseRadius = emblemSize.toPx() / 2f
			val radius = baseRadius + expand * baseRadius * RING_EXPANSION_FACTOR
			drawCircle(
				color = ringColor.copy(alpha = currentPulse * RING_MAX_ALPHA),
				radius = radius,
				style = Stroke(width = RING_STROKE_DP.dp.toPx()),
			)
		}
	}
}

internal suspend fun pulseToRest(
	animatable: Animatable<Float, *>,
	peak: Float,
	spec: AnimationSpec<Float>,
) {
	try {
		animatable.snapTo(peak)
		animatable.animateTo(0f, animationSpec = spec)
	} finally {
		withContext(NonCancellable) { animatable.snapTo(0f) }
	}
}
