package com.coolApps.MultipleAlarmClock.presentation.onboarding.v4.components

import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.motionScheme
import androidx.compose.material3.MaterialTheme.shapes
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.presentation.onboarding.ButtonState
import com.coolApps.MultipleAlarmClock.presentation.onboarding.v4.OnboardingPersonalization
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.time.Duration.Companion.milliseconds

private const val STOP_PRESS_DURATION_MS = 110
private const val SWIPE_ANTICIPATE_OFFSET = -0.035f
private const val SWIPE_ANTICIPATE_MS = 80
private const val SWIPE_EXIT_OFFSET = 1.25f
private const val SWIPE_EXIT_MS = 340
private val SwipeExitEasing = CubicBezierEasing(a = 0.45f, b = 0f, c = 1f, d = 0.6f)
private val WallpaperPrimaryBase = Color(0xFF0F172A)
private val WallpaperMidColor = Color(0xFF0D1017)
private val WallpaperTertiaryBase = Color(0xFF0D111A)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PixelLockScreenPreviewScreen(
	alarmData: AlarmData?,
	alarmTimes: List<Long>,
	personalization: OnboardingPersonalization,
	onButtonStateChange: (ButtonState) -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	val latestOnButtonStateChange by rememberUpdatedState(onButtonStateChange)

	LaunchedEffect(alarmData != null) {
		if (alarmData != null) {
			latestOnButtonStateChange(ButtonState.Enabled)
			view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
		} else {
			latestOnButtonStateChange(ButtonState.Hidden)
		}
	}

	if (alarmData == null) {
		Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
			CircularWavyProgressIndicator()
		}
		return
	}

	val effectiveTimes = remember(alarmData.startTime, alarmTimes) {
		alarmTimes.ifEmpty { listOf(alarmData.startTime) }
	}

	var activeIndex by remember(effectiveTimes) { mutableIntStateOf(0) }
	var isNotificationVisible by remember(effectiveTimes) { mutableStateOf(true) }
	var notificationTriggerId by remember(effectiveTimes) { mutableIntStateOf(0) }
	val enterProgress = remember { Animatable(1f) }
	val stopPress = remember { Animatable(0f) }
	val swipeX = remember { Animatable(0f) }
	val enterSpatialSpec = motionScheme.defaultSpatialSpec<Float>()

	LaunchedEffect(effectiveTimes) {
		activeIndex = 0
		stopPress.snapTo(0f)
		swipeX.snapTo(0f)
		enterProgress.snapTo(1f)
		isNotificationVisible = true
		notificationTriggerId++
		if (effectiveTimes.size <= 1) return@LaunchedEffect
		while (true) {
			val isLast = activeIndex == effectiveTimes.lastIndex
			delay(if (isLast) 1700.milliseconds else 1150.milliseconds)

			stopPress.animateTo(1f, tween(STOP_PRESS_DURATION_MS))
			delay(60.milliseconds)

			swipeX.animateTo(SWIPE_ANTICIPATE_OFFSET, tween(SWIPE_ANTICIPATE_MS, easing = FastOutSlowInEasing))
			swipeX.animateTo(SWIPE_EXIT_OFFSET, tween(SWIPE_EXIT_MS, easing = SwipeExitEasing))

			// Hide while swipeX is still off-screen (alpha 0) so resetting swipeX cannot flash the old card back.
			isNotificationVisible = false
			delay(140.milliseconds)

			activeIndex = (activeIndex + 1) % effectiveTimes.size
			delay(260.milliseconds)

			stopPress.snapTo(0f)
			swipeX.snapTo(0f)
			enterProgress.snapTo(0f)
			isNotificationVisible = true
			notificationTriggerId++
			enterProgress.animateTo(1f, enterSpatialSpec)
		}
	}

	val safeIndex = activeIndex.coerceIn(minimumValue = 0, maximumValue = effectiveTimes.lastIndex)
	val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
	val locale = LocalLocale.current.platformLocale
	val zoneId = remember { ZoneId.systemDefault() }
	val timeFormatter = remember(locale, is24Hour) {
		DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm", locale)
	}
	val amPmFormatter = remember(locale) { DateTimeFormatter.ofPattern("a", locale) }
	val fullTimeFormatter = remember(locale, is24Hour) {
		DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale)
	}
	val dateFormatter = remember(locale) { DateTimeFormatter.ofPattern("EEE, MMM d", locale) }

	val startFormatted = remember(alarmData.startTime, fullTimeFormatter, zoneId) {
		Instant.ofEpochMilli(alarmData.startTime).atZone(zoneId).format(fullTimeFormatter)
	}
	val endFormatted = remember(alarmData.endTime, fullTimeFormatter, zoneId) {
		Instant.ofEpochMilli(alarmData.endTime).atZone(zoneId).format(fullTimeFormatter)
	}
	val lockScreenDate = remember(alarmData.startTime, dateFormatter, zoneId) {
		Instant.ofEpochMilli(alarmData.startTime).atZone(zoneId).format(dateFormatter)
	}
	val activeTimeMillis = effectiveTimes[safeIndex]
	val formattedClock = remember(activeTimeMillis, timeFormatter, zoneId) {
		Instant.ofEpochMilli(activeTimeMillis).atZone(zoneId).format(timeFormatter)
	}
	val formattedAmPm = remember(activeTimeMillis, amPmFormatter, zoneId, is24Hour) {
		if (is24Hour) "" else Instant.ofEpochMilli(activeTimeMillis).atZone(zoneId).format(amPmFormatter)
	}
	val formattedActiveFullTime = remember(activeTimeMillis, fullTimeFormatter, zoneId) {
		Instant.ofEpochMilli(activeTimeMillis).atZone(zoneId).format(fullTimeFormatter)
	}
	val defaultMessage = stringResource(personalization.defaultAlarmMessageRes)
	val alarmTitle = alarmData.message.ifBlank { defaultMessage }

	val notificationData = LockScreenNotificationData(
		triggerId = notificationTriggerId,
		alarmNumber = safeIndex + 1,
		totalAlarms = effectiveTimes.size,
		formattedTime = formattedActiveFullTime,
		alarmMessage = alarmTitle,
	)

	val lockScreenContent: @Composable () -> Unit = {
		PixelLockScreenContent(
			lockScreenDate = lockScreenDate,
			formattedClock = formattedClock,
			formattedAmPm = formattedAmPm,
			is24Hour = is24Hour,
			notificationSlot = {
				PixelSingleNotificationSlot(
					data = notificationData,
					isVisible = isNotificationVisible,
					enterProgress = { enterProgress.value },
					stopPress = { stopPress.value },
					swipeX = { swipeX.value },
				)
			},
		)
	}

	BoxWithConstraints(
		modifier = modifier.fillMaxSize(),
		contentAlignment = Alignment.Center,
	) {
		val isWideLayout = maxWidth >= 600.dp || maxWidth > maxHeight
		if (isWideLayout) {
			WidePreviewLayout(
				personalization = personalization,
				summary = ScheduleSummaryData(
					startFormatted = startFormatted,
					endFormatted = endFormatted,
					frequencyInMin = alarmData.frequencyInMin,
					activeNumber = safeIndex + 1,
					totalCount = effectiveTimes.size,
				),
				lockScreenContent = lockScreenContent,
			)
		} else {
			CompactPreviewLayout(
				personalization = personalization,
				frequencyInMin = alarmData.frequencyInMin,
				startFormatted = startFormatted,
				endFormatted = endFormatted,
				lockScreenContent = lockScreenContent,
			)
		}
	}
}

@Immutable
private data class ScheduleSummaryData(
	val startFormatted: String,
	val endFormatted: String,
	val frequencyInMin: Long,
	val activeNumber: Int,
	val totalCount: Int,
)

@Composable
private fun WidePreviewLayout(
	personalization: OnboardingPersonalization,
	summary: ScheduleSummaryData,
	lockScreenContent: @Composable () -> Unit,
) {
	Row(
		modifier = Modifier
			.widthIn(max = 920.dp)
			.fillMaxSize()
			.padding(horizontal = 24.dp)
			.padding(top = 12.dp, bottom = 128.dp),
		horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Column(
			modifier = Modifier.weight(1f),
			horizontalAlignment = Alignment.Start,
		) {
			Text(
				text = stringResource(personalization.lockScreenTitleRes),
				style = typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
				color = colorScheme.onBackground,
			)
			Spacer(modifier = Modifier.height(8.dp))
			Text(
				text = stringResource(personalization.lockScreenSubtitleRes, summary.frequencyInMin),
				style = typography.bodyLarge,
				color = colorScheme.onSurfaceVariant,
			)
			Spacer(modifier = Modifier.height(20.dp))
			WideScheduleSummaryCard(summary = summary)
		}

		BoxWithConstraints(
			modifier = Modifier
				.weight(1f)
				.fillMaxHeight(),
			contentAlignment = Alignment.Center,
		) {
			AdaptivePixel10ProMockup(
				maxAvailableWidth = maxWidth,
				maxAvailableHeight = maxHeight,
				content = lockScreenContent,
			)
		}
	}
}

@Composable
private fun CompactPreviewLayout(
	personalization: OnboardingPersonalization,
	frequencyInMin: Long,
	startFormatted: String,
	endFormatted: String,
	lockScreenContent: @Composable () -> Unit,
) {
	Column(
		modifier = Modifier
			.fillMaxSize()
			.padding(horizontal = 24.dp)
			.padding(top = 8.dp, bottom = 128.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
	) {
		Text(
			text = stringResource(personalization.lockScreenTitleRes),
			style = typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
			color = colorScheme.onBackground,
			textAlign = TextAlign.Center,
		)
		Spacer(modifier = Modifier.height(4.dp))
		Text(
			text = stringResource(personalization.lockScreenSubtitleRes, frequencyInMin),
			style = typography.bodyMedium,
			color = colorScheme.onSurfaceVariant,
			textAlign = TextAlign.Center,
			modifier = Modifier.widthIn(max = 360.dp),
		)
		Spacer(modifier = Modifier.height(10.dp))
		Surface(
			shape = shapes.large,
			color = colorScheme.secondaryContainer,
		) {
			Text(
				text = stringResource(
					R.string.onboarding_v4_wakeup_summary,
					startFormatted,
					endFormatted,
					frequencyInMin,
				),
				style = typography.labelMedium.copy(
					fontWeight = FontWeight.Bold,
					fontFeatureSettings = "tnum",
				),
				color = colorScheme.onSecondaryContainer,
				modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
			)
		}
		Spacer(modifier = Modifier.height(14.dp))
		BoxWithConstraints(
			modifier = Modifier
				.fillMaxWidth()
				.weight(1f),
			contentAlignment = Alignment.Center,
		) {
			AdaptivePixel10ProMockup(
				maxAvailableWidth = maxWidth * 0.86f,
				maxAvailableHeight = maxHeight,
				content = lockScreenContent,
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WideScheduleSummaryCard(summary: ScheduleSummaryData) {
	val progress by animateFloatAsState(
		targetValue = summary.activeNumber.toFloat() / summary.totalCount.coerceAtLeast(1).toFloat(),
		animationSpec = motionScheme.defaultSpatialSpec(),
		label = "previewAlarmProgress",
	)

	Surface(
		shape = shapes.extraLarge,
		color = colorScheme.surfaceContainerHigh,
		modifier = Modifier.fillMaxWidth(),
	) {
		Column(
			modifier = Modifier.padding(20.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp),
		) {
			Row(
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(12.dp),
			) {
				Surface(
					shape = shapes.large,
					color = colorScheme.primaryContainer,
					modifier = Modifier.size(44.dp),
				) {
					Box(contentAlignment = Alignment.Center) {
						Icon(
							imageVector = Icons.Outlined.Alarm,
							contentDescription = null,
							tint = colorScheme.onPrimaryContainer,
						)
					}
				}
				Column {
					Row(verticalAlignment = Alignment.CenterVertically) {
						Text(
							text = summary.startFormatted,
							style = typography.titleMedium.copy(
								fontWeight = FontWeight.Bold,
								fontFeatureSettings = "tnum",
							),
							color = colorScheme.onSurface,
						)
						Icon(
							imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
							contentDescription = null,
							tint = colorScheme.onSurfaceVariant,
							modifier = Modifier
								.padding(horizontal = 8.dp)
								.size(16.dp),
						)
						Text(
							text = summary.endFormatted,
							style = typography.titleMedium.copy(
								fontWeight = FontWeight.Bold,
								fontFeatureSettings = "tnum",
							),
							color = colorScheme.onSurface,
						)
					}
					Text(
						text = stringResource(R.string.onboarding_v4_preview_every_min, summary.frequencyInMin, summary.totalCount),
						style = typography.bodySmall,
						color = colorScheme.onSurfaceVariant,
					)
				}
			}

			LinearWavyProgressIndicator(
				progress = { progress },
				modifier = Modifier.fillMaxWidth(),
			)

			Text(
				text = stringResource(R.string.onboarding_v4_preview_alarm_count, summary.activeNumber, summary.totalCount),
				style = typography.labelMedium.copy(fontFeatureSettings = "tnum"),
				color = colorScheme.primary,
			)
		}
	}
}

@Composable
private fun PixelLockScreenContent(
	lockScreenDate: String,
	formattedClock: String,
	formattedAmPm: String,
	is24Hour: Boolean,
	notificationSlot: @Composable () -> Unit,
) {
	val primaryTint = lerp(start = WallpaperPrimaryBase, stop = colorScheme.primary, fraction = 0.28f)
	val tertiaryTint = lerp(start = WallpaperTertiaryBase, stop = colorScheme.tertiary, fraction = 0.22f)
	val clockStyle = typography.displayLarge.copy(
		fontSize = 54.sp,
		lineHeight = 58.sp,
		fontWeight = FontWeight.Bold,
		letterSpacing = 0.sp,
		fontFeatureSettings = "tnum",
		color = Color.White,
	)

	Box(
		modifier = Modifier
			.fillMaxSize()
			.background(
				brush = Brush.verticalGradient(
					colors = listOf(primaryTint, WallpaperMidColor, tertiaryTint),
				),
			),
	) {
		Column(
			modifier = Modifier
				.fillMaxSize()
				.padding(horizontal = 14.dp, vertical = 10.dp),
			horizontalAlignment = Alignment.CenterHorizontally,
		) {
			LockScreenStatusBar()
			Spacer(modifier = Modifier.height(24.dp))
			Text(
				text = lockScreenDate,
				style = typography.labelMedium.copy(fontWeight = FontWeight.Medium),
				color = Color.White.copy(alpha = 0.86f),
			)
			Spacer(modifier = Modifier.height(4.dp))
			Row(
				verticalAlignment = Alignment.Bottom,
				horizontalArrangement = Arrangement.Center,
			) {
				RollingClockText(timeText = formattedClock, style = clockStyle)
				if (!is24Hour) {
					Spacer(modifier = Modifier.width(4.dp))
					RollingAmPmText(
						amPm = formattedAmPm,
						modifier = Modifier.padding(bottom = 10.dp),
					)
				}
			}
			Spacer(modifier = Modifier.height(20.dp))
			notificationSlot()
			Spacer(modifier = Modifier.weight(1f))
			LockScreenBottomChrome()
		}
	}
}

@Composable
private fun LockScreenStatusBar() {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.padding(top = 1.dp),
		horizontalArrangement = Arrangement.SpaceBetween,
		verticalAlignment = Alignment.CenterVertically,
	) {
		Icon(
			imageVector = Icons.Rounded.Alarm,
			contentDescription = null,
			tint = Color.White.copy(alpha = 0.85f),
			modifier = Modifier.size(11.dp),
		)
		Row(
			horizontalArrangement = Arrangement.spacedBy(3.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {
			Icon(
				imageVector = Icons.Rounded.SignalCellularAlt,
				contentDescription = null,
				tint = Color.White.copy(alpha = 0.85f),
				modifier = Modifier.size(11.dp),
			)
			Icon(
				imageVector = Icons.Rounded.Wifi,
				contentDescription = null,
				tint = Color.White.copy(alpha = 0.85f),
				modifier = Modifier.size(11.dp),
			)
			Icon(
				imageVector = Icons.Rounded.BatteryFull,
				contentDescription = null,
				tint = Color.White.copy(alpha = 0.85f),
				modifier = Modifier.size(11.dp),
			)
		}
	}
}

@Composable
private fun LockScreenBottomChrome() {
	Column(horizontalAlignment = Alignment.CenterHorizontally) {
		Box(
			modifier = Modifier
				.size(38.dp)
				.clip(CircleShape)
				.background(Color.White.copy(alpha = 0.09f))
				.border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
			contentAlignment = Alignment.Center,
		) {
			Icon(
				imageVector = Icons.Rounded.Fingerprint,
				contentDescription = null,
				tint = Color.White.copy(alpha = 0.85f),
				modifier = Modifier.size(22.dp),
			)
		}
		Spacer(modifier = Modifier.height(14.dp))
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.SpaceBetween,
			verticalAlignment = Alignment.CenterVertically,
		) {
			LockShortcutIcon(Icons.Rounded.FlashlightOn)
			Box(
				modifier = Modifier
					.size(width = 78.dp, height = 3.5.dp)
					.clip(CircleShape)
					.background(Color.White.copy(alpha = 0.55f)),
			)
			LockShortcutIcon(Icons.Rounded.CameraAlt)
		}
	}
}

@Composable
private fun LockShortcutIcon(icon: ImageVector) {
	Box(
		modifier = Modifier
			.size(28.dp)
			.clip(CircleShape)
			.background(Color.White.copy(alpha = 0.14f)),
		contentAlignment = Alignment.Center,
	) {
		Icon(
			imageVector = icon,
			contentDescription = null,
			tint = Color.White.copy(alpha = 0.88f),
			modifier = Modifier.size(14.dp),
		)
	}
}
