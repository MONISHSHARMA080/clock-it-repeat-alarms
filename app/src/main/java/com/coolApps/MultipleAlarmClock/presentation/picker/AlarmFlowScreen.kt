package com.coolApps.MultipleAlarmClock.presentation.picker

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.ui.NavDisplay
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallTriggerType
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType
import com.coolApps.MultipleAlarmClock.presentation.navigation.AlarmFlowRoute
import com.coolApps.MultipleAlarmClock.presentation.navigation.NavTransitions
import com.coolApps.MultipleAlarmClock.presentation.picker.listAlarmRingtone.ListAlarmSoundScreen
import com.coolApps.MultipleAlarmClock.presentation.picker.missions.AlarmMissionListScreen
import com.coolApps.MultipleAlarmClock.presentation.picker.missions.MissionSelectionGating
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun AlarmFlowScreen(
	mode: AlarmEditorMode,
	onCloseFlow: () -> Unit,
	onShowPaywall: (PaywallTriggerType) -> Unit,
	modifier: Modifier = Modifier,
	sharedTransitionScope: SharedTransitionScope? = null,
	animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
	val viewModel = assistedMetroViewModel<AlarmPickerViewModel, AlarmPickerViewModel.Factory> { create(mode) }
	val shouldShowInterstitialAds by viewModel.shouldShowInterstitialAds.collectAsStateWithLifecycle()
	LaunchedEffect(shouldShowInterstitialAds) { if (shouldShowInterstitialAds) viewModel.preloadSetAlarmAd() }

	val flowBackStack = rememberNavBackStack(AlarmFlowRoute.AlarmPicker)
	val currentScreen = flowBackStack.lastOrNull() as? AlarmFlowRoute
	LaunchedEffect(currentScreen) { currentScreen?.let { viewModel.screen(it.screenName) } }

	val isEditMode = mode is AlarmEditorMode.Edit
	val displayConfig = remember(isEditMode, mode) {
		AlarmPickerDisplayConfig(isEditMode = isEditMode, alarmId = (mode as? AlarmEditorMode.Edit)?.alarm?.id)
	}
	val navigation = rememberAlarmPickerFlowNavigation(isEditMode, viewModel, flowBackStack, onCloseFlow, onShowPaywall)
	val popFlow: () -> Unit = { flowBackStack.removeLastOrNull() }

	NavDisplay(
		backStack = flowBackStack,
		modifier = modifier,
		onBack = { if (flowBackStack.lastOrNull() == AlarmFlowRoute.AlarmPicker) onCloseFlow() else popFlow() },
		entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
		transitionSpec = { NavTransitions.forward() },
		popTransitionSpec = { NavTransitions.pop() },
		predictivePopTransitionSpec = { NavTransitions.pop() },
		entryProvider = entryProvider {
			entry<AlarmFlowRoute.AlarmPicker> {
				AlarmPickerScreen(
					viewModel = viewModel,
					navigation = navigation,
					displayConfig = displayConfig,
					sharedTransitionScope = sharedTransitionScope,
					animatedVisibilityScope = animatedVisibilityScope,
				)
			}
			entry<AlarmFlowRoute.AlarmSoundListScreen> {
				val selected by viewModel.selectedAlarmSound.collectAsStateWithLifecycle()
				val previewing by viewModel.previewingSound.collectAsStateWithLifecycle()
				DisposableEffect(Unit) { onDispose { viewModel.stopPreview() } }
				ListAlarmSoundScreen(
					viewModel,
					previewingUri = previewing?.soundUri,
					selectedUri = selected?.soundUri,
					onBack = popFlow,
					onProceed = viewModel::onAlarmSoundSelected,
					onShowPaywall = onShowPaywall,
				)
			}
			entry<AlarmFlowRoute.AlarmMissionListScreen> {
				val pickerState by viewModel.uiState.collectAsStateWithLifecycle()
				val lockedMissions by viewModel.lockedMissions.collectAsStateWithLifecycle()
				AlarmMissionListScreen(
					onBack = popFlow,
					onTrackEvent = viewModel::captureEvent,
					initialMission = pickerState.alarmData.mission,
					onConfirmMission = viewModel::onMissionSelected,
					gating = buildMissionSelectionGating(pickerState, lockedMissions, viewModel, onShowPaywall),
				)
			}
		},
	)
}

internal fun buildMissionSelectionGating(
	pickerState: AlarmPickerUiState,
	lockedMissions: Set<MissionType>,
	viewModel: AlarmPickerViewModel,
	onShowPaywall: (PaywallTriggerType) -> Unit,
): MissionSelectionGating = MissionSelectionGating(
	premiumMissions = lockedMissions,
	paywallTriggerType = pickerState.paywallTriggerType,
	onConsumePaywallTrigger = viewModel::consumePaywallTrigger,
	onShowPaywall = onShowPaywall,
	isSelectionCompleted = pickerState.isMissionSelectionCompleted,
	onConsumeSelectionCompleted = viewModel::consumeMissionSelectionCompleted,
	onClearPendingMission = viewModel::clearPendingMission,
)

@Composable
private fun rememberAlarmPickerFlowNavigation(
	isEditMode: Boolean,
	viewModel: AlarmPickerViewModel,
	flowBackStack: NavBackStack<NavKey>,
	onCloseFlow: () -> Unit,
	onShowPaywall: (PaywallTriggerType) -> Unit,
): AlarmPickerNavigation {
	val activity = LocalActivity.current
	val resultBus = LocalResultEventBus.current
	return remember(isEditMode, viewModel, flowBackStack, onCloseFlow, onShowPaywall, activity, resultBus) {
		AlarmPickerNavigation(
			onAlarmSaved = {
				// Pop before showing the ad: onCloseFlow uses dropUnlessResumed and would drop pops fired while AdActivity is dismissing.
				onCloseFlow()
				viewModel.showSetAlarmAd(activity) {
					if (!isEditMode) resultBus.sendResult(true)
				}
			},
			onAlarmDeleted = onCloseFlow,
			onCancel = onCloseFlow,
			onNavigateToSoundList = {
				if (flowBackStack.lastOrNull() == AlarmFlowRoute.AlarmPicker) {
					flowBackStack.add(AlarmFlowRoute.AlarmSoundListScreen)
				}
			},
			onNavigateToMissionList = {
				if (flowBackStack.lastOrNull() == AlarmFlowRoute.AlarmPicker) {
					flowBackStack.add(AlarmFlowRoute.AlarmMissionListScreen)
				}
			},
			onShowPaywall = onShowPaywall,
		)
	}
}
