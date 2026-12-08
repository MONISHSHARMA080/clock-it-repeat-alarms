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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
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

	val density = LocalDensity.current
	val containerSize = LocalWindowInfo.current.containerSize
	val screenHeightDp = with(density) { containerSize.height.toDp() }
	val screenWidthDp = with(density) { containerSize.width.toDp() }
	val titleSpacing = (screenHeightDp * 0.03f).coerceIn(12.dp, 28.dp)

	var activeDialog by remember { mutableStateOf<PickerTarget?>(null) }
	activeDialog?.let { target ->
		AlarmTimePickerDialog(
			target = target,
			startLocalTime = startLocalTime,
			endLocalTime = endLocalTime,
			onDismiss = { activeDialog = null },
			onConfirm = { hour, minute ->
				if (target == PickerTarget.End) onEndTimeChange(hour, minute) else onStartTimeChange(hour, minute)
				activeDialog = null
			},
			is24Hour = is24Hour,
			titleSpacing = titleSpacing,
		)
	}

	val validationError = uiState.validationResult as? AlarmDataValidationResult.TimeIntervalError
	val timeStyle = (if (screenWidthDp < 380.dp) typography.displaySmall else typography.displayMedium)
		.copy(fontWeight = FontWeight.Black)
	val timeColor = if (validationError != null) colorScheme.error else colorScheme.onBackground
	val sharedPrefix = alarmId?.takeIf { sharedTransitionScope != null && animatedVisibilityScope != null }

	Column(modifier = modifier.fillMaxWidth()) {
		Row(
			modifier = Modifier.fillMaxWidth(),
			verticalAlignment = Alignment.CenterVertically,
		) {
			TimeSlotButton(
				localTime = startLocalTime,
				timeStyle = timeStyle,
				color = timeColor,
				arrangement = Arrangement.Start,
				onClick = { activeDialog = PickerTarget.Start },
				modifier = Modifier.weight(1f),
				is24Hour = is24Hour,
				sharedBoundsModifier = Modifier.alarmTimeSharedBounds(
					sharedKey = sharedPrefix?.let { "start_time_$it" },
					sharedTransitionScope = sharedTransitionScope,
					animatedVisibilityScope = animatedVisibilityScope,
					boundsTransform = boundsTransform,
				),
			)
			Icon(
				imageVector = Icons.AutoMirrored.Filled.ArrowForward,
				contentDescription = null,
				tint = colorScheme.onBackground,
				modifier = Modifier
					.alarmTimeSharedBounds(
						sharedKey = sharedPrefix?.let { "arrow_$it" },
						sharedTransitionScope = sharedTransitionScope,
						animatedVisibilityScope = animatedVisibilityScope,
						boundsTransform = boundsTransform,
					)
					.size(32.dp),
			)
			TimeSlotButton(
				localTime = endLocalTime,
				timeStyle = timeStyle,
				color = timeColor,
				arrangement = Arrangement.End,
				onClick = { activeDialog = PickerTarget.End },
				modifier = Modifier.weight(1f),
				is24Hour = is24Hour,
				sharedBoundsModifier = Modifier.alarmTimeSharedBounds(
					sharedKey = sharedPrefix?.let { "end_time_$it" },
					sharedTransitionScope = sharedTransitionScope,
					animatedVisibilityScope = animatedVisibilityScope,
					boundsTransform = boundsTransform,
				),
			)
		}
		TimeRowErrorBanner(errorMessage = validationError?.errorMessageToDisplayToUser?.asString())
	}
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.alarmTimeSharedBounds(
	sharedKey: String?,
	sharedTransitionScope: SharedTransitionScope?,
	animatedVisibilityScope: AnimatedVisibilityScope?,
	boundsTransform: BoundsTransform,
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
	timeStyle: TextStyle,
	color: Color,
	arrangement: Arrangement.Horizontal,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	is24Hour: Boolean = false,
	sharedBoundsModifier: Modifier = Modifier,
) {
	val locale = LocalLocale.current.platformLocale
	val clockFormatter = remember(locale, is24Hour) {
		DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm ", locale)
	}
	val amPmFormatter = remember(locale) { DateTimeFormatter.ofPattern("a", locale) }
	val clockText = remember(localTime, clockFormatter) { localTime.format(clockFormatter) }
	val amPmText = remember(localTime, amPmFormatter, is24Hour) {
		if (is24Hour) "" else localTime.format(amPmFormatter)
	}
	val amPmStyle = typography.titleSmall.copy(fontWeight = FontWeight.Bold)
	Row(
		verticalAlignment = Alignment.Bottom,
		modifier = modifier.clickable(onClick = onClick),
		horizontalArrangement = arrangement,
	) {
		Row(verticalAlignment = Alignment.Bottom, modifier = sharedBoundsModifier) {
			Text(
				text = clockText,
				style = timeStyle,
				color = color,
				maxLines = 1,
				softWrap = false,
				modifier = Modifier.alignByBaseline(),
			)
			if (!is24Hour) {
				Text(
					text = amPmText,
					style = amPmStyle,
					color = color,
					maxLines = 1,
					softWrap = false,
					modifier = Modifier.alignByBaseline(),
				)
			}
		}
	}
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlarmTimePickerDialog(
	target: PickerTarget,
	startLocalTime: LocalTime,
	endLocalTime: LocalTime,
	onDismiss: () -> Unit,
	onConfirm: (hour: Int, minute: Int) -> Unit,
	is24Hour: Boolean = false,
	titleSpacing: Dp = 16.dp,
) {
	val isEnd = target == PickerTarget.End
	val initialTime = if (isEnd) endLocalTime else startLocalTime
	val timePickerState = rememberTimePickerState(
		initialHour = initialTime.hour,
		initialMinute = initialTime.minute,
		is24Hour = is24Hour,
	)
	val isCandidateInvalid = isEnd && !LocalTime.of(timePickerState.hour, timePickerState.minute).isAfter(startLocalTime)
	val locale = LocalLocale.current.platformLocale
	val fullTimeFormatter = remember(locale, is24Hour) {
		DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale)
	}
	val startFormatted = remember(startLocalTime, fullTimeFormatter) { startLocalTime.format(fullTimeFormatter) }

	val view = LocalView.current
	var isFirstRun by remember { mutableStateOf(true) }
	LaunchedEffect(timePickerState.hour, timePickerState.minute) {
		if (isFirstRun) {
			isFirstRun = false
		} else {
			view.performHapticFeedback(
				if (isCandidateInvalid) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.CLOCK_TICK,
			)
		}
	}

	TimePickerDialog(
		onDismissRequest = onDismiss,
		shape = RoundedCornerShape(32.dp),
		containerColor = colorScheme.surfaceContainerHigh,
		confirmButton = {
			Button(
				onClick = { onConfirm(timePickerState.hour, timePickerState.minute) },
				enabled = !isCandidateInvalid,
				shapes = ButtonDefaults.shapes(),
				contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
			) {
				Text(
					text = stringResource(R.string.alarm_picker_ok),
					style = typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
				)
			}
		},
		dismissButton = {
			FilledTonalButton(
				onClick = onDismiss,
				shapes = ButtonDefaults.shapes(),
				contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
			) {
				Text(
					text = stringResource(R.string.alarm_picker_cancel),
					style = typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
				)
			}
		},
		title = {
			AlarmTimePickerTitle(
				title = stringResource(
					if (isEnd) R.string.alarm_picker_select_end_time else R.string.alarm_picker_select_start_time,
				),
				titleSpacing = titleSpacing,
				invalidErrorMessage = if (isEnd) stringResource(R.string.alarm_error_fix_alarm_time, startFormatted) else null,
				isInvalid = isCandidateInvalid,
			)
		},
	) {
		TimePicker(state = timePickerState)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlarmTimePickerTitle(
	title: String,
	titleSpacing: Dp,
	invalidErrorMessage: String?,
	isInvalid: Boolean,
) {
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
