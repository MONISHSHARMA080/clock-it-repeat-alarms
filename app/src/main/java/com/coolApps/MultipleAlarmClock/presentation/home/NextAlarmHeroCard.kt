package com.coolApps.MultipleAlarmClock.presentation.home

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewFontScale
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.presentation.ExpressiveAlarmTheme
import com.coolApps.MultipleAlarmClock.presentation.picker.missions.AlarmMission
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val MINUTES_PER_HOUR = 60L
private const val HOURS_PER_DAY = 24L
private const val HERO_ACTIVE_SUPPORTING_ALPHA = 0.86f
private const val PREVIEW_NOW_MS = 1_765_530_000_000L
private const val PREVIEW_HOURS_AHEAD = 6L
private const val PREVIEW_MINUTES_AHEAD = 42L
private const val PREVIEW_WINDOW_MINUTES = 30L
private const val PREVIEW_FREQ_MINUTES = 5L
private val HERO_ACTIVE_CORNER = 28.dp
private val HERO_PAUSED_CORNER = 20.dp
private val HERO_BADGE_SIZE = 54.dp

data class NextAlarmSummary(
	val alarm: AlarmData,
	val triggerTimeMs: Long,
)

internal fun findNextUpcomingAlarm(
	items: List<AlarmListItem>?,
	nowMs: Long,
): NextAlarmSummary? = items
	?.asSequence()
	?.filterIsInstance<AlarmListItem.Alarm>()
	?.map { it.alarmData }
	?.filter { it.isReadyToUse }
	?.mapNotNull { alarm ->
		alarm.rollOverIfTimeIntervalPassed(nowEpochMillis = nowMs)
			.getNextAlarmTriggerTime(nowEpochMillis = nowMs)
			?.let { triggerMs -> NextAlarmSummary(alarm = alarm, triggerTimeMs = triggerMs) }
	}
	?.minByOrNull { it.triggerTimeMs }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NextAlarmHeroCard(
	nextAlarm: NextAlarmSummary?,
	nowMs: Long,
	onOpenAlarm: (AlarmData) -> Unit,
	modifier: Modifier = Modifier,
) {
	val hasActiveAlarm = nextAlarm != null
	val containerColor by animateColorAsState(
		targetValue = if (hasActiveAlarm) {
			MaterialTheme.colorScheme.secondaryContainer
		} else {
			MaterialTheme.colorScheme.surfaceContainerLow
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "heroContainerColor",
	)
	val headlineColor by animateColorAsState(
		targetValue = if (hasActiveAlarm) {
			MaterialTheme.colorScheme.onSecondaryContainer
		} else {
			MaterialTheme.colorScheme.onSurface
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "heroHeadlineColor",
	)
	val supportingColor by animateColorAsState(
		targetValue = if (hasActiveAlarm) {
			MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = HERO_ACTIVE_SUPPORTING_ALPHA)
		} else {
			MaterialTheme.colorScheme.onSurfaceVariant
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "heroSupportingColor",
	)
	val cornerRadius by animateDpAsState(
		targetValue = if (hasActiveAlarm) HERO_ACTIVE_CORNER else HERO_PAUSED_CORNER,
		animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
		label = "heroCornerRadius",
	)
	val editActionLabel = stringResource(R.string.home_next_alarm_edit_action)

	Surface(
		onClick = { nextAlarm?.let { onOpenAlarm(it.alarm) } },
		enabled = hasActiveAlarm,
		shape = RoundedCornerShape(cornerRadius),
		color = containerColor,
		contentColor = headlineColor,
		border = if (hasActiveAlarm) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
		modifier = modifier
			.fillMaxWidth()
			.padding(horizontal = 10.dp, vertical = 4.dp)
			.semantics(mergeDescendants = true) {
				if (hasActiveAlarm) {
					onClick(label = editActionLabel, action = null)
				}
			},
	) {
		NextAlarmHeroContent(
			nextAlarm = nextAlarm,
			nowMs = nowMs,
			headlineColor = headlineColor,
			supportingColor = supportingColor,
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NextAlarmHeroContent(
	nextAlarm: NextAlarmSummary?,
	nowMs: Long,
	headlineColor: Color,
	supportingColor: Color,
	modifier: Modifier = Modifier,
) {
	val hasActiveAlarm = nextAlarm != null
	val eyebrowRes = if (hasActiveAlarm) R.string.home_next_alarm_eyebrow else R.string.home_all_alarms_paused_eyebrow
	val headlineText = nextAlarm?.let {
		formatCountdownLabel(remainingMs = (it.triggerTimeMs - nowMs).coerceAtLeast(0L))
	} ?: stringResource(R.string.home_no_active_alarms)
	val fadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

	Row(
		modifier = modifier
			.fillMaxWidth()
			.padding(horizontal = 20.dp, vertical = 18.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(16.dp),
	) {
		NextAlarmHeroBadge(hasActiveAlarm = hasActiveAlarm)

		Column(modifier = Modifier.weight(1f)) {
			Text(
				text = stringResource(eyebrowRes),
				style = MaterialTheme.typography.labelMediumEmphasized,
				color = supportingColor,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
			)
			Spacer(modifier = Modifier.height(2.dp))
			AnimatedContent(
				targetState = headlineText,
				transitionSpec = { fadeIn(fadeSpec) togetherWith fadeOut(fadeSpec) },
				label = "heroCountdownText",
			) { label ->
				Text(
					text = label,
					style = MaterialTheme.typography.headlineSmallEmphasized.copy(fontFeatureSettings = "tnum"),
					color = headlineColor,
					maxLines = 2,
					overflow = TextOverflow.Ellipsis,
				)
			}
			Spacer(modifier = Modifier.height(4.dp))
			Text(
				text = buildHeroSubtext(nextAlarm = nextAlarm),
				style = MaterialTheme.typography.bodySmall,
				fontWeight = FontWeight.Medium,
				color = supportingColor,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis,
			)
		}

		if (hasActiveAlarm) {
			Icon(
				imageVector = Icons.Rounded.ChevronRight,
				contentDescription = null,
				tint = supportingColor,
				modifier = Modifier.size(20.dp),
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NextAlarmHeroBadge(
	hasActiveAlarm: Boolean,
	modifier: Modifier = Modifier,
) {
	val badgeShape = if (hasActiveAlarm) {
		MaterialShapes.SoftBurst.toShape()
	} else {
		MaterialTheme.shapes.large
	}
	val badgeColor by animateColorAsState(
		targetValue = if (hasActiveAlarm) {
			MaterialTheme.colorScheme.primary
		} else {
			MaterialTheme.colorScheme.surfaceContainerHighest
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "heroBadgeColor",
	)
	val iconTint by animateColorAsState(
		targetValue = if (hasActiveAlarm) {
			MaterialTheme.colorScheme.onPrimary
		} else {
			MaterialTheme.colorScheme.onSurfaceVariant
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "heroBadgeIconTint",
	)

	Box(
		modifier = modifier
			.size(HERO_BADGE_SIZE)
			.background(color = badgeColor, shape = badgeShape),
		contentAlignment = Alignment.Center,
	) {
		Icon(
			imageVector = if (hasActiveAlarm) Icons.Rounded.AlarmOn else Icons.Rounded.NotificationsPaused,
			contentDescription = null,
			tint = iconTint,
			modifier = Modifier.size(26.dp),
		)
	}
}

@Composable
@ReadOnlyComposable
private fun formatCountdownLabel(remainingMs: Long): String {
	val totalMinutes = Duration.ofMillis(remainingMs).toMinutes()
	val days = totalMinutes / (HOURS_PER_DAY * MINUTES_PER_HOUR)
	val hours = (totalMinutes / MINUTES_PER_HOUR) % HOURS_PER_DAY
	val minutes = totalMinutes % MINUTES_PER_HOUR

	return when {
		days > 0L -> stringResource(R.string.home_rings_in_days_hours, days, hours)
		hours > 0L && minutes > 0L -> stringResource(R.string.home_rings_in_hours_minutes, hours, minutes)
		hours > 0L -> stringResource(R.string.home_rings_in_hours, hours)
		minutes > 0L -> stringResource(R.string.home_rings_in_minutes, minutes)
		else -> stringResource(R.string.home_rings_in_less_than_minute)
	}
}

@Composable
private fun buildHeroSubtext(nextAlarm: NextAlarmSummary?): String {
	if (nextAlarm == null) return stringResource(R.string.home_no_active_alarms_hint)

	val context = LocalContext.current
	val is24Hour = DateFormat.is24HourFormat(context)
	val locale = LocalLocale.current.platformLocale
	val zoneId = ZoneId.systemDefault()
	val timeText = remember(nextAlarm.triggerTimeMs, is24Hour, locale, zoneId) {
		val pattern = if (is24Hour) "EEE, HH:mm" else "EEE, h:mm a"
		Instant.ofEpochMilli(nextAlarm.triggerTimeMs)
			.atZone(zoneId)
			.format(DateTimeFormatter.ofPattern(pattern, locale))
	}
	val missionLabel = nextAlarm.alarm.mission?.let { type ->
		stringResource(AlarmMission.fromType(type).titleRes)
	}
	val alarmMessage = nextAlarm.alarm.message.trim().takeIf { it.isNotEmpty() }

	return buildList {
		add(timeText)
		if (alarmMessage != null) add(alarmMessage)
		if (missionLabel != null) add(missionLabel)
	}.joinToString(separator = " · ")
}

@Preview(showBackground = true)
@PreviewFontScale
@Composable
private fun NextAlarmHeroCardActivePreview() {
	val triggerMs = PREVIEW_NOW_MS + Duration.ofHours(PREVIEW_HOURS_AHEAD).plusMinutes(PREVIEW_MINUTES_AHEAD).toMillis()
	ExpressiveAlarmTheme(darkTheme = false) {
		NextAlarmHeroCard(
			nextAlarm = NextAlarmSummary(
				alarm = AlarmData(
					id = 1,
					startTime = triggerMs,
					endTime = triggerMs + Duration.ofMinutes(PREVIEW_WINDOW_MINUTES).toMillis(),
					message = "Morning workout",
					frequencyInMin = PREVIEW_FREQ_MINUTES,
					sound = null,
					isReadyToUse = true,
				),
				triggerTimeMs = triggerMs,
			),
			nowMs = PREVIEW_NOW_MS,
			onOpenAlarm = {},
		)
	}
}

@Preview(showBackground = true)
@Composable
private fun NextAlarmHeroCardPausedPreview() {
	ExpressiveAlarmTheme(darkTheme = true) {
		NextAlarmHeroCard(
			nextAlarm = null,
			nowMs = PREVIEW_NOW_MS,
			onOpenAlarm = {},
		)
	}
}
