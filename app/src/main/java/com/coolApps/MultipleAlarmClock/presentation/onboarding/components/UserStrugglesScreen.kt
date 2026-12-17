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
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.State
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.presentation.ExpressiveAlarmTheme

private val CARD_PRESSED_CORNER = 14.dp
private val CARD_UNSELECTED_CORNER = 18.dp
private val CARD_SELECTED_CORNER = 28.dp
private const val PRESSED_SCALE = 0.98f

private data class StruggleCardVisuals(
	val cornerRadius: Dp,
	val pressScale: State<Float>,
	val containerColor: Color,
	val borderColor: Color,
	val borderWidth: Dp,
)

@Composable
fun UserStrugglesScreen(
	selectedStruggles: Set<String>,
	onStrugglesSelected: (Set<String>) -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current

	Box(
		modifier = modifier
			.fillMaxSize()
			.padding(horizontal = 16.dp),
		contentAlignment = Alignment.TopCenter,
	) {
		LazyColumn(
			modifier = Modifier
				.widthIn(max = 560.dp)
				.fillMaxSize(),
			contentPadding = PaddingValues(top = 8.dp, bottom = 140.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp),
		) {
			item(key = "struggles_header") {
				StrugglesHeader()
			}
			items(
				items = UserStruggle.entries,
				key = { it.analyticsString },
			) { struggle ->
				val isSelected = struggle.analyticsString in selectedStruggles
				StruggleStoryCard(
					struggle = struggle,
					isSelected = isSelected,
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
}

@Composable
private fun StrugglesHeader() {
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.padding(top = 4.dp, bottom = 6.dp, start = 8.dp, end = 8.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
	) {
		Text(
			text = stringResource(id = R.string.onboarding_struggles_title),
			style = MaterialTheme.typography.headlineMedium,
			textAlign = TextAlign.Center,
		)
		Spacer(modifier = Modifier.height(6.dp))
		Text(
			text = stringResource(id = R.string.onboarding_struggles_subtitle),
			style = MaterialTheme.typography.bodyLarge,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			textAlign = TextAlign.Center,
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun rememberAnimatedColor(
	selectedColor: Color,
	unselectedColor: Color,
	isSelected: Boolean,
	label: String,
): Color = animateColorAsState(
	targetValue = if (isSelected) selectedColor else unselectedColor,
	animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
	label = label,
).value

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun rememberStruggleCardVisuals(
	isSelected: Boolean,
	isPressed: Boolean,
): StruggleCardVisuals {
	val colorScheme = MaterialTheme.colorScheme
	val isDark = colorScheme.surface.luminance() < 0.5f
	val unselectedContainer = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surfaceContainerLowest
	val selectedContainer = colorScheme.primaryContainer.copy(alpha = if (isDark) 0.32f else 0.26f)
	val unselectedBorder = colorScheme.outlineVariant.copy(alpha = 0.5f)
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

	return StruggleCardVisuals(
		cornerRadius = cornerRadius,
		pressScale = pressScale,
		containerColor = rememberAnimatedColor(
			selectedColor = selectedContainer,
			unselectedColor = unselectedContainer,
			isSelected = isSelected,
			label = "struggleCardContainer",
		),
		borderColor = rememberAnimatedColor(
			selectedColor = colorScheme.primary,
			unselectedColor = unselectedBorder,
			isSelected = isSelected,
			label = "struggleCardBorder",
		),
		borderWidth = if (isSelected) 1.5.dp else 1.dp,
	)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StruggleStoryCard(
	struggle: UserStruggle,
	isSelected: Boolean,
	onToggle: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val interactionSource = remember { MutableInteractionSource() }
	val isPressed by interactionSource.collectIsPressedAsState()
	val visuals = rememberStruggleCardVisuals(isSelected = isSelected, isPressed = isPressed)
	val checkBadgeShape = MaterialShapes.Cookie9Sided.toShape()

	Surface(
		checked = isSelected,
		onCheckedChange = { onToggle() },
		interactionSource = interactionSource,
		shape = RoundedCornerShape(visuals.cornerRadius),
		color = visuals.containerColor,
		contentColor = MaterialTheme.colorScheme.onSurface,
		border = BorderStroke(width = visuals.borderWidth, color = visuals.borderColor),
		modifier = modifier
			.fillMaxWidth()
			.semantics { role = Role.Checkbox }
			.graphicsLayer {
				val currentScale = visuals.pressScale.value
				scaleX = currentScale
				scaleY = currentScale
			},
	) {
		Row(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 14.dp, vertical = 10.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(12.dp),
		) {
			StruggleIllustration(
				struggle = struggle,
				isSelected = isSelected,
				modifier = Modifier.size(76.dp),
			)
			StruggleCardCopy(struggle = struggle, isSelected = isSelected, modifier = Modifier.weight(1f))
			StruggleSelectIndicator(isSelected = isSelected, checkBadgeShape = checkBadgeShape)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StruggleCardCopy(
	struggle: UserStruggle,
	isSelected: Boolean,
	modifier: Modifier = Modifier,
) {
	Column(modifier = modifier) {
		Text(
			text = stringResource(id = struggle.titleRes),
			style = if (isSelected) MaterialTheme.typography.titleMediumEmphasized else MaterialTheme.typography.titleMedium,
			color = MaterialTheme.colorScheme.onSurface,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
		)
		Spacer(modifier = Modifier.height(3.dp))
		Text(
			text = stringResource(id = struggle.descriptionRes),
			style = MaterialTheme.typography.bodySmall,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			maxLines = 2,
			overflow = TextOverflow.Ellipsis,
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StruggleSelectIndicator(
	isSelected: Boolean,
	checkBadgeShape: Shape,
) {
	Box(
		modifier = Modifier.size(26.dp),
		contentAlignment = Alignment.Center,
	) {
		Box(
			modifier = Modifier
				.size(22.dp)
				.border(
					width = 1.75.dp,
					color = MaterialTheme.colorScheme.outlineVariant,
					shape = CircleShape,
				),
		)
		AnimatedVisibility(
			visible = isSelected,
			enter = scaleIn(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) +
				fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
			exit = scaleOut(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) +
				fadeOut(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
		) {
			Surface(
				color = MaterialTheme.colorScheme.primary,
				contentColor = MaterialTheme.colorScheme.onPrimary,
				shape = checkBadgeShape,
				modifier = Modifier.size(26.dp),
			) {
				Box(contentAlignment = Alignment.Center) {
					Icon(
						imageVector = Icons.Rounded.Check,
						contentDescription = null,
						modifier = Modifier.size(15.dp),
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
