package com.coolApps.MultipleAlarmClock.presentation.home

import android.os.Build
import android.text.format.DateFormat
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.PreviewFontScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.presentation.AlarmCardActiveCorner
import com.coolApps.MultipleAlarmClock.presentation.AlarmCardInactiveCorner
import com.coolApps.MultipleAlarmClock.presentation.AlarmContainerBoundsTransform
import com.coolApps.MultipleAlarmClock.presentation.AlarmContainerZIndex
import com.coolApps.MultipleAlarmClock.presentation.AlarmCornerSpatialSpec
import com.coolApps.MultipleAlarmClock.presentation.AlarmSharedEnterTransition
import com.coolApps.MultipleAlarmClock.presentation.AlarmSharedExitTransition
import com.coolApps.MultipleAlarmClock.presentation.AlarmTimeBoundsTransform
import com.coolApps.MultipleAlarmClock.presentation.AlarmTimeEnterTransition
import com.coolApps.MultipleAlarmClock.presentation.AlarmTimeExitTransition
import com.coolApps.MultipleAlarmClock.presentation.AlarmTimeZIndex
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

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
			val rawOffset = runCatching { dismissState.requireOffset() }.getOrDefault(0f)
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
	val secondaryContentColor = contentColor.copy(alpha = 0.65f)

	with(sharedTransitionScope) {
		Column(
			modifier = modifier
				.skipToLookaheadSize()
				.padding(horizontal = 22.dp, vertical = 20.dp)
				.fillMaxWidth(),
		) {
			Text(
				text = formatRelativeDate(
					alarmStartMs = alarmData.startTime,
					todayStartMs = todayStartMs,
				),
				style = typography.labelMedium,
				color = secondaryContentColor,
				fontWeight = FontWeight.Medium,
			)

			Spacer(modifier = Modifier.height(10.dp))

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
		}
	}
}

private const val MIN_TIME_SCALE = 0.5f
private const val TIME_SCALE_SAFETY_MARGIN = 0.97f
private val BASE_TIME_ROW_SPACING = 10.dp
private val BASE_ARROW_SIZE = 18.dp
private val BASE_PERIOD_SPACING = 4.dp

private data class AlarmTimeParts(
	val timeText: String,
	val periodText: String?,
)

private data class TimeLayoutMetrics(
	val timeStyle: TextStyle,
	val periodStyle: TextStyle,
	val periodSpacingPx: Float,
	val chromeWidthPx: Float,
)

private data class ScaledTimeMetrics(
	val timeStyle: TextStyle,
	val periodStyle: TextStyle,
	val periodSpacing: Dp,
	val arrowSize: Dp,
	val itemSpacing: Dp,
)

@Composable
private fun rememberScaledTimeMetrics(
	startParts: AlarmTimeParts,
	endParts: AlarmTimeParts,
	isActive: Boolean,
	availableWidthPx: Float,
): ScaledTimeMetrics {
	val baseTimeStyle = typography.displaySmall
	val basePeriodStyle = typography.labelSmall
	val density = LocalDensity.current
	val textMeasurer = rememberTextMeasurer()
	val scale = remember(startParts, endParts, isActive, baseTimeStyle, basePeriodStyle, availableWidthPx, density) {
		val metrics = TimeLayoutMetrics(
			timeStyle = baseTimeStyle.copy(fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Normal),
			periodStyle = basePeriodStyle.copy(fontWeight = FontWeight.ExtraBold),
			periodSpacingPx = with(density) { BASE_PERIOD_SPACING.toPx() },
			chromeWidthPx = with(density) { (BASE_ARROW_SIZE + BASE_TIME_ROW_SPACING * 2).toPx() },
		)
		calculateTimeRangeScale(textMeasurer, startParts, endParts, metrics, availableWidthPx)
	}
	return remember(baseTimeStyle, basePeriodStyle, scale) {
		ScaledTimeMetrics(
			timeStyle = baseTimeStyle.copy(
				fontSize = baseTimeStyle.fontSize * scale,
				lineHeight = baseTimeStyle.lineHeight * scale,
			),
			periodStyle = basePeriodStyle.copy(
				fontSize = basePeriodStyle.fontSize * scale,
				lineHeight = basePeriodStyle.lineHeight * scale,
			),
			periodSpacing = BASE_PERIOD_SPACING * scale,
			arrowSize = BASE_ARROW_SIZE * scale,
			itemSpacing = BASE_TIME_ROW_SPACING * scale,
		)
	}
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.AlarmRangeArrow(
	alarmId: Int,
	arrowSize: Dp,
	tint: Color,
	animatedVisibilityScope: AnimatedVisibilityScope,
) {
	Icon(
		imageVector = Icons.AutoMirrored.Filled.ArrowForward,
		contentDescription = null,
		modifier = Modifier
			.padding(vertical = 6.dp)
			.sharedBounds(
				sharedContentState = rememberSharedContentState(key = "arrow_$alarmId"),
				animatedVisibilityScope = animatedVisibilityScope,
				enter = AlarmTimeEnterTransition,
				exit = AlarmTimeExitTransition,
				boundsTransform = AlarmTimeBoundsTransform,
				resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
				zIndexInOverlay = AlarmTimeZIndex,
			)
			.size(arrowSize),
		tint = tint,
	)
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.SharedTimeDisplay(
	sharedKey: String,
	parts: AlarmTimeParts,
	contentColor: Color,
	isActive: Boolean,
	scaledMetrics: ScaledTimeMetrics,
	animatedVisibilityScope: AnimatedVisibilityScope,
) {
	TimeDisplay(
		parts = parts,
		contentColor = contentColor,
		isActive = isActive,
		scaledMetrics = scaledMetrics,
		modifier = Modifier.sharedBounds(
			sharedContentState = rememberSharedContentState(key = sharedKey),
			animatedVisibilityScope = animatedVisibilityScope,
			enter = AlarmTimeEnterTransition,
			exit = AlarmTimeExitTransition,
			boundsTransform = AlarmTimeBoundsTransform,
			resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
			zIndexInOverlay = AlarmTimeZIndex,
		),
	)
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun AlarmTimeRangeRow(
	alarmData: AlarmData,
	isActive: Boolean,
	contentColor: Color,
	secondaryContentColor: Color,
	sharedTransitionScope: SharedTransitionScope,
	animatedVisibilityScope: AnimatedVisibilityScope,
	modifier: Modifier = Modifier,
) {
	val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
	val locale = LocalLocale.current.platformLocale
	val zoneId = ZoneId.systemDefault()
	val startParts = remember(alarmData.startTime, locale, is24Hour, zoneId) {
		formatAlarmTimeParts(alarmData.startTime, locale, is24Hour, zoneId)
	}
	val endParts = remember(alarmData.endTime, locale, is24Hour, zoneId) {
		formatAlarmTimeParts(alarmData.endTime, locale, is24Hour, zoneId)
	}

	BoxWithConstraints(
		modifier = modifier,
		contentAlignment = Alignment.CenterStart,
	) {
		val scaledMetrics = rememberScaledTimeMetrics(startParts, endParts, isActive, constraints.maxWidth.toFloat())
		with(sharedTransitionScope) {
			Row(
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(scaledMetrics.itemSpacing),
			) {
				SharedTimeDisplay(
					sharedKey = "start_time_${alarmData.id}",
					parts = startParts,
					contentColor = contentColor,
					isActive = isActive,
					scaledMetrics = scaledMetrics,
					animatedVisibilityScope = animatedVisibilityScope,
				)
				AlarmRangeArrow(
					alarmId = alarmData.id,
					arrowSize = scaledMetrics.arrowSize,
					tint = secondaryContentColor,
					animatedVisibilityScope = animatedVisibilityScope,
				)
				SharedTimeDisplay(
					sharedKey = "end_time_${alarmData.id}",
					parts = endParts,
					contentColor = contentColor,
					isActive = isActive,
					scaledMetrics = scaledMetrics,
					animatedVisibilityScope = animatedVisibilityScope,
				)
			}
		}
	}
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TimeDisplay(
	parts: AlarmTimeParts,
	contentColor: Color,
	isActive: Boolean,
	scaledMetrics: ScaledTimeMetrics,
	modifier: Modifier = Modifier,
) {
	val timeAlpha by animateFloatAsState(
		targetValue = if (isActive) 1f else 0.56f,
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "timeAlpha",
	)
	val amPmAlpha by animateFloatAsState(
		targetValue = if (isActive) 0.78f else 0.50f,
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "amPmAlpha",
	)

	Row(
		modifier = modifier,
		verticalAlignment = Alignment.Bottom,
	) {
		Text(
			text = parts.timeText,
			style = scaledMetrics.timeStyle,
			fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Normal,
			color = contentColor,
			modifier = Modifier
				.alignByBaseline()
				.graphicsLayer { alpha = timeAlpha },
			softWrap = false,
			maxLines = 1,
		)
		parts.periodText?.let { period ->
			Spacer(modifier = Modifier.width(scaledMetrics.periodSpacing))
			Text(
				text = period,
				style = scaledMetrics.periodStyle,
				fontWeight = FontWeight.ExtraBold,
				color = contentColor,
				modifier = Modifier
					.alignByBaseline()
					.graphicsLayer { alpha = amPmAlpha },
				softWrap = false,
				maxLines = 1,
			)
		}
	}
}

private fun measureTimePartWidthPx(
	textMeasurer: TextMeasurer,
	parts: AlarmTimeParts,
	metrics: TimeLayoutMetrics,
): Float {
	val timeWidth = textMeasurer.measure(
		text = parts.timeText,
		style = metrics.timeStyle,
		softWrap = false,
		maxLines = 1,
	).size.width.toFloat()
	val periodWidth = parts.periodText?.let { period ->
		metrics.periodSpacingPx + textMeasurer.measure(
			text = period,
			style = metrics.periodStyle,
			softWrap = false,
			maxLines = 1,
		).size.width.toFloat()
	} ?: 0f
	return timeWidth + periodWidth
}

private fun calculateTimeRangeScale(
	textMeasurer: TextMeasurer,
	startParts: AlarmTimeParts,
	endParts: AlarmTimeParts,
	metrics: TimeLayoutMetrics,
	availableWidthPx: Float,
): Float {
	if (availableWidthPx <= 0f) return 1f
	val naturalWidthPx = measureTimePartWidthPx(textMeasurer, startParts, metrics) +
		measureTimePartWidthPx(textMeasurer, endParts, metrics) +
		metrics.chromeWidthPx
	return if (naturalWidthPx > availableWidthPx) {
		(availableWidthPx / naturalWidthPx * TIME_SCALE_SAFETY_MARGIN).coerceIn(MIN_TIME_SCALE, 1f)
	} else {
		1f
	}
}

private fun formatAlarmTimeParts(
	millis: Long,
	locale: Locale,
	is24Hour: Boolean,
	zoneId: ZoneId,
): AlarmTimeParts {
	val zoned = Instant.ofEpochMilli(millis).atZone(zoneId)
	val time = zoned.format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm", locale))
	val period = if (is24Hour) null else zoned.format(DateTimeFormatter.ofPattern("a", locale))
	return AlarmTimeParts(timeText = time, periodText = period)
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
						frequencyInMin = 2L,
						message = "",
						id = 0,
						sound = null,
						isReadyToUse = true,
						repeatDays = null,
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
