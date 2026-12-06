package com.coolApps.MultipleAlarmClock.presentation.onboarding.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallTriggerType
import com.coolApps.MultipleAlarmClock.presentation.picker.AlarmEditorMode
import com.coolApps.MultipleAlarmClock.presentation.picker.AlarmPickerDisplayConfig
import com.coolApps.MultipleAlarmClock.presentation.picker.AlarmPickerNavigation
import com.coolApps.MultipleAlarmClock.presentation.picker.AlarmPickerScreen
import com.coolApps.MultipleAlarmClock.presentation.picker.AlarmPickerViewModel
import com.coolApps.MultipleAlarmClock.presentation.picker.listAlarmRingtone.ListAlarmSoundScreen
import com.coolApps.MultipleAlarmClock.presentation.picker.missions.AlarmMissionListScreen
import com.coolApps.MultipleAlarmClock.presentation.picker.buildMissionSelectionGating
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel

private enum class CreateFirstAlarmStep {
	Picker,
	SoundList,
	MissionList,
}

@Composable
fun CreateFirstAlarmScreen(
	onAlarmSetProceed: (AlarmData) -> Unit,
	modifier: Modifier = Modifier,
	onShowPaywall: (PaywallTriggerType) -> Unit = {},
	editorMode: AlarmEditorMode = AlarmEditorMode.Create(),
	onBackOverrideChanged: ((() -> Unit)?) -> Unit = {},
	onCancelled: () -> Unit = {},
) {
	val alarmPickerViewModel = assistedMetroViewModel<AlarmPickerViewModel, AlarmPickerViewModel.Factory> {
		create(editorMode)
	}
	var currentStep by rememberSaveable { mutableStateOf(CreateFirstAlarmStep.Picker) }
	val selected by alarmPickerViewModel.selectedAlarmSound.collectAsStateWithLifecycle()
	val previewing by alarmPickerViewModel.previewingSound.collectAsStateWithLifecycle()

	LaunchedEffect(currentStep) {
		onBackOverrideChanged(
			if (currentStep != CreateFirstAlarmStep.Picker) {
				{ currentStep = CreateFirstAlarmStep.Picker }
			} else {
				null
			},
		)
	}
	DisposableEffect(Unit) {
		onDispose {
			onBackOverrideChanged(null)
		}
	}

	BackHandler(enabled = currentStep != CreateFirstAlarmStep.Picker) {
		currentStep = CreateFirstAlarmStep.Picker
	}

	val cancelLabel = stringResource(R.string.alarm_picker_previous)
	val pickerNavigation = remember(onAlarmSetProceed, onCancelled, onShowPaywall) {
		AlarmPickerNavigation(
			onAlarmSaved = onAlarmSetProceed,
			onCancel = onCancelled,
			onNavigateToSoundList = { currentStep = CreateFirstAlarmStep.SoundList },
			onNavigateToMissionList = { currentStep = CreateFirstAlarmStep.MissionList },
			onShowPaywall = onShowPaywall,
		)
	}
	val pickerDisplayConfig = remember(cancelLabel) {
		AlarmPickerDisplayConfig(
			isEditMode = false,
			shouldShowTopBar = false,
			cancelLabel = cancelLabel,
		)
	}

	AnimatedContent(
		targetState = currentStep,
		modifier = modifier,
		transitionSpec = {
			val isForward = targetState.ordinal > initialState.ordinal
			if (isForward) {
				(slideIntoContainer(
					towards = AnimatedContentTransitionScope.SlideDirection.Left,
					animationSpec = tween(320, easing = FastOutSlowInEasing),
				) + fadeIn(tween(250))) togetherWith (slideOutOfContainer(
					towards = AnimatedContentTransitionScope.SlideDirection.Left,
					animationSpec = tween(220, easing = FastOutSlowInEasing),
				) + fadeOut(tween(190)))
			} else {
				(slideIntoContainer(
					towards = AnimatedContentTransitionScope.SlideDirection.Right,
					animationSpec = tween(320, easing = FastOutSlowInEasing),
				) + fadeIn(tween(250))) togetherWith (slideOutOfContainer(
					towards = AnimatedContentTransitionScope.SlideDirection.Right,
					animationSpec = tween(220, easing = FastOutSlowInEasing),
				) + fadeOut(tween(190)))
			}
		},
	) { step ->
		when (step) {
			CreateFirstAlarmStep.Picker -> {
				AlarmPickerScreen(
					viewModel = alarmPickerViewModel,
					navigation = pickerNavigation,
					displayConfig = pickerDisplayConfig,
				)
			}

			CreateFirstAlarmStep.SoundList -> {
				DisposableEffect(Unit) {
					onDispose {
						alarmPickerViewModel.stopPreview()
					}
				}
				ListAlarmSoundScreen(
					alarmPickerViewModel,
					previewingUri = previewing?.soundUri,
					selectedUri = selected?.soundUri,
					onBack = { currentStep = CreateFirstAlarmStep.Picker },
					onProceed = alarmPickerViewModel::onAlarmSoundSelected,
					showTopBar = false,
					onShowPaywall = onShowPaywall,
				)
			}

			CreateFirstAlarmStep.MissionList -> {
				val pickerState by alarmPickerViewModel.uiState.collectAsStateWithLifecycle()
				val lockedMissions by alarmPickerViewModel.lockedMissions.collectAsStateWithLifecycle()
				AlarmMissionListScreen(
					onBack = { currentStep = CreateFirstAlarmStep.Picker },
					onTrackEvent = alarmPickerViewModel::captureEvent,
					initialMission = pickerState.alarmData.mission,
					onConfirmMission = alarmPickerViewModel::onMissionSelected,
					showTopBar = false,
					gating = buildMissionSelectionGating(pickerState, lockedMissions, alarmPickerViewModel, onShowPaywall),
				)
			}
		}
	}
}
