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
import androidx.compose.runtime.Immutable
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

private val DIALOG_BUTTON_HEIGHT = 40.dp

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
	val locale = LocalLocale.current.platformLocale
	val fullTimeFormatter = remember(locale, is24Hour) {
		DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale)
	}

	var activeDialog by remember { mutableStateOf<TimeRowModels.PickerTarget?>(null) }
	activeDialog?.let { target ->
		AlarmTimePickerDialog(
			state = TimeRowModels.ActivePickerState(
				target = target,
				startLocalTime = startLocalTime,
				endLocalTime = endLocalTime,
				is24Hour = is24Hour,
				titleSpacing = titleSpacing,
				fullTimeFormatter = fullTimeFormatter,
			),
			onDismiss = { activeDialog = null },
			onConfirm = { hour, minute ->
				if (target == TimeRowModels.PickerTarget.End) onEndTimeChange(hour, minute) else onStartTimeChange(hour, minute)
				activeDialog = null
			},
		)
	}

	val validationError = uiState.validationResult as? AlarmDataValidationResult.TimeIntervalError
	val transitionConfig = TimeRowModels.SharedTransitionConfig(
		alarmId = alarmId,
		sharedTransitionScope = sharedTransitionScope,
		animatedVisibilityScope = animatedVisibilityScope,
		boundsTransform = boundsTransform,
	)
	Column(modifier = modifier.fillMaxWidth()) {
		TimeRangeDisplayRow(
			state = TimeRowModels.DisplayState(
				startLocalTime = startLocalTime,
				endLocalTime = endLocalTime,
				is24Hour = is24Hour,
				isCompactWidth = screenWidthDp < 380.dp,
				hasError = validationError != null,
			),
			transitionConfig = transitionConfig,
			onStartClick = { activeDialog = TimeRowModels.PickerTarget.Start },
			onEndClick = { activeDialog = TimeRowModels.PickerTarget.End },
		)
		TimeRowErrorBanner(errorMessage = validationError?.errorMessageToDisplayToUser?.asString())
	}
}

private object TimeRowModels {
	enum class PickerTarget { Start, End }

	@OptIn(ExperimentalSharedTransitionApi::class)
	@Immutable
	data class SharedTransitionConfig(
		val alarmId: Int?,
		val sharedTransitionScope: SharedTransitionScope?,
		val animatedVisibilityScope: AnimatedVisibilityScope?,
		val boundsTransform: BoundsTransform,
	) {
		val sharedPrefix: Int?
			get() = alarmId?.takeIf { sharedTransitionScope != null && animatedVisibilityScope != null }
	}

	@Immutable
	data class DisplayState(
		val startLocalTime: LocalTime,
		val endLocalTime: LocalTime,
		val is24Hour: Boolean,
		val isCompactWidth: Boolean,
		val hasError: Boolean,
	)

	@Immutable
	data class SlotStyle(
		val clockFormatter: DateTimeFormatter,
		val amPmFormatter: DateTimeFormatter,
		val is24Hour: Boolean,
		val timeStyle: TextStyle,
		val amPmStyle: TextStyle,
		val color: Color,
	)

	@Immutable
	data class ActivePickerState(
		val target: PickerTarget,
		val startLocalTime: LocalTime,
		val endLocalTime: LocalTime,
		val is24Hour: Boolean,
		val titleSpacing: Dp,
		val fullTimeFormatter: DateTimeFormatter,
	)
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun TimeRangeDisplayRow(
	state: TimeRowModels.DisplayState,
	transitionConfig: TimeRowModels.SharedTransitionConfig,
	onStartClick: () -> Unit,
	onEndClick: () -> Unit,
) {
	val locale = LocalLocale.current.platformLocale
	val clockFormatter = remember(locale, state.is24Hour) {
		DateTimeFormatter.ofPattern(if (state.is24Hour) "HH:mm" else "h:mm ", locale)
	}
	val amPmFormatter = remember(locale) { DateTimeFormatter.ofPattern("a", locale) }
	val timeStyle = (if (state.isCompactWidth) typography.displaySmall else typography.displayMedium)
		.copy(fontWeight = FontWeight.Black)
	val amPmStyle = typography.titleSmall.copy(fontWeight = FontWeight.Bold)
	val timeColor = if (state.hasError) colorScheme.error else colorScheme.onBackground
	val slotStyle = TimeRowModels.SlotStyle(
		clockFormatter = clockFormatter,
		amPmFormatter = amPmFormatter,
		is24Hour = state.is24Hour,
		timeStyle = timeStyle,
		amPmStyle = amPmStyle,
		color = timeColor,
	)
	val sharedPrefix = transitionConfig.sharedPrefix

	Row(
		modifier = Modifier.fillMaxWidth(),
		verticalAlignment = Alignment.CenterVertically,
	) {
		TimeSlotButton(
			localTime = state.startLocalTime,
			slotStyle = slotStyle,
			arrangement = Arrangement.Start,
			transitionConfig = transitionConfig,
			onClick = onStartClick,
			modifier = Modifier.weight(1f),
			sharedKey = sharedPrefix?.let { "start_time_$it" },
		)
		TimeRowArrow(
			sharedKey = sharedPrefix?.let { "arrow_$it" },
			transitionConfig = transitionConfig,
		)
		TimeSlotButton(
			localTime = state.endLocalTime,
			slotStyle = slotStyle,
			arrangement = Arrangement.End,
			transitionConfig = transitionConfig,
			onClick = onEndClick,
			modifier = Modifier.weight(1f),
			sharedKey = sharedPrefix?.let { "end_time_$it" },
		)
	}
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun TimeRowArrow(
	sharedKey: String?,
	transitionConfig: TimeRowModels.SharedTransitionConfig,
) {
	Icon(
		imageVector = Icons.AutoMirrored.Filled.ArrowForward,
		contentDescription = null,
		tint = colorScheme.onBackground,
		modifier = Modifier
			.alarmTimeSharedBounds(sharedKey = sharedKey, transitionConfig = transitionConfig)
			.size(32.dp),
	)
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

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun TimeSlotButton(
	localTime: LocalTime,
	slotStyle: TimeRowModels.SlotStyle,
	arrangement: Arrangement.Horizontal,
	transitionConfig: TimeRowModels.SharedTransitionConfig,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	sharedKey: String? = null,
) {
	val clockText = remember(localTime, slotStyle.clockFormatter) { localTime.format(slotStyle.clockFormatter) }
	val amPmText = remember(localTime, slotStyle.amPmFormatter, slotStyle.is24Hour) {
		if (slotStyle.is24Hour) "" else localTime.format(slotStyle.amPmFormatter)
	}
	Row(
		verticalAlignment = Alignment.Bottom,
		modifier = modifier.clickable(onClick = onClick),
		horizontalArrangement = arrangement,
	) {
		Row(
			verticalAlignment = Alignment.Bottom,
			modifier = Modifier.alarmTimeSharedBounds(sharedKey = sharedKey, transitionConfig = transitionConfig),
		) {
			Text(
				text = clockText,
				style = slotStyle.timeStyle,
				color = slotStyle.color,
				maxLines = 1,
				softWrap = false,
				modifier = Modifier.alignByBaseline(),
			)
			if (!slotStyle.is24Hour) {
				Text(
					text = amPmText,
					style = slotStyle.amPmStyle,
					color = slotStyle.color,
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
	transitionConfig: TimeRowModels.SharedTransitionConfig,
): Modifier {
	val sharedTransitionScope = transitionConfig.sharedTransitionScope
	val animatedVisibilityScope = transitionConfig.animatedVisibilityScope
	if (sharedKey == null || sharedTransitionScope == null || animatedVisibilityScope == null) {
		return this
	}
	return with(sharedTransitionScope) {
		this@alarmTimeSharedBounds.sharedBounds(
			sharedContentState = rememberSharedContentState(key = sharedKey),
			animatedVisibilityScope = animatedVisibilityScope,
			enter = AlarmTimeEnterTransition,
			exit = AlarmTimeExitTransition,
			boundsTransform = transitionConfig.boundsTransform,
			resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
			zIndexInOverlay = AlarmTimeZIndex,
		)
	}
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlarmTimePickerDialog(
	state: TimeRowModels.ActivePickerState,
	onDismiss: () -> Unit,
	onConfirm: (hour: Int, minute: Int) -> Unit,
) {
	val isEnd = state.target == TimeRowModels.PickerTarget.End
	val initialTime = if (isEnd) state.endLocalTime else state.startLocalTime
	val startFormatted = remember(state.startLocalTime, state.fullTimeFormatter) {
		state.startLocalTime.format(state.fullTimeFormatter)
	}
	val title = stringResource(
		if (isEnd) R.string.alarm_picker_select_end_time else R.string.alarm_picker_select_start_time,
	)
	val invalidErrorMessage = if (isEnd) {
		stringResource(R.string.alarm_error_fix_alarm_time, startFormatted)
	} else {
		null
	}
	val timePickerState = rememberTimePickerState(
		initialHour = initialTime.hour,
		initialMinute = initialTime.minute,
		is24Hour = state.is24Hour,
	)
	val isCandidateInvalid = isEnd && !LocalTime.of(timePickerState.hour, timePickerState.minute).isAfter(state.startLocalTime)

	TimePickerDialog(
		onDismissRequest = onDismiss,
		shape = RoundedCornerShape(32.dp),
		containerColor = colorScheme.surfaceContainerHigh,
		confirmButton = {
			DialogConfirmButton(
				enabled = !isCandidateInvalid,
				onClick = { onConfirm(timePickerState.hour, timePickerState.minute) },
			)
		},
		dismissButton = {
			FilledTonalButton(
				onClick = onDismiss,
				shapes = ButtonDefaults.shapesFor(DIALOG_BUTTON_HEIGHT),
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
				title = title,
				titleSpacing = state.titleSpacing,
				invalidErrorMessage = invalidErrorMessage,
				isInvalid = isCandidateInvalid,
			)
		},
	) {
		TimePickerHapticEffect(hour = timePickerState.hour, minute = timePickerState.minute, isCandidateInvalid = isCandidateInvalid)
		TimePicker(state = timePickerState)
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
