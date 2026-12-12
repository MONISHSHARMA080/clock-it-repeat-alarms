package com.coolApps.MultipleAlarmClock.presentation.home

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.shapes
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewFontScale
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.local.RepeatDays
import com.coolApps.MultipleAlarmClock.domain.mission.HuntItem
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType
import com.coolApps.MultipleAlarmClock.presentation.AlarmCardActiveCorner
import com.coolApps.MultipleAlarmClock.presentation.AlarmCardInactiveCorner
import com.coolApps.MultipleAlarmClock.presentation.AlarmContainerBoundsTransform
import com.coolApps.MultipleAlarmClock.presentation.AlarmContainerZIndex
import com.coolApps.MultipleAlarmClock.presentation.AlarmCornerSpatialSpec
import com.coolApps.MultipleAlarmClock.presentation.AlarmSharedEnterTransition
import com.coolApps.MultipleAlarmClock.presentation.AlarmSharedExitTransition
import com.coolApps.MultipleAlarmClock.presentation.mission.displayLabel
import com.coolApps.MultipleAlarmClock.presentation.picker.missions.AlarmMission
import com.coolApps.MultipleAlarmClock.util.logD
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import kotlin.math.abs

private const val DAYS_IN_WEEK = 7

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlarmCard(
	alarmData: AlarmData,
	todayStartMs: Long,
	onEdit: (AlarmData) -> Unit,
	onToggle: (AlarmData, Boolean) -> Unit,
	onDelete: (AlarmData) -> Unit,
	sharedTransitionScope: SharedTransitionScope,
	animatedVisibilityScope: AnimatedVisibilityScope,
	modifier: Modifier = Modifier,
) {
	val colorScheme = colorScheme
	val isActive = alarmData.isReadyToUse
	val interactionSource = remember { MutableInteractionSource() }
	val isPressed by interactionSource.collectIsPressedAsState()

	val containerColor by animateColorAsState(
		targetValue = if (isActive) colorScheme.primaryContainer else colorScheme.surfaceContainerLow,
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "containerColor",
	)

	val contentColor by animateColorAsState(
		targetValue = if (isActive) colorScheme.onPrimaryContainer else colorScheme.onSurface,
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "contentColor",
	)

	val cardScale by animateFloatAsState(
		targetValue = if (isPressed) 0.98f else 1f,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "cardScale",
	)

	val targetCardCorner = if (isActive) AlarmCardActiveCorner else AlarmCardInactiveCorner
	val cardCorner by animateDpAsState(
		targetValue = targetCardCorner,
		animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
		label = "cardCorner",
	)
	val transitionCorner by animatedVisibilityScope.transition.animateDp(
		transitionSpec = { AlarmCornerSpatialSpec },
		label = "alarmCardTransitionCorner",
	) { state ->
		if (state == EnterExitState.Visible) targetCardCorner else 0.dp
	}
	val dismissCardShape = RoundedCornerShape(cardCorner.coerceAtLeast(0.dp))
	val activeCardShape = RoundedCornerShape(
		(if (sharedTransitionScope.isTransitionActive) transitionCorner else cardCorner).coerceAtLeast(0.dp),
	)
	val view = LocalView.current
	val dismissState = rememberSwipeToDismissBoxState()
	val horizontalPadding = 10.dp
	val verticalPadding = 3.dp
	val currentDensity = LocalDensity.current

	SwipeToDismissBox(
		state = dismissState,
		onDismiss = { _ ->
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
				view.performHapticFeedback(HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE)
			} else {
				view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
			}
			onDelete(alarmData)
		},
		backgroundContent = {
			val direction = dismissState.dismissDirection
			val alignment = if (direction == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
			val rawOffset = if (direction == SwipeToDismissBoxValue.Settled) {
				0f
			} else {
				try {
					dismissState.requireOffset()
				} catch (e: IllegalStateException) {
					logD("AlarmCard swipe offset unavailable: ${e.message.orEmpty()}")
					0f
				}
			}
			val chipWidth = with(currentDensity) { abs(rawOffset).toDp() }

			Box(
				modifier = Modifier
					.fillMaxSize()
					.padding(horizontal = horizontalPadding, vertical = verticalPadding),
				contentAlignment = alignment,
			) {
				if (direction != SwipeToDismissBoxValue.Settled && chipWidth > 0.dp) {
					Box(
						modifier = Modifier
							.fillMaxHeight()
							.width(chipWidth)
							.padding(end = if (direction == SwipeToDismissBoxValue.EndToStart) 6.dp else 0.dp)
							.clip(dismissCardShape)
							.background(colorScheme.errorContainer),
						contentAlignment = Alignment.Center,
					) {
						val iconVisible = chipWidth > 52.dp
						val iconAlpha by animateFloatAsState(
							targetValue = if (iconVisible) 1f else 0f,
							animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
							label = "iconAlpha",
						)
						val iconScale by animateFloatAsState(
							targetValue = if (iconVisible) 1f else 0.7f,
							animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
							label = "iconScale",
						)
						Surface(
							shape = shapes.extraLarge,
							color = colorScheme.error.copy(alpha = 0.14f),
							modifier = Modifier
								.size(40.dp)
								.graphicsLayer {
									scaleX = iconScale
									scaleY = iconScale
									alpha = iconAlpha
								},
						) {
							Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
								Icon(
									Icons.Default.Delete,
									contentDescription = stringResource(R.string.alarm_picker_delete_alarm),
									tint = colorScheme.onErrorContainer,
									modifier = Modifier.size(22.dp),
								)
							}
						}
					}
				}
			}
		},
		modifier = modifier.fillMaxWidth(),
	) {
		with(sharedTransitionScope) {
			Card(
				modifier = Modifier
					.fillMaxWidth()
					.padding(horizontal = horizontalPadding, vertical = verticalPadding)
					.sharedBounds(
						sharedContentState = rememberSharedContentState(key = "alarm_card_${alarmData.id}"),
						animatedVisibilityScope = animatedVisibilityScope,
						enter = AlarmSharedEnterTransition,
						exit = AlarmSharedExitTransition,
						boundsTransform = AlarmContainerBoundsTransform,
						resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
						zIndexInOverlay = AlarmContainerZIndex,
						clipInOverlayDuringTransition = OverlayClip(activeCardShape),
					)
					.graphicsLayer {
						val scale = if (isTransitionActive) 1f else cardScale
						scaleX = scale
						scaleY = scale
					}
					.clickable(
						interactionSource = interactionSource,
						indication = null,
						onClick = { onEdit(alarmData) },
					),
				colors = CardDefaults.cardColors(
					containerColor = containerColor,
					contentColor = contentColor,
				),
				shape = activeCardShape,
				elevation = CardDefaults.cardElevation(),
			) {
				AlarmCardContent(
					alarmData = alarmData,
					todayStartMs = todayStartMs,
					isActive = isActive,
					contentColor = contentColor,
					onToggle = { value ->
						onToggle(alarmData, value)
						if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
							if (value) {
								view.performHapticFeedback(HapticFeedbackConstants.TOGGLE_ON)
							} else {
								view.performHapticFeedback(HapticFeedbackConstants.TOGGLE_OFF)
							}
						}
					},
					sharedTransitionScope = sharedTransitionScope,
					animatedVisibilityScope = animatedVisibilityScope,
				)
			}
		}
	}
}

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlarmCardContent(
	alarmData: AlarmData,
	todayStartMs: Long,
	isActive: Boolean,
	contentColor: Color,
	onToggle: (Boolean) -> Unit,
	sharedTransitionScope: SharedTransitionScope,
	animatedVisibilityScope: AnimatedVisibilityScope,
	modifier: Modifier = Modifier,
) {
	val secondaryContentColor = contentColor.copy(alpha = 0.72f)
	val trimmedMessage = alarmData.message.trim()
	val hasMetadataRow = alarmData.mission != null || alarmData.repeatDays != null

	with(sharedTransitionScope) {
		Column(
			modifier = modifier
				.skipToLookaheadSize()
				.padding(horizontal = 22.dp, vertical = 20.dp)
				.fillMaxWidth(),
		) {
			Row(
				modifier = Modifier.fillMaxWidth(),
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.SpaceBetween,
			) {
				Text(
					text = formatRelativeDate(
						alarmStartMs = alarmData.startTime,
						todayStartMs = todayStartMs,
					),
					style = typography.labelMediumEmphasized,
					color = secondaryContentColor,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
					modifier = Modifier.weight(1f, fill = false),
				)

				Spacer(modifier = Modifier.width(8.dp))

				AlarmFrequencyPill(
					frequencyInMin = alarmData.frequencyInMin,
					isActive = isActive,
				)
			}

			Spacer(modifier = Modifier.height(8.dp))

			Row(
				modifier = Modifier.fillMaxWidth(),
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(12.dp),
			) {
				AlarmTimeRangeRow(
					alarmData = alarmData,
					isActive = isActive,
					contentColor = contentColor,
					secondaryContentColor = secondaryContentColor,
					sharedTransitionScope = sharedTransitionScope,
					animatedVisibilityScope = animatedVisibilityScope,
					modifier = Modifier.weight(1f),
				)
				AlarmActiveSwitch(isActive = isActive, onToggle = onToggle)
			}

			if (trimmedMessage.isNotEmpty()) {
				Spacer(modifier = Modifier.height(8.dp))
				Text(
					text = trimmedMessage,
					style = typography.bodyMedium,
					fontWeight = FontWeight.Medium,
					color = if (isActive) contentColor.copy(alpha = 0.88f) else colorScheme.onSurfaceVariant,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
			}

			if (hasMetadataRow) {
				Spacer(modifier = Modifier.height(10.dp))
				AlarmCardMetadataStrip(
					mission = alarmData.mission,
					itemHuntTarget = alarmData.itemHuntTarget,
					repeatDays = alarmData.repeatDays,
					isActive = isActive,
				)
			}
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlarmFrequencyPill(
	frequencyInMin: Long,
	isActive: Boolean,
	modifier: Modifier = Modifier,
) {
	val pillContainerColor = if (isActive) {
		colorScheme.surfaceContainerLowest
	} else {
		colorScheme.surfaceContainerHigh
	}
	val pillContentColor = if (isActive) {
		colorScheme.onSurface
	} else {
		colorScheme.onSurfaceVariant
	}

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
private fun AlarmCardMetadataStrip(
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
	val pillColor = if (isActive) {
		colorScheme.secondaryContainer
	} else {
		colorScheme.surfaceContainerHigh
	}
	val pillContentColor = if (isActive) {
		colorScheme.onSecondaryContainer
	} else {
		colorScheme.onSurfaceVariant
	}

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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
	val selectedDayBg = if (isActive) {
		colorScheme.primary
	} else {
		colorScheme.surfaceContainerHighest
	}
	val selectedDayText = if (isActive) {
		colorScheme.onPrimary
	} else {
		colorScheme.onSurface
	}
	val unselectedDayText = if (isActive) {
		colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
	} else {
		colorScheme.onSurfaceVariant
	}

	Row(
		modifier = modifier.clearAndSetSemantics { contentDescription = repeatDaysDescription },
		horizontalArrangement = Arrangement.spacedBy(3.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		orderedDays.forEach { day ->
			val isScheduled = repeatDays.isSet(day)
			val narrowLabel = remember(day, locale) { day.getDisplayName(TextStyle.NARROW, locale) }
			Box(
				modifier = Modifier
					.defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
					.then(
						if (isScheduled) {
							Modifier.background(color = selectedDayBg, shape = CircleShape)
						} else {
							Modifier
						},
					)
					.padding(horizontal = 4.dp),
				contentAlignment = Alignment.Center,
			) {
				Text(
					text = narrowLabel,
					style = if (isScheduled) typography.labelSmallEmphasized else typography.labelSmall,
					color = if (isScheduled) selectedDayText else unselectedDayText,
				)
			}
		}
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

@Composable
private fun AlarmActiveSwitch(
	isActive: Boolean,
	onToggle: (Boolean) -> Unit,
) {
	Switch(
		checked = isActive,
		onCheckedChange = onToggle,
		thumbContent = if (isActive) {
			{
				Icon(
					imageVector = Icons.Default.Check,
					contentDescription = null,
					modifier = Modifier.size(SwitchDefaults.IconSize),
				)
			}
		} else {
			null
		},
		colors = SwitchDefaults.colors(
			checkedThumbColor = colorScheme.onPrimary,
			checkedTrackColor = colorScheme.primary,
			checkedIconColor = colorScheme.primary,
			uncheckedThumbColor = colorScheme.outline,
			uncheckedTrackColor = colorScheme.surfaceContainerHighest,
		),
	)
}

@Composable
fun formatRelativeDate(
	alarmStartMs: Long,
	todayStartMs: Long,
): String {
	val zone = ZoneId.systemDefault()
	val locale = LocalLocale.current.platformLocale
	val dateFormatter = remember(locale) { DateTimeFormatter.ofPattern("EEEE, MMM d", locale) }
	val alarmDate = Instant.ofEpochMilli(alarmStartMs).atZone(zone).toLocalDate()
	val todayDate = Instant.ofEpochMilli(todayStartMs).atZone(zone).toLocalDate()

	val labelToday = stringResource(R.string.date_label_today)
	val labelYesterday = stringResource(R.string.date_label_yesterday)
	val labelTomorrow = stringResource(R.string.date_label_tomorrow)

	return when (ChronoUnit.DAYS.between(todayDate, alarmDate)) {
		0L -> labelToday
		1L -> labelTomorrow
		-1L -> labelYesterday
		else -> alarmDate.format(dateFormatter)
	}
}

@PreviewFontScale
@Composable
private fun AlarmCardFontScalePreview() {
	val zone = ZoneId.systemDefault()
	val today = LocalDate.now(zone)
	val startMs = today.atTime(LocalTime.of(19, 0)).atZone(zone).toInstant().toEpochMilli()
	val endMs = today.atTime(LocalTime.of(21, 0)).atZone(zone).toInstant().toEpochMilli()
	MaterialTheme {
		SharedTransitionLayout {
			AnimatedVisibility(visible = true) {
				AlarmCard(
					alarmData = AlarmData(
						startTime = startMs,
						endTime = endMs,
						frequencyInMin = 5L,
						message = "Morning workout",
						id = 0,
						sound = null,
						isReadyToUse = true,
						repeatDays = RepeatDays.of(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)),
						mission = MissionType.MATH,
					),
					todayStartMs = startMs,
					onEdit = {},
					onToggle = { _, _ -> },
					onDelete = {},
					sharedTransitionScope = this@SharedTransitionLayout,
					animatedVisibilityScope = this@AnimatedVisibility,
				)
			}
		}
	}
}
