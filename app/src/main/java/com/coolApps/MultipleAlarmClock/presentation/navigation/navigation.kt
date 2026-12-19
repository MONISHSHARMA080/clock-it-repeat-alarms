package com.coolApps.MultipleAlarmClock.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.result.rememberResultEventBusNavEntryDecorator
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.paywall.OfferingState
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallEvent
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallTriggerType
import com.coolApps.MultipleAlarmClock.data.preferences.OnboardingFlow
import com.coolApps.MultipleAlarmClock.presentation.AlarmScreenEnterTransition
import com.coolApps.MultipleAlarmClock.presentation.AlarmScreenExitTransition
import com.coolApps.MultipleAlarmClock.presentation.home.AlarmContainer
import com.coolApps.MultipleAlarmClock.presentation.onboarding.v4.OnboardingScreen4
import com.coolApps.MultipleAlarmClock.presentation.onboarding.v4.OnboardingStartVariant
import com.coolApps.MultipleAlarmClock.presentation.picker.AlarmEditorMode
import com.coolApps.MultipleAlarmClock.presentation.picker.AlarmFlowScreen
import com.coolApps.MultipleAlarmClock.presentation.settings.NotificationSettingsScreen
import com.coolApps.MultipleAlarmClock.presentation.settings.PremiumPaywallDialog
import com.coolApps.MultipleAlarmClock.presentation.settings.SettingsScreen
import com.revenuecat.purchases.ui.revenuecatui.customercenter.CustomerCenter

private val PaywallTriggerSaver: Saver<PaywallTriggerType?, String> = Saver(
	save = { trigger -> trigger?.placementId.orEmpty() },
	restore = { placementId ->
		when (placementId) {
			PaywallTriggerType.OnboardingEnd.placementId -> PaywallTriggerType.OnboardingEnd
			PaywallTriggerType.PremiumFeature.placementId -> PaywallTriggerType.PremiumFeature
			else -> null
		}
	},
)

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NavigationStack(
	navViewModel: NavigationViewModel,
	deepLinkScreen: Screen?,
	onConsumeDeepLink: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val isFirstLaunch by navViewModel.firstLaunchState.collectAsStateWithLifecycle()
	val onboardingFlow by navViewModel.onboardingFlow.collectAsStateWithLifecycle()
	if (isFirstLaunch == null) return
	if (isFirstLaunch == true && onboardingFlow == OnboardingFlow.ONBOARDING_FLOW_UNSPECIFIED) return

	val startKeys = remember(isFirstLaunch, onboardingFlow) {
		buildInitialKeys(
			deepLinkScreen = deepLinkScreen,
			isFirstLaunch = isFirstLaunch == true,
			onboardingFlow = onboardingFlow,
		)
	}
	val backStack = rememberNavBackStack(*startKeys.toTypedArray())

	val popBackStack: () -> Unit = {
		if (backStack.size > 1) backStack.removeLastOrNull()
	}

	var paywallTriggerType by rememberSaveable(stateSaver = PaywallTriggerSaver) {
		mutableStateOf(null)
	}
	val offeringsByPlacement by navViewModel.offeringsByPlacement.collectAsStateWithLifecycle()
	val billingState = paywallTriggerType
		?.let { trigger -> offeringsByPlacement[trigger.placementId] }
		?: OfferingState.Loading

	val showPaywall = remember(navViewModel) {
		{ trigger: PaywallTriggerType ->
			navViewModel.requestPaywallOffering(trigger)
			paywallTriggerType = trigger
		}
	}

	var isPreviousFirstLaunch by rememberSaveable { mutableStateOf(isFirstLaunch) }
	LaunchedEffect(isFirstLaunch) {
		val isOnOnboarding = (backStack.lastOrNull() as? Screen)?.isOnboarding == true
		val hasTransitionedFromOnboarding = isPreviousFirstLaunch == true && isFirstLaunch == false
		isPreviousFirstLaunch = isFirstLaunch
		if (isFirstLaunch == false && (isOnOnboarding || hasTransitionedFromOnboarding)) {
			backStack.clear()
			backStack.add(Screen.AlarmContainer)
		}
	}

	val latestConsumeDeepLink by rememberUpdatedState(onConsumeDeepLink)
	LaunchedEffect(deepLinkScreen) {
		val target = deepLinkScreen ?: return@LaunchedEffect
		if (target == Screen.Paywall) {
			if (backStack.lastOrNull() != Screen.AlarmContainer) {
				backStack.clear()
				backStack.add(Screen.AlarmContainer)
			}
			showPaywall(PaywallTriggerType.PremiumFeature)
			latestConsumeDeepLink()
			return@LaunchedEffect
		}
		if (backStack.lastOrNull() != target) {
			backStack.clear()
			when {
				target == Screen.AlarmContainer || target.isOnboarding -> backStack.add(target)
				target == Screen.NotificationSettings -> {
					backStack.add(Screen.AlarmContainer)
					backStack.add(Screen.SettingsScreen)
					backStack.add(target)
				}
				else -> {
					backStack.add(Screen.AlarmContainer)
					backStack.add(target)
				}
			}
		}
		latestConsumeDeepLink()
	}

	val currentScreen = backStack.lastOrNull() as? Screen
	LaunchedEffect(currentScreen) {
		currentScreen?.let { navViewModel.screen(it.screenName) }
	}
	LaunchedEffect(paywallTriggerType) {
		val trigger = paywallTriggerType ?: return@LaunchedEffect
		navViewModel.screen("Paywall", mapOf("placement" to trigger.placementId))
		navViewModel.requestPaywallOffering(trigger)
	}
	LaunchedEffect(billingState) {
		when (billingState) {
			is OfferingState.Loaded -> if (billingState.offering == null) paywallTriggerType = null
			OfferingState.Failed -> paywallTriggerType = null
			OfferingState.Loading -> Unit
		}
	}

	val dismissPaywall = remember(navViewModel) {
		{
			paywallTriggerType = null
			navViewModel.captureEvent("paywall_dismissed", emptyMap())
		}
	}
	BackHandler(enabled = paywallTriggerType != null, onBack = dismissPaywall)

	Surface(
		modifier = modifier.fillMaxSize(),
		color = MaterialTheme.colorScheme.background,
	) {
		SharedTransitionLayout {
			val sharedTransitionScope = this
			NavDisplay(
				backStack = backStack,
				onBack = popBackStack,
				entryDecorators = listOf(
					rememberSaveableStateHolderNavEntryDecorator(),
					rememberViewModelStoreNavEntryDecorator(),
					rememberResultEventBusNavEntryDecorator(),
				),
				transitionSpec = { NavTransitions.forward() },
				popTransitionSpec = { NavTransitions.pop() },
				predictivePopTransitionSpec = { NavTransitions.pop() },
				entryProvider = entryProvider {
					entry<Screen.Onboarding> { key ->
						OnboardingScreen4(
							startVariant = key.variant,
							onShowPaywall = showPaywall,
						)
					}

					entry<Screen.SettingsScreen> {
						val onBack = dropUnlessResumed { popBackStack() }
						val onOpenCustomerCenter = dropUnlessResumed {
							backStack.add(Screen.CustomerCenter)
						}
						val onOpenNotifications = dropUnlessResumed {
							backStack.add(Screen.NotificationSettings)
						}
						SettingsScreen(
							onNavigateBack = onBack,
							onShowPaywall = showPaywall,
							onNavigateToCustomerCenter = onOpenCustomerCenter,
							onNavigateToNotifications = onOpenNotifications,
						)
					}

					entry<Screen.NotificationSettings> {
						val onBack = dropUnlessResumed { popBackStack() }
						NotificationSettingsScreen(onNavigateBack = onBack)
					}

					entry<Screen.AlarmContainer>(
						metadata = NavDisplay.popTransitionSpec {
							if (initialState.key is Screen.AlarmEditRoute) {
								AlarmScreenEnterTransition togetherWith AlarmScreenExitTransition
							} else null
						} + NavDisplay.predictivePopTransitionSpec {
							if (initialState.key is Screen.AlarmEditRoute) {
								AlarmScreenEnterTransition togetherWith AlarmScreenExitTransition
							} else null
						},
					) {
						val lifecycleOwner = LocalLifecycleOwner.current
						val onNavigateToEdit = remember(lifecycleOwner, backStack) {
							{ alarm: AlarmData ->
								if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
									backStack.add(Screen.AlarmEditRoute(alarm.id))
								}
							}
						}
						val onNavigateToCreate = dropUnlessResumed {
							backStack.add(Screen.AlarmCreateRoute)
						}
						val onNavigateToSettings = dropUnlessResumed {
							backStack.add(Screen.SettingsScreen)
						}
						AlarmContainer(
							onNavigateToEdit = onNavigateToEdit,
							onNavigateToCreate = onNavigateToCreate,
							onNavigateToSettings = onNavigateToSettings,
							sharedTransitionScope = sharedTransitionScope,
							animatedVisibilityScope = LocalNavAnimatedContentScope.current,
						)
					}

					entry<Screen.AlarmEditRoute>(
						metadata = NavDisplay.transitionSpec {
							AlarmScreenEnterTransition togetherWith AlarmScreenExitTransition
						} + NavDisplay.popTransitionSpec {
							AlarmScreenEnterTransition togetherWith AlarmScreenExitTransition
						} + NavDisplay.predictivePopTransitionSpec {
							AlarmScreenEnterTransition togetherWith AlarmScreenExitTransition
						},
					) { key ->
						val onClose = dropUnlessResumed { popBackStack() }
						var isLoaded by remember(key.alarmId) { mutableStateOf(false) }
						val alarm by produceState<AlarmData?>(initialValue = null, key1 = key.alarmId) {
							value = navViewModel.getAlarmById(key.alarmId)
							isLoaded = true
						}
						LaunchedEffect(isLoaded, alarm) {
							if (isLoaded && alarm == null) {
								popBackStack()
							}
						}
						val loadedAlarm = alarm
						if (loadedAlarm != null) {
							AlarmFlowScreen(
								mode = AlarmEditorMode.Edit(loadedAlarm),
								onCloseFlow = onClose,
								onShowPaywall = showPaywall,
								sharedTransitionScope = sharedTransitionScope,
								animatedVisibilityScope = LocalNavAnimatedContentScope.current,
							)
						}
					}

					entry<Screen.AlarmCreateRoute> {
						val onClose = dropUnlessResumed { popBackStack() }
						AlarmFlowScreen(
							mode = AlarmEditorMode.Create(),
							onCloseFlow = onClose,
							onShowPaywall = showPaywall,
						)
					}

					entry<Screen.CustomerCenter> {
						val onDismiss = dropUnlessResumed { popBackStack() }
						CustomerCenter(onDismiss = onDismiss)
					}
				},
			)
		}
	}

	PaywallOverlay(
		isVisible = paywallTriggerType != null,
		billingState = billingState,
		onPaywallEvent = navViewModel::onPaywallEvent,
		onDismiss = dismissPaywall,
	)
}

private fun buildInitialKeys(
	deepLinkScreen: Screen?,
	isFirstLaunch: Boolean,
	onboardingFlow: OnboardingFlow,
): List<Screen> = when {
	deepLinkScreen == Screen.Paywall -> listOf(Screen.AlarmContainer)
	deepLinkScreen == Screen.NotificationSettings ->
		listOf(Screen.AlarmContainer, Screen.SettingsScreen, Screen.NotificationSettings)
	deepLinkScreen != null && deepLinkScreen != Screen.AlarmContainer && !deepLinkScreen.isOnboarding ->
		listOf(Screen.AlarmContainer, deepLinkScreen)
	deepLinkScreen != null -> listOf(deepLinkScreen)
	isFirstLaunch -> listOf(
		Screen.Onboarding(
			variant = when (onboardingFlow) {
				OnboardingFlow.ONBOARDING_FLOW_VARIANT_V3 -> OnboardingStartVariant.RepeatingAlarmProblem
				OnboardingFlow.ONBOARDING_FLOW_VARIANT_V4 -> OnboardingStartVariant.Direct
				OnboardingFlow.ONBOARDING_FLOW_UNSPECIFIED,
				OnboardingFlow.ONBOARDING_FLOW_VARIANT_LONG,
				OnboardingFlow.UNRECOGNIZED,
				-> OnboardingStartVariant.ClassicProblem
			},
		),
	)
	else -> listOf(Screen.AlarmContainer)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PaywallOverlay(
	isVisible: Boolean,
	billingState: OfferingState,
	onPaywallEvent: (PaywallEvent) -> Unit,
	onDismiss: () -> Unit,
) {
	AnimatedVisibility(
		visible = isVisible,
		enter = slideInVertically(
			animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
			initialOffsetY = { it },
		) + fadeIn(
			animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		),
		exit = slideOutVertically(
			animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
			targetOffsetY = { it },
		) + fadeOut(
			animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		),
	) {
		when (billingState) {
			is OfferingState.Loaded -> {
				val offering = billingState.offering
				if (offering != null) {
					PremiumPaywallDialog(
						offering = offering,
						onEvent = onPaywallEvent,
						onDismiss = onDismiss,
					)
				} else {
					PaywallLoaderScreen()
				}
			}
			OfferingState.Loading -> PaywallLoaderScreen()
			OfferingState.Failed -> Unit
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PaywallLoaderScreen() {
	Box(
		modifier = Modifier
			.fillMaxSize()
			.background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
			.pointerInput(Unit) {
				awaitPointerEventScope {
					while (true) {
						awaitPointerEvent().changes.forEach { it.consume() }
					}
				}
			},
		contentAlignment = Alignment.Center,
	) {
		CircularWavyProgressIndicator()
	}
}
