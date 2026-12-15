package com.coolApps.MultipleAlarmClock.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.local.RepeatDays
import com.coolApps.MultipleAlarmClock.presentation.picker.missions.AlarmMission
import java.time.DayOfWeek
import java.time.format.TextStyle

private const val EVERY_DAY_BITS = 127
private const val WEEKDAYS_BITS = 31
private const val WEEKENDS_BITS = 96

@Composable
internal fun AlarmCardTopMetaRow(
	alarmData: AlarmData,
	todayStartMs: Long,
	contentColor: Color,
	secondaryContentColor: Color,
	modifier: Modifier = Modifier,
) {
	val scheduleLabel = formatScheduleLabel(alarmData = alarmData, todayStartMs = todayStartMs)
	val trimmedMessage = alarmData.message.trim()

	Row(
		modifier = modifier.fillMaxWidth(),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(6.dp),
	) {
		Text(
			text = scheduleLabel,
			style = typography.labelMedium,
			color = secondaryContentColor,
			fontWeight = FontWeight.Medium,
			maxLines = 1,
			softWrap = false,
		)
		if (trimmedMessage.isNotEmpty()) {
			Text(
				text = "·",
				style = typography.labelMedium,
				color = secondaryContentColor,
			)
			Text(
				text = trimmedMessage,
				style = typography.labelMedium,
				color = contentColor.copy(alpha = 0.85f),
				fontWeight = FontWeight.SemiBold,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
				modifier = Modifier.weight(1f, fill = false),
			)
		}
	}
}

@Composable
internal fun AlarmCardCadenceRow(
	alarmData: AlarmData,
	contentColor: Color,
	secondaryContentColor: Color,
	modifier: Modifier = Modifier,
) {
	val pillBg = contentColor.copy(alpha = 0.08f)
	val missionTitleRes = alarmData.mission?.let(AlarmMission::fromType)?.titleRes

	Row(
		modifier = modifier.fillMaxWidth(),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(8.dp),
	) {
		CadenceBadge(
			icon = Icons.Rounded.Repeat,
			label = stringResource(R.string.alarm_card_every_min, alarmData.frequencyInMin),
			containerColor = pillBg,
			contentColor = secondaryContentColor,
		)
		if (missionTitleRes != null) {
			CadenceBadge(
				icon = Icons.Rounded.Flag,
				label = stringResource(missionTitleRes),
				containerColor = pillBg,
				contentColor = secondaryContentColor,
			)
		}
	}
}

@Composable
private fun CadenceBadge(
	icon: ImageVector,
	label: String,
	containerColor: Color,
	contentColor: Color,
	modifier: Modifier = Modifier,
) {
	Surface(
		modifier = modifier,
		shape = RoundedCornerShape(10.dp),
		color = containerColor,
	) {
		Row(
			modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(4.dp),
		) {
			Icon(
				imageVector = icon,
				contentDescription = null,
				tint = contentColor,
				modifier = Modifier.size(13.dp),
			)
			Text(
				text = label,
				style = typography.labelSmall,
				color = contentColor,
				fontWeight = FontWeight.SemiBold,
				maxLines = 1,
			)
		}
	}
}

@Composable
private fun formatScheduleLabel(
	alarmData: AlarmData,
	todayStartMs: Long,
): String {
	val repeatDays = alarmData.repeatDays ?: return formatRelativeDate(
		alarmStartMs = alarmData.startTime,
		todayStartMs = todayStartMs,
	)
	return formatRepeatDaysSummary(repeatDays)
}

@Composable
private fun formatRepeatDaysSummary(repeatDays: RepeatDays): String {
	val locale = LocalLocale.current.platformLocale
	return when (repeatDays.bits) {
		EVERY_DAY_BITS -> stringResource(R.string.alarm_card_repeat_daily)
		WEEKDAYS_BITS -> stringResource(R.string.alarm_card_repeat_weekdays)
		WEEKENDS_BITS -> stringResource(R.string.alarm_card_repeat_weekends)
		else -> remember(repeatDays.bits, locale) {
			DayOfWeek.entries
				.filter(repeatDays::isSet)
				.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
		}
	}
}
