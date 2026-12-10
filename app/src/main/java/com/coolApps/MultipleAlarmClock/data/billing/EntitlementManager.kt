package com.coolApps.MultipleAlarmClock.data.billing

import com.coolApps.MultipleAlarmClock.util.logD
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.PeriodType
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.util.concurrent.atomic.AtomicBoolean

@SingleIn(AppScope::class)
@Inject
class EntitlementManager {
	private val attached = AtomicBoolean(false)

	private val _isPremium = MutableStateFlow(false)
	val isPremium: StateFlow<Boolean> = _isPremium.asStateFlow()

	private val _trialStatus = MutableStateFlow<TrialStatus?>(null)
	val trialStatus: StateFlow<TrialStatus?> = _trialStatus.asStateFlow()

	init {
		attachToPurchases()
	}

	fun attachToPurchases() {
		if (!Purchases.isConfigured || !attached.compareAndSet(false, true)) return
		val purchases = Purchases.sharedInstance
		purchases.updatedCustomerInfoListener = UpdatedCustomerInfoListener { customerInfo ->
			updateFrom(customerInfo)
		}
		purchases.getCustomerInfoWith(
			onError = { error -> logD("Entitlement refresh failed: ${error.message}") },
			onSuccess = { customerInfo -> updateFrom(customerInfo) },
		)
	}

	private fun updateFrom(customerInfo: CustomerInfo) {
		val entitlement = customerInfo.entitlements.active[RevenueCatEntitlements.PREMIUM]
		_isPremium.value = entitlement != null

		val expMs = entitlement?.expirationDate?.time
		_trialStatus.value = if (entitlement?.periodType == PeriodType.TRIAL && expMs != null) {
			TrialStatus.Active(
				isAutoRenewing = entitlement.willRenew,
				expirationAtIso = Instant.ofEpochMilli(expMs).toString(),
				expirationTimeMs = expMs,
			)
		} else {
			TrialStatus.Inactive
		}
	}

	sealed interface TrialStatus {
		data object Inactive : TrialStatus

		data class Active(
			val isAutoRenewing: Boolean,
			val expirationAtIso: String,
			val expirationTimeMs: Long,
		) : TrialStatus
	}

	object RevenueCatEntitlements {
		const val PREMIUM = "premium"
	}
}
