package com.coolApps.MultipleAlarmClock.presentation.picker

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.ui.NavDisplay
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallTriggerType
import com.coolApps.MultipleAlarmClock.presentation.navigation.AlarmFlowRoute
import com.coolApps.MultipleAlarmClock.presentation.navigation.NavTransitions
import com.coolApps.MultipleAlarmClock.presentation.picker.listAlarmRingtone.AlarmSoundListState
import com.coolApps.MultipleAlarmClock.presentation.picker.listAlarmRingtone.ListAlarmSoundScreen
import com.coolApps.MultipleAlarmClock.presentation.picker.missions.AlarmMissionListScreen
import com.coolApps.MultipleAlarmClock.presentation.picker.missions.MissionPickerConfig
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel

private const val ONBOARDING_SLIDE_IN_MS = 320
private const val ONBOARDING_SLIDE_OUT_MS = 220
private const val ONBOARDING_FADE_IN_MS = 250
private const val ONBOARDING_FADE_OUT_MS = 190

data class AlarmFlowConfig(
	val shouldShowTopBar: Boolean = true,
	val cancelLabel: String? = null,
	val shouldUseOnboardingTransitions: Boolean = false,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun AlarmFlowScreen(
	mode: AlarmEditorMode,
	onCloseFlow: () -> Unit,
	onShowPaywall: (PaywallTriggerType) -> Unit,
	modifier: Modifier = Modifier,
	config: AlarmFlowConfig = AlarmFlowConfig(),
	onAlarmSaveOverride: ((AlarmData) -> Unit)? = null,
	onBackOverrideChange: ((() -> Unit)?) -> Unit = {},
	sharedTransitionScope: SharedTransitionScope? = null,
	animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
	val viewModel = assistedMetroViewModel<AlarmPickerViewModel, AlarmPickerViewModel.Factory> { create(mode) }
	val uiState by viewModel.uiState.collectAsStateWithLifecycle()
	val shouldShowInterstitialAds by viewModel.shouldShowInterstitialAds.collectAsStateWithLifecycle()
	LaunchedEffect(shouldShowInterstitialAds, onAlarmSaveOverride) {
		if (onAlarmSaveOverride == null && shouldShowInterstitialAds) viewModel.preloadSetAlarmAd()
	}
	AlarmFlowPaywallEffect(uiState.paywallTriggerType, onShowPaywall, viewModel::consumePaywallTrigger)

	val flowBackStack = rememberNavBackStack(AlarmFlowRoute.AlarmPicker)
	val popFlow: (AlarmFlowRoute) -> Unit = { route -> flowBackStack.popIfTop(route) }
	AlarmFlowSideEffects(flowBackStack.lastOrNull() as? AlarmFlowRoute, config.shouldShowTopBar, viewModel::screen, popFlow, onBackOverrideChange)

	val isEditMode = mode is AlarmEditorMode.Edit
	val displayConfig = remember(isEditMode, mode, config) {
		AlarmPickerDisplayConfig(isEditMode, (mode as? AlarmEditorMode.Edit)?.alarm?.id, config.shouldShowTopBar, config.cancelLabel)
	}
	val navigation = rememberAlarmPickerFlowNavigation(isEditMode, viewModel, flowBackStack, onCloseFlow, onAlarmSaveOverride)

	NavDisplay(
		backStack = flowBackStack,
		modifier = modifier,
		onBack = { flowBackStack.handleBack(onCloseFlow) },
		entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
		transitionSpec = { flowForwardTransition(config.shouldUseOnboardingTransitions) },
		popTransitionSpec = { flowPopTransition(config.shouldUseOnboardingTransitions) },
		predictivePopTransitionSpec = { flowPopTransition(config.shouldUseOnboardingTransitions) },
		entryProvider = entryProvider {
			entry<AlarmFlowRoute.AlarmPicker> {
				AlarmPickerScreen(viewModel, navigation, displayConfig, sharedTransitionScope = sharedTransitionScope, animatedVisibilityScope = animatedVisibilityScope)
			}
			entry<AlarmFlowRoute.AlarmSoundListScreen> {
				val sounds by viewModel.listOfAlarms.collectAsStateWithLifecycle()
				val selected by viewModel.selectedAlarmSound.collectAsStateWithLifecycle()
				val previewing by viewModel.previewingSound.collectAsStateWithLifecycle()
				val isPreviewingRandom by viewModel.previewingRandom.collectAsStateWithLifecycle()
				DisposableEffect(Unit) { onDispose { viewModel.stopPreview() } }
				ListAlarmSoundScreen(
					state = AlarmSoundListState(sounds = sounds, selectedSound = selected, previewingUri = previewing?.soundUri, isPreviewingRandom = isPreviewingRandom, isSelectionCompleted = uiState.soundSelectionCompletedGoBack),
					onPreviewSound = viewModel::previewSound, onConsumeSelectionComplete = viewModel::consumeSoundSelectionCompleted, onBack = { popFlow(AlarmFlowRoute.AlarmSoundListScreen) }, onProceed = { sound -> flowBackStack.ifTop(AlarmFlowRoute.AlarmSoundListScreen) { viewModel.onAlarmSoundSelected(sound) } }, showTopBar = config.shouldShowTopBar,
				)
			}
			entry<AlarmFlowRoute.AlarmMissionListScreen> {
				val lockedMissions by viewModel.lockedMissions.collectAsStateWithLifecycle()
				MissionCompletionEffect(isSelectionCompleted = uiState.isMissionSelectionCompleted, onBack = { popFlow(AlarmFlowRoute.AlarmMissionListScreen) }, onConsumeComplete = viewModel::consumeMissionSelectionCompleted, onClearPending = viewModel::clearPendingMission)
				AlarmMissionListScreen(
					onBack = { popFlow(AlarmFlowRoute.AlarmMissionListScreen) },
					onTrackEvent = viewModel::captureEvent,
					config = MissionPickerConfig(
						initialMission = uiState.alarmData.mission,
						initialItemHuntTarget = uiState.alarmData.itemHuntTarget,
						shouldShowTopBar = config.shouldShowTopBar,
						premiumMissions = lockedMissions,
					),
					onConfirmMission = { mission, target -> flowBackStack.ifTop(AlarmFlowRoute.AlarmMissionListScreen) { viewModel.onMissionSelected(mission, target) } },
				)
			}
		},
	)
}

private fun NavBackStack<NavKey>.popIfTop(route: AlarmFlowRoute) {
	if (size > 1 && lastOrNull() == route) removeLastOrNull()
}

private fun NavBackStack<NavKey>.ifTop(route: AlarmFlowRoute, action: () -> Unit) {
	if (lastOrNull() == route) action()
}

private fun NavBackStack<NavKey>.handleBack(onCloseFlow: () -> Unit) {
	val top = lastOrNull() as? AlarmFlowRoute ?: return
	if (top == AlarmFlowRoute.AlarmPicker) onCloseFlow() else popIfTop(top)
}

@Composable
private fun AlarmFlowSideEffects(
	currentScreen: AlarmFlowRoute?,
	shouldShowTopBar: Boolean,
	onTrackScreen: (String) -> Unit,
	popFlow: (AlarmFlowRoute) -> Unit,
	onBackOverrideChange: ((() -> Unit)?) -> Unit,
) {
	val latestOnTrackScreen by rememberUpdatedState(onTrackScreen)
	LaunchedEffect(currentScreen, shouldShowTopBar) {
		if (shouldShowTopBar) currentScreen?.let { latestOnTrackScreen(it.screenName) }
	}
	val latestPopFlow by rememberUpdatedState(popFlow)
	val latestOnBackOverrideChange by rememberUpdatedState(onBackOverrideChange)
	LaunchedEffect(currentScreen) {
		val override = if (currentScreen != null && currentScreen != AlarmFlowRoute.AlarmPicker) {
			{ latestPopFlow(currentScreen) }
		} else {
			null
		}
		latestOnBackOverrideChange(override)
	}
	DisposableEffect(Unit) { onDispose { latestOnBackOverrideChange(null) } }
}

@Composable
private fun AlarmFlowPaywallEffect(
	paywallTriggerType: PaywallTriggerType?,
	onShowPaywall: (PaywallTriggerType) -> Unit,
	onConsumePaywallTrigger: () -> Unit,
) {
	val latestOnShowPaywall by rememberUpdatedState(onShowPaywall)
	val latestOnConsume by rememberUpdatedState(onConsumePaywallTrigger)
	LaunchedEffect(paywallTriggerType) {
		paywallTriggerType?.let { trigger ->
			latestOnShowPaywall(trigger)
			latestOnConsume()
		}
	}
}

@Composable
private fun MissionCompletionEffect(
	isSelectionCompleted: Boolean,
	onBack: () -> Unit,
	onConsumeComplete: () -> Unit,
	onClearPending: () -> Unit,
) {
	val latestOnBack by rememberUpdatedState(onBack)
	val latestOnConsume by rememberUpdatedState(onConsumeComplete)
	val latestOnClear by rememberUpdatedState(onClearPending)
	LaunchedEffect(isSelectionCompleted) {
		if (isSelectionCompleted) {
			latestOnConsume()
			latestOnBack()
		}
	}
	DisposableEffect(Unit) { onDispose { latestOnClear() } }
}

private fun <S> AnimatedContentTransitionScope<S>.flowForwardTransition(
	shouldUseOnboardingTransitions: Boolean,
): ContentTransform = if (shouldUseOnboardingTransitions) {
	(slideIntoContainer(
		towards = AnimatedContentTransitionScope.SlideDirection.Left,
		animationSpec = tween(ONBOARDING_SLIDE_IN_MS, easing = FastOutSlowInEasing),
	) + fadeIn(tween(ONBOARDING_FADE_IN_MS))) togetherWith (slideOutOfContainer(
		towards = AnimatedContentTransitionScope.SlideDirection.Left,
		animationSpec = tween(ONBOARDING_SLIDE_OUT_MS, easing = FastOutSlowInEasing),
	) + fadeOut(tween(ONBOARDING_FADE_OUT_MS)))
} else {
	NavTransitions.forward()
}

private fun <S> AnimatedContentTransitionScope<S>.flowPopTransition(
	shouldUseOnboardingTransitions: Boolean,
): ContentTransform = if (shouldUseOnboardingTransitions) {
	(slideIntoContainer(
		towards = AnimatedContentTransitionScope.SlideDirection.Right,
		animationSpec = tween(ONBOARDING_SLIDE_IN_MS, easing = FastOutSlowInEasing),
	) + fadeIn(tween(ONBOARDING_FADE_IN_MS))) togetherWith (slideOutOfContainer(
		towards = AnimatedContentTransitionScope.SlideDirection.Right,
		animationSpec = tween(ONBOARDING_SLIDE_OUT_MS, easing = FastOutSlowInEasing),
	) + fadeOut(tween(ONBOARDING_FADE_OUT_MS)))
} else {
	NavTransitions.pop()
}

@Composable
private fun rememberAlarmPickerFlowNavigation(
	isEditMode: Boolean,
	viewModel: AlarmPickerViewModel,
	flowBackStack: NavBackStack<NavKey>,
	onCloseFlow: () -> Unit,
	onAlarmSaveOverride: ((AlarmData) -> Unit)? = null,
): AlarmPickerNavigation {
	val activity = LocalActivity.current
	val resultBus = LocalResultEventBus.current
	return remember(isEditMode, viewModel, flowBackStack, onCloseFlow, onAlarmSaveOverride, activity, resultBus) {
		AlarmPickerNavigation(
			onAlarmSaved = onAlarmSaveOverride ?: {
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
		)
	}
}
