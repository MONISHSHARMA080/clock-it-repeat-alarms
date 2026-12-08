package com.coolApps.MultipleAlarmClock.data.sensor

import com.coolApps.MultipleAlarmClock.domain.mission.PushUpSample
import kotlinx.coroutines.flow.Flow

fun interface PushUpSensorSource {
	fun pushUpSamples(): Flow<PushUpSample>?
}
