package com.coolApps.MultipleAlarmClock.presentation.onboarding.v4.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val PIXEL_10_PRO_ASPECT_RATIO = 9f / 19.6f
private const val PIXEL_BASE_WIDTH_DP = 260f
private const val POWER_BUTTON_Y_RATIO = 0.23f
private const val POWER_BUTTON_H_RATIO = 0.065f
private const val VOLUME_BUTTON_Y_RATIO = 0.33f
private const val VOLUME_BUTTON_H_RATIO = 0.125f

private val PowerButtonColor = Color(0xFF565A64)
private val VolumeButtonColor = Color(0xFF4B4F58)
private val FrameGradientTop = Color(0xFF4C505A)
private val FrameGradientMid = Color(0xFF23262D)
private val FrameGradientBottom = Color(0xFF3E424B)
private val BezelBackgroundColor = Color(0xFF0A0B0E)
private val SpeakerColor = Color(0xFF1E2128)
private val CameraOuterColor = Color(0xFF050608)
private val CameraRingColor = Color(0xFF232834)
private val CameraLensColor = Color(0xFF1F2B3E)

@Composable
internal fun AdaptivePixel10ProMockup(
	maxAvailableWidth: Dp,
	maxAvailableHeight: Dp,
	modifier: Modifier = Modifier,
	content: @Composable () -> Unit,
) {
	val targetHeight = minOf(a = maxAvailableHeight, b = maxAvailableWidth / PIXEL_10_PRO_ASPECT_RATIO)
		.coerceAtLeast(1.dp)
	val targetWidth = targetHeight * PIXEL_10_PRO_ASPECT_RATIO
	val scale = targetWidth.value / PIXEL_BASE_WIDTH_DP
	val baseDensity = LocalDensity.current

	// Scale canonical 260dp Pixel 10 Pro geometry proportionally to any viewport.
	Box(
		modifier = modifier.size(width = targetWidth, height = targetHeight),
		contentAlignment = Alignment.Center,
	) {
		CompositionLocalProvider(
			LocalDensity provides Density(
				density = baseDensity.density * scale,
				fontScale = 1f,
			),
		) {
			Pixel10ProFrame(content = content)
		}
	}
}

@Composable
private fun Pixel10ProFrame(content: @Composable () -> Unit) {
	val baseHeight = (PIXEL_BASE_WIDTH_DP / PIXEL_10_PRO_ASPECT_RATIO).dp
	val outerRadius = 38.dp
	val bezelPadding = 8.dp
	val screenRadius = outerRadius - bezelPadding

	Box(
		modifier = Modifier.size(width = PIXEL_BASE_WIDTH_DP.dp, height = baseHeight),
		contentAlignment = Alignment.Center,
	) {
		Canvas(modifier = Modifier.fillMaxSize()) {
			val buttonWidth = 3.dp.toPx()
			val x = size.width - 0.5.dp.toPx()
			drawRoundRect(
				color = PowerButtonColor,
				topLeft = Offset(x, size.height * POWER_BUTTON_Y_RATIO),
				size = Size(width = buttonWidth, height = size.height * POWER_BUTTON_H_RATIO),
				cornerRadius = CornerRadius(2.dp.toPx()),
			)
			drawRoundRect(
				color = VolumeButtonColor,
				topLeft = Offset(x, size.height * VOLUME_BUTTON_Y_RATIO),
				size = Size(width = buttonWidth, height = size.height * VOLUME_BUTTON_H_RATIO),
				cornerRadius = CornerRadius(2.dp.toPx()),
			)
		}

		Box(
			modifier = Modifier
				.fillMaxSize()
				.padding(end = 2.dp)
				.clip(RoundedCornerShape(outerRadius))
				.background(
					brush = Brush.linearGradient(
						colors = listOf(FrameGradientTop, FrameGradientMid, FrameGradientBottom),
					),
				)
				.padding(2.dp)
				.clip(RoundedCornerShape(outerRadius - 2.dp))
				.background(BezelBackgroundColor)
				.padding(bezelPadding - 2.dp),
		) {
			Box(
				modifier = Modifier
					.fillMaxSize()
					.clip(RoundedCornerShape(screenRadius)),
			) {
				content()
				PixelTopCutoutOverlay(modifier = Modifier.align(Alignment.TopCenter))
			}
		}
	}
}

@Composable
private fun PixelTopCutoutOverlay(modifier: Modifier = Modifier) {
	Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
		Box(
			modifier = Modifier
				.padding(top = 2.dp)
				.size(width = 36.dp, height = 2.dp)
				.clip(CircleShape)
				.background(SpeakerColor),
		)
		Box(
			modifier = Modifier
				.padding(top = 10.dp)
				.size(10.dp)
				.clip(CircleShape)
				.background(CameraOuterColor)
				.border(0.8.dp, CameraRingColor, CircleShape),
			contentAlignment = Alignment.Center,
		) {
			Box(
				modifier = Modifier
					.size(3.dp)
					.clip(CircleShape)
					.background(CameraLensColor),
			)
		}
	}
}
