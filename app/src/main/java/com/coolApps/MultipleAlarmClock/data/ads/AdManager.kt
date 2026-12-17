package com.coolApps.MultipleAlarmClock.data.ads

import android.app.Activity
import android.os.SystemClock
import com.coolApps.MultipleAlarmClock.data.billing.EntitlementManager
import com.coolApps.MultipleAlarmClock.di.ApplicationScope
import com.coolApps.MultipleAlarmClock.di.MainDispatcher
import com.coolApps.MultipleAlarmClock.presentation.ads.clearRetainedBannerAds
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.logD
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
	private val entitlementManager: EntitlementManager,
	private val analytics: Analytics,
	mobileAdsInitializer: MobileAdsInitializer,
	@ApplicationScope private val scope: CoroutineScope,
	@MainDispatcher private val mainDispatcher: CoroutineDispatcher,
) {
	private data class CachedInterstitial(
		val ad: InterstitialAd,
		val loadedAtMs: Long,
	)

	companion object {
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

	val shouldShowSelectionInterstitialAds: StateFlow<Boolean> = combine(
		shouldShowInterstitialAds,
		analytics.featureFlagsData,
	) { interstitialsEnabled, flags ->
		interstitialsEnabled && flags?.isSelectionInterstitialAdsEnabled == true
	}.stateIn(scope, SharingStarted.Eagerly, false)

	private val cachedInterstitials = mutableMapOf<InterstitialPlacement, CachedInterstitial>()
	private val loadingPlacements = mutableSetOf<InterstitialPlacement>()

	init {
		scope.launch(mainDispatcher) {
			shouldShowInterstitialAds.collect { shouldShow ->
				if (!shouldShow) cachedInterstitials.clear()
			}
		}
		scope.launch(mainDispatcher) {
			shouldShowSelectionInterstitialAds.collect { shouldShow ->
				if (!shouldShow) {
					cachedInterstitials.remove(InterstitialPlacement.SOUND_SELECT)
					cachedInterstitials.remove(InterstitialPlacement.MISSION_SELECT)
				}
			}
		}
		scope.launch(mainDispatcher) {
			shouldShowBannerAds.collect { shouldShow ->
				if (!shouldShow) clearRetainedBannerAds()
			}
		}
	}

	fun preloadInterstitial(placement: InterstitialPlacement) {
		scope.launch(mainDispatcher) {
			if (!canPreloadInterstitial(placement)) return@launch
			cachedInterstitials.remove(placement)
			loadingPlacements.add(placement)
			try {
				val request = AdRequest.Builder(placement.adUnitId).build()
				when (val result = Purchases.sharedInstance.adTracker.loadAndTrackInterstitialAd(request, placement.placementName)) {
					is AdLoadResult.Success -> cacheLoadedInterstitial(placement = placement, ad = result.ad)
					is AdLoadResult.Failure -> trackInterstitialLoadFailure(
						placement = placement,
						errorCode = result.error.code.name,
						errorMessage = result.error.message,
					)
				}
			} finally {
				loadingPlacements.remove(placement)
			}
		}
	}

	fun showInterstitial(
		placement: InterstitialPlacement,
		activity: Activity?,
		onFinished: () -> Unit = {},
	) {
		scope.launch(mainDispatcher) {
			if (!isPlacementEnabled(placement)) {
				cachedInterstitials.remove(placement)
				onFinished()
				return@launch
			}
			val activeActivity = activity?.takeUnless { current -> current.isFinishing || current.isDestroyed }
			if (activeActivity == null) {
				onFinished()
				return@launch
			}

			val ad = takeFreshInterstitial(placement)
			if (ad == null) {
				preloadInterstitial(placement)
				onFinished()
				return@launch
			}

			ad.setTrackingAdEventCallback(createInterstitialCallback(placement = placement, onFinished = onFinished))
			ad.show(activeActivity)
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

	private fun createInterstitialCallback(
		placement: InterstitialPlacement,
		onFinished: () -> Unit,
	): InterstitialAdEventCallback {
		fun complete() {
			scope.launch(mainDispatcher) {
				onFinished()
				if (placement == InterstitialPlacement.SET_ALARM) preloadInterstitial(placement)
			}
		}
		return object : InterstitialAdEventCallback {
			override fun onAdImpression() {
				analytics.captureEvent(
					"ad_interstitial_impression",
					mapOf(KEY_PLACEMENT to placement.placementName, KEY_AD_FORMAT to AD_FORMAT_INTERSTITIAL),
				)
			}

			override fun onAdDismissedFullScreenContent() = complete()

			override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
				logD("Interstitial ad failed to show (${placement.placementName}): ${fullScreenContentError.message}")
				analytics.captureEvent(
					"ad_interstitial_show_failed",
					mapOf(
						KEY_PLACEMENT to placement.placementName,
						KEY_AD_FORMAT to AD_FORMAT_INTERSTITIAL,
						KEY_ERROR_CODE to fullScreenContentError.code.name,
						KEY_ERROR_MESSAGE to fullScreenContentError.message,
					),
				)
				complete()
			}
		}
	}

	private fun isPlacementEnabled(placement: InterstitialPlacement): Boolean {
		if (entitlementManager.isPremium.value) return false
		return when (placement) {
			InterstitialPlacement.SET_ALARM -> shouldShowInterstitialAds.value
			InterstitialPlacement.SOUND_SELECT,
			InterstitialPlacement.MISSION_SELECT,
			-> shouldShowSelectionInterstitialAds.value
		}
	}

	private fun cacheLoadedInterstitial(placement: InterstitialPlacement, ad: InterstitialAd) {
		if (isPlacementEnabled(placement)) {
			cachedInterstitials[placement] = CachedInterstitial(ad, SystemClock.elapsedRealtime())
		}
	}

	private fun trackInterstitialLoadFailure(
		placement: InterstitialPlacement,
		errorCode: String,
		errorMessage: String,
	) {
		logD("Interstitial ad failed to load (${placement.placementName}): $errorMessage")
		analytics.captureEvent(
			"ad_interstitial_load_failed",
			mapOf(
				KEY_PLACEMENT to placement.placementName,
				KEY_AD_FORMAT to AD_FORMAT_INTERSTITIAL,
				KEY_ERROR_CODE to errorCode,
				KEY_ERROR_MESSAGE to errorMessage,
			),
		)
	}

	private fun canPreloadInterstitial(placement: InterstitialPlacement): Boolean {
		if (!isPlacementEnabled(placement) || !Purchases.isConfigured) return false
		return placement !in loadingPlacements && !hasFreshInterstitial(placement)
	}

	private fun hasFreshInterstitial(placement: InterstitialPlacement): Boolean {
		val cached = cachedInterstitials[placement] ?: return false
		return (SystemClock.elapsedRealtime() - cached.loadedAtMs) < INTERSTITIAL_EXPIRY_MS
	}

	private fun takeFreshInterstitial(placement: InterstitialPlacement): InterstitialAd? {
		val ad = if (hasFreshInterstitial(placement)) cachedInterstitials[placement]?.ad else null
		cachedInterstitials.remove(placement)
		return ad
	}
}
