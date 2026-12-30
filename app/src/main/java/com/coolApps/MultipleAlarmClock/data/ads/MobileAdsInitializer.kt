package com.coolApps.MultipleAlarmClock.data.ads

import android.content.Context
import com.coolApps.MultipleAlarmClock.BuildConfig
import com.coolApps.MultipleAlarmClock.data.billing.EntitlementManager
import com.coolApps.MultipleAlarmClock.di.ApplicationContext
import com.coolApps.MultipleAlarmClock.di.ApplicationScope
import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.Result
import com.coolApps.MultipleAlarmClock.util.hasAnyAdsEnabled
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

@SingleIn(AppScope::class)
@Inject
class MobileAdsInitializer(
	@ApplicationContext private val context: Context,
	@ApplicationScope private val applicationScope: CoroutineScope,
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
	private val entitlementManager: EntitlementManager,
	private val analytics: Analytics,
) {
	private val started = AtomicBoolean(false)
	private val _adsInitialized = MutableStateFlow(false)
	val adsInitialized: StateFlow<Boolean> = _adsInitialized.asStateFlow()

	fun initialize() {
		if (!started.compareAndSet(false, true)) return
		applicationScope.launch(ioDispatcher) {
			combine(
				entitlementManager.isPremium,
				analytics.featureFlagsData,
			) { isPremium, flags ->
				!isPremium && flags?.hasAnyAdsEnabled() == true
			}
				.filter { isEligible -> isEligible }
				.take(1)
				.collect { runInitializeSdk() }
		}
	}

	private fun runInitializeSdk() {
		val result = initializeSdk()
		if (result is Result.Failure) {
			started.set(false)
			when (val error = result.errorClass) {
				is MobileAdsInitError.InvalidState ->
					logD("MobileAds initialization failed with IllegalStateException: ${error.message}")
				is MobileAdsInitError.SecurityDenied ->
					logD("MobileAds initialization failed with SecurityException: ${error.message}")
			}
		}
	}

	private fun initializeSdk(): Result<Unit, MobileAdsInitError> = try {
		if (MobileAds.isInitialized) {
			_adsInitialized.value = true
		} else {
			MobileAds.initialize(
				context,
				InitializationConfig.Builder(BuildConfig.ADMOB_APP_ID).build(),
			) {
				_adsInitialized.value = true
			}
		}
		Result.Success(Unit)
	} catch (e: IllegalStateException) {
		Result.Failure(MobileAdsInitError.InvalidState(message = e.message.orEmpty(), cause = e))
	} catch (e: SecurityException) {
		Result.Failure(MobileAdsInitError.SecurityDenied(message = e.message.orEmpty(), cause = e))
	}
}
