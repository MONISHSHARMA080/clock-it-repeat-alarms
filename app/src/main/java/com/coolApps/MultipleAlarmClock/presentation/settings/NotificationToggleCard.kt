package com.coolApps.MultipleAlarmClock.presentation.settings

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OptionalNotificationToggleCard(
	spec: NotificationToggleItemSpec,
	onCheckedChange: (Boolean) -> Unit,
	onOpenChannelSettings: (String) -> Unit,
	modifier: Modifier = Modifier,
) {
	val interactionSource = remember { MutableInteractionSource() }
	val isPressed by interactionSource.collectIsPressedAsState()
	val transition = updateTransition(targetState = spec.isChecked, label = "notification_toggle")
	val shape = rememberAnimatedCardShape(
		isChecked = spec.isChecked,
		isPressed = isPressed,
		topCorner = spec.topCorner,
		bottomCorner = spec.bottomCorner,
	)
	val scale by animateFloatAsState(
		targetValue = if (isPressed) 0.98f else 1f,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "toggleScale",
	)
	val colorSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
	val containerColor by transition.animateColor(transitionSpec = { colorSpec }, label = "bg") { enabled ->
		if (enabled) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
	}
	val contentColor by transition.animateColor(transitionSpec = { colorSpec }, label = "fg") { enabled ->
		if (enabled) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
	}
	val badgeCorner by transition.animateDp(
		transitionSpec = { MaterialTheme.motionScheme.fastSpatialSpec() },
		label = "badgeCorner",
	) { enabled ->
		if (enabled) 24.dp else 14.dp
	}

	Surface(
		shape = shape,
		color = containerColor,
		contentColor = contentColor,
		modifier = modifier
			.fillMaxWidth()
			.graphicsLayer {
				scaleX = scale
				scaleY = scale
			},
	) {
		ToggleCardBody(
			spec = spec,
			badgeCorner = badgeCorner.coerceAtLeast(0.dp),
			interactionSource = interactionSource,
			onCheckedChange = onCheckedChange,
			onOpenChannelSettings = onOpenChannelSettings,
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun rememberAnimatedCardShape(
	isChecked: Boolean,
	isPressed: Boolean,
	topCorner: Dp,
	bottomCorner: Dp,
): RoundedCornerShape {
	val targetTop = when {
		isPressed -> 16.dp
		isChecked -> topCorner.coerceAtLeast(18.dp)
		else -> topCorner
	}
	val targetBottom = when {
		isPressed -> 16.dp
		isChecked -> bottomCorner.coerceAtLeast(18.dp)
		else -> bottomCorner
	}
	val animatedTop by animateDpAsState(
		targetValue = targetTop,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "topCorner",
	)
	val animatedBottom by animateDpAsState(
		targetValue = targetBottom,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "bottomCorner",
	)
	return RoundedCornerShape(
		topStart = animatedTop.coerceAtLeast(0.dp),
		topEnd = animatedTop.coerceAtLeast(0.dp),
		bottomStart = animatedBottom.coerceAtLeast(0.dp),
		bottomEnd = animatedBottom.coerceAtLeast(0.dp),
	)
}

@Composable
private fun ToggleCardBody(
	spec: NotificationToggleItemSpec,
	badgeCorner: Dp,
	interactionSource: MutableInteractionSource,
	onCheckedChange: (Boolean) -> Unit,
	onOpenChannelSettings: (String) -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	val badgeBg = if (spec.isChecked) {
		MaterialTheme.colorScheme.secondary
	} else {
		MaterialTheme.colorScheme.surfaceContainerHighest
	}
	val badgeFg = if (spec.isChecked) {
		MaterialTheme.colorScheme.onSecondary
	} else {
		MaterialTheme.colorScheme.onSurfaceVariant
	}
	val mutedChannelId = spec.mutedChannelId

	Column(modifier = modifier.fillMaxWidth()) {
		Row(
			modifier = Modifier
				.fillMaxWidth()
				.toggleable(
					value = spec.isChecked,
					interactionSource = interactionSource,
					indication = null,
					role = Role.Switch,
					onValueChange = { next ->
						view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
						onCheckedChange(next)
					},
				)
				.padding(horizontal = 18.dp, vertical = 16.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {
			NotificationBadge(
				icon = spec.icon,
				containerColor = badgeBg,
				contentColor = badgeFg,
				cornerRadius = badgeCorner,
			)
			Spacer(Modifier.width(16.dp))
			ToggleCardText(
				title = stringResource(spec.titleRes),
				subtitle = stringResource(spec.subtitleRes),
				isChecked = spec.isChecked,
				modifier = Modifier.weight(1f),
			)
			Spacer(Modifier.width(12.dp))
			Switch(checked = spec.isChecked, onCheckedChange = null)
		}

		if (spec.isChecked && mutedChannelId != null) {
			MutedInAndroidChip(
				onClick = {
					view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
					onOpenChannelSettings(mutedChannelId)
				},
				modifier = Modifier.padding(start = 82.dp, end = 18.dp, bottom = 14.dp),
			)
		}
	}
}

@Composable
private fun ToggleCardText(
	title: String,
	subtitle: String,
	isChecked: Boolean,
	modifier: Modifier = Modifier,
) {
	val contentColor = LocalContentColor.current
	Column(modifier = modifier) {
		Text(
			text = title,
			style = MaterialTheme.typography.titleMedium,
			fontWeight = if (isChecked) FontWeight.ExtraBold else FontWeight.SemiBold,
		)
		Spacer(Modifier.height(2.dp))
		Text(
			text = subtitle,
			style = MaterialTheme.typography.bodyMedium,
			color = contentColor.copy(alpha = 0.78f),
		)
	}
}

@Composable
private fun MutedInAndroidChip(
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	Surface(
		onClick = onClick,
		shape = RoundedCornerShape(10.dp),
		color = MaterialTheme.colorScheme.errorContainer,
		contentColor = MaterialTheme.colorScheme.onErrorContainer,
		modifier = modifier,
	) {
		Row(
			modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(6.dp),
		) {
			Icon(
				imageVector = Icons.Rounded.NotificationsOff,
				contentDescription = null,
				modifier = Modifier.size(16.dp),
			)
			Text(
				text = stringResource(R.string.notification_settings_muted_in_android),
				style = MaterialTheme.typography.labelMedium,
				fontWeight = FontWeight.Bold,
			)
		}
	}
}
