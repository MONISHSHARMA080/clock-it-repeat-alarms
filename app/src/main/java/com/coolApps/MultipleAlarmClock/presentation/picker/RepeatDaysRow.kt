package com.coolApps.MultipleAlarmClock.presentation.picker

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.temporal.WeekFields

private const val DAYS_IN_WEEK = 7
private const val UNSELECTED_DAY_ALPHA = 0.75f
private const val TAP_BOUNCE_SCALE = 1.18f
private val DayButtonSize = 40.dp
private val SelectedDayCornerRadius = 12.dp
private val UnselectedDayCornerRadius = 20.dp

@Composable
fun RepeatDaysRow(
	selectedDays: Set<DayOfWeek>,
	onDayToggle: (DayOfWeek) -> Unit,
	modifier: Modifier = Modifier,
) {
	val locale = LocalLocale.current.platformLocale
	val orderedDays = remember(locale) {
		val first = WeekFields.of(locale).firstDayOfWeek
		(0..<DAYS_IN_WEEK).map { first.plus(it.toLong()) }
	}

	Row(
		modifier = modifier
			.fillMaxWidth()
			.padding(horizontal = 16.dp, vertical = 12.dp),
		horizontalArrangement = Arrangement.SpaceBetween,
	) {
		orderedDays.forEach { day ->
			RepeatDayButton(
				day = day,
				isSelected = day in selectedDays,
				onToggle = onDayToggle,
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RepeatDayButton(
	day: DayOfWeek,
	isSelected: Boolean,
	onToggle: (DayOfWeek) -> Unit,
	modifier: Modifier = Modifier,
) {
	val locale = LocalLocale.current.platformLocale
	val narrowLabel = remember(day, locale) { day.getDisplayName(TextStyle.NARROW, locale) }
	val fullLabel = remember(day, locale) { day.getDisplayName(TextStyle.FULL, locale) }
	val view = LocalView.current
	val coroutineScope = rememberCoroutineScope()
	val scale = remember { Animatable(1f) }
	val bounceSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

	val cornerRadius by animateDpAsState(
		targetValue = if (isSelected) SelectedDayCornerRadius else UnselectedDayCornerRadius,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "day_corner_radius",
	)
	val containerColor by animateColorAsState(
		targetValue = if (isSelected) {
			colorScheme.primary
		} else {
			colorScheme.surfaceContainerHighest.copy(alpha = UNSELECTED_DAY_ALPHA)
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "day_container_color",
	)
	val contentColor by animateColorAsState(
		targetValue = if (isSelected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "day_content_color",
	)

	Surface(
		onClick = {
			view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
			coroutineScope.launch {
				scale.snapTo(1f)
				scale.animateTo(targetValue = TAP_BOUNCE_SCALE, animationSpec = bounceSpec)
				scale.animateTo(targetValue = 1f, animationSpec = bounceSpec)
			}
			onToggle(day)
		},
		shape = RoundedCornerShape(cornerRadius),
		color = containerColor,
		contentColor = contentColor,
		modifier = modifier
			.size(DayButtonSize)
			.graphicsLayer {
				scaleX = scale.value
				scaleY = scale.value
			}
			.semantics { contentDescription = fullLabel },
	) {
		Box(contentAlignment = Alignment.Center) {
			Text(
				text = narrowLabel,
				style = typography.labelLarge.copy(
					fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
				),
			)
		}
	}
}
