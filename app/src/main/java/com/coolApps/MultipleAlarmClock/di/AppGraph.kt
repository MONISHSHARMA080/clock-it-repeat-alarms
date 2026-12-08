package com.coolApps.MultipleAlarmClock.di

import android.content.Context
import com.coolApps.MultipleAlarmClock.data.ads.MobileAdsInitializer
import com.coolApps.MultipleAlarmClock.data.billing.EntitlementManager
import com.coolApps.MultipleAlarmClock.domain.repository.AlarmRepository
import com.coolApps.MultipleAlarmClock.domain.usecase.CancelAlarmUseCase
import com.coolApps.MultipleAlarmClock.domain.usecase.DeleteAlarmUseCase
import com.coolApps.MultipleAlarmClock.domain.usecase.StartAlarmSeriesUseCase
import com.coolApps.MultipleAlarmClock.receiver.AlarmSessionManager
import com.coolApps.MultipleAlarmClock.util.NotificationHandler
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metrox.android.MetroAppComponentProviders
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import kotlinx.coroutines.CoroutineDispatcher

@DependencyGraph(AppScope::class)
interface AppGraph : MetroAppComponentProviders, ViewModelGraph {
	val workerFactory: MetroWorkerFactory
	val entitlementManager: EntitlementManager
	val mobileAdsInitializer: MobileAdsInitializer
	val notificationHandler: NotificationHandler
	val alarmRepository: AlarmRepository
	val alarmSessionManager: AlarmSessionManager
	val startAlarmSeriesUseCase: StartAlarmSeriesUseCase
	val cancelAlarmUseCase: CancelAlarmUseCase
	val deleteAlarmUseCase: DeleteAlarmUseCase
	@DefaultDispatcher
	val defaultDispatcher: CoroutineDispatcher

	@DependencyGraph.Factory
	fun interface Factory {
		fun create(@Provides @ApplicationContext applicationContext: Context): AppGraph
	}
}
