package com.coolApps.MultipleAlarmClock.presentation.home

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.presentation.AlarmTimeBoundsTransform
import com.coolApps.MultipleAlarmClock.presentation.AlarmTimeEnterTransition
import com.coolApps.MultipleAlarmClock.presentation.AlarmTimeExitTransition
import com.coolApps.MultipleAlarmClock.presentation.AlarmTimeZIndex
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MIN_TIME_SCALE = 0.5f
private const val TIME_SCALE_SAFETY_MARGIN = 0.97f
private val BASE_TIME_ROW_SPACING = 10.dp
private val BASE_ARROW_SIZE = 18.dp
private val BASE_PERIOD_SPACING = 4.dp

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun AlarmTimeRangeRow(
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
		val scale = rememberTimeRangeScale(
			startParts = startParts,
			endParts = endParts,
			isActive = isActive,
			availableWidthPx = constraints.maxWidth.toFloat(),
		)
		with(sharedTransitionScope) {
			Row(
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(BASE_TIME_ROW_SPACING * scale),
			) {
				SharedTimeDisplay(
					sharedKey = "start_time_${alarmData.id}",
					timeParts = startParts,
					contentColor = contentColor,
					isActive = isActive,
					scale = scale,
					animatedVisibilityScope = animatedVisibilityScope,
				)
				AlarmRangeArrow(
					alarmId = alarmData.id,
					scale = scale,
					tint = secondaryContentColor,
					animatedVisibilityScope = animatedVisibilityScope,
				)
				SharedTimeDisplay(
					sharedKey = "end_time_${alarmData.id}",
					timeParts = endParts,
					contentColor = contentColor,
					isActive = isActive,
					scale = scale,
					animatedVisibilityScope = animatedVisibilityScope,
				)
			}
		}
	}
}

@Composable
private fun rememberTimeRangeScale(
	startParts: Pair<String, String?>,
	endParts: Pair<String, String?>,
	isActive: Boolean,
	availableWidthPx: Float,
): Float {
	val baseTimeStyle = typography.displaySmall
	val basePeriodStyle = typography.labelSmall
	val density = LocalDensity.current
	val textMeasurer = rememberTextMeasurer()
	return remember(startParts, endParts, isActive, baseTimeStyle, basePeriodStyle, availableWidthPx, density) {
		val timeStyle = baseTimeStyle.copy(fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Normal)
		val periodStyle = basePeriodStyle.copy(fontWeight = FontWeight.ExtraBold)
		val periodSpacingPx = with(density) { BASE_PERIOD_SPACING.toPx() }
		val chromeWidthPx = with(density) { (BASE_ARROW_SIZE + BASE_TIME_ROW_SPACING * 2).toPx() }
		calculateTimeRangeScale(
			textMeasurer = textMeasurer,
			timePairs = listOf(startParts, endParts),
			styles = timeStyle to periodStyle,
			spacingPx = periodSpacingPx to chromeWidthPx,
			availableWidthPx = availableWidthPx,
		)
	}
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.AlarmRangeArrow(
	alarmId: Int,
	scale: Float,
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
			.size(BASE_ARROW_SIZE * scale),
		tint = tint,
	)
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.SharedTimeDisplay(
	sharedKey: String,
	timeParts: Pair<String, String?>,
	contentColor: Color,
	isActive: Boolean,
	scale: Float,
	animatedVisibilityScope: AnimatedVisibilityScope,
) {
	TimeDisplay(
		timeText = timeParts.first,
		amPmText = timeParts.second,
		contentColor = contentColor,
		isActive = isActive,
		scale = scale,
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TimeDisplay(
	timeText: String,
	amPmText: String?,
	contentColor: Color,
	isActive: Boolean,
	scale: Float,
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
	val baseTimeStyle = typography.displaySmall
	val basePeriodStyle = typography.labelSmall
	val scaledTimeStyle = remember(key1 = baseTimeStyle, key2 = scale) {
		baseTimeStyle.copy(
			fontSize = baseTimeStyle.fontSize * scale,
			lineHeight = baseTimeStyle.lineHeight * scale,
		)
	}
	val scaledPeriodStyle = remember(key1 = basePeriodStyle, key2 = scale) {
		basePeriodStyle.copy(
			fontSize = basePeriodStyle.fontSize * scale,
			lineHeight = basePeriodStyle.lineHeight * scale,
		)
	}

	Row(
		modifier = modifier,
		verticalAlignment = Alignment.Bottom,
	) {
		Text(
			text = timeText,
			style = scaledTimeStyle,
			fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Normal,
			color = contentColor,
			modifier = Modifier
				.alignByBaseline()
				.graphicsLayer { alpha = timeAlpha },
			softWrap = false,
			maxLines = 1,
		)
		amPmText?.let { period ->
			Spacer(modifier = Modifier.width(BASE_PERIOD_SPACING * scale))
			Text(
				text = period,
				style = scaledPeriodStyle,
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

private fun calculateTimeRangeScale(
	textMeasurer: TextMeasurer,
	timePairs: List<Pair<String, String?>>,
	styles: Pair<TextStyle, TextStyle>,
	spacingPx: Pair<Float, Float>,
	availableWidthPx: Float,
): Float {
	if (availableWidthPx <= 0f) return 1f
	val (timeStyle, periodStyle) = styles
	val (periodSpacingPx, chromeWidthPx) = spacingPx
	var naturalWidthPx = chromeWidthPx
	for ((timeText, periodText) in timePairs) {
		naturalWidthPx += textMeasurer.measure(
			text = timeText,
			style = timeStyle,
			softWrap = false,
			maxLines = 1,
		).size.width.toFloat()
		if (periodText != null) {
			naturalWidthPx += periodSpacingPx + textMeasurer.measure(
				text = periodText,
				style = periodStyle,
				softWrap = false,
				maxLines = 1,
			).size.width.toFloat()
		}
	}
	return if (naturalWidthPx > availableWidthPx) {
		(availableWidthPx / naturalWidthPx * TIME_SCALE_SAFETY_MARGIN)
			.coerceIn(minimumValue = MIN_TIME_SCALE, maximumValue = 1f)
	} else {
		1f
	}
}

private fun formatAlarmTimeParts(
	millis: Long,
	locale: Locale,
	is24Hour: Boolean,
	zoneId: ZoneId,
): Pair<String, String?> {
	val zoned = Instant.ofEpochMilli(millis).atZone(zoneId)
	val time = zoned.format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm", locale))
	val period = if (is24Hour) null else zoned.format(DateTimeFormatter.ofPattern("a", locale))
	return time to period
}
