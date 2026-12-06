package com.coolApps.MultipleAlarmClock.presentation.onboarding.v4.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coolApps.MultipleAlarmClock.R
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

private const val PULSE_START = 0.01f
private const val PULSE_DURATION_MS = 650
private const val BELL_SHAKE_CYCLES = 4
private const val BELL_ROTATION_DEG = 14f
private const val BELL_SHAKE_STEP_MS = 55
private const val BELL_SETTLE_MS = 70
private const val SWIPE_ROTATION_DEG = 5.5f
private const val ENTER_SCALE_BASE = 0.92f
private const val ENTER_SCALE_DELTA = 0.08f
private const val EXIT_FADE_START = 0.25f
private const val EXIT_FADE_SPAN = 0.7f
private const val STOP_PRESS_SCALE_DELTA = 0.12f

@Immutable
internal data class LockScreenNotificationData(
	val triggerId: Int,
	val alarmNumber: Int,
	val totalAlarms: Int,
	val formattedTime: String,
	val alarmMessage: String,
)

@Composable
internal fun PixelSingleNotificationSlot(
	data: LockScreenNotificationData?,
	isVisible: Boolean,
	enterProgress: () -> Float,
	stopPress: () -> Float,
	swipeX: () -> Float,
	modifier: Modifier = Modifier,
) {
	Box(
		modifier = modifier
			.fillMaxWidth()
			.height(74.dp),
		contentAlignment = Alignment.TopCenter,
	) {
		if (isVisible && data != null) {
			LockScreenAlarmNotificationCard(
				data = data,
				enterProgress = enterProgress,
				stopPress = stopPress,
				swipeX = swipeX,
			)
		}
	}
}

@Composable
private fun LockScreenAlarmNotificationCard(
	data: LockScreenNotificationData,
	enterProgress: () -> Float,
	stopPress: () -> Float,
	swipeX: () -> Float,
) {
	val bellRotation = remember { Animatable(0f) }
	val pulse = remember { Animatable(0f) }

	LaunchedEffect(data.triggerId) {
		delay(120.milliseconds)
		pulse.snapTo(PULSE_START)
		pulse.animateTo(1f, tween(PULSE_DURATION_MS, easing = LinearOutSlowInEasing))
		pulse.snapTo(0f)
	}

	LaunchedEffect(data.triggerId) {
		delay(120.milliseconds)
		repeat(BELL_SHAKE_CYCLES) {
			bellRotation.animateTo(BELL_ROTATION_DEG, tween(BELL_SHAKE_STEP_MS))
			bellRotation.animateTo(-BELL_ROTATION_DEG, tween(BELL_SHAKE_STEP_MS))
		}
		bellRotation.animateTo(0f, tween(BELL_SETTLE_MS))
	}

	Surface(
		shape = RoundedCornerShape(18.dp),
		color = colorScheme.primaryContainer,
		modifier = Modifier
			.fillMaxWidth()
			.graphicsLayer {
				val enter = enterProgress()
				val sx = swipeX()
				val enterScale = ENTER_SCALE_BASE + ENTER_SCALE_DELTA * enter
				scaleX = enterScale
				scaleY = enterScale
				translationY = (1f - enter) * (-16.dp.toPx())
				translationX = sx * size.width
				rotationZ = sx * SWIPE_ROTATION_DEG
				val enterAlpha = enter.coerceIn(minimumValue = 0f, maximumValue = 1f)
				val exitAlpha = 1f - ((sx - EXIT_FADE_START) / EXIT_FADE_SPAN).coerceIn(
					minimumValue = 0f,
					maximumValue = 1f,
				)
				alpha = enterAlpha * exitAlpha
			},
	) {
		Row(
			modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(8.dp),
		) {
			RingingBellIcon(
				pulse = { pulse.value },
				rotationZ = { bellRotation.value },
			)
			NotificationTextColumn(
				data = data,
				modifier = Modifier.weight(1f),
			)
			StopActionPill(stopPress = stopPress)
		}
	}
}

@Composable
private fun RingingBellIcon(
	pulse: () -> Float,
	rotationZ: () -> Float,
) {
	val ringColor = colorScheme.onPrimaryContainer
	Box(
		modifier = Modifier
			.size(28.dp)
			.drawBehind {
				val p = pulse()
				if (p > 0f) {
					drawCircle(
						color = ringColor.copy(alpha = 0.35f * (1f - p)),
						radius = size.minDimension / 2f * (1f + 0.55f * p),
						style = Stroke(width = 1.5.dp.toPx()),
					)
				}
			}
			.clip(CircleShape)
			.background(colorScheme.primary.copy(alpha = 0.16f)),
		contentAlignment = Alignment.Center,
	) {
		Icon(
			imageVector = Icons.Rounded.Alarm,
			contentDescription = null,
			tint = colorScheme.onPrimaryContainer,
			modifier = Modifier
				.size(16.dp)
				.graphicsLayer { this.rotationZ = rotationZ() },
		)
	}
}

@Composable
private fun NotificationTextColumn(
	data: LockScreenNotificationData,
	modifier: Modifier = Modifier,
) {
	Column(
		modifier = modifier,
		verticalArrangement = Arrangement.spacedBy(1.dp),
	) {
		Text(
			text = stringResource(
				R.string.onboarding_v4_preview_app_time,
				stringResource(R.string.app_name),
				data.formattedTime,
			),
			style = typography.labelSmall.copy(
				fontSize = 9.5.sp,
				fontFeatureSettings = "tnum",
			),
			color = colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
		)
		Text(
			text = data.alarmMessage,
			style = typography.labelMedium.copy(
				fontSize = 11.5.sp,
				fontWeight = FontWeight.Bold,
			),
			color = colorScheme.onPrimaryContainer,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
		)
		Text(
			text = stringResource(
				R.string.onboarding_v4_preview_alarm_count,
				data.alarmNumber,
				data.totalAlarms,
			),
			style = typography.labelSmall.copy(
				fontSize = 9.sp,
				fontFeatureSettings = "tnum",
			),
			color = colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
			maxLines = 1,
		)
	}
}

@Composable
private fun StopActionPill(stopPress: () -> Float) {
	val press = stopPress()
	Surface(
		shape = CircleShape,
		color = lerp(start = colorScheme.secondaryContainer, stop = colorScheme.primary, fraction = press),
		modifier = Modifier.graphicsLayer {
			val s = 1f - STOP_PRESS_SCALE_DELTA * press
			scaleX = s
			scaleY = s
		},
	) {
		Text(
			text = stringResource(R.string.paywall_demo_stop),
			style = typography.labelSmall.copy(
				fontSize = 9.5.sp,
				fontWeight = FontWeight.Bold,
			),
			color = lerp(start = colorScheme.onSecondaryContainer, stop = colorScheme.onPrimary, fraction = press),
			modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
		)
	}
}
