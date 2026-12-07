package com.coolApps.MultipleAlarmClock.presentation.onboarding.v4.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme.motionScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset

private const val AM_PM_ALPHA = 0.72f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RollingClockText(
	timeText: String,
	style: TextStyle,
	modifier: Modifier = Modifier,
) {
	val parts = timeText.split(':')
	val hourPart = parts.getOrElse(0) { timeText }
	val minutePart = parts.getOrNull(1)

	Row(
		modifier = modifier.animateContentSize(animationSpec = motionScheme.defaultSpatialSpec()),
		verticalAlignment = Alignment.CenterVertically,
	) {
		for (i in hourPart.indices) {
			val slotFromColon = hourPart.length - 1 - i
			key(slotFromColon) {
				RollingTextSlot(
					text = hourPart[i].toString(),
					style = style,
					label = "rollingClockDigit",
				)
			}
		}
		if (minutePart != null) {
			Text(
				text = ":",
				style = style,
				maxLines = 1,
				softWrap = false,
			)
			for (i in minutePart.indices) {
				key("min_$i") {
					RollingTextSlot(
						text = minutePart[i].toString(),
						style = style,
						label = "rollingClockDigit",
					)
				}
			}
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RollingAmPmText(
	amPm: String,
	modifier: Modifier = Modifier,
) {
	RollingTextSlot(
		text = amPm,
		style = typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
		label = "rollingAmPm",
		color = Color.White.copy(alpha = AM_PM_ALPHA),
		modifier = modifier,
	)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RollingTextSlot(
	text: String,
	style: TextStyle,
	label: String,
	modifier: Modifier = Modifier,
	color: Color = Color.Unspecified,
) {
	val spatialSpec = motionScheme.defaultSpatialSpec<IntOffset>()
	val effectsSpec = motionScheme.defaultEffectsSpec<Float>()

	AnimatedContent(
		targetState = text,
		modifier = modifier.clipToBounds(),
		transitionSpec = {
			(slideInVertically(spatialSpec) { it } + fadeIn(effectsSpec)) togetherWith
				(slideOutVertically(spatialSpec) { -it } + fadeOut(effectsSpec)) using
				SizeTransform(clip = true)
		},
		label = label,
	) { value ->
		Text(
			text = value,
			style = style,
			color = color,
			maxLines = 1,
			softWrap = false,
		)
	}
}
