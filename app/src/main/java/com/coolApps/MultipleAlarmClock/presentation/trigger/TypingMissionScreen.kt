package com.coolApps.MultipleAlarmClock.presentation.trigger

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.coolApps.MultipleAlarmClock.R

private val PHRASE_CARD_PADDING_H = 20.dp
private val PHRASE_CARD_PADDING_V_REGULAR = 28.dp
private val PHRASE_CARD_PADDING_V_COMPACT = 18.dp
private val PHRASE_CARD_SPACING = 22.dp
private val PHRASE_CARD_SPACING_COMPACT = 14.dp
private val TOP_TO_CARD_SPACING_REGULAR = 40.dp
private val TOP_TO_CARD_SPACING_COMPACT = 16.dp
private val CARD_TO_HINT_SPACING = 12.dp
private val TYPING_PROGRESS_HEIGHT = 6.dp
private const val ERROR_CONTAINER_TINT_ALPHA = 0.25f
private const val TYPING_SHAKE_DP = 6f
private const val TYPING_SHAKE_STEP_MS = 40

private val TypingKeyboardOptions = KeyboardOptions(
	capitalization = KeyboardCapitalization.Sentences,
	autoCorrectEnabled = false,
	imeAction = ImeAction.Done,
)

@Immutable
private data class TypingCardDisplay(
	val targetPhrase: String,
	val trimmedInput: String,
	val isFocused: Boolean,
	val hasError: Boolean,
	val isCompactHeight: Boolean,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TypingMissionScreen(
	state: AlarmRingingUiState.TypingMission,
	onInputChange: (String) -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	val trimmed = state.input.trimStart()
	val hasError = hasTypingError(target = state.targetPhrase, input = trimmed)
	val matchedCount = matchedPrefixLength(target = state.targetPhrase, input = trimmed)
	val charProgress = animateFloatAsState(
		targetValue = (matchedCount.toFloat() / state.targetPhrase.length.coerceAtLeast(1))
			.coerceIn(minimumValue = 0f, maximumValue = 1f),
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "typingCharProgress",
	)
	val shakeOffset = remember { Animatable(0f) }
	var lastMatchedTick by rememberSaveable { mutableIntStateOf(state.matchedTick) }
	var lastErrorCount by rememberSaveable { mutableIntStateOf(state.errorAttemptCount) }

	SideEffect {
		if (state.matchedTick > lastMatchedTick) {
			view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
		}
		lastMatchedTick = state.matchedTick
	}

	LaunchedEffect(state.errorAttemptCount) {
		if (state.errorAttemptCount > lastErrorCount) {
			view.performHapticFeedback(HapticFeedbackConstants.REJECT)
			animateErrorShake(shakeOffset, listOf(-TYPING_SHAKE_DP, TYPING_SHAKE_DP, 0f), TYPING_SHAKE_STEP_MS)
		}
		lastErrorCount = state.errorAttemptCount
	}

	MissionScaffold(modifier = modifier) {
		TypingMissionBody(
			state = state,
			trimmedInput = trimmed,
			hasError = hasError,
			progress = { charProgress.value },
			shakeOffsetDp = { shakeOffset.value },
			onInputChange = onInputChange,
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TypingMissionBody(
	state: AlarmRingingUiState.TypingMission,
	trimmedInput: String,
	hasError: Boolean,
	progress: () -> Float,
	shakeOffsetDp: () -> Float,
	onInputChange: (String) -> Unit,
	modifier: Modifier = Modifier,
) {
	val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
	val isCompactHeight = !windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
	var isFocused by remember { mutableStateOf(false) }
	val hintAlpha = animateFloatAsState(
		targetValue = if (isFocused) 0f else 1f,
		animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
		label = "typingTapHintAlpha",
	)
	val cardDisplay = TypingCardDisplay(
		targetPhrase = state.targetPhrase,
		trimmedInput = trimmedInput,
		isFocused = isFocused,
		hasError = hasError,
		isCompactHeight = isCompactHeight,
	)

	Column(
		modifier = modifier.fillMaxWidth(),
		horizontalAlignment = Alignment.CenterHorizontally,
	) {
		MissionTopBar(
			currentStep = state.currentPhraseIndex + 1,
			totalSteps = state.totalPhrases,
			message = state.message,
		)
		Spacer(modifier = Modifier.height(if (isCompactHeight) TOP_TO_CARD_SPACING_COMPACT else TOP_TO_CARD_SPACING_REGULAR))
		HiddenMissionTextField(
			config = HiddenInputConfig(
				input = trimmedInput,
				isFocused = isFocused,
				textStyle = MaterialTheme.typography.headlineSmall,
				keyboardOptions = TypingKeyboardOptions,
				transformEmittedText = String::trimStart,
			),
			onFocusChange = { focused -> isFocused = focused },
			onInputChange = onInputChange,
			modifier = Modifier.fillMaxWidth(),
		) { requestInput ->
			TypingMissionCard(
				display = cardDisplay,
				progress = progress,
				shakeOffsetDp = shakeOffsetDp,
				onClick = requestInput,
			)
		}
		Spacer(modifier = Modifier.height(CARD_TO_HINT_SPACING))
		Text(
			text = stringResource(R.string.mission_typing_input_hint),
			style = MaterialTheme.typography.labelLarge,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			modifier = Modifier.graphicsLayer { alpha = hintAlpha.value },
		)
	}
}

@Composable
private fun TypingMissionCard(
	display: TypingCardDisplay,
	progress: () -> Float,
	shakeOffsetDp: () -> Float,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	MissionInputCard(
		isActive = display.isFocused,
		isError = display.hasError,
		shakeOffsetDp = shakeOffsetDp,
		onClick = onClick,
		errorContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = ERROR_CONTAINER_TINT_ALPHA),
		modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
	) {
		Column(
			modifier = Modifier
				.fillMaxWidth()
				.padding(
					horizontal = PHRASE_CARD_PADDING_H,
					vertical = if (display.isCompactHeight) PHRASE_CARD_PADDING_V_COMPACT else PHRASE_CARD_PADDING_V_REGULAR,
				),
			horizontalAlignment = Alignment.CenterHorizontally,
			verticalArrangement = Arrangement.spacedBy(
				if (display.isCompactHeight) PHRASE_CARD_SPACING_COMPACT else PHRASE_CARD_SPACING,
			),
		) {
			TypingPhraseFlow(targetPhrase = display.targetPhrase, input = display.trimmedInput, isActive = display.isFocused)
			LinearProgressIndicator(
				progress = progress,
				modifier = Modifier
					.fillMaxWidth()
					.height(TYPING_PROGRESS_HEIGHT)
					.clip(CircleShape),
			)
		}
	}
}
