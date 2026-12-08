package com.coolApps.MultipleAlarmClock.presentation.trigger

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.domain.mission.PushUpPhase
import com.coolApps.MultipleAlarmClock.presentation.ExpressiveAlarmTheme

private val PUSH_UP_CUE_PADDING_H = 20.dp
private val PUSH_UP_CUE_PADDING_V = 12.dp
private val PUSH_UP_CUE_BOTTOM_PADDING = 16.dp
private const val PUSH_UP_DOWN_SCALE = 0.90f
private const val PUSH_UP_PREVIEW_REPS = 4
private const val PUSH_UP_PREVIEW_TARGET = 10

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PushUpMissionScreen(
	state: AlarmRingingUiState.PushUpMission,
	modifier: Modifier = Modifier,
) {
	val rawProgress = (state.currentReps.toFloat() / state.targetReps.coerceAtLeast(1)).coerceIn(minimumValue = 0f, maximumValue = 1f)
	val animatedProgress = animateFloatAsState(rawProgress, MaterialTheme.motionScheme.fastSpatialSpec(), label = "pushUpProgress")
	val phaseScale = animateFloatAsState(
		targetValue = if (state.phase == PushUpPhase.DOWN) PUSH_UP_DOWN_SCALE else 1f,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "pushUpPhaseScale",
	)
	val pulse = remember { Animatable(0f) }
	PushUpFeedbackEffect(repTick = state.repTick, pulse = pulse)

	val isCompactHeight = isCompactMissionHeight()
	val remaining = (state.targetReps - state.currentReps).coerceAtLeast(0)
	val (emblemColor, contentColor) = pushUpEmblemColors(state.phase)
	val messageColor = if (rawProgress >= COUNTER_TOP_FILL_THRESHOLD) {
		MaterialTheme.colorScheme.onTertiaryContainer
	} else {
		MaterialTheme.colorScheme.onSurfaceVariant
	}

	MissionScaffold(
		scrollable = isCompactHeight,
		verticalArrangement = counterVerticalArrangement(isCompactHeight),
		backdrop = {
			PushUpRisingBackdrop(
				progress = { animatedProgress.value },
				fillColor = MaterialTheme.colorScheme.tertiaryContainer,
				modifier = Modifier.fillMaxSize(),
			)
		},
		modifier = modifier,
	) {
		MissionTopBar(
			currentStep = state.currentReps,
			totalSteps = state.targetReps,
			message = state.message,
			showStepBar = false,
			messageColor = messageColor,
		)
		MissionHeroCounter(
			remaining = remaining,
			remainingContentDescription = pluralStringResource(id = R.plurals.mission_push_up_remaining_desc, count = remaining, remaining),
			style = counterHeroStyle(
				isCompactHeight = isCompactHeight,
				emblemColor = emblemColor,
				contentColor = contentColor,
				emblemShape = MaterialShapes.Cookie4Sided.toShape(),
			),
			pulse = { pulse.value },
			emblemTransform = {
				val s = phaseScale.value + pulse.value * COUNTER_PULSE_SCALE
				scaleX = s
				scaleY = s
			},
		)
		PushUpPhaseCue(phase = state.phase)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PushUpFeedbackEffect(
	repTick: Int,
	pulse: Animatable<Float, *>,
) {
	val view = LocalView.current
	val defaultSpatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
	var lastHandledTick by rememberSaveable { mutableIntStateOf(repTick) }

	LaunchedEffect(repTick) {
		if (repTick > lastHandledTick) {
			view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
			pulseToRest(animatable = pulse, peak = 1f, spec = defaultSpatialSpec)
		}
		lastHandledTick = repTick
	}
}

@Composable
private fun PushUpRisingBackdrop(
	progress: () -> Float,
	fillColor: Color,
	modifier: Modifier = Modifier,
) {
	Canvas(modifier = modifier) {
		val currentProgress = progress()
		if (currentProgress <= 0f) return@Canvas
		val fillTop = size.height * (1f - currentProgress)
		drawRect(
			color = fillColor,
			topLeft = Offset(x = 0f, y = fillTop),
			size = Size(width = size.width, height = size.height - fillTop),
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun pushUpEmblemColors(phase: PushUpPhase): Pair<Color, Color> {
	val emblemColor by animateColorAsState(
		targetValue = when (phase) {
			PushUpPhase.DOWN -> MaterialTheme.colorScheme.primary
			PushUpPhase.PLACE_FLAT -> MaterialTheme.colorScheme.secondary
			PushUpPhase.READY -> MaterialTheme.colorScheme.tertiary
		},
		animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
		label = "pushUpEmblemColor",
	)
	val contentColor = when (phase) {
		PushUpPhase.DOWN -> MaterialTheme.colorScheme.onPrimary
		PushUpPhase.PLACE_FLAT -> MaterialTheme.colorScheme.onSecondary
		PushUpPhase.READY -> MaterialTheme.colorScheme.onTertiary
	}
	return emblemColor to contentColor
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PushUpPhaseCue(
	phase: PushUpPhase,
	modifier: Modifier = Modifier,
) {
	val containerColor by animateColorAsState(
		targetValue = when (phase) {
			PushUpPhase.PLACE_FLAT -> MaterialTheme.colorScheme.errorContainer
			PushUpPhase.DOWN -> MaterialTheme.colorScheme.primaryContainer
			PushUpPhase.READY -> MaterialTheme.colorScheme.surfaceContainerHigh
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "pushUpCueContainer",
	)
	val contentColor by animateColorAsState(
		targetValue = when (phase) {
			PushUpPhase.PLACE_FLAT -> MaterialTheme.colorScheme.onErrorContainer
			PushUpPhase.DOWN -> MaterialTheme.colorScheme.onPrimaryContainer
			PushUpPhase.READY -> MaterialTheme.colorScheme.onSurface
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "pushUpCueContent",
	)
	val cueTextRes = when (phase) {
		PushUpPhase.PLACE_FLAT -> R.string.mission_push_up_cue_place_flat
		PushUpPhase.DOWN -> R.string.mission_push_up_cue_push_up
		PushUpPhase.READY -> R.string.mission_push_up_cue_lower
	}

	Surface(
		shape = CircleShape,
		color = containerColor,
		contentColor = contentColor,
		modifier = modifier.padding(bottom = PUSH_UP_CUE_BOTTOM_PADDING),
	) {
		Text(
			text = stringResource(cueTextRes),
			style = MaterialTheme.typography.titleMediumEmphasized,
			modifier = Modifier.padding(horizontal = PUSH_UP_CUE_PADDING_H, vertical = PUSH_UP_CUE_PADDING_V),
		)
	}
}

@Preview(showBackground = true)
@Composable
private fun PushUpMissionScreenPreview() {
	ExpressiveAlarmTheme(darkTheme = false) {
		PushUpMissionScreen(
			state = AlarmRingingUiState.PushUpMission(
				message = "Morning workout",
				currentReps = PUSH_UP_PREVIEW_REPS,
				targetReps = PUSH_UP_PREVIEW_TARGET,
				phase = PushUpPhase.READY,
			),
		)
	}
}
