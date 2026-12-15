package com.coolApps.MultipleAlarmClock.presentation.picker

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.ads.BannerAdEvent
import com.coolApps.MultipleAlarmClock.data.ads.BannerPlacement
import com.coolApps.MultipleAlarmClock.presentation.ads.ExpressiveBannerAdCard
import com.coolApps.MultipleAlarmClock.data.local.AlarmDataValidationResult
import com.coolApps.MultipleAlarmClock.domain.mission.HuntItem
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType
import com.coolApps.MultipleAlarmClock.domain.mission.forMission
import com.coolApps.MultipleAlarmClock.presentation.mission.displayLabel
import com.coolApps.MultipleAlarmClock.presentation.picker.missions.AlarmMission
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val MAX_FREQUENCY_MINUTES = 720L
private const val MIN_RING_DURATION_MINUTES = 1L
private const val MAX_RING_DURATION_MINUTES = 30L

private val CardCornerRadius = 28.dp
private val InitialScrollOffset = 62.dp

private val SegmentedTopShape = RoundedCornerShape(
	topStart = 24.dp,
	topEnd = 24.dp,
	bottomStart = 6.dp,
	bottomEnd = 6.dp,
)

private val SegmentedMiddleShape = RoundedCornerShape(6.dp)

private val SegmentedBottomShape = RoundedCornerShape(
	topStart = 6.dp,
	topEnd = 6.dp,
	bottomStart = 24.dp,
	bottomEnd = 24.dp,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsCard(
	uiState: AlarmPickerUiState,
	selectedSoundName: String,
	onEvent: (AlarmPickerEvent) -> Unit,
	modifier: Modifier = Modifier,
	animateScroll: Boolean = true,
	shouldShowBannerAd: Boolean = false,
	onBannerEvent: (BannerPlacement, BannerAdEvent) -> Unit = { _, _ -> },
) {
	val locale = LocalLocale.current.platformLocale
	val zoneId = ZoneId.systemDefault()
	val dateFormatter = remember(locale) { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", locale) }
	val formattedDate = remember(uiState.alarmData.startTime, dateFormatter, zoneId) {
		Instant.ofEpochMilli(uiState.alarmData.startTime).atZone(zoneId).format(dateFormatter)
	}
	val density = LocalDensity.current
	val initialScroll = remember(animateScroll) {
		if (animateScroll) with(density) { InitialScrollOffset.toPx().toInt() } else 0
	}
	val scrollState = rememberScrollState(initial = initialScroll)
	val scrollSpec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()

	LaunchedEffect(animateScroll) {
		if (animateScroll && scrollState.value > 0) {
			scrollState.animateScrollTo(value = 0, animationSpec = scrollSpec)
		}
	}

	Surface(
		shape = RoundedCornerShape(CardCornerRadius),
		color = colorScheme.surfaceContainerLow,
		modifier = modifier.fillMaxWidth(),
	) {
		SettingsCardRows(
			uiState = uiState,
			selectedSoundName = selectedSoundName,
			formattedDate = formattedDate,
			scrollState = scrollState,
			onEvent = onEvent,
			shouldShowBannerAd = shouldShowBannerAd,
			onBannerEvent = onBannerEvent,
		)
	}
}

@Composable
private fun SettingsCardRows(
	uiState: AlarmPickerUiState,
	selectedSoundName: String,
	formattedDate: String,
	scrollState: ScrollState,
	onEvent: (AlarmPickerEvent) -> Unit,
	modifier: Modifier = Modifier,
	shouldShowBannerAd: Boolean = false,
	onBannerEvent: (BannerPlacement, BannerAdEvent) -> Unit = { _, _ -> },
) {
	Column(
		modifier = modifier
			.fillMaxWidth()
			.imePadding()
			.verticalScroll(scrollState)
			.padding(4.dp),
		verticalArrangement = Arrangement.spacedBy(4.dp),
	) {
		SegmentedSettingRow(shape = SegmentedTopShape) {
			RepeatDaysRow(
				selectedDays = uiState.alarmData.repeatDays?.toSet().orEmpty(),
				onDayToggle = { day -> onEvent(AlarmPickerEvent.RepeatDayClicked(day)) },
			)
		}
		SegmentedSettingRow(shape = SegmentedMiddleShape) { FrequencyRow(uiState = uiState, onEvent = onEvent) }
		SegmentedSettingRow(shape = SegmentedMiddleShape) {
			SettingRow(
				icon = Icons.Rounded.CalendarMonth,
				title = stringResource(R.string.alarm_picker_date),
				value = formattedDate,
				onClick = { onEvent(AlarmPickerEvent.ShowCalendar) },
			)
		}
		SegmentedSettingRow(shape = SegmentedMiddleShape) {
			SoundRow(selectedSoundName = selectedSoundName, onClick = { onEvent(AlarmPickerEvent.NavigateToSoundList) })
		}
		SegmentedSettingRow(shape = SegmentedMiddleShape) {
			MissionRow(
				mission = uiState.alarmData.mission,
				itemHuntTarget = uiState.alarmData.itemHuntTarget,
				onClick = { onEvent(AlarmPickerEvent.NavigateToMissionList) },
			)
		}
		SegmentedSettingRow(shape = SegmentedMiddleShape) {
			MessageRow(
				icon = Icons.AutoMirrored.Rounded.Message,
				title = stringResource(R.string.alarm_picker_message),
				value = uiState.alarmData.message,
				onValueChange = { message -> onEvent(AlarmPickerEvent.MessageChanged(message)) },
			)
		}
		AlarmVolumeRow(
			volume = uiState.alarmData.alarmVolume,
			shape = SegmentedMiddleShape,
			onVolumeChange = { volume -> onEvent(AlarmPickerEvent.AlarmVolumeChanged(volume)) },
			onUseSystemVolume = { onEvent(AlarmPickerEvent.AlarmVolumeChanged(null)) },
		)
		Column(modifier = Modifier.fillMaxWidth()) {
			SegmentedSettingRow(shape = SegmentedBottomShape) { AutoStopRow(uiState = uiState, onEvent = onEvent) }
			if (shouldShowBannerAd) {
				ExpressiveBannerAdCard(placement = BannerPlacement.ALARM_PICKER, onBannerEvent = onBannerEvent, shape = RoundedCornerShape(24.dp), containerColor = colorScheme.surfaceContainer, outerPadding = PaddingValues(top = 8.dp))
			}
		}
	}
}

@Composable
internal fun SegmentedSettingRow(
	shape: Shape,
	modifier: Modifier = Modifier,
	content: @Composable () -> Unit,
) {
	Surface(
		shape = shape,
		color = colorScheme.surfaceContainer,
		contentColor = colorScheme.onSurface,
		modifier = modifier.fillMaxWidth(),
		content = content,
	)
}

@Composable
internal fun ExpressiveSettingIconBadge(
	icon: ImageVector,
	modifier: Modifier = Modifier,
	contentColor: Color = colorScheme.onSurface,
) {
	Box(
		modifier = modifier.size(36.dp),
		contentAlignment = Alignment.Center,
	) {
		Icon(
			imageVector = icon,
			contentDescription = null,
			tint = contentColor,
			modifier = Modifier.size(20.dp),
		)
	}
}

@Composable
private fun FrequencyRow(
	uiState: AlarmPickerUiState,
	onEvent: (AlarmPickerEvent) -> Unit,
	modifier: Modifier = Modifier,
) {
	Column(modifier = modifier.fillMaxWidth()) {
		MinuteStepperRow(
			icon = Icons.Rounded.Timer,
			title = stringResource(R.string.alarm_picker_repeat_every),
			value = uiState.alarmData.frequencyInMin,
			onValueChange = { newValue ->
				if (newValue in 0..<MAX_FREQUENCY_MINUTES) {
					onEvent(AlarmPickerEvent.FrequencyChanged(newValue))
				}
			},
			hasError = uiState.validationResult is AlarmDataValidationResult.Frequency,
		)
		IntervalPresetChips(
			selectedMinutes = uiState.alarmData.frequencyInMin,
			onSelectMinutes = { preset -> onEvent(AlarmPickerEvent.FrequencyChanged(preset)) },
		)
	}
}

@Composable
private fun SoundRow(
	selectedSoundName: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	SettingRow(
		icon = Icons.Rounded.Notifications,
		title = stringResource(R.string.alarm_picker_sound),
		value = selectedSoundName,
		onClick = onClick,
		modifier = modifier,
	)
}

@Composable
private fun MissionRow(
	mission: MissionType?,
	itemHuntTarget: HuntItem?,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val selectedMissionRes = mission
		?.let(AlarmMission::fromType)
		?.titleRes
		?: R.string.alarm_picker_missions_none
	val missionLabel = stringResource(selectedMissionRes)
	val resolvedTarget = itemHuntTarget.forMission(mission)
	val missionValue = if (resolvedTarget != null) {
		stringResource(
			R.string.alarm_picker_mission_with_target,
			missionLabel,
			resolvedTarget.displayLabel(),
		)
	} else {
		missionLabel
	}
	SettingRow(
		icon = Icons.Rounded.Flag,
		title = stringResource(R.string.alarm_picker_missions),
		value = missionValue,
		onClick = onClick,
		modifier = modifier,
	)
}

@Composable
private fun AutoStopRow(
	uiState: AlarmPickerUiState,
	onEvent: (AlarmPickerEvent) -> Unit,
	modifier: Modifier = Modifier,
) {
	MinuteStepperRow(
		icon = Icons.Rounded.Schedule,
		title = stringResource(R.string.alarm_picker_auto_stop_after),
		value = uiState.alarmData.ringDurationInMin,
		onValueChange = { newValue ->
			if (newValue in 0..MAX_RING_DURATION_MINUTES) {
				onEvent(AlarmPickerEvent.RingDurationChanged(newValue))
			}
		},
		modifier = modifier,
		hasError = uiState.validationResult is AlarmDataValidationResult.RingDuration,
		minValue = MIN_RING_DURATION_MINUTES,
		maxValue = MAX_RING_DURATION_MINUTES,
		emphasized = false,
	)
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingRow(
	icon: ImageVector,
	title: String,
	value: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	Row(
		modifier = modifier
			.fillMaxWidth()
			.clickable(onClick = onClick)
			.padding(horizontal = 16.dp, vertical = 14.dp)
			.animateContentSize(
				animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
			),
		verticalAlignment = Alignment.CenterVertically,
	) {
		ExpressiveSettingIconBadge(icon = icon)
		Spacer(modifier = Modifier.width(14.dp))
		FlowRow(
			modifier = Modifier.weight(1f),
			horizontalArrangement = Arrangement.SpaceBetween,
			verticalArrangement = Arrangement.spacedBy(8.dp),
			itemVerticalAlignment = Alignment.CenterVertically,
		) {
			Text(
				text = title,
				color = colorScheme.onSurface,
				style = typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
				modifier = Modifier.padding(end = 12.dp),
			)
			Surface(
				shape = RoundedCornerShape(12.dp),
				color = colorScheme.surfaceContainerHighest,
			) {
				Text(
					text = value,
					color = colorScheme.onSurfaceVariant,
					style = typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
					modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
				)
			}
		}
	}
}
