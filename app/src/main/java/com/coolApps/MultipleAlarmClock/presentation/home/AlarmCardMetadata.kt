package com.coolApps.MultipleAlarmClock.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.local.RepeatDays
import com.coolApps.MultipleAlarmClock.domain.mission.HuntItem
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType
import com.coolApps.MultipleAlarmClock.presentation.mission.displayLabel
import com.coolApps.MultipleAlarmClock.presentation.picker.missions.AlarmMission
import java.time.format.TextStyle
import java.time.temporal.WeekFields

private const val DAYS_IN_WEEK = 7
private const val UNSELECTED_ACTIVE_DAY_ALPHA = 0.75f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AlarmFrequencyPill(
	frequencyInMin: Long,
	isActive: Boolean,
	modifier: Modifier = Modifier,
) {
	val pillContainerColor = if (isActive) colorScheme.surfaceContainerLowest else colorScheme.surfaceContainerHigh
	val pillContentColor = if (isActive) colorScheme.onSurface else colorScheme.onSurfaceVariant

	Surface(
		shape = CircleShape,
		color = pillContainerColor,
		contentColor = pillContentColor,
		modifier = modifier,
	) {
		Row(
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(4.dp),
			modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
		) {
			Icon(
				imageVector = Icons.Rounded.AvTimer,
				contentDescription = null,
				modifier = Modifier.size(14.dp),
			)
			Text(
				text = stringResource(R.string.home_card_every_minutes, frequencyInMin),
				style = typography.labelSmallEmphasized,
				maxLines = 1,
			)
		}
	}
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AlarmCardMetadataStrip(
	mission: MissionType?,
	itemHuntTarget: HuntItem?,
	repeatDays: RepeatDays?,
	isActive: Boolean,
	modifier: Modifier = Modifier,
) {
	FlowRow(
		modifier = modifier.fillMaxWidth(),
		horizontalArrangement = Arrangement.spacedBy(8.dp),
		verticalArrangement = Arrangement.spacedBy(6.dp),
		itemVerticalAlignment = Alignment.CenterVertically,
	) {
		mission?.let { type ->
			AlarmMissionPill(
				mission = type,
				itemHuntTarget = itemHuntTarget,
				isActive = isActive,
			)
		}
		repeatDays?.let { days ->
			AlarmRepeatDaysStrip(
				repeatDays = days,
				isActive = isActive,
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlarmMissionPill(
	mission: MissionType,
	itemHuntTarget: HuntItem?,
	isActive: Boolean,
	modifier: Modifier = Modifier,
) {
	val alarmMission = remember(mission) { AlarmMission.fromType(mission) }
	val missionTitle = stringResource(alarmMission.titleRes)
	val label = if (mission == MissionType.ITEM_HUNT && itemHuntTarget != null) {
		stringResource(R.string.alarm_picker_mission_with_target, missionTitle, itemHuntTarget.displayLabel())
	} else {
		missionTitle
	}
	val pillColor = if (isActive) colorScheme.secondaryContainer else colorScheme.surfaceContainerHigh
	val pillContentColor = if (isActive) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant

	Surface(
		shape = CircleShape,
		color = pillColor,
		contentColor = pillContentColor,
		modifier = modifier,
	) {
		Row(
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(5.dp),
			modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
		) {
			Icon(
				imageVector = mission.badgeIcon(),
				contentDescription = null,
				modifier = Modifier.size(14.dp),
			)
			Text(
				text = label,
				style = typography.labelSmallEmphasized,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
			)
		}
	}
}

@Composable
private fun AlarmRepeatDaysStrip(
	repeatDays: RepeatDays,
	isActive: Boolean,
	modifier: Modifier = Modifier,
) {
	val locale = LocalLocale.current.platformLocale
	val orderedDays = remember(locale) {
		val firstDay = WeekFields.of(locale).firstDayOfWeek
		(0 until DAYS_IN_WEEK).map { firstDay.plus(it.toLong()) }
	}
	val scheduledDaysList = remember(repeatDays, orderedDays, locale) {
		orderedDays
			.filter { repeatDays.isSet(it) }
			.joinToString(separator = ", ") { it.getDisplayName(TextStyle.FULL, locale) }
	}
	val repeatDaysDescription = stringResource(R.string.home_repeat_days_desc, scheduledDaysList)
	val selectedDayBg = if (isActive) colorScheme.primary else colorScheme.surfaceContainerHighest
	val selectedDayText = if (isActive) colorScheme.onPrimary else colorScheme.onSurface
	val unselectedDayText = if (isActive) {
		colorScheme.onPrimaryContainer.copy(alpha = UNSELECTED_ACTIVE_DAY_ALPHA)
	} else {
		colorScheme.onSurfaceVariant
	}

	Row(
		modifier = modifier.clearAndSetSemantics { contentDescription = repeatDaysDescription },
		horizontalArrangement = Arrangement.spacedBy(3.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		orderedDays.forEach { day ->
			val narrowLabel = remember(day, locale) { day.getDisplayName(TextStyle.NARROW, locale) }
			RepeatDayDot(
				label = narrowLabel,
				isScheduled = repeatDays.isSet(day),
				selectedBg = selectedDayBg,
				selectedText = selectedDayText,
				unselectedText = unselectedDayText,
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RepeatDayDot(
	label: String,
	isScheduled: Boolean,
	selectedBg: Color,
	selectedText: Color,
	unselectedText: Color,
	modifier: Modifier = Modifier,
) {
	val bgModifier = if (isScheduled) Modifier.background(color = selectedBg, shape = CircleShape) else Modifier
	Box(
		modifier = modifier
			.defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
			.then(bgModifier)
			.padding(horizontal = 4.dp),
		contentAlignment = Alignment.Center,
	) {
		Text(
			text = label,
			style = if (isScheduled) typography.labelSmallEmphasized else typography.labelSmall,
			color = if (isScheduled) selectedText else unselectedText,
		)
	}
}

private fun MissionType.badgeIcon(): ImageVector = when (this) {
	MissionType.RANDOM -> Icons.Rounded.Shuffle
	MissionType.SHAKE -> Icons.Rounded.Vibration
	MissionType.MATH -> Icons.Rounded.Calculate
	MissionType.TYPING -> Icons.Rounded.Keyboard
	MissionType.ITEM_HUNT -> Icons.Rounded.PhotoCamera
	MissionType.PUSH_UPS -> Icons.Rounded.FitnessCenter
}
