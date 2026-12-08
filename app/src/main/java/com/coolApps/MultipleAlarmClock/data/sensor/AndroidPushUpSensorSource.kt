package com.coolApps.MultipleAlarmClock.data.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import com.coolApps.MultipleAlarmClock.di.ApplicationContext
import com.coolApps.MultipleAlarmClock.domain.mission.PushUpSample
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private const val PUSH_UP_SENSOR_THREAD_NAME = "PushUpSensorThread"
private const val MAX_NEAR_DISTANCE_CM = 5f
private const val FLAT_FACE_UP_Z_MIN = 7.0f

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class AndroidPushUpSensorSource(
	@ApplicationContext context: Context,
) : PushUpSensorSource {
	private val sensorManager = context.getSystemService(SensorManager::class.java)

	override fun pushUpSamples(): Flow<PushUpSample>? {
		val manager = sensorManager ?: return null
		val proximitySensor = manager.getDefaultSensor(Sensor.TYPE_PROXIMITY) ?: return null
		if (proximitySensor.maximumRange <= 0f) return null
		val accelerometer = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
		val nearThresholdCm = minOf(a = proximitySensor.maximumRange, b = MAX_NEAR_DISTANCE_CM)

		return callbackFlow {
			val handlerThread = HandlerThread(PUSH_UP_SENSOR_THREAD_NAME).apply { start() }
			val handler = Handler(handlerThread.looper)
			val listener = createPushUpListener(
				nearThresholdCm = nearThresholdCm,
				hasAccelerometer = accelerometer != null,
				emitSample = ::trySend,
			)

			val isRegistered = manager.registerListener(listener, proximitySensor, SensorManager.SENSOR_DELAY_GAME, handler)
			if (!isRegistered) {
				handlerThread.quitSafely()
				close()
				return@callbackFlow
			}
			accelerometer?.let { accel ->
				manager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI, handler)
			}
			awaitClose {
				manager.unregisterListener(listener)
				handlerThread.quitSafely()
			}
		}
	}

	private fun createPushUpListener(
		nearThresholdCm: Float,
		hasAccelerometer: Boolean,
		emitSample: (PushUpSample) -> Unit,
	): SensorEventListener {
		var isLastNear = false
		var isLastFlatFaceUp = !hasAccelerometer
		var hasAccelerometerReading = !hasAccelerometer

		return object : SensorEventListener {
			override fun onSensorChanged(event: SensorEvent) {
				val nowMs = SystemClock.elapsedRealtime()
				if (event.sensor.type == Sensor.TYPE_PROXIMITY) {
					isLastNear = event.values[0] < nearThresholdCm
					emitSample(PushUpSample(isNear = isLastNear, isPhoneFlatFaceUp = isLastFlatFaceUp, timestampMs = nowMs))
				} else if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
					val isFlat = event.values[2] >= FLAT_FACE_UP_Z_MIN
					if (!hasAccelerometerReading || isFlat != isLastFlatFaceUp) {
						hasAccelerometerReading = true
						isLastFlatFaceUp = isFlat
						emitSample(PushUpSample(isNear = isLastNear, isPhoneFlatFaceUp = isLastFlatFaceUp, timestampMs = nowMs))
					}
				}
			}

			override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
		}
	}
}
