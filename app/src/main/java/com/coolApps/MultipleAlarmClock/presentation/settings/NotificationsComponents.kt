package com.coolApps.MultipleAlarmClock.presentation.settings

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NotificationsDisabledBanner(
	onOpenSettings: () -> Unit,
	modifier: Modifier = Modifier,
) {
	Surface(
		modifier = modifier.fillMaxWidth(),
		shape = RoundedCornerShape(24.dp),
		color = MaterialTheme.colorScheme.errorContainer,
		border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.28f)),
	) {
		Column(
			modifier = Modifier
				.fillMaxWidth()
				.padding(18.dp),
			verticalArrangement = Arrangement.spacedBy(14.dp),
		) {
			Row(
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(14.dp),
			) {
				SettingsIconBox(
					icon = Icons.Outlined.NotificationsOff,
					containerColor = MaterialTheme.colorScheme.error,
					iconTint = MaterialTheme.colorScheme.onError,
					boxSize = 44.dp,
					cornerRadius = 12.dp,
				)
				Column(modifier = Modifier.weight(1f)) {
					Text(
						text = stringResource(R.string.notifications_disabled_title),
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.Bold,
						color = MaterialTheme.colorScheme.onErrorContainer,
					)
					Spacer(modifier = Modifier.height(2.dp))
					Text(
						text = stringResource(R.string.notifications_disabled_subtitle),
						style = MaterialTheme.typography.bodyMedium,
						color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.84f),
					)
				}
			}
			FilledTonalButton(
				onClick = onOpenSettings,
				shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
			) {
				Text(
					text = stringResource(R.string.notifications_disabled_action),
					fontWeight = FontWeight.Bold,
				)
			}
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AlarmNotificationCard(
	isChannelMuted: Boolean,
	onOpenChannelSettings: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val containerColor by animateColorAsState(
		targetValue = if (isChannelMuted) {
			MaterialTheme.colorScheme.errorContainer
		} else {
			MaterialTheme.colorScheme.surfaceContainerLow
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "alarmCardBg",
	)
	val contentColor = if (isChannelMuted) {
		MaterialTheme.colorScheme.onErrorContainer
	} else {
		MaterialTheme.colorScheme.onSurface
	}
	Surface(
		modifier = modifier.fillMaxWidth(),
		shape = RoundedCornerShape(24.dp),
		color = containerColor,
	) {
		Column(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 18.dp, vertical = 16.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp),
		) {
			AlarmNotificationHeader(isChannelMuted = isChannelMuted, contentColor = contentColor)
			if (isChannelMuted) {
				FilledTonalButton(
					onClick = onOpenChannelSettings,
					shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
				) {
					Text(
						text = stringResource(R.string.notifications_alarm_muted_action),
						fontWeight = FontWeight.Bold,
					)
				}
			}
		}
	}
}

@Composable
private fun AlarmNotificationHeader(
	isChannelMuted: Boolean,
	contentColor: Color,
) {
	val iconBg = if (isChannelMuted) {
		MaterialTheme.colorScheme.error
	} else {
		MaterialTheme.colorScheme.primaryContainer
	}
	val iconTint = if (isChannelMuted) {
		MaterialTheme.colorScheme.onError
	} else {
		MaterialTheme.colorScheme.onPrimaryContainer
	}
	val subtitleRes = if (isChannelMuted) {
		R.string.notifications_alarm_muted_subtitle
	} else {
		R.string.notifications_alarm_subtitle
	}
	Row(
		modifier = Modifier.fillMaxWidth(),
		verticalAlignment = Alignment.CenterVertically,
	) {
		SettingsIconBox(
			icon = Icons.Outlined.Alarm,
			containerColor = iconBg,
			iconTint = iconTint,
		)
		Spacer(modifier = Modifier.width(16.dp))
		Column(modifier = Modifier.weight(1f)) {
			Text(
				text = stringResource(R.string.notifications_alarm_title),
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.Bold,
				color = contentColor,
			)
			Spacer(modifier = Modifier.height(3.dp))
			Text(
				text = stringResource(subtitleRes),
				style = MaterialTheme.typography.bodyMedium,
				color = contentColor.copy(alpha = 0.78f),
			)
		}
		if (!isChannelMuted) {
			Spacer(modifier = Modifier.width(12.dp))
			AlwaysOnPill()
		}
	}
}

@Composable
private fun AlwaysOnPill() {
	Surface(
		shape = CircleShape,
		color = MaterialTheme.colorScheme.secondaryContainer,
		contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
	) {
		Row(
			modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(4.dp),
		) {
			Icon(
				imageVector = Icons.Rounded.Lock,
				contentDescription = null,
				modifier = Modifier.size(14.dp),
			)
			Text(
				text = stringResource(R.string.notifications_alarm_always_on),
				style = MaterialTheme.typography.labelMedium,
				fontWeight = FontWeight.Bold,
			)
		}
	}
}

@Composable
internal fun ToggleableNotificationRow(
	icon: ImageVector,
	title: String,
	subtitle: String,
	isChecked: Boolean,
	onCheckedChange: (Boolean) -> Unit,
	onOpenChannelSettings: () -> Unit,
	modifier: Modifier = Modifier,
	isChannelMuted: Boolean = false,
	topCorner: Dp = 24.dp,
	bottomCorner: Dp = 24.dp,
) {
	val view = LocalView.current
	SettingsListItem(
		icon = icon,
		title = title,
		subtitle = subtitle,
		onClick = {
			view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
			onCheckedChange(!isChecked)
		},
		topCorner = topCorner,
		bottomCorner = bottomCorner,
		modifier = modifier.semantics {
			role = Role.Switch
			toggleableState = ToggleableState(isChecked)
		},
		trailing = {
			Switch(checked = isChecked, onCheckedChange = null)
		},
		footer = if (isChannelMuted) {
			{ MutedChannelAction(onClick = onOpenChannelSettings) }
		} else {
			null
		},
	)
}

@Composable
private fun MutedChannelAction(
	onClick: () -> Unit,
) {
	val view = LocalView.current
	val chipShape = RoundedCornerShape(12.dp)
	Surface(
		modifier = Modifier
			.padding(start = 18.dp, end = 18.dp, bottom = 14.dp)
			.clip(chipShape)
			.clickable {
				view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
				onClick()
			},
		shape = chipShape,
		color = MaterialTheme.colorScheme.errorContainer,
		contentColor = MaterialTheme.colorScheme.onErrorContainer,
	) {
		Row(
			modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(8.dp),
		) {
			Icon(
				imageVector = Icons.Rounded.WarningAmber,
				contentDescription = null,
				modifier = Modifier.size(16.dp),
			)
			Text(
				text = stringResource(R.string.notifications_channel_muted_action),
				style = MaterialTheme.typography.labelMedium,
				fontWeight = FontWeight.Bold,
			)
		}
	}
}
