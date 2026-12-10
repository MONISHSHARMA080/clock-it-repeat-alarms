package com.coolApps.MultipleAlarmClock.presentation.settings

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.util.NotificationChannelType
import com.coolApps.MultipleAlarmClock.util.openAppNotificationSettings
import com.coolApps.MultipleAlarmClock.util.openChannelNotificationSettings
import dev.zacsweers.metrox.viewmodel.metroViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
	onNavigateBack: () -> Unit,
	modifier: Modifier = Modifier,
	viewModel: NotificationsViewModel = metroViewModel(),
) {
	val uiState by viewModel.uiState.collectAsStateWithLifecycle()
	val context = LocalContext.current
	val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

	LifecycleResumeEffect(Unit) {
		viewModel.refreshSystemStatus()
		onPauseOrDispose {}
	}

	Scaffold(
		modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
		containerColor = MaterialTheme.colorScheme.surface,
		contentWindowInsets = WindowInsets.safeDrawing,
		topBar = {
			SettingsTopBar(
				title = stringResource(R.string.notifications_title),
				scrollBehavior = scrollBehavior,
				onNavigateBack = onNavigateBack,
			)
		},
	) { paddingValues ->
		NotificationsContent(
			uiState = uiState,
			onOpenAppSettings = { source ->
				viewModel.onSystemSettingsOpened(source)
				openAppNotificationSettings(context)
			},
			onOpenChannelSettings = { channelId, source ->
				viewModel.onSystemSettingsOpened(source)
				openChannelNotificationSettings(context, channelId)
			},
			onPushToggle = viewModel::onPushNotificationsToggled,
			onTrialToggle = viewModel::onTrialRemindersToggled,
			modifier = Modifier
				.fillMaxSize()
				.padding(paddingValues),
		)
	}
}

@Composable
private fun NotificationsContent(
	uiState: NotificationsUiState,
	onOpenAppSettings: (String) -> Unit,
	onOpenChannelSettings: (String, String) -> Unit,
	onPushToggle: (Boolean) -> Unit,
	onTrialToggle: (Boolean) -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
		LazyColumn(
			modifier = Modifier
				.widthIn(max = 640.dp)
				.fillMaxSize(),
			contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 36.dp),
			verticalArrangement = Arrangement.spacedBy(24.dp),
		) {
			if (!uiState.areAppNotificationsEnabled) {
				item(key = "disabled_banner") {
					NotificationsDisabledBanner(
						onOpenSettings = { onOpenAppSettings("disabled_banner") },
						modifier = Modifier.animateItem(),
					)
				}
			}
			item {
				SettingsSection(title = stringResource(R.string.notifications_section_essential)) {
					AlarmNotificationCard(
						isChannelMuted = uiState.isAlarmChannelMuted,
						onOpenChannelSettings = {
							onOpenChannelSettings(
								NotificationChannelType.AlarmNotification.channelId,
								"alarm_channel_warning",
							)
						},
					)
				}
			}
			item {
				RemindersSection(
					uiState = uiState,
					onPushToggle = onPushToggle,
					onTrialToggle = onTrialToggle,
					onOpenChannelSettings = onOpenChannelSettings,
				)
			}
			item {
				SettingsSection(title = stringResource(R.string.notifications_section_system)) {
					SettingsListItem(
						icon = Icons.Outlined.Tune,
						title = stringResource(R.string.notifications_system_title),
						subtitle = stringResource(R.string.notifications_system_subtitle),
						onClick = {
							view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
							onOpenAppSettings("system_card")
						},
						trailing = { SettingsChevronBadge() },
					)
				}
			}
		}
	}
}

@Composable
private fun RemindersSection(
	uiState: NotificationsUiState,
	onPushToggle: (Boolean) -> Unit,
	onTrialToggle: (Boolean) -> Unit,
	onOpenChannelSettings: (String, String) -> Unit,
) {
	SettingsSection(title = stringResource(R.string.notifications_section_reminders)) {
		Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
			ToggleableNotificationRow(
				icon = Icons.Outlined.NotificationsActive,
				title = stringResource(R.string.notifications_push_title),
				subtitle = stringResource(R.string.notifications_push_subtitle),
				isChecked = uiState.isPushNotificationsEnabled,
				isChannelMuted = uiState.isPushChannelMuted,
				topCorner = 24.dp,
				bottomCorner = 6.dp,
				onCheckedChange = onPushToggle,
				onOpenChannelSettings = {
					onOpenChannelSettings(
						NotificationChannelType.PushNotification.channelId,
						"push_channel_muted",
					)
				},
			)
			ToggleableNotificationRow(
				icon = Icons.Outlined.Schedule,
				title = stringResource(R.string.notifications_trial_title),
				subtitle = stringResource(R.string.notifications_trial_subtitle),
				isChecked = uiState.isTrialRemindersEnabled,
				isChannelMuted = uiState.isTrialChannelMuted,
				topCorner = 6.dp,
				bottomCorner = 24.dp,
				onCheckedChange = onTrialToggle,
				onOpenChannelSettings = {
					onOpenChannelSettings(
						NotificationChannelType.TrialReminder.channelId,
						"trial_channel_muted",
					)
				},
			)
		}
	}
}
