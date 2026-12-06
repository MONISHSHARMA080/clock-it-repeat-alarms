package com.coolApps.MultipleAlarmClock.presentation.trigger

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.coolApps.MultipleAlarmClock.R

private val MATH_MAX_WIDTH = 440.dp
private val MATH_LANDSCAPE_MAX_WIDTH = 720.dp
private val TOP_SPACING_REGULAR = 40.dp
private val TOP_SPACING_COMPACT = 16.dp
private val EQUATION_SPACING_REGULAR = 24.dp
private val EQUATION_SPACING_COMPACT = 12.dp
private val LANDSCAPE_PANE_GAP = 24.dp
private val INPUT_ROW_SPACING = 12.dp
private val INPUT_TO_HINT_SPACING = 12.dp
private val ANSWER_BOX_HEIGHT_REGULAR = 72.dp
private val ANSWER_BOX_HEIGHT_COMPACT = 64.dp
private val ANSWER_BOX_PADDING_H = 16.dp
private val ANSWER_BOX_PADDING_V = 8.dp
private val SUBMIT_ICON_SIZE = 28.dp
private const val PLACEHOLDER_ALPHA = 0.72f
private const val ERROR_SHAKE_DP = 8f
private const val ERROR_SHAKE_STEP_MS = 45
private const val SLIDE_DISTANCE_DIVISOR = 3

private val MATH_INPUT_TRANSFORMATION = InputTransformation {
	if (length > MAX_MATH_INPUT_LENGTH || asCharSequence().any { ch -> !ch.isDigit() }) {
		revertAllChanges()
	}
}

@Composable
fun MathMissionScreen(
	state: AlarmRingingUiState.MathMission,
	onInputChange: (String) -> Unit,
	onSubmit: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	val shakeOffset = remember { Animatable(0f) }
	var lastCorrectCount by rememberSaveable { mutableIntStateOf(state.correctCount) }
	var lastErrorCount by rememberSaveable { mutableIntStateOf(state.errorAttemptCount) }

	SideEffect {
		if (state.correctCount > lastCorrectCount) {
			view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
		}
		lastCorrectCount = state.correctCount
	}

	LaunchedEffect(state.errorAttemptCount) {
		if (state.errorAttemptCount > lastErrorCount) {
			view.performHapticFeedback(HapticFeedbackConstants.REJECT)
			animateErrorShake(
				shakeOffset = shakeOffset,
				targets = listOf(-ERROR_SHAKE_DP, ERROR_SHAKE_DP, -ERROR_SHAKE_DP / 2f, 0f),
				stepMs = ERROR_SHAKE_STEP_MS,
			)
		}
		lastErrorCount = state.errorAttemptCount
	}

	val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
	val isCompactHeight = !windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
	val isWideEnough = windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
	val isLandscape = isCompactHeight && isWideEnough

	MissionScaffold(
		maxContentWidth = if (isLandscape) MATH_LANDSCAPE_MAX_WIDTH else MATH_MAX_WIDTH,
		modifier = modifier,
	) {
		MissionTopBar(
			currentStep = state.currentProblemIndex + 1,
			totalSteps = state.totalProblems,
			message = state.message,
		)
		Spacer(modifier = Modifier.height(if (isCompactHeight) TOP_SPACING_COMPACT else TOP_SPACING_REGULAR))
		MathMissionStage(
			state = state,
			isLandscape = isLandscape,
			isCompactHeight = isCompactHeight,
			shakeOffsetDp = { shakeOffset.value },
			onInputChange = onInputChange,
			onSubmit = onSubmit,
		)
	}
}

@Composable
private fun MathMissionStage(
	state: AlarmRingingUiState.MathMission,
	isLandscape: Boolean,
	isCompactHeight: Boolean,
	shakeOffsetDp: () -> Float,
	onInputChange: (String) -> Unit,
	onSubmit: () -> Unit,
) {
	val fieldHeight = if (isCompactHeight) ANSWER_BOX_HEIGHT_COMPACT else ANSWER_BOX_HEIGHT_REGULAR
	if (isLandscape) {
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.spacedBy(LANDSCAPE_PANE_GAP),
			verticalAlignment = Alignment.CenterVertically,
		) {
			MathEquationHeader(
				expression = state.expression,
				isCompact = true,
				modifier = Modifier.weight(1f),
			)
			MathInputSection(
				state = state,
				fieldHeight = fieldHeight,
				shakeOffsetDp = shakeOffsetDp,
				onInputChange = onInputChange,
				onSubmit = onSubmit,
				modifier = Modifier.weight(1f),
			)
		}
	} else {
		MathEquationHeader(expression = state.expression, isCompact = isCompactHeight)
		Spacer(modifier = Modifier.height(if (isCompactHeight) EQUATION_SPACING_COMPACT else EQUATION_SPACING_REGULAR))
		MathInputSection(
			state = state,
			fieldHeight = fieldHeight,
			shakeOffsetDp = shakeOffsetDp,
			onInputChange = onInputChange,
			onSubmit = onSubmit,
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MathEquationHeader(
	expression: String,
	isCompact: Boolean,
	modifier: Modifier = Modifier,
) {
	val slideSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
	val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
	val textStyle = if (isCompact) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displayLarge

	AnimatedContent(
		targetState = expression,
		transitionSpec = {
			val enter = slideInHorizontally(slideSpec) { w -> w / SLIDE_DISTANCE_DIVISOR } + fadeIn(fadeSpec)
			val exit = slideOutHorizontally(slideSpec) { w -> -w / SLIDE_DISTANCE_DIVISOR } + fadeOut(fadeSpec)
			enter togetherWith exit
		},
		label = "mathExpression",
		modifier = modifier.fillMaxWidth(),
	) { currentExpression ->
		Text(
			text = currentExpression,
			style = textStyle.copy(fontFeatureSettings = "tnum"),
			color = MaterialTheme.colorScheme.onSurface,
			textAlign = TextAlign.Center,
			modifier = Modifier.fillMaxWidth(),
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MathInputSection(
	state: AlarmRingingUiState.MathMission,
	fieldHeight: Dp,
	shakeOffsetDp: () -> Float,
	onInputChange: (String) -> Unit,
	onSubmit: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	var isFocused by remember { mutableStateOf(false) }
	val hintAlpha = animateFloatAsState(
		targetValue = if (isFocused) 0f else 1f,
		animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
		label = "mathTapHintAlpha",
	)
	val isLastProblem = state.currentProblemIndex + 1 >= state.totalProblems
	val imeAction = if (isLastProblem) ImeAction.Done else ImeAction.Next

	val inputConfig = HiddenInputConfig(
		input = state.input,
		isFocused = isFocused,
		textStyle = MaterialTheme.typography.headlineLarge,
		keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = imeAction),
		inputTransformation = MATH_INPUT_TRANSFORMATION,
		onKeyboardAction = {
			if (state.input.isNotEmpty()) {
				view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
				onSubmit()
			}
		},
	)
	Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.spacedBy(INPUT_ROW_SPACING),
			verticalAlignment = Alignment.CenterVertically,
		) {
			HiddenMissionTextField(
				config = inputConfig,
				onFocusChange = { focused -> isFocused = focused },
				onInputChange = onInputChange,
				modifier = Modifier.weight(1f),
			) { requestInput ->
				MathAnswerSurface(
					input = state.input,
					isActive = isFocused,
					isWrongAnswer = state.isWrongAnswer,
					minHeight = fieldHeight,
					shakeOffsetDp = shakeOffsetDp,
					onClick = requestInput,
				)
			}
			MathSubmitButton(enabled = state.input.isNotEmpty(), size = fieldHeight, onClick = onSubmit)
		}
		Spacer(modifier = Modifier.height(INPUT_TO_HINT_SPACING))
		Text(
			text = stringResource(R.string.mission_math_tap_hint),
			style = MaterialTheme.typography.labelLarge,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			modifier = Modifier.graphicsLayer { alpha = hintAlpha.value },
		)
	}
}

@Composable
private fun MathAnswerSurface(
	input: String,
	isActive: Boolean,
	isWrongAnswer: Boolean,
	minHeight: Dp,
	shakeOffsetDp: () -> Float,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val scheme = MaterialTheme.colorScheme
	val hasInput = input.isNotEmpty()
	val displayText = when {
		hasInput -> input
		isWrongAnswer -> stringResource(R.string.mission_math_wrong_answer)
		else -> stringResource(R.string.mission_math_answer_hint)
	}
	val textColor = when {
		isWrongAnswer -> scheme.onErrorContainer
		hasInput -> scheme.onSurface
		else -> scheme.onSurfaceVariant.copy(alpha = PLACEHOLDER_ALPHA)
	}
	MissionInputCard(
		isActive = isActive,
		isError = isWrongAnswer,
		shakeOffsetDp = shakeOffsetDp,
		onClick = onClick,
		modifier = modifier
			.heightIn(min = minHeight)
			.semantics { liveRegion = LiveRegionMode.Polite },
	) {
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.fillMaxWidth()
				.heightIn(min = minHeight)
				.padding(horizontal = ANSWER_BOX_PADDING_H, vertical = ANSWER_BOX_PADDING_V),
		) {
			Text(
				text = displayText,
				style = if (hasInput) {
					MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
				} else {
					MaterialTheme.typography.titleLarge
				},
				color = textColor,
				maxLines = 1,
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MathSubmitButton(
	enabled: Boolean,
	size: Dp,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	Button(
		onClick = {
			view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
			onClick()
		},
		enabled = enabled,
		shapes = ButtonDefaults.shapesFor(size),
		contentPadding = PaddingValues(0.dp),
		modifier = modifier.size(size),
	) {
		Icon(
			imageVector = Icons.Rounded.Check,
			contentDescription = stringResource(R.string.mission_math_submit_desc),
			modifier = Modifier.size(SUBMIT_ICON_SIZE),
		)
	}
}
