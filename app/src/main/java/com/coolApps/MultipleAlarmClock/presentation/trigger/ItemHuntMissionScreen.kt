package com.coolApps.MultipleAlarmClock.presentation.trigger

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.mission.ItemHuntFrameAnalyzer
import com.coolApps.MultipleAlarmClock.domain.mission.HuntItem
import com.coolApps.MultipleAlarmClock.presentation.ExpressiveAlarmTheme
import com.coolApps.MultipleAlarmClock.presentation.mission.titleRes

private val RETICLE_SIZE = 240.dp
private val RETICLE_STROKE = 4.dp
private val RETICLE_CORNER_LEN = 38.dp
private val HUD_PADDING_H = 20.dp
private val HUD_PADDING_V = 16.dp
private val PROMPT_CHIP_RADIUS = 24.dp
private val TORCH_BUTTON_SIZE = 52.dp
private const val TOP_SCRIM_ALPHA = 0.62f
private const val BOTTOM_SCRIM_ALPHA = 0.72f
private const val DETECTED_CHIP_ALPHA = 0.78f
private const val MATCHED_RETICLE_SCALE = 1.06f
private const val CONFIDENCE_BOOST_THRESHOLD = 0.35f

@Composable
fun ItemHuntMissionScreen(
	state: AlarmRingingUiState.ItemHuntMission,
	onEvent: (ItemHuntEvent) -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	val latestOnEvent by rememberUpdatedState(onEvent)
	var hasTriggeredMatchHaptic by rememberSaveable { mutableStateOf(state.isMatched) }

	SideEffect {
		if (state.isMatched && !hasTriggeredMatchHaptic) {
			view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
		}
		hasTriggeredMatchHaptic = state.isMatched
	}

	CameraPermissionGate(
		bodyRes = R.string.mission_item_hunt_camera_permission_body,
		onSwitchMission = { latestOnEvent(ItemHuntEvent.FallbackRequested) },
		modifier = modifier,
	) {
		var isTorchEnabled by remember { mutableStateOf(false) }
		var hasFlashUnit by remember { mutableStateOf(false) }

		Box(modifier = Modifier.fillMaxSize()) {
			MissionCameraFeed(
				isFrontCamera = false,
				createAnalyzer = { _ -> createItemHuntAnalyzer(onEvent = { latestOnEvent(it) }) },
				onCameraFailure = { latestOnEvent(ItemHuntEvent.FallbackRequested) },
				isTorchEnabled = isTorchEnabled,
				onHasFlashUnitChange = { available -> hasFlashUnit = available },
				modifier = Modifier.fillMaxSize(),
			)
			ItemHuntHudOverlay(
				state = state,
				hasFlashUnit = hasFlashUnit,
				isTorchEnabled = isTorchEnabled,
				onTorchToggle = { enabled -> isTorchEnabled = enabled },
				onReshuffle = {
					view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
					latestOnEvent(ItemHuntEvent.Reshuffle)
				},
				modifier = Modifier.fillMaxSize(),
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ItemHuntHudOverlay(
	state: AlarmRingingUiState.ItemHuntMission,
	hasFlashUnit: Boolean,
	isTorchEnabled: Boolean,
	onTorchToggle: (Boolean) -> Unit,
	onReshuffle: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val itemTitle = stringResource(state.targetItem.titleRes())
	Box(modifier = modifier.fillMaxSize()) {
		Box(
			modifier = Modifier
				.fillMaxWidth()
				.height(180.dp)
				.align(Alignment.TopCenter)
				.background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = TOP_SCRIM_ALPHA), Color.Transparent))),
		)
		Box(
			modifier = Modifier
				.fillMaxWidth()
				.height(180.dp)
				.align(Alignment.BottomCenter)
				.background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = BOTTOM_SCRIM_ALPHA)))),
		)
		Column(
			modifier = Modifier
				.fillMaxSize()
				.windowInsetsPadding(WindowInsets.safeDrawing)
				.padding(horizontal = HUD_PADDING_H, vertical = HUD_PADDING_V),
			horizontalAlignment = Alignment.CenterHorizontally,
			verticalArrangement = Arrangement.SpaceBetween,
		) {
			ItemHuntPromptHeader(itemTitle = itemTitle, message = state.message)
			ItemHuntReticleStage(state = state)
			ItemHuntControlsBar(
				hasFlashUnit = hasFlashUnit,
				isTorchEnabled = isTorchEnabled,
				reshufflesRemaining = state.reshufflesRemaining,
				onTorchToggle = onTorchToggle,
				onReshuffle = onReshuffle,
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ItemHuntPromptHeader(
	itemTitle: String,
	message: String,
	modifier: Modifier = Modifier,
) {
	Column(
		modifier = modifier.fillMaxWidth(),
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(8.dp),
	) {
		Surface(
			shape = RoundedCornerShape(PROMPT_CHIP_RADIUS),
			color = MaterialTheme.colorScheme.primaryContainer,
			contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
		) {
			Text(
				text = stringResource(R.string.mission_item_hunt_find_prompt, itemTitle),
				style = MaterialTheme.typography.headlineSmallEmphasized,
				textAlign = TextAlign.Center,
				modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
			)
		}
		if (message.isNotEmpty()) {
			Text(
				text = message,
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
private fun ItemHuntReticleStage(
	state: AlarmRingingUiState.ItemHuntMission,
	modifier: Modifier = Modifier,
) {
	val reticleColor by animateColorAsState(
		targetValue = when {
			state.isMatched -> MaterialTheme.colorScheme.tertiary
			state.matchConfidence >= CONFIDENCE_BOOST_THRESHOLD -> MaterialTheme.colorScheme.primary
			else -> Color.White
		},
		animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
		label = "itemHuntReticleColor",
	)
	val reticleScale = animateFloatAsState(
		targetValue = if (state.isMatched) MATCHED_RETICLE_SCALE else 1f,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "itemHuntReticleScale",
	)
	val statusText = when {
		state.isMatched -> stringResource(R.string.mission_item_hunt_matched)
		state.detectedLabel != null -> stringResource(R.string.mission_item_hunt_spotted, state.detectedLabel)
		else -> stringResource(R.string.mission_item_hunt_scanning)
	}

	Column(
		modifier = modifier,
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(16.dp),
	) {
		Box(
			modifier = Modifier
				.size(RETICLE_SIZE)
				.graphicsLayer {
					scaleX = reticleScale.value
					scaleY = reticleScale.value
				},
			contentAlignment = Alignment.Center,
		) {
			ViewfinderBrackets(color = reticleColor, modifier = Modifier.fillMaxSize())
			if (state.isMatched) {
				Icon(
					imageVector = Icons.Rounded.CheckCircle,
					contentDescription = null,
					tint = MaterialTheme.colorScheme.tertiary,
					modifier = Modifier.size(64.dp),
				)
			}
		}
		Surface(
			shape = CircleShape,
			color = Color.Black.copy(alpha = DETECTED_CHIP_ALPHA),
			contentColor = Color.White,
		) {
			Text(
				text = statusText,
				style = MaterialTheme.typography.labelLarge,
				modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
			)
		}
	}
}

@Composable
private fun ViewfinderBrackets(
	color: Color,
	modifier: Modifier = Modifier,
) {
	val path = remember { Path() }
	Canvas(modifier = modifier) {
		val strokePx = RETICLE_STROKE.toPx()
		val len = RETICLE_CORNER_LEN.toPx()
		val half = strokePx / 2f
		val r = size.width - half
		val b = size.height - half
		path.reset()
		path.moveTo(x = half, y = half + len)
		path.lineTo(x = half, y = half)
		path.lineTo(x = half + len, y = half)
		path.moveTo(x = r - len, y = half)
		path.lineTo(x = r, y = half)
		path.lineTo(x = r, y = half + len)
		path.moveTo(x = half, y = b - len)
		path.lineTo(x = half, y = b)
		path.lineTo(x = half + len, y = b)
		path.moveTo(x = r - len, y = b)
		path.lineTo(x = r, y = b)
		path.lineTo(x = r, y = b - len)
		drawPath(path = path, color = color, style = Stroke(width = strokePx, cap = StrokeCap.Round))
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ItemHuntControlsBar(
	hasFlashUnit: Boolean,
	isTorchEnabled: Boolean,
	reshufflesRemaining: Int,
	onTorchToggle: (Boolean) -> Unit,
	onReshuffle: () -> Unit,
	modifier: Modifier = Modifier,
) {
	Row(
		modifier = modifier.fillMaxWidth(),
		horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
		verticalAlignment = Alignment.CenterVertically,
	) {
		if (hasFlashUnit) {
			ItemHuntTorchButton(isTorchEnabled = isTorchEnabled, onTorchToggle = onTorchToggle)
		}
		if (reshufflesRemaining > 0) {
			FilledTonalButton(
				onClick = onReshuffle,
				shapes = ButtonDefaults.shapesFor(TORCH_BUTTON_SIZE),
				modifier = Modifier.height(TORCH_BUTTON_SIZE),
			) {
				Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null)
				Spacer(modifier = Modifier.size(8.dp))
				Text(
					text = stringResource(R.string.mission_item_hunt_reshuffle, reshufflesRemaining),
					style = MaterialTheme.typography.labelLargeEmphasized,
				)
			}
		}
	}
}

@Composable
private fun ItemHuntTorchButton(
	isTorchEnabled: Boolean,
	onTorchToggle: (Boolean) -> Unit,
	modifier: Modifier = Modifier,
) {
	val icon = if (isTorchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff
	val descRes = if (isTorchEnabled) R.string.mission_item_hunt_torch_on_desc else R.string.mission_item_hunt_torch_off_desc
	FilledTonalIconToggleButton(
		checked = isTorchEnabled,
		onCheckedChange = onTorchToggle,
		modifier = modifier.size(TORCH_BUTTON_SIZE),
	) {
		Icon(imageVector = icon, contentDescription = stringResource(descRes))
	}
}

@Preview(showBackground = true)
@Composable
private fun ItemHuntHudOverlayPreview() {
	ExpressiveAlarmTheme(darkTheme = true) {
		Box(modifier = Modifier.fillMaxSize().background(Color.DarkGray)) {
			ItemHuntHudOverlay(
				state = AlarmRingingUiState.ItemHuntMission(
					message = "Time to wake up",
					targetItem = HuntItem.CHAIR,
					detectedLabel = "Desk",
					matchConfidence = 0.4f,
				),
				hasFlashUnit = true,
				isTorchEnabled = false,
				onTorchToggle = {},
				onReshuffle = {},
			)
		}
	}
}

private fun createItemHuntAnalyzer(
	onEvent: (ItemHuntEvent) -> Unit,
): CameraAnalyzerSession {
	val analyzer = ItemHuntFrameAnalyzer(
		onLabelsDetected = { labels -> onEvent(ItemHuntEvent.LabelsDetected(labels)) },
		onLabelerFailure = { onEvent(ItemHuntEvent.FallbackRequested) },
	)
	return CameraAnalyzerSession(analyzer = analyzer, release = analyzer::release)
}
