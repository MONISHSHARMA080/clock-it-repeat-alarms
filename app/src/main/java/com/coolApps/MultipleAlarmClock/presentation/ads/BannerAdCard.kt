package com.coolApps.MultipleAlarmClock.presentation.ads

import android.content.Context
import android.view.ViewGroup
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.coolApps.MultipleAlarmClock.R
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

enum class BannerLoadState { Loading, Loaded, Failed }

private val retainedBannerViews = mutableMapOf<String, AdView>()
private val retainedBannerHeightsPx = mutableMapOf<String, Int>()
private val retainedBannerStates = mutableMapOf<String, BannerLoadState>()

@Composable
fun ExpressiveBannerAdCard(
	placement: BannerPlacement,
	onBannerEvent: (BannerAdEvent) -> Unit,
	modifier: Modifier = Modifier,
	shape: Shape = RoundedCornerShape(24.dp),
	containerColor: Color = colorScheme.surfaceContainerLow,
	outerPadding: PaddingValues = PaddingValues(0.dp),
) {
	var isLoaded by remember(placement) {
		mutableStateOf(hasRetainedLoadedBanner(placement.placementName, placement.adUnitId))
	}

	Card(
		modifier = modifier
			.fillMaxWidth()
			.then(if (isLoaded) Modifier.padding(outerPadding) else Modifier),
		colors = CardDefaults.cardColors(
			containerColor = if (isLoaded) containerColor else Color.Transparent,
			contentColor = colorScheme.onSurfaceVariant,
		),
		shape = shape,
	) {
		Column(
			modifier = Modifier
				.fillMaxWidth()
				.padding(vertical = if (isLoaded) 10.dp else 0.dp),
			horizontalAlignment = Alignment.CenterHorizontally,
		) {
			if (isLoaded) {
				Text(
					text = stringResource(R.string.ad_label),
					style = typography.labelSmall,
					fontWeight = FontWeight.Medium,
					color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
					modifier = Modifier
						.align(Alignment.Start)
						.padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
				)
			}
			AdMobBanner(
				adUnitId = placement.adUnitId,
				placement = placement.placementName,
				onLoadStateChanged = { state -> isLoaded = state == BannerLoadState.Loaded },
				onAdLoaded = { onBannerEvent(BannerAdEvent.Loaded) },
				onAdFailedToLoad = { error -> onBannerEvent(BannerAdEvent.FailedToLoad(error)) },
				onAdImpression = { onBannerEvent(BannerAdEvent.Impression) },
			)
		}
	}
}

@Composable
fun AdMobBanner(
	adUnitId: String,
	placement: String,
	modifier: Modifier = Modifier,
	onLoadStateChanged: (BannerLoadState) -> Unit = {},
	onAdLoaded: () -> Unit = {},
	onAdFailedToLoad: (LoadAdError) -> Unit = {},
	onAdImpression: () -> Unit = {},
) {
	val appContext = LocalContext.current.applicationContext
	val density = LocalDensity.current
	val latestOnLoadStateChanged by rememberUpdatedState(onLoadStateChanged)
	val latestOnAdLoaded by rememberUpdatedState(onAdLoaded)
	val latestOnAdFailedToLoad by rememberUpdatedState(onAdFailedToLoad)
	val latestOnAdImpression by rememberUpdatedState(onAdImpression)

	BoxWithConstraints(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
		val adWidthDp = maxWidth.value.toInt()
		if (adWidthDp <= 0) return@BoxWithConstraints

		val adSize = remember(adWidthDp, appContext) {
			AdSize.getLargeAnchoredAdaptiveBannerAdSize(appContext, adWidthDp)
		}
		val cacheKey = remember(placement, adUnitId, adSize) {
			bannerCacheKey(placement = placement, adUnitId = adUnitId, adSize = adSize)
		}
		var loadState by remember(cacheKey) { mutableStateOf(retainedBannerStates[cacheKey] ?: BannerLoadState.Loading) }
		var loadedHeightPx by remember(cacheKey) { mutableIntStateOf(retainedBannerHeightsPx[cacheKey] ?: 0) }

		LaunchedEffect(loadState) { latestOnLoadStateChanged(loadState) }
		if (loadState == BannerLoadState.Failed) return@BoxWithConstraints

		val adView = remember(cacheKey) { acquireRetainedAdView(appContext, cacheKey) }
		val bannerHeight = with(density) { loadedHeightPx.toDp() }

		LaunchedEffect(cacheKey, adView) {
			if (retainedBannerStates[cacheKey] == BannerLoadState.Loaded) return@LaunchedEffect
			adView.loadBannerAd(
				adUnitId = adUnitId,
				adSize = adSize,
				placement = placement,
				onLoaded = { heightPx -> loadedHeightPx = heightPx; loadState = BannerLoadState.Loaded; latestOnAdLoaded() },
				onFailed = { adError -> loadedHeightPx = 0; loadState = BannerLoadState.Failed; latestOnAdFailedToLoad(adError) },
				onImpression = { latestOnAdImpression() },
			)
		}

		DisposableEffect(adView) { onDispose { adView.detachFromParent() } }

		key(adView) {
			AndroidView(
				factory = { adView.also { view -> view.detachFromParent() } },
				modifier = Modifier.fillMaxWidth().height(bannerHeight),
			)
		}
	}
}

private fun bannerCacheKey(placement: String, adUnitId: String, adSize: AdSize): String =
	"$placement:$adUnitId:${adSize.width}x${adSize.height}"

private fun hasRetainedLoadedBanner(placement: String, adUnitId: String): Boolean =
	retainedBannerStates.any { (key, state) ->
		key.startsWith("$placement:$adUnitId:") && state == BannerLoadState.Loaded
	}

private fun acquireRetainedAdView(appContext: Context, cacheKey: String): AdView =
	retainedBannerViews.getOrPut(cacheKey) { AdView(appContext) }

private fun AdView.detachFromParent() {
	(parent as? ViewGroup)?.removeView(this)
}

private fun AdView.loadBannerAd(
	adUnitId: String,
	adSize: AdSize,
	placement: String,
	onLoaded: (Int) -> Unit,
	onFailed: (LoadAdError) -> Unit,
	onImpression: () -> Unit,
) {
	val cacheKey = bannerCacheKey(placement = placement, adUnitId = adUnitId, adSize = adSize)
	val request = BannerAdRequest.Builder(adUnitId, adSize).build()
	loadAndTrackAd(
		adRequest = request,
		placement = placement,
		loadCallback = object : AdLoadCallback<BannerAd> {
			override fun onAdLoaded(ad: BannerAd) {
				val heightPx = ad.getAdSize().getHeightInPixels(context)
					.takeIf { it > 0 }
					?: adSize.getHeightInPixels(context)
				retainedBannerHeightsPx[cacheKey] = heightPx
				retainedBannerStates[cacheKey] = BannerLoadState.Loaded
				onLoaded(heightPx)
			}

			override fun onAdFailedToLoad(adError: LoadAdError) {
				retainedBannerHeightsPx.remove(cacheKey)
				retainedBannerStates.remove(cacheKey)
				onFailed(adError)
			}
		},
		adEventCallback = object : BannerAdEventCallback {
			override fun onAdImpression() {
				onImpression()
			}
		},
	)
}
