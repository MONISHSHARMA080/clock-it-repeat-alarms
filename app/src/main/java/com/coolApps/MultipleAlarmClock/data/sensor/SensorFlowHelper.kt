package com.coolApps.MultipleAlarmClock.data.sensor

import android.hardware.Sensor
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

internal fun <T> sensorCallbackFlow(
	manager: SensorManager,
	threadName: String,
	primarySensor: Sensor,
	primarySamplingPeriodUs: Int = SensorManager.SENSOR_DELAY_GAME,
	secondarySensor: Pair<Sensor, Int>? = null,
	createListener: (emit: (T) -> Unit) -> SensorEventListener,
): Flow<T> = callbackFlow {
	val handlerThread = HandlerThread(threadName).apply { start() }
	val handler = Handler(handlerThread.looper)
	val listener = createListener { sample -> trySend(sample) }

	val isRegistered = manager.registerListener(listener, primarySensor, primarySamplingPeriodUs, handler)
	if (!isRegistered) {
		handlerThread.quitSafely()
		close()
		return@callbackFlow
	}
	secondarySensor?.let { (sensor, samplingPeriodUs) ->
		manager.registerListener(listener, sensor, samplingPeriodUs, handler)
	}
	awaitClose {
		manager.unregisterListener(listener)
		handlerThread.quitSafely()
	}
}
