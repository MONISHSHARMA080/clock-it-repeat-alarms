package com.coolApps.MultipleAlarmClock.presentation.trigger

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.mission.PushUpPoseFrameAnalyzer
import com.coolApps.MultipleAlarmClock.domain.mission.PushUpPhase
import com.coolApps.MultipleAlarmClock.presentation.ExpressiveAlarmTheme

private val PUSH_UP_HUD_PADDING_H = 20.dp
private val PUSH_UP_TOP_PADDING_V = 12.dp
private val PUSH_UP_BOTTOM_PADDING_V = 16.dp
private val PUSH_UP_TOP_SCRIM_HEIGHT = 140.dp
private val PUSH_UP_BOTTOM_SCRIM_HEIGHT = 220.dp
private val PUSH_UP_DOCK_RADIUS = 28.dp
private val PUSH_UP_DOCK_INNER_RADIUS = 12.dp
private val PUSH_UP_DOCK_PADDING_H = 20.dp
private val PUSH_UP_DOCK_PADDING_V = 16.dp
private val PUSH_UP_DOCK_SPACING = 12.dp
private val PUSH_UP_PILL_PADDING_H = 16.dp
private val PUSH_UP_PILL_PADDING_V = 10.dp
private val PUSH_UP_PILL_RESTING_RADIUS = 20.dp
private val PUSH_UP_PILL_ACTIVE_RADIUS = 12.dp
private val PUSH_UP_PHASE_DOT_SIZE = 8.dp
private val PUSH_UP_CAMERA_SWITCH_SIZE = 48.dp
private val PUSH_UP_COUNTER_GAP = 4.dp
private val PUSH_UP_COUNTER_SUFFIX_BOTTOM_OFFSET = 8.dp
private val PUSH_UP_MESSAGE_CHIP_PADDING_H = 12.dp
private val PUSH_UP_MESSAGE_CHIP_PADDING_V = 6.dp
private const val PUSH_UP_TOP_SCRIM_ALPHA = 0.56f
private const val PUSH_UP_BOTTOM_SCRIM_ALPHA = 0.68f
private const val PUSH_UP_SURFACE_ALPHA = 0.92f
private const val PUSH_UP_PILL_ACTIVE_ALPHA = 0.94f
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
				.height(PUSH_UP_TOP_SCRIM_HEIGHT)
				.align(Alignment.TopCenter)
				.background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = PUSH_UP_TOP_SCRIM_ALPHA), Color.Transparent))),
		)
		Box(
			modifier = Modifier
				.fillMaxWidth()
				.height(PUSH_UP_BOTTOM_SCRIM_HEIGHT)
				.align(Alignment.BottomCenter)
				.background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = PUSH_UP_BOTTOM_SCRIM_ALPHA)))),
		)
		Column(
			modifier = Modifier
				.fillMaxSize()
				.windowInsetsPadding(WindowInsets.safeDrawing),
			verticalArrangement = Arrangement.SpaceBetween,
		) {
			PushUpTopChrome(
				phase = state.phase,
				canSwitchCamera = canSwitchCamera,
				onSwitchCamera = onSwitchCamera,
			)
			PushUpBottomDock(
				state = state,
				pulse = { pulse.value },
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PushUpTopChrome(
	phase: PushUpPhase,
	canSwitchCamera: Boolean,
	onSwitchCamera: () -> Unit,
	modifier: Modifier = Modifier,
) {
	Row(
		modifier = modifier
			.fillMaxWidth()
			.padding(horizontal = PUSH_UP_HUD_PADDING_H, vertical = PUSH_UP_TOP_PADDING_V),
		horizontalArrangement = Arrangement.SpaceBetween,
		verticalAlignment = Alignment.CenterVertically,
	) {
		PushUpPhasePill(phase = phase)
		if (canSwitchCamera) {
			FilledTonalIconButton(
				onClick = onSwitchCamera,
				shapes = IconButtonDefaults.shapes(),
				colors = IconButtonDefaults.filledTonalIconButtonColors(
					containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = PUSH_UP_SURFACE_ALPHA),
					contentColor = MaterialTheme.colorScheme.onSurface,
				),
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
private fun PushUpPhasePill(
	phase: PushUpPhase,
	modifier: Modifier = Modifier,
) {
	val colors = MaterialTheme.colorScheme
	val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
	val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
	val isDown = phase == PushUpPhase.DOWN
	val pillCornerRadius by animateDpAsState(
		targetValue = if (isDown) PUSH_UP_PILL_ACTIVE_RADIUS else PUSH_UP_PILL_RESTING_RADIUS,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "pushUpPhasePillRadius",
	)
	val dotColor by animateColorAsState(
		targetValue = when (phase) {
			PushUpPhase.POSITION_BODY -> colors.error
			PushUpPhase.READY -> colors.tertiary
			PushUpPhase.DOWN -> colors.primary
		},
		animationSpec = colorSpec,
		label = "pushUpPhaseDotColor",
	)
	val containerColor by animateColorAsState(
		targetValue = if (isDown) colors.primaryContainer.copy(alpha = PUSH_UP_PILL_ACTIVE_ALPHA) else colors.surfaceContainerHigh.copy(alpha = PUSH_UP_SURFACE_ALPHA),
		animationSpec = colorSpec,
		label = "pushUpPhasePillContainer",
	)
	val contentColor by animateColorAsState(
		targetValue = if (isDown) colors.onPrimaryContainer else colors.onSurface,
		animationSpec = colorSpec,
		label = "pushUpPhasePillContent",
	)

	Surface(shape = RoundedCornerShape(pillCornerRadius), color = containerColor, contentColor = contentColor, modifier = modifier) {
		Row(
			modifier = Modifier.padding(horizontal = PUSH_UP_PILL_PADDING_H, vertical = PUSH_UP_PILL_PADDING_V),
			horizontalArrangement = Arrangement.spacedBy(PUSH_UP_PHASE_DOT_SIZE),
			verticalAlignment = Alignment.CenterVertically,
		) {
			Box(modifier = Modifier.size(PUSH_UP_PHASE_DOT_SIZE).background(color = dotColor, shape = CircleShape))
			AnimatedContent(
				targetState = phase,
				transitionSpec = { fadeIn(fadeSpec).togetherWith(fadeOut(fadeSpec)) },
				label = "pushUpPhaseLabel",
			) { currentPhase ->
				Text(
					text = stringResource(phaseLabelRes(currentPhase)),
					style = MaterialTheme.typography.labelLargeEmphasized,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
			}
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PushUpBottomDock(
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
	val dockColor by animateColorAsState(
		targetValue = if (state.phase == PushUpPhase.DOWN) {
			MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = PUSH_UP_PILL_ACTIVE_ALPHA)
		} else {
			MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = PUSH_UP_SURFACE_ALPHA)
		},
		animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
		label = "pushUpDockContainer",
	)
	val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

	Surface(
		shape = RoundedCornerShape(PUSH_UP_DOCK_RADIUS),
		color = dockColor,
		contentColor = MaterialTheme.colorScheme.onSurface,
		modifier = modifier
			.fillMaxWidth()
			.padding(horizontal = PUSH_UP_HUD_PADDING_H, vertical = PUSH_UP_BOTTOM_PADDING_V),
	) {
		Column(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = PUSH_UP_DOCK_PADDING_H, vertical = PUSH_UP_DOCK_PADDING_V),
			verticalArrangement = Arrangement.spacedBy(PUSH_UP_DOCK_SPACING),
		) {
			PushUpHeroCounter(state = state, pulse = pulse)
			LinearWavyProgressIndicator(
				progress = { progress },
				modifier = Modifier.fillMaxWidth(),
			)
			AnimatedContent(
				targetState = state.phase,
				transitionSpec = { fadeIn(fadeSpec).togetherWith(fadeOut(fadeSpec)) },
				label = "pushUpGuidanceCue",
			) { currentPhase ->
				val cueRes = when (currentPhase) {
					PushUpPhase.POSITION_BODY -> R.string.mission_push_up_cue_position_body
					PushUpPhase.READY -> R.string.mission_push_up_cue_lower
					PushUpPhase.DOWN -> R.string.mission_push_up_cue_push_up
				}
				Text(
					text = stringResource(cueRes),
					style = MaterialTheme.typography.bodyMedium,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
			}
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PushUpHeroCounter(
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
	val countColor by animateColorAsState(
		targetValue = if (state.phase == PushUpPhase.DOWN) {
			MaterialTheme.colorScheme.primary
		} else {
			MaterialTheme.colorScheme.onSurface
		},
		animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
		label = "pushUpHeroCountColor",
	)

	Row(
		modifier = modifier.fillMaxWidth(),
		horizontalArrangement = Arrangement.spacedBy(PUSH_UP_DOCK_SPACING),
		verticalAlignment = Alignment.Bottom,
	) {
		Row(
			modifier = Modifier.semantics(mergeDescendants = true) {
				contentDescription = remainingDesc
				liveRegion = LiveRegionMode.Polite
			},
			verticalAlignment = Alignment.Bottom,
			horizontalArrangement = Arrangement.spacedBy(PUSH_UP_COUNTER_GAP),
		) {
			Text(
				text = state.currentReps.toString(),
				style = MaterialTheme.typography.displayLargeEmphasized.copy(fontFeatureSettings = "tnum"),
				color = countColor,
				modifier = Modifier.graphicsLayer {
					val scale = 1f + pulse() * PUSH_UP_REP_PULSE_SCALE
					scaleX = scale
					scaleY = scale
				},
			)
			Text(
				text = stringResource(R.string.mission_push_up_target_suffix, state.targetReps),
				style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				modifier = Modifier.padding(bottom = PUSH_UP_COUNTER_SUFFIX_BOTTOM_OFFSET),
			)
		}
		if (state.message.isNotEmpty()) {
			Box(
				modifier = Modifier.weight(1f),
				contentAlignment = Alignment.BottomEnd,
			) {
				PushUpMessageChip(message = state.message)
			}
		}
	}
}

@Composable
private fun PushUpMessageChip(
	message: String,
	modifier: Modifier = Modifier,
) {
	Surface(
		shape = RoundedCornerShape(PUSH_UP_DOCK_INNER_RADIUS),
		color = MaterialTheme.colorScheme.surfaceContainerHighest,
		contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
		modifier = modifier,
	) {
		Text(
			text = message,
			style = MaterialTheme.typography.labelMedium,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.padding(
				horizontal = PUSH_UP_MESSAGE_CHIP_PADDING_H,
				vertical = PUSH_UP_MESSAGE_CHIP_PADDING_V,
			),
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PushUpFeedbackEffect(
	repTick: Int,
	pulse: Animatable<Float, *>,
) {
	val view = LocalView.current
	val fastSpatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
	var lastHandledTick by rememberSaveable { mutableIntStateOf(repTick) }

	LaunchedEffect(repTick) {
		if (repTick > lastHandledTick) {
			view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
			pulseToRest(animatable = pulse, peak = 1f, spec = fastSpatialSpec)
		}
		lastHandledTick = repTick
	}
}

private fun phaseLabelRes(phase: PushUpPhase): Int = when (phase) {
	PushUpPhase.POSITION_BODY -> R.string.mission_push_up_phase_positioning
	PushUpPhase.READY -> R.string.mission_push_up_phase_ready
	PushUpPhase.DOWN -> R.string.mission_push_up_phase_down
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
