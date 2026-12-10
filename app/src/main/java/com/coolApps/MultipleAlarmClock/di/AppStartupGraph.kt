package com.coolApps.MultipleAlarmClock.di

import com.coolApps.MultipleAlarmClock.data.ads.MobileAdsInitializer
import com.coolApps.MultipleAlarmClock.data.billing.EntitlementManager
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.NotificationHandler

interface AppStartupGraph {
	val analytics: Analytics
	val entitlementManager: EntitlementManager
	val mobileAdsInitializer: MobileAdsInitializer
	val notificationHandler: NotificationHandler
}
