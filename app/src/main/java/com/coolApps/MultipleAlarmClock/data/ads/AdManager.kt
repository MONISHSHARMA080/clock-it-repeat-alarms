package com.coolApps.MultipleAlarmClock.data.ads

import android.app.Activity
import android.os.SystemClock
import com.coolApps.MultipleAlarmClock.BuildConfig
import com.coolApps.MultipleAlarmClock.data.billing.EntitlementManager
import com.coolApps.MultipleAlarmClock.di.ApplicationScope
import com.coolApps.MultipleAlarmClock.di.MainDispatcher
import com.coolApps.MultipleAlarmClock.util.logD
import com.coolApps.MultipleAlarmClock.presentation.ads.clearRetainedBannerAds
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadResult
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.admob.nextgen.loadAndTrackInterstitialAd
import com.revenuecat.purchases.admob.nextgen.setTrackingAdEventCallback
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.minutes

@SingleIn(AppScope::class)
@Inject
class AdManager(
	entitlementManager: EntitlementManager,
	private val analytics: Analytics,
	mobileAdsInitializer: MobileAdsInitializer,
	@ApplicationScope private val scope: CoroutineScope,
	@MainDispatcher private val mainDispatcher: CoroutineDispatcher,
) {
	companion object {
		const val PLACEMENT_SET_ALARM = "set_alarm_interstitial"
		private const val KEY_PLACEMENT = "placement"
		private const val KEY_AD_FORMAT = "ad_format"
		private const val KEY_ERROR_CODE = "error_code"
		private const val KEY_ERROR_MESSAGE = "error_message"
		private const val AD_FORMAT_BANNER = "banner"
		private const val AD_FORMAT_INTERSTITIAL = "interstitial"
		private val INTERSTITIAL_EXPIRY_MS = 55.minutes.inWholeMilliseconds
	}

	val shouldShowBannerAds: StateFlow<Boolean> = combine(
		entitlementManager.isPremium,
		analytics.featureFlagsData,
		mobileAdsInitializer.adsInitialized,
	) { isPremium, flags, adsReady ->
		adsReady && !isPremium && flags?.isBannerAdsEnabled == true
	}.stateIn(scope, SharingStarted.Eagerly, false)

	val shouldShowInterstitialAds: StateFlow<Boolean> = combine(
		entitlementManager.isPremium,
		analytics.featureFlagsData,
		mobileAdsInitializer.adsInitialized,
	) { isPremium, flags, adsReady ->
		adsReady && !isPremium && flags?.isInterstitialAdsEnabled == true
	}.stateIn(scope, SharingStarted.Eagerly, false)

	private var setAlarmInterstitial: InterstitialAd? = null
	private var interstitialLoadedAtMs: Long = 0L
	private var isLoadingInterstitial = false

	init {
		scope.launch(mainDispatcher) {
			shouldShowInterstitialAds.collect { shouldShow ->
				if (!shouldShow) clearCachedInterstitial()
			}
		}
		scope.launch(mainDispatcher) {
			shouldShowBannerAds.collect { shouldShow ->
				if (!shouldShow) clearRetainedBannerAds()
			}
		}
	}

	fun preloadSetAlarmInterstitial() {
		scope.launch(mainDispatcher) {
			if (!canPreloadInterstitial()) return@launch
			clearCachedInterstitial()
			isLoadingInterstitial = true
			try {
				val request = AdRequest.Builder(BuildConfig.ADMOB_INTERSTITIAL_SET_ALARM_AD_UNIT_ID).build()
				when (val result = Purchases.sharedInstance.adTracker.loadAndTrackInterstitialAd(request, PLACEMENT_SET_ALARM)) {
					is AdLoadResult.Success -> if (shouldShowInterstitialAds.value) {
						setAlarmInterstitial = result.ad
						interstitialLoadedAtMs = SystemClock.elapsedRealtime()
					}
					is AdLoadResult.Failure -> {
						logD("Interstitial ad failed to load: ${result.error.message}")
						analytics.captureEvent(
							"ad_interstitial_load_failed",
							mapOf(
								KEY_PLACEMENT to PLACEMENT_SET_ALARM,
								KEY_AD_FORMAT to AD_FORMAT_INTERSTITIAL,
								KEY_ERROR_CODE to result.error.code.name,
								KEY_ERROR_MESSAGE to result.error.message,
							),
						)
					}
				}
			} finally {
				isLoadingInterstitial = false
			}
		}
	}

	fun showSetAlarmInterstitial(activity: Activity?, onFinished: () -> Unit) {
		scope.launch(mainDispatcher) {
			if (!shouldShowInterstitialAds.value) {
				clearCachedInterstitial()
				onFinished()
				return@launch
			}
			if (activity == null || activity.isFinishing || activity.isDestroyed) {
				onFinished()
				return@launch
			}

			val ad = setAlarmInterstitial.takeIf { hasFreshInterstitial() }
			clearCachedInterstitial()
			if (ad == null) {
				preloadSetAlarmInterstitial()
				onFinished()
				return@launch
			}

			fun complete() {
				scope.launch(mainDispatcher) {
					onFinished()
					preloadSetAlarmInterstitial()
				}
			}

			ad.setTrackingAdEventCallback(
				object : InterstitialAdEventCallback {
					override fun onAdImpression() {
						analytics.captureEvent(
							"ad_interstitial_impression",
							mapOf(KEY_PLACEMENT to PLACEMENT_SET_ALARM, KEY_AD_FORMAT to AD_FORMAT_INTERSTITIAL),
						)
					}

					override fun onAdDismissedFullScreenContent() = complete()

					override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
						logD("Interstitial ad failed to show: ${fullScreenContentError.message}")
						analytics.captureEvent(
							"ad_interstitial_show_failed",
							mapOf(
								KEY_PLACEMENT to PLACEMENT_SET_ALARM,
								KEY_AD_FORMAT to AD_FORMAT_INTERSTITIAL,
								KEY_ERROR_CODE to fullScreenContentError.code.name,
								KEY_ERROR_MESSAGE to fullScreenContentError.message,
							),
						)
						complete()
					}
				},
			)
			ad.show(activity)
		}
	}

	fun trackBannerEvent(placement: BannerPlacement, event: BannerAdEvent) {
		when (event) {
			BannerAdEvent.Loaded -> analytics.captureEvent(
				"ad_banner_loaded",
				mapOf(KEY_PLACEMENT to placement.placementName, KEY_AD_FORMAT to AD_FORMAT_BANNER),
			)
			BannerAdEvent.Impression -> analytics.captureEvent(
				"ad_banner_impression",
				mapOf(KEY_PLACEMENT to placement.placementName, KEY_AD_FORMAT to AD_FORMAT_BANNER),
			)
			is BannerAdEvent.FailedToLoad -> analytics.captureEvent(
				"ad_banner_load_failed",
				mapOf(
					KEY_PLACEMENT to placement.placementName,
					KEY_AD_FORMAT to AD_FORMAT_BANNER,
					KEY_ERROR_CODE to event.error.code.name,
					KEY_ERROR_MESSAGE to event.error.message,
				),
			)
		}
	}

	private fun canPreloadInterstitial(): Boolean {
		if (!shouldShowInterstitialAds.value || !Purchases.isConfigured) return false
		return !isLoadingInterstitial && !hasFreshInterstitial()
	}

	private fun hasFreshInterstitial(): Boolean =
		setAlarmInterstitial != null && (SystemClock.elapsedRealtime() - interstitialLoadedAtMs) < INTERSTITIAL_EXPIRY_MS

	private fun clearCachedInterstitial() {
		setAlarmInterstitial = null
		interstitialLoadedAtMs = 0L
	}
}
