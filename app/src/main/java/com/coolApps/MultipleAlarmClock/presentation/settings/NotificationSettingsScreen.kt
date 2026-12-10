package com.coolApps.MultipleAlarmClock.presentation.settings

import android.Manifest
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.domain.model.NotificationHeroWarning
import com.coolApps.MultipleAlarmClock.domain.model.NotificationOsSnapshot
import com.coolApps.MultipleAlarmClock.domain.model.NotificationPreferences
import com.coolApps.MultipleAlarmClock.domain.model.OptionalNotificationCategory
import com.coolApps.MultipleAlarmClock.domain.model.heroWarning
import com.coolApps.MultipleAlarmClock.domain.model.mutedChannelIdIfAppAllowed
import com.coolApps.MultipleAlarmClock.domain.model.readNotificationOsSnapshot
import com.coolApps.MultipleAlarmClock.util.NotificationChannelType
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import dev.zacsweers.metrox.viewmodel.metroViewModel

@OptIn(
	ExperimentalMaterial3Api::class,
	ExperimentalPermissionsApi::class,
)
@Composable
fun NotificationSettingsScreen(
	onNavigateBack: () -> Unit,
	modifier: Modifier = Modifier,
	viewModel: NotificationSettingsViewModel = metroViewModel(),
) {
	val preferences by viewModel.preferences.collectAsStateWithLifecycle()
	val context = LocalContext.current
	val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

	var osSnapshot by remember(context) { mutableStateOf(readNotificationOsSnapshot(context)) }
	var hasRequestedPermission by rememberSaveable { mutableStateOf(false) }
	val permissionState = rememberPermissionState(Manifest.permission.POST_NOTIFICATIONS) {
		osSnapshot = readNotificationOsSnapshot(context)
	}
	val canPromptRuntimePermission = !permissionState.status.isGranted &&
		(!hasRequestedPermission || permissionState.status.shouldShowRationale)

	LifecycleResumeEffect(Unit) {
		osSnapshot = readNotificationOsSnapshot(context)
		onPauseOrDispose {}
	}

	val callbacks = remember(viewModel, context, permissionState) {
		NotificationSettingsCallbacks(
			onToggleCategory = viewModel::setCategoryEnabled,
			onRequestPermission = {
				hasRequestedPermission = true
				permissionState.launchPermissionRequest()
			},
			onOpenAppSettings = { openAppNotificationSettings(context) },
			onOpenChannelSettings = { channelId -> openChannelNotificationSettings(context, channelId) },
		)
	}

	Scaffold(
		modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
		containerColor = MaterialTheme.colorScheme.surface,
		contentWindowInsets = WindowInsets.safeDrawing,
		topBar = {
			NotificationSettingsTopBar(
				scrollBehavior = scrollBehavior,
				onNavigateBack = onNavigateBack,
			)
		},
	) { paddingValues ->
		NotificationSettingsContent(
			preferences = preferences,
			osSnapshot = osSnapshot,
			canPromptRuntimePermission = canPromptRuntimePermission,
			callbacks = callbacks,
			modifier = Modifier.padding(paddingValues),
		)
	}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationSettingsTopBar(
	scrollBehavior: TopAppBarScrollBehavior,
	onNavigateBack: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	LargeTopAppBar(
		modifier = modifier,
		title = {
			Text(
				text = stringResource(R.string.notification_settings_title),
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
					contentDescription = stringResource(R.string.notification_settings_back_desc),
				)
			}
		},
		colors = TopAppBarDefaults.topAppBarColors(
			containerColor = MaterialTheme.colorScheme.surface,
			scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
		),
		scrollBehavior = scrollBehavior,
	)
}

@Composable
private fun NotificationSettingsContent(
	preferences: NotificationPreferences,
	osSnapshot: NotificationOsSnapshot,
	canPromptRuntimePermission: Boolean,
	callbacks: NotificationSettingsCallbacks,
	modifier: Modifier = Modifier,
) {
	val heroWarning = osSnapshot.heroWarning(canPromptRuntimePermission)

	Box(
		modifier = modifier.fillMaxSize(),
		contentAlignment = Alignment.TopCenter,
	) {
		LazyColumn(
			modifier = Modifier
				.widthIn(max = 640.dp)
				.fillMaxSize(),
			contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
			verticalArrangement = Arrangement.spacedBy(3.dp),
		) {
			item(key = "hero_warning") {
				AnimatedHeroWarningItem(
					warning = heroWarning,
					callbacks = callbacks,
				)
			}

			item(key = "alarms_locked") {
				AlarmsLockedCard(
					mutedChannelId = osSnapshot.mutedChannelIdIfAppAllowed(
						NotificationChannelType.AlarmNotification,
					),
					onFixChannel = callbacks.onOpenChannelSettings,
				)
				Spacer(Modifier.height(20.dp))
			}

			item(key = "optional_categories") {
				OptionalCategoriesStack(
					preferences = preferences,
					osSnapshot = osSnapshot,
					callbacks = callbacks,
				)
			}

			item(key = "android_settings_footer") {
				Spacer(Modifier.height(20.dp))
				AndroidNotificationSettingsCard(onClick = callbacks.onOpenAppSettings)
			}
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AnimatedHeroWarningItem(
	warning: NotificationHeroWarning?,
	callbacks: NotificationSettingsCallbacks,
	modifier: Modifier = Modifier,
) {
	AnimatedVisibility(
		visible = warning != null,
		enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
			fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
		exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
			fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
		modifier = modifier,
	) {
		if (warning != null) {
			Column {
				NotificationHeroWarningBanner(
					warning = warning,
					onRequestPermission = callbacks.onRequestPermission,
					onOpenAppSettings = callbacks.onOpenAppSettings,
					onOpenChannelSettings = callbacks.onOpenChannelSettings,
				)
				Spacer(Modifier.height(17.dp))
			}
		}
	}
}

@Composable
private fun OptionalCategoriesStack(
	preferences: NotificationPreferences,
	osSnapshot: NotificationOsSnapshot,
	callbacks: NotificationSettingsCallbacks,
	modifier: Modifier = Modifier,
) {
	val pushSpec = NotificationToggleItemSpec(
		icon = Icons.Rounded.NotificationsActive,
		titleRes = R.string.notification_settings_push_title,
		subtitleRes = R.string.notification_settings_push_subtitle,
		isChecked = preferences.isPushNotificationsEnabled,
		mutedChannelId = osSnapshot.mutedChannelIdIfAppAllowed(
			OptionalNotificationCategory.PushNotifications.channelType,
		),
		topCorner = 24.dp,
		bottomCorner = 6.dp,
	)
	val trialSpec = NotificationToggleItemSpec(
		icon = Icons.Rounded.WorkspacePremium,
		titleRes = R.string.notification_settings_trial_title,
		subtitleRes = R.string.notification_settings_trial_subtitle,
		isChecked = preferences.isTrialRemindersEnabled,
		mutedChannelId = osSnapshot.mutedChannelIdIfAppAllowed(
			OptionalNotificationCategory.TrialEndingReminder.channelType,
		),
		topCorner = 6.dp,
		bottomCorner = 24.dp,
	)

	Column(
		modifier = modifier,
		verticalArrangement = Arrangement.spacedBy(3.dp),
	) {
		OptionalNotificationToggleCard(
			spec = pushSpec,
			onCheckedChange = { isEnabled ->
				callbacks.onToggleCategory(OptionalNotificationCategory.PushNotifications, isEnabled)
			},
			onOpenChannelSettings = callbacks.onOpenChannelSettings,
		)

		OptionalNotificationToggleCard(
			spec = trialSpec,
			onCheckedChange = { isEnabled ->
				callbacks.onToggleCategory(OptionalNotificationCategory.TrialEndingReminder, isEnabled)
			},
			onOpenChannelSettings = callbacks.onOpenChannelSettings,
		)
	}
}
