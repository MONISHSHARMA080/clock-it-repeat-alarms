package com.coolApps.MultipleAlarmClock.data.ads

import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError

sealed interface BannerAdEvent {
	data object Loaded : BannerAdEvent
	data object Impression : BannerAdEvent
	data class FailedToLoad(val error: LoadAdError) : BannerAdEvent
}
