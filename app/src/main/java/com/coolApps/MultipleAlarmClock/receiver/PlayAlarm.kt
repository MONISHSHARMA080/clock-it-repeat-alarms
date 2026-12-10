package com.coolApps.MultipleAlarmClock.receiver

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.util.Log
import com.coolApps.MultipleAlarmClock.di.ApplicationContext
import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.coolApps.MultipleAlarmClock.di.MainDispatcher
import com.coolApps.MultipleAlarmClock.util.Analytics
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

class PlayAlarm @Inject constructor(
	@ApplicationContext context: Context,
	private val analytics: Analytics,
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
	@MainDispatcher mainDispatcher: CoroutineDispatcher,
) {
	sealed interface PlaybackState {
		data object Idle : PlaybackState
		data class Playing(val soundUri: Uri, val hasAudioFocus: Boolean) : PlaybackState
		data class Failed(val reason: String) : PlaybackState
	}

	data class PlaybackContext(
		val isForegroundService: Boolean = false,
		val foregroundServiceType: Int = 0,
		val canUseFullScreenIntent: Boolean = false,
		val areNotificationsEnabled: Boolean = false,
	)

	private val appContext = context.applicationContext
	private val audioManager =
		appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

	private val _playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
	val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

	private var mediaPlayer: MediaPlayer? = null
	private var currentSoundUri: Uri? = null
	private var hasAudioFocus = false
	private var activeAudioFocusRequest: AudioFocusRequest? = null
	private var originalAlarmVolume: Int? = null
	private var playJob: Job? = null

	private val mainScope = CoroutineScope(SupervisorJob() + mainDispatcher)

	private val audioFocusChangeListener =
		AudioManager.OnAudioFocusChangeListener { focusChange ->
			mainScope.launch {
				analytics.captureEvent("audio focus changed", mapOf("focus_change" to focusChange))
				when (focusChange) {
					AudioManager.AUDIOFOCUS_GAIN -> {
						val player = mediaPlayer ?: return@launch
						hasAudioFocus = true
						val error = resumePlaybackAfterFocusGain(player)
						if (error != null) {
							analytics.captureEvent("play alarm delayed start failed", mapOf("message" to error))
							handlePlaybackFailure(player, error)
						} else {
							currentSoundUri?.let { uri ->
								_playbackState.value = PlaybackState.Playing(soundUri = uri, hasAudioFocus = true)
							}
						}
					}
					AudioManager.AUDIOFOCUS_LOSS,
					AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
					AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
						hasAudioFocus = false
						(_playbackState.value as? PlaybackState.Playing)?.let { playing ->
							_playbackState.value = playing.copy(hasAudioFocus = false)
						}
					}
				}
			}
		}

	private val audioFocusRequest: AudioFocusRequest by lazy {
		buildAlarmAudioFocusRequest(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE, audioFocusChangeListener)
	}
	private val fallbackAudioFocusRequest: AudioFocusRequest by lazy {
		buildAlarmAudioFocusRequest(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT, audioFocusChangeListener)
	}

	fun play(
		soundUri: Uri,
		alarmVolume: Float? = null,
		playbackContext: PlaybackContext = PlaybackContext(),
	) {
		stop(abandonFocus = true)
		val job = mainScope.launch(start = CoroutineStart.LAZY) {
			val currentJob = coroutineContext[Job]
			val prepareResult = prepareMediaPlayer(soundUri, currentJob)
			if (!isActive || playJob !== currentJob) {
				if (prepareResult is PrepareResult.Ready) releasePlayerSafely(prepareResult.player)
				return@launch
			}
			val player = when (prepareResult) {
				is PrepareResult.Ready -> prepareResult.player
				is PrepareResult.Failed -> {
					_playbackState.value = PlaybackState.Failed(prepareResult.message)
					return@launch
				}
				PrepareResult.Cancelled -> return@launch
			}

			mediaPlayer = player
			currentSoundUri = soundUri
			if (alarmVolume != null) {
				originalAlarmVolume = applyAlarmVolume(audioManager, player, alarmVolume)
			}

			val (focusResult, retriesAttempted) = requestAudioFocusWithRetry(player, currentJob)
			if (!isActive || playJob !== currentJob || mediaPlayer !== player) return@launch

			applyFocusResult(player, soundUri, focusResult, retriesAttempted, playbackContext)
		}
		playJob = job
		job.start()
	}

	fun stop(abandonFocus: Boolean = true) {
		playJob?.cancel()
		playJob = null
		restoreAlarmVolume()

		mediaPlayer?.let { player ->
			try {
				if (player.isPlaying) {
					player.stop()
				}
			} catch (e: IllegalStateException) {
				Log.w(PLAY_ALARM_LOG_TAG, "Failed to stop MediaPlayer", e)
			}
			releasePlayerSafely(player)
		}
		mediaPlayer = null
		currentSoundUri = null
		_playbackState.value = PlaybackState.Idle

		if (abandonFocus) {
			abandonFocusIfNeeded()
		}
	}

	fun destroy() {
		stop(abandonFocus = true)
		mainScope.cancel()
	}

	private fun applyFocusResult(
		player: MediaPlayer,
		soundUri: Uri,
		focusResult: Int,
		retriesAttempted: Int,
		playbackContext: PlaybackContext,
	) {
		var hasAttemptedStart = true
		val playbackError = when (focusResult) {
			AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> {
				hasAudioFocus = true
				activeAudioFocusRequest = audioFocusRequest
				startPlayerSafely(player)
			}
			AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> {
				hasAudioFocus = false
				activeAudioFocusRequest = audioFocusRequest
				hasAttemptedStart = false
				null
			}
			AudioManager.AUDIOFOCUS_REQUEST_FAILED -> {
				val fallbackResult = audioManager.requestAudioFocus(fallbackAudioFocusRequest)
				if (fallbackResult == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
					hasAudioFocus = true
					activeAudioFocusRequest = fallbackAudioFocusRequest
					startPlayerSafely(player)
				} else if (fallbackResult == AudioManager.AUDIOFOCUS_REQUEST_DELAYED) {
					hasAudioFocus = false
					activeAudioFocusRequest = fallbackAudioFocusRequest
					hasAttemptedStart = false
					null
				} else {
					hasAudioFocus = false
					val fallbackPlaybackError = startPlayerSafely(player)
					val properties = buildFocusFailureProperties(
						focusResult = focusResult,
						fallbackFocusResult = fallbackResult,
						retriesAttempted = retriesAttempted,
						playbackContext = playbackContext,
						audioMode = audioManager.mode,
						fallbackPlaybackError = fallbackPlaybackError,
					)
					mainScope.launch(ioDispatcher) {
						analytics.captureEvent("audio focus permanently failed - falling back", properties)
					}
					fallbackPlaybackError
				}
			}
			else -> {
				hasAttemptedStart = false
				null
			}
		}
		if (hasAttemptedStart) {
			if (playbackError == null) {
				_playbackState.value = PlaybackState.Playing(soundUri = soundUri, hasAudioFocus = hasAudioFocus)
			} else {
				handlePlaybackFailure(player, playbackError)
			}
		}
	}

	private sealed interface PrepareResult {
		data class Ready(val player: MediaPlayer) : PrepareResult
		data class Failed(val message: String) : PrepareResult
		data object Cancelled : PrepareResult
	}

	private suspend fun prepareMediaPlayer(soundUri: Uri, ownerJob: Job?): PrepareResult =
		withContext(ioDispatcher) {
			val player = MediaPlayer()
			val errorListener = MediaPlayer.OnErrorListener { mp, what, extra ->
				onMediaPlayerError(mp, what, extra, ownerJob)
			}
			val failure = runPrepare(player, appContext, soundUri, errorListener)
			when {
				failure != null -> {
					releasePlayerSafely(player)
					val msg = failure.message ?: "unknown"
					analytics.captureEvent("play alarm create failed", mapOf("message" to msg))
					PrepareResult.Failed(msg)
				}
				!isActive -> {
					releasePlayerSafely(player)
					PrepareResult.Cancelled
				}
				else -> PrepareResult.Ready(player)
			}
		}

	private fun onMediaPlayerError(mp: MediaPlayer, what: Int, extra: Int, ownerJob: Job?): Boolean {
		mainScope.launch {
			analytics.captureEvent("play alarm error", mapOf("what" to what, "extra" to extra))
			handlePlaybackFailure(
				player = mp,
				reason = "MediaPlayer error what=$what extra=$extra",
				restoreSystemAudio = playJob === ownerJob,
			)
		}
		return true
	}

	private suspend fun requestAudioFocusWithRetry(player: MediaPlayer, ownerJob: Job?): Pair<Int, Int> {
		var focusResult = audioManager.requestAudioFocus(audioFocusRequest)
		if (focusResult != AudioManager.AUDIOFOCUS_REQUEST_FAILED) {
			return focusResult to 0
		}
		var retriesAttempted = 0
		for (attempt in 1..MAX_AUDIO_FOCUS_RETRIES) {
			delay(AUDIO_FOCUS_RETRY_DELAY_MS.milliseconds)
			if (!mainScope.isActive || playJob !== ownerJob || mediaPlayer !== player) {
				return focusResult to retriesAttempted
			}
			retriesAttempted = attempt
			focusResult = audioManager.requestAudioFocus(audioFocusRequest)
			if (focusResult != AudioManager.AUDIOFOCUS_REQUEST_FAILED) {
				break
			}
		}
		return focusResult to retriesAttempted
	}

	private fun handlePlaybackFailure(
		player: MediaPlayer,
		reason: String,
		restoreSystemAudio: Boolean = true,
	) {
		releasePlayerSafely(player)
		if (mediaPlayer === player) {
			mediaPlayer = null
			currentSoundUri = null
			_playbackState.value = PlaybackState.Failed(reason)
			if (restoreSystemAudio) {
				restoreAlarmVolume()
				abandonFocusIfNeeded()
			}
		}
	}

	private fun restoreAlarmVolume() {
		originalAlarmVolume?.let { originalVolume ->
			try {
				audioManager.setStreamVolume(AudioManager.STREAM_ALARM, originalVolume, 0)
			} catch (e: SecurityException) {
				Log.w(PLAY_ALARM_LOG_TAG, "Failed to restore stream volume", e)
			}
			originalAlarmVolume = null
		}
	}

	private fun abandonFocusIfNeeded() {
		val activeRequest = activeAudioFocusRequest
		if (hasAudioFocus || activeRequest != null) {
			val requestToAbandon = activeRequest ?: audioFocusRequest
			try {
				audioManager.abandonAudioFocusRequest(requestToAbandon)
			} catch (e: IllegalArgumentException) {
				Log.w(PLAY_ALARM_LOG_TAG, "Failed to abandon audio focus", e)
			}
			activeAudioFocusRequest = null
			hasAudioFocus = false
		}
	}

	private companion object {
		const val MAX_AUDIO_FOCUS_RETRIES = 5
		const val AUDIO_FOCUS_RETRY_DELAY_MS = 250L
	}
}

private const val PLAY_ALARM_LOG_TAG = "PlayAlarm"

private fun buildAlarmAudioFocusRequest(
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

private fun buildFocusFailureProperties(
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

private fun runPrepare(
	player: MediaPlayer,
	context: Context,
	soundUri: Uri,
	errorListener: MediaPlayer.OnErrorListener,
): Throwable? = try {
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
	e
} catch (e: IllegalStateException) {
	e
} catch (e: IllegalArgumentException) {
	e
} catch (e: SecurityException) {
	e
}

private fun releasePlayerSafely(player: MediaPlayer) {
	try {
		player.release()
	} catch (e: IllegalStateException) {
		Log.w(PLAY_ALARM_LOG_TAG, "Failed to release MediaPlayer", e)
	}
}

private fun startPlayerSafely(player: MediaPlayer): String? = try {
	player.start()
	null
} catch (e: IllegalStateException) {
	Log.w(PLAY_ALARM_LOG_TAG, "Failed to start MediaPlayer", e)
	e.message.orEmpty().ifBlank { e.javaClass.simpleName }
}

private fun resumePlaybackAfterFocusGain(player: MediaPlayer): String? {
	val isCurrentlyPlaying = try {
		player.isPlaying
	} catch (e: IllegalStateException) {
		Log.w(PLAY_ALARM_LOG_TAG, "Failed to query MediaPlayer state", e)
		true
	}
	return if (!isCurrentlyPlaying) startPlayerSafely(player) else null
}

private fun applyAlarmVolume(
	audioManager: AudioManager,
	player: MediaPlayer,
	alarmVolume: Float,
): Int? {
	if (!alarmVolume.isFinite()) return null
	val clampedVolume = alarmVolume.coerceIn(0f, 1f)
	if (clampedVolume <= 0f) {
		player.setVolume(0f, 0f)
		return null
	}
	val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
	if (maxVolume <= 0) return null
	val targetVolume = (clampedVolume * maxVolume).roundToInt()
	val previousVolume = try {
		val current = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
		audioManager.setStreamVolume(AudioManager.STREAM_ALARM, targetVolume, 0)
		current
	} catch (e: SecurityException) {
		Log.w(PLAY_ALARM_LOG_TAG, "Failed to set stream volume", e)
		null
	}
	val actualVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
	if (actualVolume > targetVolume && actualVolume > 0) {
		val playerGain = (clampedVolume * maxVolume / actualVolume).coerceIn(0f, 1f)
		player.setVolume(playerGain, playerGain)
	}
	return previousVolume
}
