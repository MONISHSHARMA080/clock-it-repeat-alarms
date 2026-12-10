package com.coolApps.MultipleAlarmClock.data.paywall

import com.coolApps.MultipleAlarmClock.util.Analytics
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

@SingleIn(AppScope::class)
@Inject
class PaywallEventHandler(
	private val analytics: Analytics,
) {
	fun handle(event: PaywallEvent) {
		analytics.captureEvent(event.eventName, event.eventParams)
	}
}
