package com.coolApps.MultipleAlarmClock.presentation.trigger

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.mission.PushUpPoseFrameAnalyzer
import com.coolApps.MultipleAlarmClock.domain.mission.PushUpPhase
import com.coolApps.MultipleAlarmClock.presentation.ExpressiveAlarmTheme

private val PUSH_UP_HUD_PADDING_H = 20.dp
private val PUSH_UP_HUD_PADDING_V = 16.dp
private val PUSH_UP_SCRIM_HEIGHT = 180.dp
private val PUSH_UP_COUNTER_RADIUS = 28.dp
private val PUSH_UP_COUNTER_PADDING_H = 28.dp
private val PUSH_UP_COUNTER_PADDING_V = 14.dp
private val PUSH_UP_PROGRESS_HEIGHT = 8.dp
private val PUSH_UP_CUE_PADDING_H = 20.dp
private val PUSH_UP_CUE_PADDING_V = 12.dp
private val PUSH_UP_CAMERA_SWITCH_SIZE = 52.dp
private const val PUSH_UP_TOP_SCRIM_ALPHA = 0.68f
private const val PUSH_UP_BOTTOM_SCRIM_ALPHA = 0.74f
private const val PUSH_UP_REP_PULSE_SCALE = 0.14f
private const val PUSH_UP_PREVIEW_REPS = 4
private const val PUSH_UP_PREVIEW_TARGET = 10

@Composable
fun PushUpMissionScreen(
	state: AlarmRingingUiState.PushUpMission,
	onEvent: (PushUpEvent) -> Unit,
	modifier: Modifier = Modifier,
) {
	val latestOnEvent by rememberUpdatedState(onEvent)

	CameraPermissionGate(
		bodyRes = R.string.mission_push_up_camera_permission_body,
		onSwitchMission = { latestOnEvent(PushUpEvent.FallbackRequested) },
		modifier = modifier,
	) {
		var isFrontCamera by rememberSaveable { mutableStateOf(true) }
		var canSwitchCamera by remember { mutableStateOf(false) }

		Box(modifier = Modifier.fillMaxSize()) {
			MissionCameraFeed(
				isFrontCamera = isFrontCamera,
				createAnalyzer = { actualIsFront ->
					val analyzer = PushUpPoseFrameAnalyzer(
						isFrontCamera = actualIsFront,
						onPoseDetected = { frame -> latestOnEvent(PushUpEvent.PoseDetected(frame)) },
						onDetectorFailure = { latestOnEvent(PushUpEvent.FallbackRequested) },
					)
					CameraAnalyzerSession(analyzer = analyzer, release = analyzer::release)
				},
				onCameraFailure = { latestOnEvent(PushUpEvent.FallbackRequested) },
				onCanSwitchCameraChange = { available -> canSwitchCamera = available },
				modifier = Modifier.fillMaxSize(),
			)
			PushUpSkeletonOverlay(
				poseFrame = state.poseFrame,
				phase = state.phase,
				modifier = Modifier.fillMaxSize(),
			)
			PushUpHudOverlay(
				state = state,
				canSwitchCamera = canSwitchCamera,
				onSwitchCamera = {
					isFrontCamera = !isFrontCamera
					latestOnEvent(PushUpEvent.CameraSwitched)
				},
				modifier = Modifier.fillMaxSize(),
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PushUpHudOverlay(
	state: AlarmRingingUiState.PushUpMission,
	canSwitchCamera: Boolean,
	onSwitchCamera: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val pulse = remember { Animatable(0f) }
	PushUpFeedbackEffect(repTick = state.repTick, pulse = pulse)

	Box(modifier = modifier.fillMaxSize()) {
		Box(
			modifier = Modifier
				.fillMaxWidth()
				.height(PUSH_UP_SCRIM_HEIGHT)
				.align(Alignment.TopCenter)
				.background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = PUSH_UP_TOP_SCRIM_ALPHA), Color.Transparent))),
		)
		Box(
			modifier = Modifier
				.fillMaxWidth()
				.height(PUSH_UP_SCRIM_HEIGHT)
				.align(Alignment.BottomCenter)
				.background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = PUSH_UP_BOTTOM_SCRIM_ALPHA)))),
		)
		Column(
			modifier = Modifier
				.fillMaxSize()
				.windowInsetsPadding(WindowInsets.safeDrawing)
				.padding(horizontal = PUSH_UP_HUD_PADDING_H, vertical = PUSH_UP_HUD_PADDING_V),
			horizontalAlignment = Alignment.CenterHorizontally,
			verticalArrangement = Arrangement.SpaceBetween,
		) {
			PushUpCounterHeader(
				state = state,
				pulse = { pulse.value },
			)
			PushUpBottomControls(
				phase = state.phase,
				canSwitchCamera = canSwitchCamera,
				onSwitchCamera = onSwitchCamera,
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PushUpCounterHeader(
	state: AlarmRingingUiState.PushUpMission,
	pulse: () -> Float,
	modifier: Modifier = Modifier,
) {
	val progress by animateFloatAsState(
		targetValue = if (state.targetReps > 0) {
			(state.currentReps.toFloat() / state.targetReps).coerceIn(minimumValue = 0f, maximumValue = 1f)
		} else {
			0f
		},
		animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
		label = "pushUpProgress",
	)

	Column(
		modifier = modifier.fillMaxWidth(),
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(10.dp),
	) {
		PushUpCounterBadge(state = state, pulse = pulse)
		LinearProgressIndicator(
			progress = { progress },
			modifier = Modifier
				.fillMaxWidth()
				.height(PUSH_UP_PROGRESS_HEIGHT)
				.clip(CircleShape),
		)
		if (state.message.isNotEmpty()) {
			Text(
				text = state.message,
				style = MaterialTheme.typography.bodyLarge,
				color = Color.White,
				textAlign = TextAlign.Center,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis,
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PushUpCounterBadge(
	state: AlarmRingingUiState.PushUpMission,
	pulse: () -> Float,
	modifier: Modifier = Modifier,
) {
	val remaining = (state.targetReps - state.currentReps).coerceAtLeast(0)
	val remainingDesc = pluralStringResource(
		id = R.plurals.mission_push_up_remaining_desc,
		count = remaining,
		remaining,
	)
	val isDown = state.phase == PushUpPhase.DOWN
	val badgeColor by animateColorAsState(
		targetValue = if (isDown) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
		animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
		label = "pushUpBadgeColor",
	)
	val badgeContentColor by animateColorAsState(
		targetValue = if (isDown) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
		animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
		label = "pushUpBadgeContentColor",
	)

	Surface(
		shape = RoundedCornerShape(PUSH_UP_COUNTER_RADIUS),
		color = badgeColor,
		contentColor = badgeContentColor,
		modifier = modifier
			.semantics { contentDescription = remainingDesc }
			.graphicsLayer {
				val s = 1f + pulse() * PUSH_UP_REP_PULSE_SCALE
				scaleX = s
				scaleY = s
			},
	) {
		Text(
			text = stringResource(R.string.mission_push_up_counter, state.currentReps, state.targetReps),
			style = MaterialTheme.typography.displaySmall,
			fontWeight = FontWeight.Bold,
			modifier = Modifier.padding(horizontal = PUSH_UP_COUNTER_PADDING_H, vertical = PUSH_UP_COUNTER_PADDING_V),
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PushUpBottomControls(
	phase: PushUpPhase,
	canSwitchCamera: Boolean,
	onSwitchCamera: () -> Unit,
	modifier: Modifier = Modifier,
) {
	Row(
		modifier = modifier.fillMaxWidth(),
		horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
		verticalAlignment = Alignment.CenterVertically,
	) {
		PushUpPhaseCue(phase = phase)
		if (canSwitchCamera) {
			FilledTonalIconButton(
				onClick = onSwitchCamera,
				modifier = Modifier.size(PUSH_UP_CAMERA_SWITCH_SIZE),
			) {
				Icon(
					imageVector = Icons.Rounded.Cameraswitch,
					contentDescription = stringResource(R.string.mission_push_up_flip_camera_desc),
				)
			}
		}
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PushUpPhaseCue(
	phase: PushUpPhase,
	modifier: Modifier = Modifier,
) {
	val containerColor by animateColorAsState(
		targetValue = when (phase) {
			PushUpPhase.POSITION_BODY -> MaterialTheme.colorScheme.errorContainer
			PushUpPhase.DOWN -> MaterialTheme.colorScheme.primaryContainer
			PushUpPhase.READY -> MaterialTheme.colorScheme.surfaceContainerHigh
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "pushUpCueContainer",
	)
	val contentColor by animateColorAsState(
		targetValue = when (phase) {
			PushUpPhase.POSITION_BODY -> MaterialTheme.colorScheme.onErrorContainer
			PushUpPhase.DOWN -> MaterialTheme.colorScheme.onPrimaryContainer
			PushUpPhase.READY -> MaterialTheme.colorScheme.onSurface
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "pushUpCueContent",
	)
	val cueTextRes = when (phase) {
		PushUpPhase.POSITION_BODY -> R.string.mission_push_up_cue_position_body
		PushUpPhase.DOWN -> R.string.mission_push_up_cue_push_up
		PushUpPhase.READY -> R.string.mission_push_up_cue_lower
	}

	Surface(
		shape = CircleShape,
		color = containerColor,
		contentColor = contentColor,
		modifier = modifier,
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
	ExpressiveAlarmTheme(darkTheme = true) {
		Box(modifier = Modifier.fillMaxSize().background(Color.DarkGray)) {
			PushUpHudOverlay(
				state = AlarmRingingUiState.PushUpMission(
					message = "Morning workout",
					currentReps = PUSH_UP_PREVIEW_REPS,
					targetReps = PUSH_UP_PREVIEW_TARGET,
					phase = PushUpPhase.READY,
				),
				canSwitchCamera = true,
				onSwitchCamera = {},
			)
		}
	}
}
