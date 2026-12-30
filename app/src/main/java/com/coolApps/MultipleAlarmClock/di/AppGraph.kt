package com.coolApps.MultipleAlarmClock.di

import android.content.Context
import com.coolApps.MultipleAlarmClock.domain.repository.AlarmRepository
import com.coolApps.MultipleAlarmClock.domain.usecase.CancelAlarmUseCase
import com.coolApps.MultipleAlarmClock.domain.usecase.DeleteAlarmUseCase
import com.coolApps.MultipleAlarmClock.domain.usecase.StartAlarmSeriesUseCase
import com.coolApps.MultipleAlarmClock.receiver.AlarmSessionManager
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metrox.android.MetroAppComponentProviders
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import kotlinx.coroutines.CoroutineDispatcher

@DependencyGraph(AppScope::class)
interface AppGraph : AppStartupGraph, MetroAppComponentProviders, ViewModelGraph {
	val workerFactory: MetroWorkerFactory
	val alarmRepository: AlarmRepository
	val alarmSessionManager: AlarmSessionManager
	val startAlarmSeriesUseCase: StartAlarmSeriesUseCase
	val cancelAlarmUseCase: CancelAlarmUseCase
	val deleteAlarmUseCase: DeleteAlarmUseCase
	@DefaultDispatcher
	val defaultDispatcher: CoroutineDispatcher
	@IoDispatcher
	val ioDispatcher: CoroutineDispatcher

	@DependencyGraph.Factory
	fun interface Factory {
		fun create(@Provides @ApplicationContext applicationContext: Context): AppGraph
	}
}
