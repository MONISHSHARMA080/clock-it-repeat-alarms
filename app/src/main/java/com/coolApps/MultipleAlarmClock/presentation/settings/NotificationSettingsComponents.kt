package com.coolApps.MultipleAlarmClock.presentation.settings

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.domain.model.NotificationHeroWarning

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NotificationHeroWarningBanner(
	warning: NotificationHeroWarning,
	onRequestPermission: () -> Unit,
	onOpenAppSettings: () -> Unit,
	onOpenChannelSettings: (String) -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	val (titleRes, bodyRes, ctaRes) = heroWarningStrings(warning)

	Surface(
		modifier = modifier.fillMaxWidth(),
		shape = RoundedCornerShape(24.dp),
		color = MaterialTheme.colorScheme.errorContainer,
		contentColor = MaterialTheme.colorScheme.onErrorContainer,
	) {
		Column(
			modifier = Modifier.padding(18.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp),
		) {
			Row(
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(14.dp),
			) {
				NotificationBadge(
					icon = Icons.Rounded.Warning,
					containerColor = MaterialTheme.colorScheme.error,
					contentColor = MaterialTheme.colorScheme.onError,
					cornerRadius = 14.dp,
				)
				Column(modifier = Modifier.weight(1f)) {
					Text(
						text = stringResource(titleRes),
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.ExtraBold,
					)
					Spacer(Modifier.height(2.dp))
					Text(
						text = stringResource(bodyRes),
						style = MaterialTheme.typography.bodyMedium,
						color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
					)
				}
			}

			Button(
				onClick = {
					view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
					when (warning) {
						NotificationHeroWarning.PermissionRequired -> onRequestPermission()
						NotificationHeroWarning.BlockedInSystemSettings -> onOpenAppSettings()
						is NotificationHeroWarning.AlarmChannelMuted -> onOpenChannelSettings(warning.channelId)
					}
				},
				colors = ButtonDefaults.buttonColors(
					containerColor = MaterialTheme.colorScheme.error,
					contentColor = MaterialTheme.colorScheme.onError,
				),
				shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
				modifier = Modifier.fillMaxWidth(),
			) {
				Text(text = stringResource(ctaRes), fontWeight = FontWeight.Bold)
			}
		}
	}
}

private fun heroWarningStrings(warning: NotificationHeroWarning): Triple<Int, Int, Int> = when (warning) {
	NotificationHeroWarning.PermissionRequired -> Triple(
		first = R.string.notification_settings_warning_permission_title,
		second = R.string.notification_settings_warning_permission_body,
		third = R.string.notification_settings_warning_permission_cta,
	)
	NotificationHeroWarning.BlockedInSystemSettings -> Triple(
		first = R.string.notification_settings_warning_blocked_title,
		second = R.string.notification_settings_warning_blocked_body,
		third = R.string.notification_settings_open_settings,
	)
	is NotificationHeroWarning.AlarmChannelMuted -> Triple(
		first = R.string.notification_settings_warning_alarm_channel_title,
		second = R.string.notification_settings_warning_alarm_channel_body,
		third = R.string.notification_settings_open_settings,
	)
}

@Composable
internal fun AlarmsLockedCard(
	mutedChannelId: String?,
	onFixChannel: (String) -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	val isMuted = mutedChannelId != null

	Surface(
		modifier = modifier.fillMaxWidth(),
		shape = RoundedCornerShape(24.dp),
		color = MaterialTheme.colorScheme.surfaceContainerLow,
		contentColor = MaterialTheme.colorScheme.onSurface,
	) {
		Row(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 18.dp, vertical = 16.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {
			NotificationBadge(
				icon = Icons.Rounded.Alarm,
				containerColor = if (isMuted) {
					MaterialTheme.colorScheme.errorContainer
				} else {
					MaterialTheme.colorScheme.primaryContainer
				},
				contentColor = if (isMuted) {
					MaterialTheme.colorScheme.onErrorContainer
				} else {
					MaterialTheme.colorScheme.onPrimaryContainer
				},
				cornerRadius = 14.dp,
			)
			Spacer(Modifier.width(16.dp))
			Column(modifier = Modifier.weight(1f)) {
				Text(
					text = stringResource(R.string.notification_settings_alarms_title),
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.ExtraBold,
				)
				Spacer(Modifier.height(2.dp))
				Text(
					text = stringResource(R.string.notification_settings_alarms_subtitle),
					style = MaterialTheme.typography.bodyMedium,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
				)
			}
			Spacer(Modifier.width(12.dp))
			AlarmsTrailingPill(
				mutedChannelId = mutedChannelId,
				onFixClick = { channelId ->
					view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
					onFixChannel(channelId)
				},
			)
		}
	}
}

@Composable
private fun AlarmsTrailingPill(
	mutedChannelId: String?,
	onFixClick: (String) -> Unit,
	modifier: Modifier = Modifier,
) {
	if (mutedChannelId != null) {
		Surface(
			onClick = { onFixClick(mutedChannelId) },
			shape = CircleShape,
			color = MaterialTheme.colorScheme.error,
			contentColor = MaterialTheme.colorScheme.onError,
			modifier = modifier,
		) {
			Text(
				text = stringResource(R.string.notification_settings_fix_action),
				style = MaterialTheme.typography.labelLarge,
				fontWeight = FontWeight.Bold,
				modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
			)
		}
	} else {
		Surface(
			shape = CircleShape,
			color = MaterialTheme.colorScheme.secondaryContainer,
			contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
			modifier = modifier,
		) {
			Row(
				modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(5.dp),
			) {
				Icon(
					imageVector = Icons.Rounded.Lock,
					contentDescription = null,
					modifier = Modifier.size(14.dp),
				)
				Text(
					text = stringResource(R.string.notification_settings_always_on),
					style = MaterialTheme.typography.labelMedium,
					fontWeight = FontWeight.Bold,
				)
			}
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AndroidNotificationSettingsCard(
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	val interactionSource = remember { MutableInteractionSource() }
	val isPressed by interactionSource.collectIsPressedAsState()
	val corner by animateDpAsState(
		targetValue = if (isPressed) 16.dp else 24.dp,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "androidSettingsCorner",
	)
	val scale by animateFloatAsState(
		targetValue = if (isPressed) 0.98f else 1f,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "androidSettingsScale",
	)

	Surface(
		onClick = {
			view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
			onClick()
		},
		interactionSource = interactionSource,
		shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
		color = MaterialTheme.colorScheme.surfaceContainerLow,
		contentColor = MaterialTheme.colorScheme.onSurface,
		modifier = modifier
			.fillMaxWidth()
			.graphicsLayer {
				scaleX = scale
				scaleY = scale
			},
	) {
		AndroidSettingsCardRow()
	}
}

@Composable
private fun AndroidSettingsCardRow(modifier: Modifier = Modifier) {
	Row(
		modifier = modifier
			.fillMaxWidth()
			.padding(horizontal = 18.dp, vertical = 16.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		NotificationBadge(
			icon = Icons.Outlined.Tune,
			containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
			contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
			cornerRadius = 14.dp,
		)
		Spacer(Modifier.width(16.dp))
		Column(modifier = Modifier.weight(1f)) {
			Text(
				text = stringResource(R.string.notification_settings_android_settings_title),
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.Bold,
			)
			Spacer(Modifier.height(2.dp))
			Text(
				text = stringResource(R.string.notification_settings_android_settings_subtitle),
				style = MaterialTheme.typography.bodyMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
			)
		}
		Spacer(Modifier.width(12.dp))
		Surface(
			shape = RoundedCornerShape(10.dp),
			color = MaterialTheme.colorScheme.surfaceContainerHighest,
			modifier = Modifier.size(32.dp),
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
}

@Composable
internal fun NotificationBadge(
	icon: ImageVector,
	containerColor: Color,
	contentColor: Color,
	cornerRadius: Dp,
	modifier: Modifier = Modifier,
) {
	Surface(
		color = containerColor,
		contentColor = contentColor,
		shape = RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp)),
		modifier = modifier,
	) {
		Box(
			modifier = Modifier.size(48.dp),
			contentAlignment = Alignment.Center,
		) {
			Icon(
				imageVector = icon,
				contentDescription = null,
				modifier = Modifier.size(24.dp),
			)
		}
	}
}
