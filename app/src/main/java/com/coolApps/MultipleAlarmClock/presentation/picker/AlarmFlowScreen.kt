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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.ui.NavDisplay
import com.coolApps.MultipleAlarmClock.data.ads.InterstitialPlacement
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
	val shouldShowAds: Boolean = true,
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
	val activity = LocalActivity.current
	val uiState by viewModel.uiState.collectAsStateWithLifecycle()
	val shouldShowInterstitialAds by viewModel.shouldShowInterstitialAds.collectAsStateWithLifecycle()
	val shouldShowSelectionInterstitials by viewModel.shouldShowSelectionInterstitialAds.collectAsStateWithLifecycle()
	val shouldShowBannerAds by viewModel.shouldShowBannerAds.collectAsStateWithLifecycle()
	val shouldShowFlowBanners = config.shouldShowAds && shouldShowBannerAds
	PreloadInterstitialEffect(
		shouldPreload = config.shouldShowAds && shouldShowInterstitialAds,
		onPreload = { viewModel.preloadInterstitialAd(InterstitialPlacement.SET_ALARM) },
	)
	AlarmFlowPaywallEffect(uiState.paywallTriggerType, onShowPaywall, viewModel::consumePaywallTrigger)

	val flowBackStack = rememberNavBackStack(AlarmFlowRoute.AlarmPicker)
	val popFlow: () -> Unit = { if (flowBackStack.size > 1) flowBackStack.removeLastOrNull() }
	AlarmFlowSideEffects(flowBackStack.lastOrNull() as? AlarmFlowRoute, config.shouldShowTopBar, viewModel::screen, popFlow, onBackOverrideChange)

	val isEditMode = mode is AlarmEditorMode.Edit
	val displayConfig = remember(isEditMode, mode, config) { AlarmPickerDisplayConfig(isEditMode, (mode as? AlarmEditorMode.Edit)?.alarm?.id, config.shouldShowTopBar, config.cancelLabel) }
	val navigation = rememberAlarmPickerFlowNavigation(isEditMode, viewModel, flowBackStack, onCloseFlow, onAlarmSaveOverride)

	NavDisplay(
		backStack = flowBackStack, modifier = modifier,
		onBack = { if (flowBackStack.size <= 1) onCloseFlow() else popFlow() },
		entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
		transitionSpec = { flowForwardTransition(config.shouldUseOnboardingTransitions) },
		popTransitionSpec = { flowPopTransition(config.shouldUseOnboardingTransitions) },
		predictivePopTransitionSpec = { flowPopTransition(config.shouldUseOnboardingTransitions) },
		entryProvider = entryProvider {
			entry<AlarmFlowRoute.AlarmPicker> {
				AlarmPickerScreen(viewModel, navigation, displayConfig, shouldShowBannerAd = shouldShowFlowBanners, sharedTransitionScope = sharedTransitionScope, animatedVisibilityScope = animatedVisibilityScope)
			}
			entry<AlarmFlowRoute.AlarmSoundListScreen> {
				val sounds by viewModel.listOfAlarms.collectAsStateWithLifecycle()
				val selected by viewModel.selectedAlarmSound.collectAsStateWithLifecycle()
				val previewing by viewModel.previewingSound.collectAsStateWithLifecycle()
				val isPreviewingRandom by viewModel.previewingRandom.collectAsStateWithLifecycle()
				SelectionCompletionEffect(
					isSelectionCompleted = uiState.soundSelectionCompletedGoBack, shouldPreloadAd = config.shouldShowAds && shouldShowSelectionInterstitials, onBack = popFlow, onConsumeComplete = viewModel::consumeSoundSelectionCompleted,
					onPreloadAd = { viewModel.preloadInterstitialAd(InterstitialPlacement.SOUND_SELECT) }, onShowAd = { viewModel.showInterstitialAd(InterstitialPlacement.SOUND_SELECT, activity) }, shouldShowAd = config.shouldShowAds, onDisposeEffect = viewModel::stopPreview,
				)
				ListAlarmSoundScreen(
					state = AlarmSoundListState(sounds = sounds, selectedSound = selected, previewingUri = previewing?.soundUri, isPreviewingRandom = isPreviewingRandom, shouldShowBannerAd = shouldShowFlowBanners),
					onPreviewSound = viewModel::previewSound, onBack = dropUnlessResumed(block = popFlow), onProceed = rememberDropUnlessResumed(viewModel::onAlarmSoundSelected), onBannerEvent = viewModel::onBannerAdEvent, showTopBar = config.shouldShowTopBar,
				)
			}
			entry<AlarmFlowRoute.AlarmMissionListScreen> {
				val lockedMissions by viewModel.lockedMissions.collectAsStateWithLifecycle()
				SelectionCompletionEffect(
					isSelectionCompleted = uiState.isMissionSelectionCompleted, shouldPreloadAd = config.shouldShowAds && shouldShowSelectionInterstitials, onBack = popFlow, onConsumeComplete = viewModel::consumeMissionSelectionCompleted,
					onPreloadAd = { viewModel.preloadInterstitialAd(InterstitialPlacement.MISSION_SELECT) }, onShowAd = { viewModel.showInterstitialAd(InterstitialPlacement.MISSION_SELECT, activity) }, shouldShowAd = config.shouldShowAds, onDisposeEffect = viewModel::clearPendingMission,
				)
				AlarmMissionListScreen(
					onBack = dropUnlessResumed(block = popFlow), onTrackEvent = viewModel::captureEvent,
					config = MissionPickerConfig(initialMission = uiState.alarmData.mission, initialItemHuntTarget = uiState.alarmData.itemHuntTarget, shouldShowTopBar = config.shouldShowTopBar, premiumMissions = lockedMissions, shouldShowBannerAd = shouldShowFlowBanners),
					onBannerEvent = viewModel::onBannerAdEvent, onConfirmMission = rememberDropUnlessResumed(viewModel::onMissionSelected),
				)
			}
		},
	)
}

@Composable
private fun PreloadInterstitialEffect(
	shouldPreload: Boolean,
	onPreload: () -> Unit,
) {
	val latestOnPreload by rememberUpdatedState(onPreload)
	LaunchedEffect(key1 = shouldPreload) {
		if (shouldPreload) latestOnPreload()
	}
}

@Composable
private fun AlarmFlowSideEffects(
	currentScreen: AlarmFlowRoute?,
	shouldShowTopBar: Boolean,
	onTrackScreen: (String) -> Unit,
	popFlow: () -> Unit,
	onBackOverrideChange: ((() -> Unit)?) -> Unit,
) {
	val latestOnTrackScreen by rememberUpdatedState(onTrackScreen)
	LaunchedEffect(currentScreen, shouldShowTopBar) {
		if (shouldShowTopBar) currentScreen?.let { latestOnTrackScreen(it.screenName) }
	}
	val latestOnBackOverrideChange by rememberUpdatedState(onBackOverrideChange)
	LaunchedEffect(currentScreen) {
		val override = if (currentScreen != null && currentScreen != AlarmFlowRoute.AlarmPicker) popFlow else null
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
private fun SelectionCompletionEffect(
	isSelectionCompleted: Boolean,
	shouldPreloadAd: Boolean,
	onBack: () -> Unit,
	onConsumeComplete: () -> Unit,
	onPreloadAd: () -> Unit,
	onShowAd: () -> Unit,
	shouldShowAd: Boolean = true,
	onDisposeEffect: () -> Unit = {},
) {
	val latestOnBack by rememberUpdatedState(onBack)
	val latestOnConsume by rememberUpdatedState(onConsumeComplete)
	val latestOnPreloadAd by rememberUpdatedState(onPreloadAd)
	val latestOnShowAd by rememberUpdatedState(onShowAd)
	val latestOnDispose by rememberUpdatedState(onDisposeEffect)
	LaunchedEffect(key1 = shouldPreloadAd) {
		if (shouldPreloadAd) latestOnPreloadAd()
	}
	LaunchedEffect(key1 = isSelectionCompleted) {
		if (isSelectionCompleted) {
			latestOnDispose()
			latestOnConsume()
			latestOnBack()
			if (shouldShowAd) latestOnShowAd()
		}
	}
	DisposableEffect(Unit) { onDispose { latestOnDispose() } }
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
				viewModel.showInterstitialAd(InterstitialPlacement.SET_ALARM, activity) {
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

@Composable
private fun <T> rememberDropUnlessResumed(action: (T) -> Unit): (T) -> Unit {
	val lifecycleOwner = LocalLifecycleOwner.current
	val latestAction by rememberUpdatedState(action)
	return remember(lifecycleOwner) {
		{ value ->
			if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
				latestAction(value)
			}
		}
	}
}

@Composable
private fun <A, B> rememberDropUnlessResumed(action: (A, B) -> Unit): (A, B) -> Unit {
	val lifecycleOwner = LocalLifecycleOwner.current
	val latestAction by rememberUpdatedState(action)
	return remember(lifecycleOwner) {
		{ first, second ->
			if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
				latestAction(first, second)
			}
		}
	}
}
