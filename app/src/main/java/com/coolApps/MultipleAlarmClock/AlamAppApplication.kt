package com.coolApps.MultipleAlarmClock

import android.app.Activity
import android.app.Application
import android.app.KeyguardManager
import android.content.Context
import android.os.Bundle
import android.os.Looper
import androidx.work.Configuration
import com.coolApps.MultipleAlarmClock.di.AppGraph
import com.google.android.play.core.splitcompat.SplitCompat
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import dev.zacsweers.metro.createGraphFactory
import dev.zacsweers.metrox.android.MetroAppComponentProviders
import dev.zacsweers.metrox.android.MetroApplication
import java.util.Locale

class AlarmApp : Application(), Configuration.Provider, MetroApplication {

	private val appGraph: AppGraph by lazy {
		createGraphFactory<AppGraph.Factory>().create(this)
	}

	internal val graph: AppGraph
		get() = appGraph

	override val appComponentProviders: MetroAppComponentProviders
		get() = appGraph

	override fun attachBaseContext(base: Context) {
		super.attachBaseContext(base)
		SplitCompat.install(this)
	}

	override fun onCreate() {
		super.onCreate()
		if (!Purchases.isConfigured) {
			Purchases.logLevel = if (BuildConfig.DEBUG) LogLevel.DEBUG else LogLevel.WARN
			Purchases.configure(
				PurchasesConfiguration.Builder(this, BuildConfig.REVENUECAT_API_KEY)
					.preferredUILocaleOverride(Locale.getDefault().language)
					.build(),
			)
		}
		appGraph.entitlementManager.attachToPurchases()
		appGraph.postHogProfileSync.start()
		appGraph.notificationHandler.createNotificationChannels()
		registerActivityLifecycleCallbacks(
			object : ActivityLifecycleCallbacks {
				override fun onActivityResumed(activity: Activity) {
					val keyguardManager = getSystemService(KeyguardManager::class.java)
					if (keyguardManager?.isKeyguardLocked == true) return
					unregisterActivityLifecycleCallbacks(this)
					activity.window.decorView.post {
						Looper.getMainLooper().queue.addIdleHandler {
							appGraph.mobileAdsInitializer.initialize()
							false
						}
					}
				}

				override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
				override fun onActivityStarted(activity: Activity) = Unit
				override fun onActivityPaused(activity: Activity) = Unit
				override fun onActivityStopped(activity: Activity) = Unit
				override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
				override fun onActivityDestroyed(activity: Activity) = Unit
			},
		)
	}

	override val workManagerConfiguration: Configuration get() = Configuration.Builder()
		.setWorkerFactory(appGraph.workerFactory)
		.build()
}
