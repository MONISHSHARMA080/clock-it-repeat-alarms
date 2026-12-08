package com.coolApps.MultipleAlarmClock.presentation.picker.missions

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

private const val TWO_PI = (2.0 * PI).toFloat()
private const val TYPING_PHRASE = "WAKE UP"

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlarmMission.expressiveBackdropShape(): Shape = when (this) {
	AlarmMission.RANDOM -> MaterialShapes.VerySunny.toShape()
	AlarmMission.SHAKE -> MaterialShapes.SoftBurst.toShape()
	AlarmMission.TYPING -> MaterialShapes.Clover4Leaf.toShape()
	AlarmMission.MATH -> MaterialShapes.Cookie6Sided.toShape()
	AlarmMission.ITEM_HUNT -> MaterialShapes.Flower.toShape()
	AlarmMission.PUSH_UPS -> MaterialShapes.Cookie4Sided.toShape()
}

@Composable
@ReadOnlyComposable
fun AlarmMission.expressiveAccentContainerColor(): Color = when (this) {
	AlarmMission.RANDOM, AlarmMission.SHAKE -> MaterialTheme.colorScheme.primaryContainer
	AlarmMission.TYPING, AlarmMission.ITEM_HUNT -> MaterialTheme.colorScheme.secondaryContainer
	AlarmMission.MATH, AlarmMission.PUSH_UPS -> MaterialTheme.colorScheme.tertiaryContainer
}

@Composable
fun MissionIllustration(
	mission: AlarmMission,
	isSelected: Boolean,
	modifier: Modifier = Modifier,
) {
	val cardColor = if (isSelected) {
		MaterialTheme.colorScheme.surfaceContainerLowest
	} else {
		MaterialTheme.colorScheme.surfaceContainerHigh
	}
	when (mission) {
		AlarmMission.RANDOM -> RandomMissionIllustration(isSelected = isSelected, cardColor = cardColor, modifier = modifier)
		AlarmMission.SHAKE -> ShakeMissionIllustration(isSelected = isSelected, cardColor = cardColor, modifier = modifier)
		AlarmMission.TYPING -> TypingMissionIllustration(isSelected = isSelected, cardColor = cardColor, modifier = modifier)
		AlarmMission.MATH -> MathMissionIllustration(isSelected = isSelected, cardColor = cardColor, modifier = modifier)
		AlarmMission.ITEM_HUNT -> ItemHuntMissionIllustration(isSelected = isSelected, cardColor = cardColor, modifier = modifier)
		AlarmMission.PUSH_UPS -> PushUpsMissionIllustration(isSelected = isSelected, modifier = modifier)
	}
}

@Composable
private fun rememberMissionPhase(
	isActive: Boolean,
	durationMillis: Int,
	initialValue: Float = 0f,
	targetValue: Float = 1f,
	restValue: Float = initialValue,
	repeatMode: RepeatMode = RepeatMode.Reverse,
	easing: Easing = FastOutSlowInEasing,
): State<Float> = if (isActive) {
	rememberInfiniteTransition(label = "mission_phase").animateFloat(
		initialValue = initialValue,
		targetValue = targetValue,
		animationSpec = infiniteRepeatable(animation = tween(durationMillis = durationMillis, easing = easing), repeatMode = repeatMode),
		label = "mission_phase_value",
	)
} else {
	remember(restValue) { mutableFloatStateOf(restValue) }
}

@Composable
private fun ShakeMissionIllustration(
	isSelected: Boolean,
	cardColor: Color,
	modifier: Modifier = Modifier,
) {
	val phase = rememberMissionPhase(isActive = isSelected, durationMillis = 1500, targetValue = TWO_PI, restValue = 0f, repeatMode = RepeatMode.Restart, easing = LinearEasing)
	val colors = MaterialTheme.colorScheme

	Canvas(modifier = modifier.fillMaxSize()) {
		val sinPhase = sin(phase.value.toDouble()).toFloat()
		val cx = size.width / 2f + (sinPhase * 4f).dp.toPx()
		val cy = size.height / 2f
		val phoneW = size.minDimension * 0.42f
		val phoneH = size.minDimension * 0.72f
		val radius = CornerRadius(x = phoneW * 0.22f)
		val waveAlpha = 0.40f + 0.45f * abs(sinPhase)
		val fillRatio = 0.60f + 0.30f * abs(sinPhase)
		val innerStroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
		val outerStroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)

		listOf(-1f, 1f).forEach { dir ->
			val arcX = cx + dir * (phoneW * 0.78f)
			val innerSize = Size(width = 20.dp.toPx(), height = phoneH * 0.56f)
			val outerSize = Size(width = 26.dp.toPx(), height = phoneH * 0.72f)
			drawArc(color = colors.primary.copy(alpha = waveAlpha), startAngle = if (dir < 0f) 140f else -40f, sweepAngle = 80f, useCenter = false, topLeft = Offset(x = arcX - 10.dp.toPx(), y = cy - innerSize.height / 2f), size = innerSize, style = innerStroke)
			drawArc(color = colors.secondary.copy(alpha = waveAlpha * 0.65f), startAngle = if (dir < 0f) 145f else -35f, sweepAngle = 70f, useCenter = false, topLeft = Offset(x = arcX + dir * 7.dp.toPx() - 13.dp.toPx(), y = cy - outerSize.height / 2f), size = outerSize, style = outerStroke)
		}

		rotate(degrees = sinPhase * 14f, pivot = Offset(x = cx, y = cy)) {
			val topLeft = Offset(x = cx - phoneW / 2f, y = cy - phoneH / 2f)
			val phoneSize = Size(width = phoneW, height = phoneH)
			val speakerY = topLeft.y + phoneH * 0.12f
			val barW = phoneW * 0.68f
			val barH = phoneH * 0.14f
			val barOrigin = Offset(x = cx - barW / 2f, y = cy - barH / 2f)
			val barRadius = CornerRadius(x = barH / 2f)

			drawRoundRect(color = cardColor, topLeft = topLeft, size = phoneSize, cornerRadius = radius)
			drawRoundRect(color = colors.primary, topLeft = topLeft, size = phoneSize, cornerRadius = radius, style = Stroke(width = 2.dp.toPx()))
			drawLine(color = colors.onSurfaceVariant.copy(alpha = 0.45f), start = Offset(x = cx - phoneW * 0.16f, y = speakerY), end = Offset(x = cx + phoneW * 0.16f, y = speakerY), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
			drawRoundRect(color = colors.surfaceVariant, topLeft = barOrigin, size = Size(width = barW, height = barH), cornerRadius = barRadius)
			drawRoundRect(color = colors.primary, topLeft = barOrigin, size = Size(width = barW * fillRatio, height = barH), cornerRadius = barRadius)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TypingMissionIllustration(
	isSelected: Boolean,
	cardColor: Color,
	modifier: Modifier = Modifier,
) {
	val phase = rememberMissionPhase(isActive = isSelected, durationMillis = 2200, restValue = 1f, repeatMode = RepeatMode.Restart, easing = LinearEasing)
	val colors = MaterialTheme.colorScheme
	val step = (phase.value * (TYPING_PHRASE.length + 1)).toInt()
	val visibleCount = if (isSelected) step.coerceIn(minimumValue = 1, maximumValue = TYPING_PHRASE.length) else TYPING_PHRASE.length

	Column(
		modifier = modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.Center,
	) {
		Surface(shape = RoundedCornerShape(size = 12.dp), color = cardColor, modifier = Modifier.fillMaxWidth(fraction = 0.88f)) {
			Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
				Text(text = TYPING_PHRASE.take(visibleCount), style = MaterialTheme.typography.labelLargeEmphasized.copy(fontFeatureSettings = "tnum"), color = colors.onSurface, maxLines = 1)
				Spacer(modifier = Modifier.width(width = 2.dp))
				Box(
					modifier = Modifier.width(width = 2.dp).height(height = 14.dp).graphicsLayer {
						val blinkCycle = (phase.value * 6f).toInt()
						val blinkAlpha = if (!isSelected || blinkCycle % 2 == 0) 1f else 0.15f
						alpha = blinkAlpha
					}.background(color = colors.primary, shape = RoundedCornerShape(size = 1.dp)),
				)
			}
		}

		Spacer(modifier = Modifier.height(height = 10.dp))

		Canvas(modifier = Modifier.fillMaxWidth(fraction = 0.84f).height(height = 34.dp)) {
			val activeKey = if (isSelected) (phase.value * 9f).toInt() % 9 else -1
			val gap = 4.dp.toPx()
			val rowCounts = listOf(5, 4, 3)
			val keyH = (size.height - gap * 2f) / rowCounts.size
			val corner = CornerRadius(x = 3.dp.toPx())
			var keyIdx = 0

			rowCounts.forEachIndexed { row, count ->
				val totalW = size.width * if (row == 2) 0.72f else 1f - row * 0.08f
				val startX = (size.width - totalW) / 2f
				val keyW = (totalW - gap * (count - 1)) / count
				val y = row * (keyH + gap)
				repeat(count) { col ->
					val isHighlighted = keyIdx == activeKey
					drawRoundRect(color = if (isHighlighted) colors.primary else colors.surfaceContainerHighest, topLeft = Offset(x = startX + col * (keyW + gap), y = y), size = Size(width = keyW, height = keyH), cornerRadius = corner)
					keyIdx++
				}
			}
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MathMissionIllustration(
	isSelected: Boolean,
	cardColor: Color,
	modifier: Modifier = Modifier,
) {
	val progress = rememberMissionPhase(isActive = isSelected, durationMillis = 2200, restValue = 0f)
	val isAnswered = isSelected && progress.value > 0.55f
	val colors = MaterialTheme.colorScheme

	Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 10.dp).graphicsLayer {
				val bobY = -progress.value * 3.dp.toPx()
				translationY = bobY
			}.size(size = 22.dp).background(color = colors.tertiaryContainer, shape = CircleShape),
		) {
			Text(text = "×", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = colors.onTertiaryContainer)
		}

		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 10.dp).graphicsLayer {
				val bobY = progress.value * 3.dp.toPx()
				translationY = bobY
			}.size(size = 22.dp).background(color = colors.secondaryContainer, shape = CircleShape),
		) {
			Text(text = "+", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = colors.onSecondaryContainer)
		}

		Surface(shape = RoundedCornerShape(size = 16.dp), color = cardColor, tonalElevation = 2.dp) {
			Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
				Text(text = "14 + 27", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = colors.onSurfaceVariant)
				Spacer(modifier = Modifier.height(height = 2.dp))
				Text(text = if (isAnswered) "= 41" else "= ?", style = MaterialTheme.typography.titleMediumEmphasized.copy(fontFeatureSettings = "tnum"), color = colors.primary)
			}
		}
	}
}

@Composable
private fun ItemHuntMissionIllustration(
	isSelected: Boolean,
	cardColor: Color,
	modifier: Modifier = Modifier,
) {
	val scanFraction = rememberMissionPhase(isActive = isSelected, durationMillis = 1900, initialValue = 0.18f, targetValue = 0.82f, restValue = 0.5f)
	val potPath = remember { Path() }
	val colors = MaterialTheme.colorScheme

	Canvas(modifier = modifier.fillMaxSize()) {
		val cx = size.width / 2f
		val cy = size.height / 2f
		val boxSize = size.minDimension * 0.78f
		val left = cx - boxSize / 2f
		val top = cy - boxSize / 2f
		val potTopW = boxSize * 0.34f
		val potBottomW = boxSize * 0.24f
		val potTopY = cy + boxSize * 0.08f
		val potBottomY = potTopY + boxSize * 0.26f

		drawRoundRect(color = cardColor, topLeft = Offset(x = left, y = top), size = Size(width = boxSize, height = boxSize), cornerRadius = CornerRadius(x = 14.dp.toPx()))
		potPath.reset()
		potPath.moveTo(x = cx - potTopW / 2f, y = potTopY)
		potPath.lineTo(x = cx + potTopW / 2f, y = potTopY)
		potPath.lineTo(x = cx + potBottomW / 2f, y = potBottomY)
		potPath.lineTo(x = cx - potBottomW / 2f, y = potBottomY)
		potPath.close()
		drawPath(path = potPath, color = colors.tertiary)
		drawRoundRect(color = colors.tertiaryContainer, topLeft = Offset(x = cx - potTopW * 0.56f, y = potTopY - 4.dp.toPx()), size = Size(width = potTopW * 1.12f, height = 6.dp.toPx()), cornerRadius = CornerRadius(x = 3.dp.toPx()))

		val stemBaseY = potTopY - 4.dp.toPx()
		drawLine(color = colors.secondary, start = Offset(x = cx, y = stemBaseY), end = Offset(x = cx, y = stemBaseY - boxSize * 0.28f), strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)

		val leafSize = Size(width = boxSize * 0.14f, height = boxSize * 0.26f)
		val leafAnchorY = stemBaseY - boxSize * 0.24f
		val leaves = listOf(-42f to colors.primary, 42f to colors.secondary, 0f to colors.primary)
		leaves.forEach { (angle, tint) ->
			rotate(degrees = angle, pivot = Offset(x = cx, y = leafAnchorY)) {
				drawOval(color = tint, topLeft = Offset(x = cx - leafSize.width / 2f, y = leafAnchorY - leafSize.height), size = leafSize)
			}
		}

		val scanY = top + boxSize * scanFraction.value
		val scanPad = 4.dp.toPx()
		val scanBrush = Brush.horizontalGradient(colors = listOf(Color.Transparent, colors.primary.copy(alpha = 0.75f), Color.Transparent), startX = left + scanPad, endX = left + boxSize - scanPad)
		drawLine(brush = scanBrush, start = Offset(x = left + scanPad, y = scanY), end = Offset(x = left + boxSize - scanPad, y = scanY), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)

		val bracketLen = boxSize * 0.2f
		val inset = 2.dp.toPx()
		val strokeW = 2.6.dp.toPx()
		val corners = listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)
		corners.forEach { (sx, sy) ->
			val cornerX = if (sx < 0f) left + inset else left + boxSize - inset
			val cornerY = if (sy < 0f) top + inset else top + boxSize - inset
			val corner = Offset(x = cornerX, y = cornerY)
			drawLine(color = colors.primary, start = corner, end = Offset(x = cornerX - sx * bracketLen, y = cornerY), strokeWidth = strokeW, cap = StrokeCap.Round)
			drawLine(color = colors.primary, start = corner, end = Offset(x = cornerX, y = cornerY - sy * bracketLen), strokeWidth = strokeW, cap = StrokeCap.Round)
		}
	}
}

@Composable
private fun PushUpsMissionIllustration(
	isSelected: Boolean,
	modifier: Modifier = Modifier,
) {
	val bend = rememberMissionPhase(isActive = isSelected, durationMillis = 900, restValue = 0.2f)
	val colors = MaterialTheme.colorScheme
	val matColor = if (isSelected) colors.onPrimaryContainer.copy(alpha = 0.25f) else colors.onSurfaceVariant.copy(alpha = 0.28f)

	Canvas(modifier = modifier.fillMaxSize()) {
		val currentBend = bend.value
		val cx = size.width / 2f
		val floorY = size.height * 0.72f
		val span = size.minDimension * 0.66f
		val matHalf = span * 0.62f

		drawLine(color = matColor, start = Offset(x = cx - matHalf, y = floorY + 2.dp.toPx()), end = Offset(x = cx + matHalf, y = floorY + 2.dp.toPx()), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)

		val toes = Offset(x = cx - span * 0.48f, y = floorY)
		val hand = Offset(x = cx + span * 0.24f, y = floorY)
		val shoulderHeight = 24.dp.toPx() * (1f - 0.56f * currentBend)
		val shoulder = Offset(x = cx + span * 0.20f, y = floorY - shoulderHeight)
		val elbow = Offset(x = hand.x - 10.dp.toPx() * currentBend - 2.dp.toPx(), y = (hand.y + shoulder.y) / 2f)

		val bodyDx = shoulder.x - toes.x
		val bodyDy = shoulder.y - toes.y
		val bodyLen = hypot(x = bodyDx.toDouble(), y = bodyDy.toDouble()).toFloat().coerceAtLeast(1f)
		val headCenter = Offset(x = shoulder.x + (bodyDx / bodyLen) * 10.dp.toPx(), y = shoulder.y + (bodyDy / bodyLen) * 10.dp.toPx() - 2.dp.toPx())

		val sparkAlpha = (1f - currentBend).coerceIn(minimumValue = 0f, maximumValue = 1f) * 0.7f
		val minSparkAlpha = 0.08f
		if (sparkAlpha > minSparkAlpha) {
			val sparkTop = shoulder.y - 12.dp.toPx() - (1f - currentBend) * 3.dp.toPx()
			val sparkTip = Offset(x = shoulder.x, y = sparkTop)
			val sparkColor = colors.primary.copy(alpha = sparkAlpha)
			drawLine(color = sparkColor, start = Offset(x = shoulder.x - 6.dp.toPx(), y = sparkTop + 4.dp.toPx()), end = sparkTip, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
			drawLine(color = sparkColor, start = sparkTip, end = Offset(x = shoulder.x + 6.dp.toPx(), y = sparkTop + 4.dp.toPx()), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
		}

		drawLine(color = colors.secondary, start = hand, end = elbow, strokeWidth = 3.4.dp.toPx(), cap = StrokeCap.Round)
		drawLine(color = colors.secondary, start = elbow, end = shoulder, strokeWidth = 3.4.dp.toPx(), cap = StrokeCap.Round)
		drawLine(color = colors.primary, start = toes, end = shoulder, strokeWidth = 4.6.dp.toPx(), cap = StrokeCap.Round)
		drawCircle(color = colors.primary, radius = 6.dp.toPx(), center = headCenter)
	}
}

@Composable
private fun RandomMissionIllustration(
	isSelected: Boolean,
	cardColor: Color,
	modifier: Modifier = Modifier,
) {
	val phase = rememberMissionPhase(isActive = isSelected, durationMillis = 2400, targetValue = TWO_PI, restValue = 0f, repeatMode = RepeatMode.Restart, easing = LinearEasing)
	val colors = MaterialTheme.colorScheme
	val accentCards = listOf(-1f to colors.secondaryContainer.copy(alpha = 0.85f), 1f to colors.tertiaryContainer.copy(alpha = 0.85f))

	Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
		accentCards.forEach { (dir, tint) ->
			Box(
				modifier = Modifier.size(size = 48.dp).graphicsLayer {
					val tilt = sin(phase.value.toDouble()).toFloat() * 6f
					val offsetX = dir * 10.dp.toPx()
					val offsetY = dir * 4.dp.toPx()
					val angle = dir * (12f + tilt * 0.4f)
					translationX = offsetX
					translationY = offsetY
					rotationZ = angle
				}.background(color = tint, shape = RoundedCornerShape(size = 16.dp)),
			)
		}

		Surface(
			shape = RoundedCornerShape(size = 18.dp),
			color = cardColor,
			tonalElevation = 2.dp,
			modifier = Modifier.size(size = 54.dp).graphicsLayer {
				val wave = sin(phase.value.toDouble()).toFloat()
				val bobY = (wave * 3f).dp.toPx()
				val angle = wave * 6f
				translationY = bobY
				rotationZ = angle
			},
		) {
			Box(contentAlignment = Alignment.Center) {
				Icon(imageVector = Icons.Rounded.Shuffle, contentDescription = null, tint = colors.primary, modifier = Modifier.size(size = 28.dp))
			}
		}
	}
}
