package com.coolApps.MultipleAlarmClock.data.billing

import com.coolApps.MultipleAlarmClock.presentation.logD
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@SingleIn(AppScope::class)
@Inject
class EntitlementManager {
	private val _isPremium = MutableStateFlow(false)
	val isPremium: StateFlow<Boolean> = _isPremium.asStateFlow()

	init {
		if (Purchases.isConfigured) {
			val purchases = Purchases.sharedInstance
			purchases.updatedCustomerInfoListener =
				UpdatedCustomerInfoListener { customerInfo ->
					updateFrom(customerInfo)
				}
			purchases.getCustomerInfoWith(
				onSuccess = ::updateFrom,
				onError = { error ->
					logD("GooglePlayPaywallManager Error fetching customer info: $error")
				}
			)
		}
	}

	private fun updateFrom(customerInfo: CustomerInfo) {
		_isPremium.value =
			customerInfo.entitlements
				.active
				.containsKey(RevenueCatEntitlements.PREMIUM)
	}

	object RevenueCatEntitlements {
		const val PREMIUM = "premium"
	}
}
