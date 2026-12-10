package com.coolApps.MultipleAlarmClock.presentation.settings

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coolApps.MultipleAlarmClock.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsTopBar(
	title: String,
	scrollBehavior: TopAppBarScrollBehavior,
	onNavigateBack: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	TopAppBar(
		modifier = modifier,
		title = {
			Text(
				text = title,
				style = MaterialTheme.typography.headlineSmall,
				fontWeight = FontWeight.ExtraBold,
			)
		},
		navigationIcon = {
			IconButton(
				onClick = {
					view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
					onNavigateBack()
				},
			) {
				Icon(
					imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
					contentDescription = stringResource(R.string.settings_back_desc),
				)
			}
		},
		colors = TopAppBarDefaults.topAppBarColors(
			containerColor = Color.Transparent,
			scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
		),
		scrollBehavior = scrollBehavior,
	)
}

@Composable
internal fun SettingsSection(
	title: String,
	modifier: Modifier = Modifier,
	content: @Composable ColumnScope.() -> Unit,
) {
	Column(
		modifier = modifier.fillMaxWidth(),
		verticalArrangement = Arrangement.spacedBy(10.dp),
	) {
		Text(
			text = title.uppercase(LocalLocale.current.platformLocale),
			style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.8.sp),
			color = MaterialTheme.colorScheme.primary,
			fontWeight = FontWeight.ExtraBold,
			modifier = Modifier.padding(start = 8.dp, bottom = 2.dp),
		)
		content()
	}
}

@Composable
internal fun SettingsIconBox(
	icon: ImageVector,
	containerColor: Color,
	iconTint: Color,
	modifier: Modifier = Modifier,
	boxSize: Dp = 46.dp,
	cornerRadius: Dp = 14.dp,
	iconSize: Dp = 24.dp,
) {
	Box(
		modifier = modifier
			.size(boxSize)
			.clip(RoundedCornerShape(cornerRadius))
			.background(containerColor),
		contentAlignment = Alignment.Center,
	) {
		Icon(
			imageVector = icon,
			contentDescription = null,
			tint = iconTint,
			modifier = Modifier.size(iconSize),
		)
	}
}

@Composable
internal fun SettingsChevronBadge(
	modifier: Modifier = Modifier,
	isEmphasized: Boolean = false,
) {
	Surface(
		shape = RoundedCornerShape(10.dp),
		color = if (isEmphasized) {
			MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
		} else {
			MaterialTheme.colorScheme.surfaceContainerHighest
		},
		modifier = modifier.size(32.dp),
	) {
		Box(contentAlignment = Alignment.Center) {
			Icon(
				imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
				contentDescription = null,
				modifier = Modifier.size(20.dp),
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsListItem(
	icon: ImageVector,
	title: String,
	modifier: Modifier = Modifier,
	subtitle: String? = null,
	onClick: (() -> Unit)? = null,
	isEmphasized: Boolean = false,
	topCorner: Dp = 24.dp,
	bottomCorner: Dp = 24.dp,
	trailing: (@Composable () -> Unit)? = null,
	footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
	val interactionSource = remember { MutableInteractionSource() }
	val isPressed by interactionSource.collectIsPressedAsState()
	val isInteractive = isPressed && onClick != null
	val animatedTopCorner by animateDpAsState(
		targetValue = if (isInteractive) 16.dp else topCorner,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "topCorner",
	)
	val animatedBottomCorner by animateDpAsState(
		targetValue = if (isInteractive) 16.dp else bottomCorner,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "bottomCorner",
	)
	val scale by animateFloatAsState(
		targetValue = if (isInteractive) 0.98f else 1f,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "itemScale",
	)
	val colors = rememberSettingsItemColors(isEmphasized)
	val shape = RoundedCornerShape(
		topStart = animatedTopCorner,
		topEnd = animatedTopCorner,
		bottomStart = animatedBottomCorner,
		bottomEnd = animatedBottomCorner,
	)
	val clickableModifier = onClick?.let { click ->
		Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = click)
	} ?: Modifier

	Surface(
		modifier = modifier
			.fillMaxWidth()
			.graphicsLayer {
				scaleX = scale
				scaleY = scale
			}
			.clip(shape)
			.then(clickableModifier),
		shape = shape,
		color = colors.containerColor,
		border = colors.border,
		tonalElevation = 0.dp,
		shadowElevation = 0.dp,
	) {
		Column(modifier = Modifier.fillMaxWidth()) {
			SettingsListItemRow(
				icon = icon,
				title = title,
				subtitle = subtitle,
				isEmphasized = isEmphasized,
				colors = colors,
				trailing = trailing,
			)
			footer?.invoke(this)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun rememberSettingsItemColors(isEmphasized: Boolean): SettingsItemColors {
	val containerColor by animateColorAsState(
		targetValue = if (isEmphasized) {
			MaterialTheme.colorScheme.primaryContainer
		} else {
			MaterialTheme.colorScheme.surfaceContainerLow
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "itemBg",
	)
	val contentColor by animateColorAsState(
		targetValue = if (isEmphasized) {
			MaterialTheme.colorScheme.onPrimaryContainer
		} else {
			MaterialTheme.colorScheme.onSurface
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "itemContent",
	)
	return SettingsItemColors(
		containerColor = containerColor,
		contentColor = contentColor,
		iconContainerColor = if (isEmphasized) {
			MaterialTheme.colorScheme.primary
		} else {
			MaterialTheme.colorScheme.secondaryContainer
		},
		iconTint = if (isEmphasized) {
			MaterialTheme.colorScheme.onPrimary
		} else {
			MaterialTheme.colorScheme.onSecondaryContainer
		},
		border = if (isEmphasized) {
			BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
		} else {
			null
		},
	)
}

@Composable
private fun SettingsListItemRow(
	icon: ImageVector,
	title: String,
	subtitle: String?,
	isEmphasized: Boolean,
	colors: SettingsItemColors,
	trailing: (@Composable () -> Unit)?,
) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 18.dp, vertical = 16.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		SettingsIconBox(
			icon = icon,
			containerColor = colors.iconContainerColor,
			iconTint = colors.iconTint,
		)
		Spacer(modifier = Modifier.width(16.dp))
		Column(modifier = Modifier.weight(1f)) {
			Text(
				text = title,
				style = MaterialTheme.typography.titleMedium,
				color = colors.contentColor,
				fontWeight = if (isEmphasized) FontWeight.ExtraBold else FontWeight.Bold,
			)
			if (subtitle != null) {
				Spacer(modifier = Modifier.height(3.dp))
				Text(
					text = subtitle,
					style = MaterialTheme.typography.bodyMedium,
					color = colors.contentColor.copy(alpha = 0.76f),
				)
			}
		}
		if (trailing != null) {
			Spacer(modifier = Modifier.width(12.dp))
			CompositionLocalProvider(LocalContentColor provides colors.contentColor) {
				trailing()
			}
		}
	}
}

private data class SettingsItemColors(
	val containerColor: Color,
	val contentColor: Color,
	val iconContainerColor: Color,
	val iconTint: Color,
	val border: BorderStroke?,
)
