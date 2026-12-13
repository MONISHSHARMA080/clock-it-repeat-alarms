package com.coolApps.MultipleAlarmClock.presentation.navigation

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.paywall.OfferingState
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallEvent
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallEventHandler
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallTriggerType
import com.coolApps.MultipleAlarmClock.data.preferences.OnboardingFlow
import com.coolApps.MultipleAlarmClock.domain.repository.AlarmRepository
import com.coolApps.MultipleAlarmClock.domain.repository.BillingRepository
import com.coolApps.MultipleAlarmClock.domain.repository.UserPreferencesRepository
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.logD
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class NavigationViewModel(
	private val userPreferencesRepository: UserPreferencesRepository,
	private val billingRepository: BillingRepository,
	private val alarmRepository: AlarmRepository,
	private val analytics: Analytics,
	private val paywallEventHandler: PaywallEventHandler,
) : ViewModel() {

	val firstLaunchState: StateFlow<Boolean?> = userPreferencesRepository.firstLaunchStream
		.stateIn(
			scope = viewModelScope,
			started = SharingStarted.Eagerly,
			initialValue = null,
		)

	private val _onboardingFlow = MutableStateFlow(OnboardingFlow.ONBOARDING_FLOW_UNSPECIFIED)
	val onboardingFlow: StateFlow<OnboardingFlow> = _onboardingFlow.asStateFlow()

	init {
		viewModelScope.launch {
			if (userPreferencesRepository.getSettings().isFirstLaunch) selectOnboardingFlow()
		}
	}

	suspend fun selectOnboardingFlow(): OnboardingFlow {
		val stored = userPreferencesRepository.getSettings().onboardingFlow
		if (
			stored != OnboardingFlow.ONBOARDING_FLOW_UNSPECIFIED &&
			stored != OnboardingFlow.UNRECOGNIZED
		) {
			_onboardingFlow.value = stored
			return stored
		}
		val candidate = when (Random.nextInt(3)) {
			0 -> OnboardingFlow.ONBOARDING_FLOW_VARIANT_LONG
			1 -> OnboardingFlow.ONBOARDING_FLOW_VARIANT_V3
			else -> OnboardingFlow.ONBOARDING_FLOW_VARIANT_V4
		}
		val assigned = userPreferencesRepository.assignOnboardingFlowIfUnset(candidate)
		_onboardingFlow.value = assigned
		logD("onboarding flow: assigned $assigned")
		analytics.captureEvent("onboarding_variant_assigned", mapOf("variant" to assigned.name))
		return assigned
	}

	private val _offeringsByPlacement = MutableStateFlow<Map<String, OfferingState>>(emptyMap())
	val offeringsByPlacement: StateFlow<Map<String, OfferingState>> = _offeringsByPlacement.asStateFlow()

	fun requestPaywallOffering(trigger: PaywallTriggerType) {
		when (_offeringsByPlacement.value[trigger.placementId]) {
			is OfferingState.Loaded, OfferingState.Loading -> return
			OfferingState.Failed, null -> Unit
		}
		_offeringsByPlacement.update { it + (trigger.placementId to OfferingState.Loading) }
		viewModelScope.launch {
			val state = billingRepository.getOfferingForPlacement(trigger.placementId).fold(
				onSuccess = { OfferingState.Loaded(it) },
				onError = { OfferingState.Failed },
			)
			_offeringsByPlacement.update { it + (trigger.placementId to state) }
		}
	}

	suspend fun getAlarmById(id: Int): AlarmData? = alarmRepository.getAlarmById(id)

	fun captureEvent(eventName: String, properties: Map<String, Any>) {
		analytics.captureEvent(eventName, properties)
	}

	fun capturePushNotificationOpened(intent: Intent) {
		analytics.capturePushNotificationOpened(intent)
	}

	fun onPaywallEvent(event: PaywallEvent) {
		paywallEventHandler.handle(event)
	}

	fun screen(screenName: String, properties: Map<String, Any>? = null) {
		analytics.screen(screenName, properties)
	}
}
