package com.coolApps.MultipleAlarmClock.presentation.settings

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.domain.model.NotificationOsSnapshot

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NotificationHeroWarningBanner(
	warning: NotificationOsSnapshot.HeroWarning,
	onRequestPermission: () -> Unit,
	onOpenSettings: (String?) -> Unit,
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
		Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
				NotificationBadge(
					icon = Icons.Rounded.Warning,
					containerColor = MaterialTheme.colorScheme.error,
					contentColor = MaterialTheme.colorScheme.onError,
				)
				Column(modifier = Modifier.weight(1f)) {
					Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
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
						NotificationOsSnapshot.HeroWarning.PermissionRequired -> onRequestPermission()
						NotificationOsSnapshot.HeroWarning.BlockedInSystemSettings -> onOpenSettings(null)
						is NotificationOsSnapshot.HeroWarning.AlarmChannelMuted -> onOpenSettings(warning.channelId)
					}
				},
				colors = ButtonDefaults.buttonColors(
					containerColor = MaterialTheme.colorScheme.error,
					contentColor = MaterialTheme.colorScheme.onError,
				),
				shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
				modifier = Modifier.fillMaxWidth(),
			) {
				Text(stringResource(ctaRes), fontWeight = FontWeight.Bold)
			}
		}
	}
}

private fun heroWarningStrings(warning: NotificationOsSnapshot.HeroWarning): Triple<Int, Int, Int> =
	when (warning) {
		NotificationOsSnapshot.HeroWarning.PermissionRequired -> Triple(
			first = R.string.notification_settings_warning_permission_title,
			second = R.string.notification_settings_warning_permission_body,
			third = R.string.notification_settings_warning_permission_cta,
		)
		NotificationOsSnapshot.HeroWarning.BlockedInSystemSettings -> Triple(
			first = R.string.notification_settings_warning_blocked_title,
			second = R.string.notification_settings_warning_blocked_body,
			third = R.string.notification_settings_open_settings,
		)
		is NotificationOsSnapshot.HeroWarning.AlarmChannelMuted -> Triple(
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
	val isMuted = mutedChannelId != null
	Surface(
		modifier = modifier.fillMaxWidth(),
		shape = RoundedCornerShape(24.dp),
		color = MaterialTheme.colorScheme.surfaceContainerLow,
		contentColor = MaterialTheme.colorScheme.onSurface,
	) {
		NotificationCardRow(
			icon = Icons.Rounded.Alarm,
			badgeContainerColor = if (isMuted) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
			badgeContentColor = if (isMuted) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
			title = stringResource(R.string.notification_settings_alarms_title),
			subtitle = stringResource(R.string.notification_settings_alarms_subtitle),
			trailing = { AlarmsTrailingPill(mutedChannelId, onFixChannel) },
		)
	}
}

@Composable
private fun AlarmsTrailingPill(mutedChannelId: String?, onFixChannel: (String) -> Unit) {
	val view = LocalView.current
	if (mutedChannelId != null) {
		Surface(
			onClick = {
				view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
				onFixChannel(mutedChannelId)
			},
			shape = CircleShape,
			color = MaterialTheme.colorScheme.error,
			contentColor = MaterialTheme.colorScheme.onError,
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
		) {
			Row(
				modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(5.dp),
			) {
				Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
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
internal fun OptionalNotificationToggleCard(
	icon: ImageVector,
	title: String,
	subtitle: String,
	isChecked: Boolean,
	onCheckedChange: (Boolean) -> Unit,
	onOpenChannelSettings: (String) -> Unit,
	modifier: Modifier = Modifier,
	mutedChannelId: String? = null,
	topCorner: Dp = 24.dp,
	bottomCorner: Dp = 24.dp,
) {
	val view = LocalView.current
	val colorScheme = MaterialTheme.colorScheme
	val targetContainer = if (isChecked) colorScheme.secondaryContainer else colorScheme.surfaceContainerLow
	val targetContent = if (isChecked) colorScheme.onSecondaryContainer else colorScheme.onSurface
	val badgeBg = if (isChecked) colorScheme.secondary else colorScheme.surfaceContainerHighest
	val badgeFg = if (isChecked) colorScheme.onSecondary else colorScheme.onSurfaceVariant
	val titleWeight = if (isChecked) FontWeight.ExtraBold else FontWeight.SemiBold
	val containerColor by animateColorAsState(targetContainer, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "toggleBg")
	val contentColor by animateColorAsState(targetContent, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "toggleFg")
	val badgeCorner by animateDpAsState(if (isChecked) 24.dp else 14.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "badgeCorner")
	val mutedChipChannel = mutedChannelId.takeIf { isChecked }

	Surface(
		shape = RoundedCornerShape(topStart = topCorner, topEnd = topCorner, bottomStart = bottomCorner, bottomEnd = bottomCorner),
		color = containerColor,
		contentColor = contentColor,
		modifier = modifier.fillMaxWidth(),
	) {
		Column(modifier = Modifier.fillMaxWidth()) {
			NotificationCardRow(
				icon = icon,
				badgeContainerColor = badgeBg,
				badgeContentColor = badgeFg,
				title = title,
				subtitle = subtitle,
				badgeCorner = badgeCorner.coerceAtLeast(0.dp),
				titleFontWeight = titleWeight,
				modifier = Modifier.toggleable(
					value = isChecked,
					role = Role.Switch,
					onValueChange = { next ->
						view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
						onCheckedChange(next)
					},
				),
				trailing = { Switch(checked = isChecked, onCheckedChange = null) },
			)
			mutedChipChannel?.let { channelId ->
				MutedChannelChip(
					onClick = {
						view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
						onOpenChannelSettings(channelId)
					},
					modifier = Modifier.padding(start = 82.dp, end = 18.dp, bottom = 14.dp),
				)
			}
		}
	}
}

@Composable
private fun MutedChannelChip(onClick: () -> Unit, modifier: Modifier = Modifier) {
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
			Icon(Icons.Rounded.NotificationsOff, contentDescription = null, modifier = Modifier.size(16.dp))
			Text(
				text = stringResource(R.string.notification_settings_muted_in_android),
				style = MaterialTheme.typography.labelMedium,
				fontWeight = FontWeight.Bold,
			)
		}
	}
}

@Composable
internal fun AndroidNotificationSettingsCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
	val view = LocalView.current
	Surface(
		onClick = {
			view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
			onClick()
		},
		shape = RoundedCornerShape(24.dp),
		color = MaterialTheme.colorScheme.surfaceContainerLow,
		contentColor = MaterialTheme.colorScheme.onSurface,
		modifier = modifier.fillMaxWidth(),
	) {
		NotificationCardRow(
			icon = Icons.Outlined.Tune,
			badgeContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
			badgeContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
			title = stringResource(R.string.notification_settings_android_settings_title),
			subtitle = stringResource(R.string.notification_settings_android_settings_subtitle),
			titleFontWeight = FontWeight.Bold,
			trailing = {
				Surface(
					shape = RoundedCornerShape(10.dp),
					color = MaterialTheme.colorScheme.surfaceContainerHighest,
					modifier = Modifier.size(32.dp),
				) {
					Box(contentAlignment = Alignment.Center) {
						Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(20.dp))
					}
				}
			},
		)
	}
}

@Composable
private fun NotificationCardRow(
	icon: ImageVector,
	badgeContainerColor: Color,
	badgeContentColor: Color,
	title: String,
	subtitle: String,
	trailing: @Composable () -> Unit,
	modifier: Modifier = Modifier,
	badgeCorner: Dp = 14.dp,
	titleFontWeight: FontWeight = FontWeight.ExtraBold,
) {
	Row(
		modifier = modifier
			.fillMaxWidth()
			.padding(horizontal = 18.dp, vertical = 16.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		NotificationBadge(
			icon = icon,
			containerColor = badgeContainerColor,
			contentColor = badgeContentColor,
			cornerRadius = badgeCorner,
		)
		Spacer(Modifier.width(16.dp))
		Column(modifier = Modifier.weight(1f)) {
			Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = titleFontWeight)
			Spacer(Modifier.height(2.dp))
			Text(
				text = subtitle,
				style = MaterialTheme.typography.bodyMedium,
				color = LocalContentColor.current.copy(alpha = 0.78f),
			)
		}
		Spacer(Modifier.width(12.dp))
		trailing()
	}
}

@Composable
private fun NotificationBadge(
	icon: ImageVector,
	containerColor: Color,
	contentColor: Color,
	modifier: Modifier = Modifier,
	cornerRadius: Dp = 14.dp,
) {
	Surface(color = containerColor, contentColor = contentColor, shape = RoundedCornerShape(cornerRadius), modifier = modifier) {
		Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
			Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(24.dp))
		}
	}
}
