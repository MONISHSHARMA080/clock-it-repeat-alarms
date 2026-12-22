package com.coolApps.MultipleAlarmClock.data.ads

import android.content.Context
import android.os.Looper
import android.view.View
import com.coolApps.MultipleAlarmClock.BuildConfig
import com.coolApps.MultipleAlarmClock.di.ApplicationContext
import com.coolApps.MultipleAlarmClock.di.ApplicationScope
import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.coolApps.MultipleAlarmClock.util.Result
import com.coolApps.MultipleAlarmClock.util.logD
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

@SingleIn(AppScope::class)
@Inject
class MobileAdsInitializer(
	@ApplicationContext private val context: Context,
	@ApplicationScope private val applicationScope: CoroutineScope,
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
	private val started = AtomicBoolean(false)
	private val _adsInitialized = MutableStateFlow(false)
	val adsInitialized: StateFlow<Boolean> = _adsInitialized.asStateFlow()

	fun scheduleAfterFirstFrame(decorView: View) {
		if (started.get()) return
		decorView.post {
			if (started.get()) return@post
			Looper.getMainLooper().queue.addIdleHandler {
				initialize()
				false
			}
		}
	}

	fun initialize() {
		if (!started.compareAndSet(false, true)) return
		applicationScope.launch(ioDispatcher) {
			try {
				initializeSdk().fold(
					onSuccess = { _adsInitialized.value = true },
					onError = { error ->
						when (error) {
							is MobileAdsInitError.InvalidState ->
								logD("MobileAds initialization failed with IllegalStateException: ${error.message}")
							is MobileAdsInitError.SecurityDenied ->
								logD("MobileAds initialization failed with SecurityException: ${error.message}")
						}
					},
				)
			} finally {
				if (!_adsInitialized.value) {
					started.set(false)
				}
			}
		}
	}

	private fun initializeSdk(): Result<Unit, MobileAdsInitError> = try {
		if (!MobileAds.isInitialized) {
			MobileAds.initialize(
				context,
				InitializationConfig.Builder(BuildConfig.ADMOB_APP_ID).build(),
			)
		}
		Result.Success(Unit)
	} catch (e: IllegalStateException) {
		Result.Failure(MobileAdsInitError.InvalidState(message = e.message.orEmpty(), cause = e))
	} catch (e: SecurityException) {
		Result.Failure(MobileAdsInitError.SecurityDenied(message = e.message.orEmpty(), cause = e))
	}
}
