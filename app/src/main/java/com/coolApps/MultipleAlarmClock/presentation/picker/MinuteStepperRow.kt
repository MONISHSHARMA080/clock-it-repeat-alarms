package com.coolApps.MultipleAlarmClock.presentation.picker

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import kotlinx.coroutines.flow.collectLatest

private const val DEFAULT_MAX_MINUTES = 700L
private const val SLIDE_OFFSET_FRACTION = 0.75
private val StepperButtonSize = 36.dp
private val MinStepperValueWidth = 58.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MinuteStepperRow(
	icon: ImageVector,
	title: String,
	value: Long,
	onValueChange: (Long) -> Unit,
	modifier: Modifier = Modifier,
	hasError: Boolean = false,
	minValue: Long = 1,
	maxValue: Long = DEFAULT_MAX_MINUTES,
	emphasized: Boolean = true,
) {
	val textFieldState = rememberTextFieldState(initialText = if (value == 0L) "" else value.toString())
	SyncMinuteTextFieldState(value = value, textFieldState = textFieldState, onValueChange = onValueChange)

	val spatialIntSizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
	val containerColor = when {
		hasError -> colorScheme.errorContainer
		emphasized -> colorScheme.secondaryContainer
		else -> colorScheme.surfaceContainerHighest
	}

	Row(
		modifier = modifier
			.fillMaxWidth()
			.padding(horizontal = 16.dp, vertical = 12.dp)
			.animateContentSize(animationSpec = spatialIntSizeSpec),
		verticalAlignment = Alignment.CenterVertically,
	) {
		ExpressiveSettingIconBadge(icon = icon)
		Spacer(modifier = Modifier.width(14.dp))
		Text(
			text = title,
			color = colorScheme.onSurface,
			style = typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
			modifier = Modifier.weight(1f),
		)
		Spacer(modifier = Modifier.width(8.dp))
		MinuteStepperControls(
			textFieldState = textFieldState,
			value = value,
			minValue = minValue,
			maxValue = maxValue,
			containerColor = containerColor,
			onValueChange = onValueChange,
		)
	}
}

@Composable
private fun SyncMinuteTextFieldState(
	value: Long,
	textFieldState: TextFieldState,
	onValueChange: (Long) -> Unit,
) {
	val latestValue by rememberUpdatedState(value)
	val latestOnValueChange by rememberUpdatedState(onValueChange)
	var lastSyncedValue by remember { mutableLongStateOf(value) }

	SideEffect {
		if (value == lastSyncedValue) return@SideEffect
		lastSyncedValue = value
		val targetText = value.takeIf { it != 0L }?.toString().orEmpty()
		if (value != textFieldState.text.toString().toLongOrNull()) {
			textFieldState.setTextAndPlaceCursorAtEnd(targetText)
		}
	}

	LaunchedEffect(textFieldState) {
		snapshotFlow { textFieldState.text.toString().filter(Char::isDigit).toLongOrNull() }
			.collectLatest { parsed ->
				if (parsed != null && parsed != latestValue) latestOnValueChange(parsed)
			}
	}
}

@Composable
private fun MinuteStepperControls(
	textFieldState: TextFieldState,
	value: Long,
	minValue: Long,
	maxValue: Long,
	containerColor: Color,
	onValueChange: (Long) -> Unit,
	modifier: Modifier = Modifier,
) {
	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier
			.background(color = containerColor, shape = RoundedCornerShape(16.dp))
			.padding(4.dp),
	) {
		StepperIconButton(
			icon = Icons.Rounded.Remove,
			contentDescription = stringResource(R.string.alarm_picker_decrease_desc),
			isEnabled = value - 1 >= minValue,
			onStep = { onValueChange(value - 1) },
		)
		MinuteValueInput(textFieldState = textFieldState)
		StepperIconButton(
			icon = Icons.Rounded.Add,
			contentDescription = stringResource(R.string.alarm_picker_increase_desc),
			isEnabled = value + 1 <= maxValue,
			onStep = { onValueChange(value + 1) },
		)
	}
}

@Composable
private fun StepperIconButton(
	icon: ImageVector,
	contentDescription: String,
	isEnabled: Boolean,
	onStep: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	IconButton(
		onClick = {
			if (isEnabled) {
				view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
				onStep()
			} else {
				view.performHapticFeedback(HapticFeedbackConstants.REJECT)
			}
		},
		modifier = modifier.size(StepperButtonSize),
	) {
		Icon(
			imageVector = icon,
			contentDescription = contentDescription,
			tint = colorScheme.onSecondaryContainer,
		)
	}
}

@Composable
private fun MinuteValueInput(
	textFieldState: TextFieldState,
	modifier: Modifier = Modifier,
) {
	val minSuffixTransformation = remember {
		OutputTransformation {
			if (length > 0) append(" min")
		}
	}
	val digitsOnlyTransformation = remember {
		InputTransformation {
			val filtered = toString().filter { it.isDigit() }
			if (filtered.length != length) replace(start = 0, end = length, text = filtered)
		}
	}

	Box(
		modifier = modifier.widthIn(min = MinStepperValueWidth),
		contentAlignment = Alignment.Center,
	) {
		AnimatedMinuteDigits(textValue = textFieldState.text.toString())
		BasicTextField(
			state = textFieldState,
			inputTransformation = digitsOnlyTransformation,
			outputTransformation = minSuffixTransformation,
			lineLimits = TextFieldLineLimits.SingleLine,
			modifier = Modifier.matchParentSize(),
			textStyle = typography.titleMedium.copy(
				textAlign = TextAlign.Center,
				color = Color.Transparent,
				fontWeight = FontWeight.ExtraBold,
			),
			keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
			cursorBrush = SolidColor(colorScheme.onSecondaryContainer),
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AnimatedMinuteDigits(
	textValue: String,
	modifier: Modifier = Modifier,
) {
	val currentNum = textValue.toLongOrNull() ?: 0L
	var previousNum by remember { mutableLongStateOf(currentNum) }
	val isIncreasing = currentNum >= previousNum
	SideEffect {
		previousNum = currentNum
	}
	val spatialIntSizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()

	Row(
		modifier = modifier
			.animateContentSize(animationSpec = spatialIntSizeSpec)
			.padding(horizontal = 4.dp),
		horizontalArrangement = Arrangement.Center,
		verticalAlignment = Alignment.CenterVertically,
	) {
		textValue.forEachIndexed { index, char ->
			val digitWeight = textValue.length - index
			key(digitWeight) {
				AnimatedDigitChar(
					char = char,
					isIncreasing = isIncreasing,
					label = "char_anim_$digitWeight",
				)
			}
		}
		if (textValue.isNotEmpty()) {
			Text(
				text = " min",
				maxLines = 1,
				softWrap = false,
				style = typography.titleMedium.copy(
					textAlign = TextAlign.Center,
					color = colorScheme.onSecondaryContainer,
					fontWeight = FontWeight.ExtraBold,
				),
			)
		} else {
			Text(
				text = " ",
				maxLines = 1,
				style = typography.titleMedium,
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AnimatedDigitChar(
	char: Char,
	isIncreasing: Boolean,
	label: String,
	modifier: Modifier = Modifier,
) {
	val spatialIntOffsetSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
	val effectsFloatSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

	AnimatedContent(
		targetState = char,
		modifier = modifier,
		transitionSpec = {
			val slideIn = slideInVertically(
				animationSpec = spatialIntOffsetSpec,
				initialOffsetY = { if (isIncreasing) (it * SLIDE_OFFSET_FRACTION).toInt() else -(it * SLIDE_OFFSET_FRACTION).toInt() },
			)
			val slideOut = slideOutVertically(
				animationSpec = spatialIntOffsetSpec,
				targetOffsetY = { if (isIncreasing) -(it * SLIDE_OFFSET_FRACTION).toInt() else (it * SLIDE_OFFSET_FRACTION).toInt() },
			)
			(slideIn + fadeIn(animationSpec = effectsFloatSpec)).togetherWith(
				slideOut + fadeOut(animationSpec = effectsFloatSpec),
			).using(SizeTransform(clip = false))
		},
		label = label,
	) { targetChar ->
		Text(
			text = targetChar.toString(),
			style = typography.titleMedium.copy(
				textAlign = TextAlign.Center,
				color = colorScheme.onSecondaryContainer,
				fontWeight = FontWeight.ExtraBold,
			),
		)
	}
}
