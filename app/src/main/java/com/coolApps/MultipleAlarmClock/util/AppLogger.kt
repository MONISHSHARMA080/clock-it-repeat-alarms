package com.coolApps.MultipleAlarmClock.util

import android.util.Log
import com.coolApps.MultipleAlarmClock.BuildConfig

fun logD(message: String) {
	if (BuildConfig.DEBUG) Log.d("AAAAA", message)
}
