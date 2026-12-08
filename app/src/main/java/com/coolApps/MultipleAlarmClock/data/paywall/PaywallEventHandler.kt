package com.coolApps.MultipleAlarmClock.data.paywall

import android.content.Context
import com.coolApps.MultipleAlarmClock.di.ApplicationContext
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.TrialReminderScheduler
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

@SingleIn(AppScope::class)
@Inject
class PaywallEventHandler(
	private val analytics: Analytics,
	@ApplicationContext private val context: Context,
) {
	fun handle(event: PaywallEvent) {
		analytics.captureEvent(event.eventName, event.eventParams)
		when (event) {
			is PaywallEvent.PurchaseCompleted -> {
				TrialReminderScheduler.scheduleIfOnTrial(context, event.customerInfo)
			}
			is PaywallEvent.RestoreCompleted -> {
				TrialReminderScheduler.scheduleIfOnTrial(context, event.customerInfo)
			}
			is PaywallEvent.PurchaseStarted,
			PaywallEvent.PurchaseCancelled,
			is PaywallEvent.PurchaseError,
			PaywallEvent.RestoreStarted,
			is PaywallEvent.RestoreError -> Unit
		}
	}
}
