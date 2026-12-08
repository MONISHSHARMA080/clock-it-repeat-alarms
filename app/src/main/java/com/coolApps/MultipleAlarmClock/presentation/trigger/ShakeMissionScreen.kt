package com.coolApps.MultipleAlarmClock.presentation.trigger

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private val SHAKE_CUE_PADDING_BOTTOM = 16.dp
private const val SHAKE_JOLT_DEGREES = 9f
private const val SHAKE_PROGRESS_ROTATION = 45f
private const val SHAKE_WAVE_BASE_DP = 10f
private const val SHAKE_WAVE_JOLT_DP = 14f
private const val SHAKE_WAVE_MIN_FACTOR = 0.35f
private const val SHAKE_WAVE_EDGE_FACTOR = 0.65f
private const val SHAKE_WAVE_MIDPOINT = 0.5f
private const val SHAKE_WAVE_PHASE_STEP = 1.15f
private const val SHAKE_WAVE_JOLT_PHASE = 1.4f
private const val SHAKE_WAVE_SAMPLES = 36
private const val SHAKE_IDLE_CUE_ALPHA = 0.85f
private const val SHAKE_ACTIVE_CUE_ALPHA = 0.65f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShakeMissionScreen(
	state: AlarmRingingUiState.ShakeMission,
	modifier: Modifier = Modifier,
) {
	val rawProgress = (state.currentShakes.toFloat() / state.targetShakes.coerceAtLeast(1)).coerceIn(minimumValue = 0f, maximumValue = 1f)
	val animatedProgress = animateFloatAsState(rawProgress, MaterialTheme.motionScheme.fastSpatialSpec(), label = "shakeProgress")
	val jolt = remember { Animatable(0f) }
	val pulse = remember { Animatable(0f) }
	ShakeFeedbackEffect(shakeTick = state.shakeTick, jolt = jolt, pulse = pulse)

	val isCompactHeight = isCompactMissionHeight()
	val remaining = (state.targetShakes - state.currentShakes).coerceAtLeast(0)
	val messageColor = if (rawProgress >= COUNTER_TOP_FILL_THRESHOLD) {
		MaterialTheme.colorScheme.onPrimaryContainer
	} else {
		MaterialTheme.colorScheme.onSurfaceVariant
	}

	MissionScaffold(
		scrollable = isCompactHeight,
		verticalArrangement = counterVerticalArrangement(isCompactHeight),
		backdrop = {
			ShakeRisingBackdrop(
				progress = { animatedProgress.value },
				jolt = { jolt.value },
				shakeCount = state.currentShakes,
				fillColor = MaterialTheme.colorScheme.primaryContainer,
				modifier = Modifier.fillMaxSize(),
			)
		},
		modifier = modifier,
	) {
		MissionTopBar(
			currentStep = state.currentShakes,
			totalSteps = state.targetShakes,
			message = state.message,
			showStepBar = false,
			messageColor = messageColor,
		)
		MissionHeroCounter(
			remaining = remaining,
			remainingContentDescription = pluralStringResource(id = R.plurals.mission_shake_remaining_desc, count = remaining, remaining),
			style = counterHeroStyle(
				isCompactHeight = isCompactHeight,
				emblemColor = MaterialTheme.colorScheme.primary,
				contentColor = MaterialTheme.colorScheme.onPrimary,
				emblemShape = MaterialShapes.SoftBurst.toShape(),
			),
			pulse = { pulse.value },
			emblemTransform = {
				val s = 1f + pulse.value * COUNTER_PULSE_SCALE
				scaleX = s
				scaleY = s
				rotationZ = animatedProgress.value * SHAKE_PROGRESS_ROTATION + jolt.value * SHAKE_JOLT_DEGREES
			},
		)
		ShakeBottomCue(hasStarted = state.currentShakes > 0)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShakeFeedbackEffect(
	shakeTick: Int,
	jolt: Animatable<Float, *>,
	pulse: Animatable<Float, *>,
) {
	val view = LocalView.current
	val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
	val defaultSpatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
	var lastHandledTick by rememberSaveable { mutableIntStateOf(shakeTick) }

	LaunchedEffect(shakeTick) {
		if (shakeTick > lastHandledTick) {
			view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
			val direction = if (shakeTick % 2 == 0) 1f else -1f
			launch { pulseToRest(animatable = jolt, peak = direction, spec = spatialSpec) }
			launch { pulseToRest(animatable = pulse, peak = 1f, spec = defaultSpatialSpec) }
		}
		lastHandledTick = shakeTick
	}
}

@Composable
private fun ShakeRisingBackdrop(
	progress: () -> Float,
	jolt: () -> Float,
	shakeCount: Int,
	fillColor: Color,
	modifier: Modifier = Modifier,
) {
	val path = remember { Path() }
	Canvas(modifier = modifier) {
		val currentProgress = progress()
		if (currentProgress <= 0f) return@Canvas
		val currentJolt = jolt()
		val fillTop = size.height * (1f - currentProgress)
		val edgeFade = (1f - abs(currentProgress - SHAKE_WAVE_MIDPOINT) * 2f)
			.coerceIn(minimumValue = 0f, maximumValue = 1f)
		val baseAmp = SHAKE_WAVE_BASE_DP.dp.toPx() + abs(currentJolt) * SHAKE_WAVE_JOLT_DP.dp.toPx()
		val waveAmp = baseAmp * (SHAKE_WAVE_MIN_FACTOR + SHAKE_WAVE_EDGE_FACTOR * edgeFade)
		val phase = shakeCount * SHAKE_WAVE_PHASE_STEP + currentJolt * SHAKE_WAVE_JOLT_PHASE
		path.reset()
		path.moveTo(x = 0f, y = size.height)
		path.lineTo(x = 0f, y = fillTop)
		for (step in 0..SHAKE_WAVE_SAMPLES) {
			val fraction = step.toFloat() / SHAKE_WAVE_SAMPLES
			val x = size.width * fraction
			val y = fillTop + sin(fraction * 2.0 * PI + phase).toFloat() * waveAmp
			path.lineTo(x = x, y = y)
		}
		path.lineTo(x = size.width, y = size.height)
		path.close()
		drawPath(path = path, color = fillColor)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShakeBottomCue(
	hasStarted: Boolean,
	modifier: Modifier = Modifier,
) {
	val alpha = animateFloatAsState(
		targetValue = if (hasStarted) SHAKE_ACTIVE_CUE_ALPHA else SHAKE_IDLE_CUE_ALPHA,
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "shakeCueAlpha",
	)
	val cueColor by animateColorAsState(
		targetValue = if (hasStarted) {
			MaterialTheme.colorScheme.onPrimaryContainer
		} else {
			MaterialTheme.colorScheme.onSurfaceVariant
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "shakeCueColor",
	)
	Text(
		text = stringResource(R.string.mission_shake_cue),
		style = MaterialTheme.typography.titleMedium,
		color = cueColor,
		modifier = modifier
			.padding(bottom = SHAKE_CUE_PADDING_BOTTOM)
			.graphicsLayer { this.alpha = alpha.value },
	)
}
