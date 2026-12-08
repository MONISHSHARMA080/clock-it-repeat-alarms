package com.coolApps.MultipleAlarmClock.data.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import com.coolApps.MultipleAlarmClock.di.ApplicationContext
import com.coolApps.MultipleAlarmClock.domain.mission.AccelSample
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate

private const val SHAKE_SENSOR_THREAD_NAME = "ShakeSensorThread"

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class AndroidShakeSensorSource(
	@ApplicationContext context: Context,
) : ShakeSensorSource {
	private val sensorManager = context.getSystemService(SensorManager::class.java)

	override fun accelerometerSamples(): Flow<AccelSample>? {
		val manager = sensorManager ?: return null
		val accelerometer = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return null
		return sensorCallbackFlow(
			manager = manager,
			threadName = SHAKE_SENSOR_THREAD_NAME,
			primarySensor = accelerometer,
		) { emitSample ->
			object : SensorEventListener {
				override fun onSensorChanged(event: SensorEvent) {
					emitSample(
						AccelSample(
							x = event.values[0],
							y = event.values[1],
							z = event.values[2],
							timestampMs = SystemClock.elapsedRealtime(),
						),
					)
				}

				override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
			}
		}.conflate()
	}
}
