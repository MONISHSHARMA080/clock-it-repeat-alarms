package com.coolApps.MultipleAlarmClock.presentation.ads

import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.coolApps.MultipleAlarmClock.data.ads.BannerAdEvent
import com.coolApps.MultipleAlarmClock.data.ads.BannerPlacement
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.revenuecat.purchases.admob.nextgen.loadAndTrackAd

private const val MAX_INLINE_BANNER_HEIGHT_DP = 60

private val mainHandler = Handler(Looper.getMainLooper())

private inline fun runOnMain(crossinline block: () -> Unit) {
	if (Looper.myLooper() == Looper.getMainLooper()) {
		block()
	} else {
		mainHandler.post { block() }
	}
}

private class RetainedBanner(val adView: AdView) {
	data class CacheKey(
		val placement: BannerPlacement,
		val slotKey: String,
		val widthDp: Int,
	)

	var heightPx by mutableIntStateOf(0)
	var isLoading = false
	var isFailed by mutableStateOf(false)

	fun shouldLoad(): Boolean = heightPx <= 0 && !isLoading && !isFailed

	fun destroy() {
		adView.detachFromParent()
		adView.destroy()
	}
}

private val retainedBanners = mutableMapOf<RetainedBanner.CacheKey, RetainedBanner>()

fun clearRetainedBannerAds() {
	runOnMain {
		retainedBanners.values.forEach(RetainedBanner::destroy)
		retainedBanners.clear()
	}
}

@Composable
fun AdMobBanner(
	placement: BannerPlacement,
	modifier: Modifier = Modifier,
	slotKey: String = "",
	contentPadding: PaddingValues = PaddingValues(0.dp),
	onBannerEvent: (BannerPlacement, BannerAdEvent) -> Unit = { _, _ -> },
) {
	BoxWithConstraints(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
		val width = maxWidth.value.toInt()
		if (width <= 0) return@BoxWithConstraints

		val maxHeight = MAX_INLINE_BANNER_HEIGHT_DP
		val adSize = remember(width) { AdSize.getInlineAdaptiveBannerAdSize(width, maxHeight) }
		val cacheKey = remember(placement, slotKey, width) {
			RetainedBanner.CacheKey(placement = placement, slotKey = slotKey, widthDp = width)
		}

		AdMobBannerHost(
			cacheKey = cacheKey,
			adSize = adSize,
			contentPadding = contentPadding,
			onBannerEvent = onBannerEvent,
		)
	}
}

@Composable
private fun AdMobBannerHost(
	cacheKey: RetainedBanner.CacheKey,
	adSize: AdSize,
	contentPadding: PaddingValues,
	onBannerEvent: (BannerPlacement, BannerAdEvent) -> Unit,
) {
	val appContext = LocalContext.current.applicationContext
	val density = LocalDensity.current
	val latestOnBannerEvent by rememberUpdatedState(onBannerEvent)
	val banner = remember(cacheKey) {
		retainedBanners.getOrPut(cacheKey) { RetainedBanner(AdView(appContext)) }
	}
	if (banner.isFailed) return

	LaunchedEffect(cacheKey, banner) {
		if (!banner.shouldLoad()) return@LaunchedEffect
		banner.isLoading = true
		banner.loadBannerAd(
			cacheKey = cacheKey,
			adSize = adSize,
			onEvent = { event -> latestOnBannerEvent(cacheKey.placement, event) },
		)
	}

	DisposableEffect(banner) {
		onDispose { banner.adView.detachFromParent() }
	}

	val appliedPadding = if (banner.heightPx > 0) contentPadding else PaddingValues(0.dp)
	val bannerHeight = with(density) { banner.heightPx.toDp() }

	key(banner) {
		AndroidView(
			factory = { banner.adView.also(AdView::detachFromParent) },
			modifier = Modifier
				.fillMaxWidth()
				.padding(appliedPadding)
				.height(bannerHeight),
		)
	}
}

private fun AdView.detachFromParent() {
	(parent as? ViewGroup)?.removeView(this)
}

private fun RetainedBanner.loadBannerAd(
	cacheKey: RetainedBanner.CacheKey,
	adSize: AdSize,
	onEvent: (BannerAdEvent) -> Unit,
) {
	val request = BannerAdRequest.Builder(cacheKey.placement.adUnitId, adSize).build()
	adView.loadAndTrackAd(
		adRequest = request,
		placement = cacheKey.placement.placementName,
		loadCallback = object : AdLoadCallback<BannerAd> {
			override fun onAdLoaded(ad: BannerAd) {
				runOnMain {
					if (retainedBanners[cacheKey] !== this@loadBannerAd) return@runOnMain
					isLoading = false
					heightPx = ad.getAdSize().getHeightInPixels(adView.context)
						.takeIf { it > 0 }
						?: AdSize.BANNER.getHeightInPixels(adView.context)
					onEvent(BannerAdEvent.Loaded)
				}
			}

			override fun onAdFailedToLoad(adError: LoadAdError) {
				runOnMain {
					if (retainedBanners[cacheKey] !== this@loadBannerAd) return@runOnMain
					retainedBanners.remove(cacheKey)
					isLoading = false
					heightPx = 0
					isFailed = true
					destroy()
					onEvent(BannerAdEvent.FailedToLoad(adError))
				}
			}
		},
		adEventCallback = object : BannerAdEventCallback {
			override fun onAdImpression() {
				runOnMain {
					if (retainedBanners[cacheKey] !== this@loadBannerAd) return@runOnMain
					onEvent(BannerAdEvent.Impression)
				}
			}
		},
	)
}
