package com.coolApps.MultipleAlarmClock.data.billing

import com.coolApps.MultipleAlarmClock.di.ApplicationScope
import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.coolApps.MultipleAlarmClock.domain.repository.UserPreferencesRepository
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.logD
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.PeriodType
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

@SingleIn(AppScope::class)
@Inject
class EntitlementManager(
	private val analytics: Analytics,
	private val userPreferencesRepository: UserPreferencesRepository,
	@ApplicationScope private val applicationScope: CoroutineScope,
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
	private val attached = AtomicBoolean(false)
	private val _isPremium = MutableStateFlow(false)
	val isPremium: StateFlow<Boolean> = _isPremium.asStateFlow()

	private val trialStateFlow = MutableStateFlow<TrialState?>(null)

	init {
		observeTrialState()
		attachToPurchases()
	}

	fun attachToPurchases() {
		if (!Purchases.isConfigured || !attached.compareAndSet(false, true)) return
		val purchases = Purchases.sharedInstance
		purchases.updatedCustomerInfoListener =
			UpdatedCustomerInfoListener { customerInfo ->
				updateFrom(customerInfo)
			}
		purchases.getCustomerInfoWith(
			onSuccess = ::updateFrom,
			onError = { error ->
				logD("GooglePlayPaywallManager Error fetching customer info: $error")
			},
		)
	}

	fun updateFrom(customerInfo: CustomerInfo) {
		_isPremium.value =
			customerInfo.entitlements
				.active
				.containsKey(RevenueCatEntitlements.PREMIUM)
		trialStateFlow.value = extractTrialState(customerInfo)
	}

	private fun observeTrialState() {
		applicationScope.launch(ioDispatcher) {
			trialStateFlow.filterNotNull().collect { state ->
				analytics.syncTrialProperties(
					isTrialActive = state.isTrialActive,
					isTrialWillRenew = state.isTrialWillRenew,
					trialExpirationAt = state.trialExpirationAt,
				)
				if (state.isTrialWillRenew && state.purchaseEpochMs > 0L && state.trialExpirationAt.isNotBlank()) {
					recordAndCaptureTrialIfNew(
						purchaseEpochMs = state.purchaseEpochMs,
						trialExpirationAt = state.trialExpirationAt,
						productIdentifier = state.productId,
					)
				}
			}
		}
	}

	private fun extractTrialState(customerInfo: CustomerInfo): TrialState {
		val entitlement = customerInfo.entitlements.active[RevenueCatEntitlements.PREMIUM]
		val isTrialActive = entitlement != null && entitlement.periodType == PeriodType.TRIAL
		val isTrialWillRenew = isTrialActive && entitlement.willRenew
		val trialExpirationAt = if (isTrialActive) {
			entitlement.expirationDate?.toInstant()?.toString().orEmpty()
		} else {
			""
		}
		val purchaseEpochMs = if (isTrialWillRenew) {
			entitlement.latestPurchaseDate.toInstant().toEpochMilli()
		} else {
			0L
		}
		return TrialState(
			isTrialActive = isTrialActive,
			isTrialWillRenew = isTrialWillRenew,
			trialExpirationAt = trialExpirationAt,
			purchaseEpochMs = purchaseEpochMs,
			productId = entitlement?.productIdentifier.orEmpty(),
		)
	}

	private suspend fun recordAndCaptureTrialIfNew(
		purchaseEpochMs: Long,
		trialExpirationAt: String,
		productIdentifier: String,
	) {
		val isNewTrial = try {
			userPreferencesRepository.recordTrackedTrialPurchaseIfNew(purchaseEpochMs)
		} catch (e: IOException) {
			logD("Failed to persist tracked trial purchase: ${e.message.orEmpty()}")
			false
		}
		if (isNewTrial) {
			analytics.captureTrialStarted(
				trialExpirationAt = trialExpirationAt,
				isTrialWillRenew = true,
				productIdentifier = productIdentifier,
			)
		}
	}

	private data class TrialState(
		val isTrialActive: Boolean,
		val isTrialWillRenew: Boolean,
		val trialExpirationAt: String,
		val purchaseEpochMs: Long,
		val productId: String,
	)

	object RevenueCatEntitlements {
		const val PREMIUM = "premium"
	}
}
