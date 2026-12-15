package com.coolApps.MultipleAlarmClock.presentation.picker

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.ads.BannerAdEvent
import com.coolApps.MultipleAlarmClock.data.ads.BannerPlacement
import com.coolApps.MultipleAlarmClock.presentation.AlarmCardActiveCorner
import com.coolApps.MultipleAlarmClock.presentation.AlarmCardInactiveCorner
import com.coolApps.MultipleAlarmClock.presentation.AlarmContainerBoundsTransform
import com.coolApps.MultipleAlarmClock.presentation.AlarmContainerZIndex
import com.coolApps.MultipleAlarmClock.presentation.AlarmCornerSpatialSpec
import com.coolApps.MultipleAlarmClock.presentation.AlarmEditorBodyChromeEnterTransition
import com.coolApps.MultipleAlarmClock.presentation.AlarmEditorChromeExitTransition
import com.coolApps.MultipleAlarmClock.presentation.AlarmEditorTopBarEnterTransition
import com.coolApps.MultipleAlarmClock.presentation.AlarmSharedEnterTransition
import com.coolApps.MultipleAlarmClock.presentation.AlarmSharedExitTransition
import com.coolApps.MultipleAlarmClock.presentation.AlarmTimeBoundsTransform
import com.coolApps.MultipleAlarmClock.presentation.util.Permissions.AlarmPermissionDialog
import java.time.LocalDate

@OptIn(
	ExperimentalMaterial3Api::class,
	ExperimentalMaterial3ExpressiveApi::class,
	ExperimentalSharedTransitionApi::class,
)
@Composable
fun AlarmPickerScreen(
	viewModel: AlarmPickerViewModel,
	navigation: AlarmPickerNavigation,
	displayConfig: AlarmPickerDisplayConfig,
	modifier: Modifier = Modifier,
	shouldShowBannerAd: Boolean = false,
	sharedTransitionScope: SharedTransitionScope? = null,
	animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
	val uiState by viewModel.uiState.collectAsStateWithLifecycle()
	val selectedSound by viewModel.selectedAlarmSound.collectAsStateWithLifecycle()
	val view = LocalView.current
	var isDeleted by remember { mutableStateOf(false) }
	var isCalendarVisible by remember { mutableStateOf(false) }
	val latestNavigation by rememberUpdatedState(navigation)

	LaunchedEffect(uiState.completedAction) {
		when (val action = uiState.completedAction) {
			is AlarmCompletionAction.Saved -> {
				viewModel.consumeAlarmOperationCompleted()
				latestNavigation.onAlarmSaved(action.alarmData)
			}
			AlarmCompletionAction.Deleted -> {
				isDeleted = true
				viewModel.consumeAlarmOperationCompleted()
				latestNavigation.onAlarmDeleted()
			}
			null -> Unit
		}
	}
	LifecycleResumeEffect(Unit) {
		viewModel.checkPermissions()
		onPauseOrDispose {}
	}

	AlarmPickerDialogs(
		uiState = uiState,
		isCalendarVisible = isCalendarVisible,
		onDismissPermissionDialog = viewModel::dismissPermissionDialog,
		onTrackEvent = viewModel::captureEvent,
		onDateSelect = viewModel::updateDate,
		onDismissCalendar = { isCalendarVisible = false },
		onAllCriticalPermissionsGranted = viewModel::onAllCriticalPermissionsGranted,
	)

	val onEvent = rememberAlarmPickerEventHandler(viewModel, navigation, displayConfig.isEditMode) { isCalendarVisible = true }
	AlarmPickerScaffold(
		uiState = uiState,
		selectedSoundTitle = selectedSound?.title,
		displayConfig = displayConfig,
		isDeleted = isDeleted,
		actions = AlarmPickerScaffoldParams(
			onCancel = navigation.onCancel,
			onDelete = viewModel::onDeleteClicked,
			onPrimaryClick = { handlePrimaryAlarmAction(uiState, viewModel, view) },
			onEvent = onEvent,
			shouldShowBannerAd = shouldShowBannerAd,
			onBannerEvent = viewModel::onBannerAdEvent,
			sharedTransitionScope = sharedTransitionScope,
			animatedVisibilityScope = animatedVisibilityScope,
		),
		modifier = modifier,
	)
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Immutable
private data class AlarmPickerScaffoldParams(
	val onCancel: () -> Unit,
	val onDelete: () -> Unit,
	val onPrimaryClick: () -> Unit,
	val onEvent: (AlarmPickerEvent) -> Unit,
	val shouldShowBannerAd: Boolean,
	val onBannerEvent: (BannerPlacement, BannerAdEvent) -> Unit,
	val sharedTransitionScope: SharedTransitionScope?,
	val animatedVisibilityScope: AnimatedVisibilityScope?,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun AlarmPickerScaffold(
	uiState: AlarmPickerUiState,
	selectedSoundTitle: String?,
	displayConfig: AlarmPickerDisplayConfig,
	isDeleted: Boolean,
	actions: AlarmPickerScaffoldParams,
	modifier: Modifier = Modifier,
) {
	val activeSharedScope = if (isDeleted) null else actions.sharedTransitionScope
	val activeVisibilityScope = if (isDeleted) null else actions.animatedVisibilityScope
	val topBarModifier = Modifier.chromeTransition(activeVisibilityScope, isTopBar = true)
	val bodyChromeModifier = Modifier.chromeTransition(activeVisibilityScope, isTopBar = false)
	val lookaheadModifier = if (activeSharedScope != null) {
		with(activeSharedScope) { Modifier.skipToLookaheadSize() }
	} else {
		Modifier
	}
	val secondaryClick = if (displayConfig.isEditMode) actions.onDelete else actions.onCancel
	val cancelLabel = displayConfig.cancelLabel ?: stringResource(R.string.alarm_picker_cancel)

	Scaffold(
		modifier = modifier.sharedCardBounds(
			alarmId = displayConfig.alarmId,
			isReadyToUse = uiState.alarmData.isReadyToUse,
			sharedTransitionScope = activeSharedScope,
			animatedVisibilityScope = activeVisibilityScope,
		),
		containerColor = colorScheme.surface,
		contentWindowInsets = if (displayConfig.shouldShowTopBar) WindowInsets.safeDrawing else WindowInsets(0),
		topBar = {
			if (displayConfig.shouldShowTopBar) {
				ExpressiveAlarmTopBar(onBackClick = actions.onCancel, modifier = topBarModifier)
			}
		},
		bottomBar = {
			AlarmPickerBottomBar(
				uiState = uiState,
				isEditMode = displayConfig.isEditMode,
				shouldShowTopBar = displayConfig.shouldShowTopBar,
				cancelLabel = cancelLabel,
				onSecondaryClick = secondaryClick,
				onPrimaryClick = actions.onPrimaryClick,
				modifier = bodyChromeModifier,
			)
		},
	) { screenPadding ->
		AlarmEditorBody(
			uiState = uiState,
			selectedSoundTitle = selectedSoundTitle,
			onEvent = actions.onEvent,
			modifier = Modifier
				.fillMaxSize()
				.then(lookaheadModifier)
				.padding(screenPadding)
				.consumeWindowInsets(screenPadding)
				.padding(horizontal = 14.dp),
			settingsModifier = bodyChromeModifier,
			alarmId = displayConfig.alarmId,
			sharedTransitionScope = activeSharedScope,
			animatedVisibilityScope = activeVisibilityScope,
			animateScroll = displayConfig.shouldAnimateScroll,
			shouldShowBannerAd = actions.shouldShowBannerAd,
			onBannerEvent = actions.onBannerEvent,
		)
	}
}

private fun handlePrimaryAlarmAction(
	uiState: AlarmPickerUiState,
	viewModel: AlarmPickerViewModel,
	view: View,
) {
	if (uiState.canSetAlarm()) {
		viewModel.onSetAlarmClicked()
		view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
	}
}

@Composable
private fun AlarmPickerDialogs(
	uiState: AlarmPickerUiState,
	isCalendarVisible: Boolean,
	onDismissPermissionDialog: () -> Unit,
	onTrackEvent: (String, Map<String, Any>) -> Unit,
	onDateSelect: (LocalDate) -> Unit,
	onDismissCalendar: () -> Unit,
	onAllCriticalPermissionsGranted: () -> Unit = onDismissPermissionDialog,
) {
	if (uiState.showPermissionDialog) {
		AlarmPermissionDialog(
			missingSteps = uiState.missingSteps,
			onAllCriticalGranted = onAllCriticalPermissionsGranted,
			onDismiss = onDismissPermissionDialog,
			onTrackEvent = onTrackEvent,
		)
	}
	if (isCalendarVisible) {
		DatePickerModal(
			onDateSelect = onDateSelect,
			onDismiss = onDismissCalendar,
		)
	}
}

@Composable
private fun rememberAlarmPickerEventHandler(
	viewModel: AlarmPickerViewModel,
	navigation: AlarmPickerNavigation,
	isEditMode: Boolean,
	onShowCalendar: () -> Unit,
): (AlarmPickerEvent) -> Unit {
	val latestNavigation by rememberUpdatedState(navigation)
	val latestOnShowCalendar by rememberUpdatedState(onShowCalendar)
	return remember(viewModel, isEditMode) {
		{ event: AlarmPickerEvent ->
			when (event) {
				is AlarmPickerEvent.StartTimeChanged -> viewModel.updateStartTime(hour = event.hour, minute = event.minute)
				is AlarmPickerEvent.EndTimeChanged -> viewModel.updateEndTime(hour = event.hour, minute = event.minute)
				is AlarmPickerEvent.FrequencyChanged -> viewModel.updateFrequency(event.frequencyInMin)
				is AlarmPickerEvent.RingDurationChanged -> viewModel.updateRingDuration(event.durationInMin)
				is AlarmPickerEvent.MessageChanged -> viewModel.updateMessage(event.message)
				is AlarmPickerEvent.AlarmVolumeChanged -> viewModel.updateAlarmVolume(event.volume)
				is AlarmPickerEvent.RepeatDayClicked -> viewModel.onRepeatDayClicked(event.day)
				AlarmPickerEvent.ShowCalendar -> latestOnShowCalendar()
				AlarmPickerEvent.NavigateToSoundList -> latestNavigation.onNavigateToSoundList()
				AlarmPickerEvent.NavigateToMissionList -> {
					viewModel.captureEvent("mission_row_clicked", mapOf("is_edit" to isEditMode))
					latestNavigation.onNavigateToMissionList()
				}
			}
		}
	}
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.sharedCardBounds(
	alarmId: Int?,
	isReadyToUse: Boolean,
	sharedTransitionScope: SharedTransitionScope?,
	animatedVisibilityScope: AnimatedVisibilityScope?,
): Modifier {
	if (alarmId == null || sharedTransitionScope == null || animatedVisibilityScope == null) {
		return this
	}
	val cardCorner = if (isReadyToUse) AlarmCardActiveCorner else AlarmCardInactiveCorner
	val transitionCorner by animatedVisibilityScope.transition.animateDp(
		transitionSpec = { AlarmCornerSpatialSpec },
		label = "editScreenTransitionCorner",
	) { state ->
		if (state == EnterExitState.Visible) 0.dp else cardCorner
	}
	return with(sharedTransitionScope) {
		this@sharedCardBounds.sharedBounds(
			sharedContentState = rememberSharedContentState(key = "alarm_card_$alarmId"),
			animatedVisibilityScope = animatedVisibilityScope,
			enter = AlarmSharedEnterTransition,
			exit = AlarmSharedExitTransition,
			boundsTransform = AlarmContainerBoundsTransform,
			resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
			zIndexInOverlay = AlarmContainerZIndex,
			clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(transitionCorner.coerceAtLeast(0.dp))),
		)
	}
}

private fun Modifier.chromeTransition(
	animatedVisibilityScope: AnimatedVisibilityScope?,
	isTopBar: Boolean,
): Modifier {
	if (animatedVisibilityScope == null) return this
	return with(animatedVisibilityScope) {
		this@chromeTransition.animateEnterExit(
			enter = if (isTopBar) AlarmEditorTopBarEnterTransition else AlarmEditorBodyChromeEnterTransition,
			exit = AlarmEditorChromeExitTransition,
		)
	}
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun AlarmEditorBody(
	uiState: AlarmPickerUiState,
	selectedSoundTitle: String?,
	onEvent: (AlarmPickerEvent) -> Unit,
	modifier: Modifier = Modifier,
	settingsModifier: Modifier = Modifier,
	alarmId: Int? = null,
	sharedTransitionScope: SharedTransitionScope? = null,
	animatedVisibilityScope: AnimatedVisibilityScope? = null,
	animateScroll: Boolean = true,
	shouldShowBannerAd: Boolean = false,
	onBannerEvent: (BannerPlacement, BannerAdEvent) -> Unit = { _, _ -> },
) {
	Box(
		modifier = modifier,
		contentAlignment = Alignment.TopCenter,
	) {
		Column(
			modifier = Modifier
				.widthIn(max = 600.dp)
				.fillMaxSize(),
			horizontalAlignment = Alignment.CenterHorizontally,
		) {
			Spacer(modifier = Modifier.weight(0.44f))
			TimeRow(
				uiState = uiState,
				onStartTimeChange = { hour, minute ->
					onEvent(AlarmPickerEvent.StartTimeChanged(hour, minute))
				},
				onEndTimeChange = { hour, minute ->
					onEvent(AlarmPickerEvent.EndTimeChanged(hour, minute))
				},
				sharedTransitionScope = sharedTransitionScope,
				animatedVisibilityScope = animatedVisibilityScope,
				alarmId = alarmId,
				boundsTransform = AlarmTimeBoundsTransform,
			)
			Spacer(modifier = Modifier.weight(0.45f))
			SettingsCard(
				uiState = uiState,
				selectedSoundName = selectedSoundTitle ?: stringResource(R.string.alarm_picker_sound_random),
				onEvent = onEvent,
				modifier = Modifier
					.weight(1f, fill = false)
					.then(settingsModifier),
				animateScroll = animateScroll,
				shouldShowBannerAd = shouldShowBannerAd,
				onBannerEvent = onBannerEvent,
			)
			Spacer(modifier = Modifier.weight(0.04f))
		}
	}
}
