package com.coolApps.MultipleAlarmClock.di

import com.coolApps.MultipleAlarmClock.data.ads.MobileAdsInitializer
import com.coolApps.MultipleAlarmClock.data.billing.EntitlementManager
import com.coolApps.MultipleAlarmClock.util.NotificationHandler
import com.coolApps.MultipleAlarmClock.util.PostHogProfileSync

interface AppStartupGraph {
	val entitlementManager: EntitlementManager
	val postHogProfileSync: PostHogProfileSync
	val mobileAdsInitializer: MobileAdsInitializer
	val notificationHandler: NotificationHandler
}
