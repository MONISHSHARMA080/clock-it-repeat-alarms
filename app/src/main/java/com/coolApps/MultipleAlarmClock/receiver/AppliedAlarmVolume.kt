package com.coolApps.MultipleAlarmClock.receiver

import android.media.AudioManager
import com.coolApps.MultipleAlarmClock.util.logD
import kotlin.math.ceil

internal data class AppliedAlarmVolume(
	val playerGain: Float,
	val streamOverride: StreamOverride?,
) {
	data class StreamOverride(
		val originalVolume: Int,
		val appliedVolume: Int,
	)
}

internal fun isMutedAlarmVolume(alarmVolume: Float?): Boolean =
	alarmVolume != null && (alarmVolume.isNaN() || alarmVolume <= 0f)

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
): AppliedAlarmVolume {
	val previousVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
	val minVolume = audioManager.getStreamMinVolume(AudioManager.STREAM_ALARM)
	val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
	val targetIndex = computeTargetStreamVolume(
		fraction = fraction,
		minStreamVolume = minVolume,
		maxStreamVolume = maxVolume,
	)
	var streamOverride: AppliedAlarmVolume.StreamOverride? = null
	if (targetIndex != null && targetIndex > previousVolume) {
		try {
			audioManager.setStreamVolume(AudioManager.STREAM_ALARM, targetIndex, 0)
			val postWriteVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
			if (postWriteVolume > previousVolume) {
				streamOverride = AppliedAlarmVolume.StreamOverride(
					originalVolume = previousVolume,
					appliedVolume = postWriteVolume,
				)
			}
		} catch (e: SecurityException) {
			logD("[$PLAY_ALARM_LOG_TAG] Failed to set stream volume: $e")
		} catch (e: IllegalArgumentException) {
			logD("[$PLAY_ALARM_LOG_TAG] Failed to set stream volume: $e")
		}
	}
	val appliedStreamVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
	val playerGain = computePlayerGain(
		requestedFraction = fraction,
		appliedStreamVolume = appliedStreamVolume,
		maxStreamVolume = maxVolume,
	)
	return AppliedAlarmVolume(
		playerGain = playerGain,
		streamOverride = streamOverride,
	)
}

internal fun restoreAlarmStreamVolume(
	audioManager: AudioManager,
	override: AppliedAlarmVolume.StreamOverride,
) {
	if (audioManager.getStreamVolume(AudioManager.STREAM_ALARM) != override.appliedVolume) return
	try {
		audioManager.setStreamVolume(AudioManager.STREAM_ALARM, override.originalVolume, 0)
	} catch (e: SecurityException) {
		logD("[$PLAY_ALARM_LOG_TAG] Failed to restore stream volume: $e")
	} catch (e: IllegalArgumentException) {
		logD("[$PLAY_ALARM_LOG_TAG] Failed to restore stream volume: $e")
	}
}
