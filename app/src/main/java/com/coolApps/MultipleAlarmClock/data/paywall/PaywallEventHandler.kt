package com.coolApps.MultipleAlarmClock.data.paywall

import com.coolApps.MultipleAlarmClock.data.billing.EntitlementManager
import com.coolApps.MultipleAlarmClock.util.Analytics
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

@SingleIn(AppScope::class)
@Inject
class PaywallEventHandler(
	private val analytics: Analytics,
	private val entitlementManager: EntitlementManager,
) {
	fun handle(event: PaywallEvent) {
		analytics.captureEvent(event.eventName, event.eventParams)
		when (event) {
			is PaywallEvent.PurchaseCompleted -> {
				entitlementManager.updateFrom(event.customerInfo)
			}
			is PaywallEvent.RestoreCompleted -> {
				entitlementManager.updateFrom(event.customerInfo)
			}
			is PaywallEvent.PurchaseStarted,
			PaywallEvent.PurchaseCancelled,
			is PaywallEvent.PurchaseError,
			PaywallEvent.RestoreStarted,
			is PaywallEvent.RestoreError -> Unit
		}
	}
}
