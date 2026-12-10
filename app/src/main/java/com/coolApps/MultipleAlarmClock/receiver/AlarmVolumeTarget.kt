package com.coolApps.MultipleAlarmClock.receiver

import android.media.AudioManager
import android.util.Log
import kotlin.math.ceil

internal sealed interface AlarmVolumeTarget {
	data object SystemDefault : AlarmVolumeTarget
	data object Muted : AlarmVolumeTarget
	data class Custom(val fraction: Float) : AlarmVolumeTarget

	data class StreamVolumeOverride(
		val originalVolume: Int,
		val appliedVolume: Int,
	)

	data class Applied(
		val playerGain: Float,
		val streamVolumeOverride: StreamVolumeOverride?,
	)
}

internal fun resolveAlarmVolumeTarget(alarmVolume: Float?): AlarmVolumeTarget = when {
	alarmVolume == null -> AlarmVolumeTarget.SystemDefault
	alarmVolume.isNaN() || alarmVolume <= 0f -> AlarmVolumeTarget.Muted
	else -> AlarmVolumeTarget.Custom(alarmVolume.coerceIn(minimumValue = 0f, maximumValue = 1f))
}

internal fun computeTargetStreamVolume(
	fraction: Float,
	minStreamVolume: Int,
	maxStreamVolume: Int,
): Int? {
	if (maxStreamVolume <= 0) return null
	val minAudible = minStreamVolume.coerceIn(minimumValue = 1, maximumValue = maxStreamVolume)
	val clampedFraction = fraction.coerceIn(minimumValue = 0f, maximumValue = 1f)
	return ceil(clampedFraction * maxStreamVolume)
		.toInt()
		.coerceIn(minimumValue = minAudible, maximumValue = maxStreamVolume)
}

internal fun computePlayerGain(
	requestedFraction: Float,
	appliedStreamVolume: Int,
	maxStreamVolume: Int,
): Float {
	if (requestedFraction.isNaN() || requestedFraction <= 0f) return 0f
	if (maxStreamVolume <= 0 || appliedStreamVolume <= 0) return 1f
	val appliedStreamFraction = appliedStreamVolume.toFloat() / maxStreamVolume.toFloat()
	val clampedFraction = requestedFraction.coerceIn(minimumValue = 0f, maximumValue = 1f)
	return (clampedFraction / appliedStreamFraction).coerceIn(minimumValue = 0f, maximumValue = 1f)
}

internal fun applyAlarmStreamVolume(
	audioManager: AudioManager,
	fraction: Float,
): AlarmVolumeTarget.Applied {
	val previousVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
	val minVolume = audioManager.getStreamMinVolume(AudioManager.STREAM_ALARM)
	val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
	val targetIndex = computeTargetStreamVolume(
		fraction = fraction,
		minStreamVolume = minVolume,
		maxStreamVolume = maxVolume,
	)
	var streamVolumeOverride: AlarmVolumeTarget.StreamVolumeOverride? = null
	if (targetIndex != null && targetIndex > previousVolume) {
		try {
			audioManager.setStreamVolume(AudioManager.STREAM_ALARM, targetIndex, 0)
			val postWriteVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
			if (postWriteVolume > previousVolume) {
				streamVolumeOverride = AlarmVolumeTarget.StreamVolumeOverride(
					originalVolume = previousVolume,
					appliedVolume = postWriteVolume,
				)
			}
		} catch (e: SecurityException) {
			Log.w(PLAY_ALARM_LOG_TAG, "Failed to set stream volume", e)
		} catch (e: IllegalArgumentException) {
			Log.w(PLAY_ALARM_LOG_TAG, "Failed to set stream volume", e)
		}
	}
	val appliedStreamVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
	val playerGain = computePlayerGain(
		requestedFraction = fraction,
		appliedStreamVolume = appliedStreamVolume,
		maxStreamVolume = maxVolume,
	)
	return AlarmVolumeTarget.Applied(
		playerGain = playerGain,
		streamVolumeOverride = streamVolumeOverride,
	)
}

internal fun restoreAlarmStreamVolume(
	audioManager: AudioManager,
	override: AlarmVolumeTarget.StreamVolumeOverride,
) {
	if (audioManager.getStreamVolume(AudioManager.STREAM_ALARM) != override.appliedVolume) return
	try {
		audioManager.setStreamVolume(AudioManager.STREAM_ALARM, override.originalVolume, 0)
	} catch (e: SecurityException) {
		Log.w(PLAY_ALARM_LOG_TAG, "Failed to restore stream volume", e)
	} catch (e: IllegalArgumentException) {
		Log.w(PLAY_ALARM_LOG_TAG, "Failed to restore stream volume", e)
	}
}
