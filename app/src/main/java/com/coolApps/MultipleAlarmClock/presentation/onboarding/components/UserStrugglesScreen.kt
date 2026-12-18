package com.coolApps.MultipleAlarmClock.presentation.onboarding.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.presentation.ExpressiveAlarmTheme

private val CARD_PRESSED_CORNER = 16.dp
private val CARD_UNSELECTED_CORNER = 22.dp
private val CARD_SELECTED_CORNER = 26.dp
private const val PRESSED_SCALE = 0.98f
private const val DARK_LUMINANCE_THRESHOLD = 0.5f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UserStrugglesScreen(
	selectedStruggles: Set<String>,
	onStrugglesSelected: (Set<String>) -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	val checkBadgeShape = MaterialShapes.Cookie9Sided.toShape()

	LazyVerticalGrid(
		columns = GridCells.Adaptive(minSize = 340.dp),
		modifier = modifier
			.fillMaxSize()
			.padding(horizontal = 20.dp),
		contentPadding = PaddingValues(top = 8.dp, bottom = 140.dp),
		horizontalArrangement = Arrangement.spacedBy(14.dp),
		verticalArrangement = Arrangement.spacedBy(14.dp),
	) {
		item(
			key = "struggles_header",
			span = { GridItemSpan(maxLineSpan) },
		) {
			StrugglesHeader()
		}
		items(
			items = UserStruggle.entries,
			key = { it.analyticsString },
		) { struggle ->
			val isSelected = struggle.analyticsString in selectedStruggles
			StruggleCard(
				struggle = struggle,
				isSelected = isSelected,
				checkBadgeShape = checkBadgeShape,
				onToggle = {
					view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
					val updated = if (isSelected) {
						selectedStruggles - struggle.analyticsString
					} else {
						selectedStruggles + struggle.analyticsString
					}
					onStrugglesSelected(updated)
				},
			)
		}
	}
}

@Composable
private fun StrugglesHeader() {
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.padding(top = 4.dp, bottom = 8.dp),
		horizontalAlignment = Alignment.Start,
	) {
		Text(
			text = stringResource(id = R.string.onboarding_struggles_title),
			style = MaterialTheme.typography.headlineMedium,
		)
		Spacer(modifier = Modifier.height(6.dp))
		Text(
			text = stringResource(id = R.string.onboarding_struggles_subtitle),
			style = MaterialTheme.typography.bodyLarge,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
		)
	}
}

private fun resolveCardCorner(
	isSelected: Boolean,
	isPressed: Boolean,
): Dp = when {
	isPressed -> CARD_PRESSED_CORNER
	isSelected -> CARD_SELECTED_CORNER
	else -> CARD_UNSELECTED_CORNER
}

@Composable
@ReadOnlyComposable
private fun resolveCardContainerColor(isSelected: Boolean): Color {
	val colorScheme = MaterialTheme.colorScheme
	return when {
		isSelected -> colorScheme.surfaceContainerHigh
		colorScheme.surface.luminance() < DARK_LUMINANCE_THRESHOLD -> colorScheme.surfaceContainerLow
		else -> colorScheme.surfaceContainerLowest
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StruggleCard(
	struggle: UserStruggle,
	isSelected: Boolean,
	checkBadgeShape: Shape,
	onToggle: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val interactionSource = remember { MutableInteractionSource() }
	val isPressed by interactionSource.collectIsPressedAsState()
	val colorScheme = MaterialTheme.colorScheme
	val cornerRadius by animateDpAsState(
		targetValue = resolveCardCorner(isSelected = isSelected, isPressed = isPressed),
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "struggleCardCorner",
	)
	val pressScale = animateFloatAsState(
		targetValue = if (isPressed) PRESSED_SCALE else 1f,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "struggleCardScale",
	)
	val containerColor by animateColorAsState(
		targetValue = resolveCardContainerColor(isSelected = isSelected),
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "struggleCardContainer",
	)
	val borderColor by animateColorAsState(
		targetValue = if (isSelected) {
			colorScheme.outline.copy(alpha = 0.55f)
		} else {
			colorScheme.outlineVariant.copy(alpha = 0.65f)
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "struggleCardBorder",
	)

	Surface(
		checked = isSelected,
		onCheckedChange = { onToggle() },
		interactionSource = interactionSource,
		shape = RoundedCornerShape(cornerRadius),
		color = containerColor,
		contentColor = colorScheme.onSurface,
		border = BorderStroke(width = if (isSelected) 1.5.dp else 1.dp, color = borderColor),
		modifier = modifier
			.fillMaxWidth()
			.semantics { role = Role.Checkbox }
			.graphicsLayer {
				val scale = pressScale.value
				scaleX = scale
				scaleY = scale
			},
	) {
		StruggleCardContent(
			struggle = struggle,
			isSelected = isSelected,
			checkBadgeShape = checkBadgeShape,
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StruggleCardContent(
	struggle: UserStruggle,
	isSelected: Boolean,
	checkBadgeShape: Shape,
) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.padding(start = 14.dp, end = 18.dp, top = 12.dp, bottom = 12.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(14.dp),
	) {
		StruggleIllustration(
			struggle = struggle,
			modifier = Modifier.size(width = 80.dp, height = 64.dp),
		)
		Text(
			text = stringResource(id = struggle.titleRes),
			style = if (isSelected) {
				MaterialTheme.typography.titleMediumEmphasized
			} else {
				MaterialTheme.typography.titleMedium
			},
			color = MaterialTheme.colorScheme.onSurface,
			maxLines = 2,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.weight(1f),
		)
		StruggleCheckBadge(isSelected = isSelected, shape = checkBadgeShape)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StruggleCheckBadge(
	isSelected: Boolean,
	shape: Shape,
) {
	Box(
		modifier = Modifier.size(28.dp),
		contentAlignment = Alignment.Center,
	) {
		AnimatedVisibility(
			visible = isSelected,
			enter = scaleIn(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) +
				fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
			exit = scaleOut(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) +
				fadeOut(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
		) {
			Surface(
				color = MaterialTheme.colorScheme.onSurface,
				contentColor = MaterialTheme.colorScheme.surface,
				shape = shape,
				modifier = Modifier.size(28.dp),
			) {
				Box(contentAlignment = Alignment.Center) {
					Icon(
						imageVector = Icons.Rounded.Check,
						contentDescription = null,
						modifier = Modifier.size(16.dp),
					)
				}
			}
		}
	}
}

@Preview(showBackground = true)
@Composable
private fun UserStrugglesScreenLightPreview() {
	ExpressiveAlarmTheme(darkTheme = false) {
		UserStrugglesScreen(
			selectedStruggles = setOf(
				UserStruggle.WAKING_UP.analyticsString,
				UserStruggle.HEAVY_SLEEPER.analyticsString,
			),
			onStrugglesSelected = {},
		)
	}
}

@Preview(showBackground = true)
@Composable
private fun UserStrugglesScreenDarkPreview() {
	ExpressiveAlarmTheme(darkTheme = true) {
		UserStrugglesScreen(
			selectedStruggles = setOf(
				UserStruggle.WAKING_UP.analyticsString,
				UserStruggle.HEAVY_SLEEPER.analyticsString,
			),
			onStrugglesSelected = {},
		)
	}
}
