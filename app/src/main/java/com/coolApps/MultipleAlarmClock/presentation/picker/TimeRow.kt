package com.coolApps.MultipleAlarmClock.presentation.picker

import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.local.AlarmDataValidationResult
import com.coolApps.MultipleAlarmClock.presentation.AlarmTimeBoundsTransform
import com.coolApps.MultipleAlarmClock.presentation.AlarmTimeEnterTransition
import com.coolApps.MultipleAlarmClock.presentation.AlarmTimeExitTransition
import com.coolApps.MultipleAlarmClock.presentation.AlarmTimeZIndex
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DIALOG_BUTTON_HEIGHT = 40.dp
private val COMPACT_WIDTH_THRESHOLD = 380.dp
private const val TITLE_SPACING_RATIO = 0.03f

private enum class PickerTarget { Start, End }

@OptIn(
	ExperimentalMaterial3Api::class,
	ExperimentalMaterial3ExpressiveApi::class,
	ExperimentalSharedTransitionApi::class,
)
@Composable
fun TimeRow(
	uiState: AlarmPickerUiState,
	onStartTimeChange: (hour: Int, minute: Int) -> Unit,
	onEndTimeChange: (hour: Int, minute: Int) -> Unit,
	modifier: Modifier = Modifier,
	sharedTransitionScope: SharedTransitionScope? = null,
	animatedVisibilityScope: AnimatedVisibilityScope? = null,
	alarmId: Int? = null,
	boundsTransform: BoundsTransform = AlarmTimeBoundsTransform,
) {
	val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
	val zoneId = ZoneId.systemDefault()
	val startLocalTime = remember(uiState.alarmData.startTime, zoneId) {
		Instant.ofEpochMilli(uiState.alarmData.startTime).atZone(zoneId).toLocalTime()
	}
	val endLocalTime = remember(uiState.alarmData.endTime, zoneId) {
		Instant.ofEpochMilli(uiState.alarmData.endTime).atZone(zoneId).toLocalTime()
	}

	var activeDialog by remember { mutableStateOf<PickerTarget?>(null) }
	activeDialog?.let { target ->
		AlarmTimePickerDialog(
			target = target,
			startLocalTime = startLocalTime,
			endLocalTime = endLocalTime,
			is24Hour = is24Hour,
			onDismiss = { activeDialog = null },
			onConfirm = { hour, minute ->
				if (target == PickerTarget.End) onEndTimeChange(hour, minute) else onStartTimeChange(hour, minute)
				activeDialog = null
			},
		)
	}

	val validationError = uiState.validationResult as? AlarmDataValidationResult.TimeIntervalError
	Column(modifier = modifier.fillMaxWidth()) {
		TimeRangeDisplayRow(
			startLocalTime = startLocalTime,
			endLocalTime = endLocalTime,
			is24Hour = is24Hour,
			hasError = validationError != null,
			onStartClick = { activeDialog = PickerTarget.Start },
			onEndClick = { activeDialog = PickerTarget.End },
			sharedTransitionScope = sharedTransitionScope,
			animatedVisibilityScope = animatedVisibilityScope,
			alarmId = alarmId,
			boundsTransform = boundsTransform,
		)
		TimeRowErrorBanner(errorMessage = validationError?.errorMessageToDisplayToUser?.asString())
	}
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun TimeRangeDisplayRow(
	startLocalTime: LocalTime,
	endLocalTime: LocalTime,
	is24Hour: Boolean,
	hasError: Boolean,
	onStartClick: () -> Unit,
	onEndClick: () -> Unit,
	sharedTransitionScope: SharedTransitionScope? = null,
	animatedVisibilityScope: AnimatedVisibilityScope? = null,
	alarmId: Int? = null,
	boundsTransform: BoundsTransform = AlarmTimeBoundsTransform,
) {
	val density = LocalDensity.current
	val containerSize = LocalWindowInfo.current.containerSize
	val isCompactWidth = with(density) { containerSize.width.toDp() } < COMPACT_WIDTH_THRESHOLD
	val sharedPrefix = alarmId?.takeIf { sharedTransitionScope != null && animatedVisibilityScope != null }
	val startBounds = Modifier.alarmTimeSharedBounds(sharedPrefix?.let { "start_time_$it" }, sharedTransitionScope, animatedVisibilityScope, boundsTransform)
	val arrowBounds = Modifier.alarmTimeSharedBounds(sharedPrefix?.let { "arrow_$it" }, sharedTransitionScope, animatedVisibilityScope, boundsTransform)
	val endBounds = Modifier.alarmTimeSharedBounds(sharedPrefix?.let { "end_time_$it" }, sharedTransitionScope, animatedVisibilityScope, boundsTransform)

	Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
		TimeSlotButton(
			localTime = startLocalTime,
			is24Hour = is24Hour,
			isCompactWidth = isCompactWidth,
			hasError = hasError,
			arrangement = Arrangement.Start,
			onClick = onStartClick,
			modifier = Modifier.weight(1f),
			sharedBoundsModifier = startBounds,
		)
		Icon(
			imageVector = Icons.AutoMirrored.Filled.ArrowForward,
			contentDescription = null,
			tint = colorScheme.onBackground,
			modifier = arrowBounds.size(32.dp),
		)
		TimeSlotButton(
			localTime = endLocalTime,
			is24Hour = is24Hour,
			isCompactWidth = isCompactWidth,
			hasError = hasError,
			arrangement = Arrangement.End,
			onClick = onEndClick,
			modifier = Modifier.weight(1f),
			sharedBoundsModifier = endBounds,
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TimeRowErrorBanner(errorMessage: String?) {
	val spatialIntSizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
	val effectsFloatSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
	Spacer(modifier = Modifier.padding(3.dp))
	AnimatedVisibility(
		visible = errorMessage != null,
		enter = expandVertically(spatialIntSizeSpec) + fadeIn(effectsFloatSpec),
		exit = shrinkVertically(spatialIntSizeSpec) + fadeOut(effectsFloatSpec),
	) {
		Text(
			text = errorMessage.orEmpty(),
			style = typography.labelMedium,
			textAlign = TextAlign.Start,
			modifier = Modifier.padding(top = 5.dp),
			color = colorScheme.error,
		)
	}
}

@Composable
private fun TimeSlotButton(
	localTime: LocalTime,
	is24Hour: Boolean,
	isCompactWidth: Boolean,
	hasError: Boolean,
	arrangement: Arrangement.Horizontal,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	sharedBoundsModifier: Modifier = Modifier,
) {
	val locale = LocalLocale.current.platformLocale
	val clockPattern = if (is24Hour) "HH:mm" else "h:mm "
	val clockFormatter = remember(locale, clockPattern) { DateTimeFormatter.ofPattern(clockPattern, locale) }
	val amPmFormatter = remember(locale) { DateTimeFormatter.ofPattern("a", locale) }
	val clockText = remember(localTime, clockFormatter) { localTime.format(clockFormatter) }
	val amPmText = remember(localTime, amPmFormatter) { localTime.format(amPmFormatter) }
	val timeStyle = (if (isCompactWidth) typography.displaySmall else typography.displayMedium)
		.copy(fontWeight = FontWeight.Black)
	val amPmStyle = typography.titleSmall.copy(fontWeight = FontWeight.Bold)
	val timeColor = if (hasError) colorScheme.error else colorScheme.onBackground

	Row(
		verticalAlignment = Alignment.Bottom,
		modifier = modifier.clickable(onClick = onClick),
		horizontalArrangement = arrangement,
	) {
		Row(verticalAlignment = Alignment.Bottom, modifier = sharedBoundsModifier) {
			Text(
				text = clockText,
				style = timeStyle,
				color = timeColor,
				maxLines = 1,
				softWrap = false,
				modifier = Modifier.alignByBaseline(),
			)
			if (!is24Hour) {
				Text(
					text = amPmText,
					style = amPmStyle,
					color = timeColor,
					maxLines = 1,
					softWrap = false,
					modifier = Modifier.alignByBaseline(),
				)
			}
		}
	}
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.alarmTimeSharedBounds(
	sharedKey: String?,
	sharedTransitionScope: SharedTransitionScope?,
	animatedVisibilityScope: AnimatedVisibilityScope?,
	boundsTransform: BoundsTransform = AlarmTimeBoundsTransform,
): Modifier {
	if (sharedKey == null || sharedTransitionScope == null || animatedVisibilityScope == null) {
		return this
	}
	return with(sharedTransitionScope) {
		this@alarmTimeSharedBounds.sharedBounds(
			sharedContentState = rememberSharedContentState(key = sharedKey),
			animatedVisibilityScope = animatedVisibilityScope,
			enter = AlarmTimeEnterTransition,
			exit = AlarmTimeExitTransition,
			boundsTransform = boundsTransform,
			resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
			zIndexInOverlay = AlarmTimeZIndex,
		)
	}
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlarmTimePickerDialog(
	target: PickerTarget,
	startLocalTime: LocalTime,
	endLocalTime: LocalTime,
	is24Hour: Boolean,
	onDismiss: () -> Unit,
	onConfirm: (hour: Int, minute: Int) -> Unit,
) {
	val isEnd = target == PickerTarget.End
	val initialTime = if (isEnd) endLocalTime else startLocalTime
	val locale = LocalLocale.current.platformLocale
	val fullTimeFormatter = remember(locale, is24Hour) {
		DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale)
	}
	val startFormatted = remember(startLocalTime, fullTimeFormatter) { startLocalTime.format(fullTimeFormatter) }
	val title = stringResource(if (isEnd) R.string.alarm_picker_select_end_time else R.string.alarm_picker_select_start_time)
	val invalidErrorMessage = if (isEnd) stringResource(R.string.alarm_error_fix_alarm_time, startFormatted) else null
	val timePickerState = rememberTimePickerState(initialHour = initialTime.hour, initialMinute = initialTime.minute, is24Hour = is24Hour)
	val isCandidateInvalid = isEnd && !LocalTime.of(timePickerState.hour, timePickerState.minute).isAfter(startLocalTime)

	TimePickerDialog(
		onDismissRequest = onDismiss,
		shape = RoundedCornerShape(32.dp),
		containerColor = colorScheme.surfaceContainerHigh,
		confirmButton = {
			DialogConfirmButton(enabled = !isCandidateInvalid, onClick = { onConfirm(timePickerState.hour, timePickerState.minute) })
		},
		dismissButton = {
			FilledTonalButton(
				onClick = onDismiss,
				shapes = ButtonDefaults.shapesFor(DIALOG_BUTTON_HEIGHT),
				contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
			) {
				Text(text = stringResource(R.string.alarm_picker_cancel), style = typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
			}
		},
		title = { AlarmTimePickerTitle(title = title, invalidErrorMessage = invalidErrorMessage, isInvalid = isCandidateInvalid) },
	) {
		TimePickerHapticEffect(hour = timePickerState.hour, minute = timePickerState.minute, isCandidateInvalid = isCandidateInvalid)
		TimePicker(
			state = timePickerState,
			colors = TimePickerDefaults.colors(
				periodSelectorContainerColor = colorScheme.surfaceContainerHighest,
			),
		)
	}
}

@Composable
private fun TimePickerHapticEffect(hour: Int, minute: Int, isCandidateInvalid: Boolean) {
	val view = LocalView.current
	var isFirstRun by remember { mutableStateOf(true) }
	LaunchedEffect(hour, minute) {
		if (isFirstRun) {
			isFirstRun = false
		} else {
			val feedback = if (isCandidateInvalid) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.CLOCK_TICK
			view.performHapticFeedback(feedback)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DialogConfirmButton(enabled: Boolean, onClick: () -> Unit) {
	Button(
		onClick = onClick,
		enabled = enabled,
		shapes = ButtonDefaults.shapesFor(DIALOG_BUTTON_HEIGHT),
		contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
	) {
		Text(
			text = stringResource(R.string.alarm_picker_ok),
			style = typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlarmTimePickerTitle(
	title: String,
	invalidErrorMessage: String?,
	isInvalid: Boolean,
) {
	val density = LocalDensity.current
	val containerSize = LocalWindowInfo.current.containerSize
	val screenHeightDp = with(density) { containerSize.height.toDp() }
	val titleSpacing = (screenHeightDp * TITLE_SPACING_RATIO).coerceIn(minimumValue = 12.dp, maximumValue = 28.dp)
	val spatialIntSizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
	val effectsFloatSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
	Column {
		Text(
			text = title,
			style = typography.titleMedium,
			color = colorScheme.onSurfaceVariant,
			maxLines = 1,
			softWrap = false,
		)
		if (invalidErrorMessage != null) {
			AnimatedVisibility(
				visible = isInvalid,
				enter = expandVertically(spatialIntSizeSpec) + fadeIn(effectsFloatSpec),
				exit = shrinkVertically(spatialIntSizeSpec) + fadeOut(effectsFloatSpec),
			) {
				Text(
					text = invalidErrorMessage,
					style = typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
					color = colorScheme.error,
					modifier = Modifier.padding(top = 6.dp),
				)
			}
		}
		Spacer(modifier = Modifier.height(titleSpacing))
	}
}
