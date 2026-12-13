package com.coolApps.MultipleAlarmClock.receiver

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.Result
import com.coolApps.MultipleAlarmClock.util.logD
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import java.io.IOException

internal const val PLAY_ALARM_LOG_TAG = "PlayAlarm"

internal suspend fun prepareAlarmMediaPlayer(
	player: MediaPlayer,
	context: Context,
	soundUri: Uri,
	errorListener: MediaPlayer.OnErrorListener,
	analytics: Analytics,
): Result<MediaPlayer, AudioPrepareError> {
	val prepareError = try {
		player.apply {
			setAudioAttributes(
				AudioAttributes.Builder()
					.setUsage(AudioAttributes.USAGE_ALARM)
					.setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
					.build(),
			)
			setDataSource(context, soundUri)
			isLooping = true
			setOnErrorListener(errorListener)
			prepare()
		}
		null
	} catch (e: IOException) {
		AudioPrepareError.IoFailure(message = e.audioErrorMessage(), cause = e)
	} catch (e: IllegalStateException) {
		AudioPrepareError.InvalidState(message = e.audioErrorMessage(), cause = e)
	} catch (e: IllegalArgumentException) {
		AudioPrepareError.InvalidArgument(message = e.audioErrorMessage(), cause = e)
	} catch (e: SecurityException) {
		AudioPrepareError.SecurityDenied(message = e.audioErrorMessage(), cause = e)
	}
	return when {
		prepareError != null -> {
			releasePlayerSafely(player)
			analytics.captureEvent("play alarm create failed", mapOf("message" to prepareError.failureMessage()))
			Result.Failure(prepareError)
		}
		!currentCoroutineContext().isActive -> {
			releasePlayerSafely(player)
			Result.Failure(AudioPrepareError.Cancelled)
		}
		else -> Result.Success(player)
	}
}

internal fun buildAlarmAudioFocusRequest(
	focusGain: Int,
	listener: AudioManager.OnAudioFocusChangeListener,
): AudioFocusRequest = AudioFocusRequest.Builder(focusGain)
	.setAudioAttributes(
		AudioAttributes.Builder()
			.setUsage(AudioAttributes.USAGE_ALARM)
			.setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
			.build(),
	)
	.setAcceptsDelayedFocusGain(true)
	.setOnAudioFocusChangeListener(listener)
	.build()

internal fun abandonFocusRequestSafely(
	audioManager: AudioManager,
	request: AudioFocusRequest,
) {
	try {
		audioManager.abandonAudioFocusRequest(request)
	} catch (e: IllegalArgumentException) {
		logD("[$PLAY_ALARM_LOG_TAG] Failed to abandon audio focus: $e")
	}
}

internal fun buildFocusFailureProperties(
	focusResult: Int,
	fallbackFocusResult: Int,
	retriesAttempted: Int,
	playbackContext: PlayAlarm.PlaybackContext,
	audioMode: Int,
	fallbackPlaybackError: String?,
): Map<String, Any> = mapOf(
	"focus_result" to focusResult,
	"fallback_focus_result" to fallbackFocusResult,
	"retry_count" to retriesAttempted,
	"is_foreground_service" to playbackContext.isForegroundService,
	"foreground_service_type" to playbackContext.foregroundServiceType,
	"can_use_full_screen_intent" to playbackContext.canUseFullScreenIntent,
	"notifications_enabled" to playbackContext.areNotificationsEnabled,
	"audio_mode" to audioMode,
	"sdk_int" to Build.VERSION.SDK_INT,
	"fallback_playback_started" to (fallbackPlaybackError == null),
	"fallback_playback_error" to fallbackPlaybackError.orEmpty(),
)

internal fun stopAndReleasePlayer(player: MediaPlayer) {
	try {
		if (player.isPlaying) {
			player.stop()
		}
	} catch (e: IllegalStateException) {
		logD("[$PLAY_ALARM_LOG_TAG] Failed to stop MediaPlayer: $e")
	}
	releasePlayerSafely(player)
}

internal fun releasePlayerSafely(player: MediaPlayer) {
	try {
		player.release()
	} catch (e: IllegalStateException) {
		logD("[$PLAY_ALARM_LOG_TAG] Failed to release MediaPlayer: $e")
	}
}

internal fun startPlayerSafely(player: MediaPlayer): Result<Unit, AudioStartError> = try {
	player.start()
	Result.Success(Unit)
} catch (e: IllegalStateException) {
	logD("[$PLAY_ALARM_LOG_TAG] Failed to start MediaPlayer: $e")
	val message = e.message.orEmpty().ifBlank { e.javaClass.simpleName }
	Result.Failure(AudioStartError.IllegalState(message = message, cause = e))
}

internal fun pausePlayerSafely(player: MediaPlayer) {
	try {
		if (player.isPlaying) {
			player.pause()
		}
	} catch (e: IllegalStateException) {
		logD("[$PLAY_ALARM_LOG_TAG] Failed to pause MediaPlayer: $e")
	}
}

internal fun setPlayerVolumeSafely(player: MediaPlayer, gain: Float) {
	val clamped = gain.coerceIn(minimumValue = 0f, maximumValue = 1f)
	try {
		player.setVolume(clamped, clamped)
	} catch (e: IllegalStateException) {
		logD("[$PLAY_ALARM_LOG_TAG] Failed to set MediaPlayer volume: $e")
	}
}

internal fun resumePlaybackAfterFocusGain(player: MediaPlayer): Result<Unit, AudioStartError> {
	val isCurrentlyPlaying = try {
		player.isPlaying
	} catch (e: IllegalStateException) {
		logD("[$PLAY_ALARM_LOG_TAG] Failed to query MediaPlayer state: $e")
		true
	}
	return if (!isCurrentlyPlaying) startPlayerSafely(player) else Result.Success(Unit)
}
