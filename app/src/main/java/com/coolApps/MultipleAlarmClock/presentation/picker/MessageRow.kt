package com.coolApps.MultipleAlarmClock.presentation.picker

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private const val MESSAGE_TEXT_ALPHA = 0.85f
private const val MAX_MESSAGE_LINES = 3
private val MinMessageInputWidth = 60.dp

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MessageRow(
	icon: ImageVector,
	title: String,
	value: String,
	onValueChange: (String) -> Unit,
	modifier: Modifier = Modifier,
) {
	var isEditing by rememberSaveable { mutableStateOf(false) }
	val textFieldState = rememberTextFieldState(value)
	val focusRequester = remember { FocusRequester() }
	val bringIntoViewRequester = remember { BringIntoViewRequester() }

	SyncMessageTextFieldState(value = value, textFieldState = textFieldState, onValueChange = onValueChange)
	MessageEditingEffects(
		isEditing = isEditing,
		focusRequester = focusRequester,
		bringIntoViewRequester = bringIntoViewRequester,
		onFinishEditing = { isEditing = false },
	)

	Row(
		modifier = modifier
			.fillMaxWidth()
			.clickable(enabled = !isEditing, onClick = { isEditing = true })
			.padding(horizontal = 16.dp, vertical = 14.dp)
			.animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
		verticalAlignment = Alignment.CenterVertically,
	) {
		ExpressiveSettingIconBadge(icon = icon)
		Spacer(modifier = Modifier.width(14.dp))
		FlowRow(
			modifier = Modifier
				.weight(1f)
				.bringIntoViewRequester(bringIntoViewRequester),
			horizontalArrangement = Arrangement.SpaceBetween,
			verticalArrangement = Arrangement.Center,
		) {
			Text(
				text = title,
				color = colorScheme.onSurface,
				style = typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
				modifier = Modifier.padding(top = 1.dp),
				maxLines = 1,
				softWrap = false,
			)
			Spacer(modifier = Modifier.width(12.dp))
			if (isEditing) {
				MessageInputField(
					textFieldState = textFieldState,
					focusRequester = focusRequester,
					bringIntoViewRequester = bringIntoViewRequester,
					onFinishEditing = { isEditing = false },
				)
			} else {
				MessagePreviewText(value = value)
			}
		}
	}
}

@Composable
private fun SyncMessageTextFieldState(
	value: String,
	textFieldState: TextFieldState,
	onValueChange: (String) -> Unit,
) {
	val latestValue by rememberUpdatedState(value)
	val latestOnValueChange by rememberUpdatedState(onValueChange)
	var lastSyncedValue by remember { mutableStateOf(value) }

	SideEffect {
		if (value != lastSyncedValue) {
			lastSyncedValue = value
			if (value != textFieldState.text.toString()) {
				textFieldState.setTextAndPlaceCursorAtEnd(value)
			}
		}
	}

	LaunchedEffect(textFieldState) {
		snapshotFlow { textFieldState.text.toString() }
			.collectLatest { text ->
				if (text != latestValue) latestOnValueChange(text)
			}
	}
}

@Composable
private fun MessageEditingEffects(
	isEditing: Boolean,
	focusRequester: FocusRequester,
	bringIntoViewRequester: BringIntoViewRequester,
	onFinishEditing: () -> Unit,
) {
	val focusManager = LocalFocusManager.current

	LaunchedEffect(isEditing) {
		if (isEditing) {
			withFrameNanos { }
			focusRequester.requestFocus()
			bringIntoViewRequester.bringIntoView()
		}
	}

	if (isEditing) {
		BackHandler {
			onFinishEditing()
			focusManager.clearFocus()
		}
	}
}

@Composable
private fun MessageInputField(
	textFieldState: TextFieldState,
	focusRequester: FocusRequester,
	bringIntoViewRequester: BringIntoViewRequester,
	onFinishEditing: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val coroutineScope = rememberCoroutineScope()
	val focusManager = LocalFocusManager.current
	var isFocused by remember { mutableStateOf(false) }

	BasicTextField(
		state = textFieldState,
		textStyle = typography.bodyMedium.copy(
			color = colorScheme.onSurface.copy(alpha = MESSAGE_TEXT_ALPHA),
			textAlign = TextAlign.Start,
		),
		cursorBrush = SolidColor(colorScheme.secondary),
		keyboardOptions = KeyboardOptions(
			imeAction = ImeAction.Done,
			keyboardType = KeyboardType.Text,
		),
		onKeyboardAction = {
			focusManager.clearFocus()
			onFinishEditing()
		},
		lineLimits = TextFieldLineLimits.MultiLine(
			minHeightInLines = 1,
			maxHeightInLines = MAX_MESSAGE_LINES,
		),
		modifier = modifier
			.widthIn(min = MinMessageInputWidth)
			.focusRequester(focusRequester)
			.onFocusChanged { focusState ->
				val isPreviouslyFocused = isFocused
				isFocused = focusState.isFocused
				if (isFocused) {
					coroutineScope.launch { bringIntoViewRequester.bringIntoView() }
				} else if (isPreviouslyFocused) {
					onFinishEditing()
				}
			},
	)
}

@Composable
private fun MessagePreviewText(
	value: String,
	modifier: Modifier = Modifier,
) {
	Text(
		text = value.ifBlank { stringResource(R.string.alarm_picker_message_placeholder) },
		color = if (value.isBlank()) colorScheme.onSurfaceVariant else colorScheme.onSurface.copy(alpha = MESSAGE_TEXT_ALPHA),
		style = typography.bodyMedium,
		modifier = modifier.padding(top = 1.dp),
		maxLines = 1,
		overflow = TextOverflow.Ellipsis,
	)
}
