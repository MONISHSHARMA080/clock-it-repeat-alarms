package com.coolApps.MultipleAlarmClock.presentation.picker

import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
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
	onDisabledTimeSelected: () -> Unit,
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
		ActiveTimePickerDialog(
			state = TimeRowModels.ActivePickerState(
				target = target,
				startLocalTime = startLocalTime,
				endLocalTime = endLocalTime,
				is24Hour = is24Hour,
				titleSpacing = titleSpacing,
				fullTimeFormatter = fullTimeFormatter,
			),
			onDisabledTimeSelect = onDisabledTimeSelected,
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

	@Immutable
	data class DialogConfig(
		val title: String,
		val initialTime: LocalTime,
		val is24Hour: Boolean,
		val titleSpacing: Dp,
		val minTime: LocalTime?,
		val invalidErrorMessage: String?,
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
	val sharedTransitionScope = transitionConfig.sharedTransitionScope
	val animatedVisibilityScope = transitionConfig.animatedVisibilityScope
	Icon(
		imageVector = Icons.AutoMirrored.Filled.ArrowForward,
		contentDescription = null,
		tint = colorScheme.onBackground,
		modifier = Modifier
			.then(
				if (sharedKey != null && sharedTransitionScope != null && animatedVisibilityScope != null) {
					with(sharedTransitionScope) {
						Modifier.sharedBounds(
							sharedContentState = rememberSharedContentState(key = sharedKey),
							animatedVisibilityScope = animatedVisibilityScope,
							enter = AlarmTimeEnterTransition,
							exit = AlarmTimeExitTransition,
							boundsTransform = transitionConfig.boundsTransform,
							resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
							zIndexInOverlay = AlarmTimeZIndex,
						)
					}
				} else {
					Modifier
				},
			)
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

@Composable
private fun ActiveTimePickerDialog(
	state: TimeRowModels.ActivePickerState,
	onDisabledTimeSelect: () -> Unit,
	onDismiss: () -> Unit,
	onConfirm: (hour: Int, minute: Int) -> Unit,
) {
	val isEnd = state.target == TimeRowModels.PickerTarget.End
	val startFormatted = remember(state.startLocalTime, state.fullTimeFormatter) {
		state.startLocalTime.format(state.fullTimeFormatter)
	}
	val minTime = if (isEnd) {
		state.startLocalTime.takeIf { it.hour == 23 && it.minute == 59 } ?: state.startLocalTime.plusMinutes(1)
	} else {
		null
	}
	AlarmTimePickerDialog(
		config = TimeRowModels.DialogConfig(
			title = stringResource(
				if (isEnd) R.string.alarm_picker_select_end_time else R.string.alarm_picker_select_start_time,
			),
			initialTime = if (isEnd) state.endLocalTime else state.startLocalTime,
			is24Hour = state.is24Hour,
			titleSpacing = state.titleSpacing,
			minTime = minTime,
			invalidErrorMessage = if (isEnd) {
				stringResource(R.string.alarm_error_fix_alarm_time, startFormatted)
			} else {
				null
			},
		),
		isTimeInvalid = { hour, minute -> isEnd && !LocalTime.of(hour, minute).isAfter(state.startLocalTime) },
		onDisabledTimeSelect = if (isEnd) onDisabledTimeSelect else null,
		onDismiss = onDismiss,
		onConfirm = onConfirm,
	)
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
	val sharedTransitionScope = transitionConfig.sharedTransitionScope
	val animatedVisibilityScope = transitionConfig.animatedVisibilityScope
	Row(
		verticalAlignment = Alignment.Bottom,
		modifier = modifier.clickable(onClick = onClick),
		horizontalArrangement = arrangement,
	) {
		Row(
			verticalAlignment = Alignment.Bottom,
			modifier = Modifier.then(
				if (sharedKey != null && sharedTransitionScope != null && animatedVisibilityScope != null) {
					with(sharedTransitionScope) {
						Modifier.sharedBounds(
							sharedContentState = rememberSharedContentState(key = sharedKey),
							animatedVisibilityScope = animatedVisibilityScope,
							enter = AlarmTimeEnterTransition,
							exit = AlarmTimeExitTransition,
							boundsTransform = transitionConfig.boundsTransform,
							resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
							zIndexInOverlay = AlarmTimeZIndex,
						)
					}
				} else {
					Modifier
				},
			),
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlarmTimePickerDialog(
	config: TimeRowModels.DialogConfig,
	isTimeInvalid: (hour: Int, minute: Int) -> Boolean,
	onDisabledTimeSelect: (() -> Unit)?,
	onDismiss: () -> Unit,
	onConfirm: (hour: Int, minute: Int) -> Unit,
) {
	val timePickerState = rememberTimePickerState(
		initialHour = config.initialTime.hour,
		initialMinute = config.initialTime.minute,
		is24Hour = config.is24Hour,
	)
	val isCandidateInvalid = isTimeInvalid(timePickerState.hour, timePickerState.minute)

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
		dismissButton = { DialogDismissButton(onClick = onDismiss) },
		title = {
			AlarmTimePickerTitle(
				title = config.title,
				titleSpacing = config.titleSpacing,
				invalidErrorMessage = config.invalidErrorMessage,
				isInvalid = isCandidateInvalid,
			)
		},
	) {
		val view = LocalView.current
		var isFirstRun by remember { mutableStateOf(true) }
		LaunchedEffect(timePickerState.hour, timePickerState.minute) {
			if (isFirstRun) {
				isFirstRun = false
			} else {
				view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
			}
		}
		TimePicker(
			state = timePickerState,
			minHour = config.minTime?.hour,
			minMinute = config.minTime?.minute,
			onDisabledTimeSelected = onDisabledTimeSelect,
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DialogConfirmButton(enabled: Boolean, onClick: () -> Unit) {
	val interaction = remember { MutableInteractionSource() }
	val isPressed by interaction.collectIsPressedAsState()
	val corner by animateDpAsState(
		targetValue = if (isPressed) 12.dp else 20.dp,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "time_picker_confirm_corner",
	)
	Button(
		onClick = onClick,
		enabled = enabled,
		interactionSource = interaction,
		shape = RoundedCornerShape(corner),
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
private fun DialogDismissButton(onClick: () -> Unit) {
	val interaction = remember { MutableInteractionSource() }
	val isPressed by interaction.collectIsPressedAsState()
	val corner by animateDpAsState(
		targetValue = if (isPressed) 12.dp else 20.dp,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "time_picker_dismiss_corner",
	)
	FilledTonalButton(
		onClick = onClick,
		interactionSource = interaction,
		shape = RoundedCornerShape(corner),
		contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
	) {
		Text(
			text = stringResource(R.string.alarm_picker_cancel),
			style = typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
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
