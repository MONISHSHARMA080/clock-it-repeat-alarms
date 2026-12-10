package com.coolApps.MultipleAlarmClock.receiver

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

@Inject
class PlayAlarm(
	@ApplicationContext context: Context,
	private val analytics: Analytics,
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
	@MainDispatcher mainDispatcher: CoroutineDispatcher,
) {
	sealed interface PlaybackState {
		data object Idle : PlaybackState
		data class Playing(val soundUri: Uri, val hasAudioFocus: Boolean) : PlaybackState
		data class Paused(val soundUri: Uri) : PlaybackState
		data class Muted(val soundUri: Uri) : PlaybackState
		data class Failed(val reason: String) : PlaybackState
	}

	data class PlaybackContext(
		val isForegroundService: Boolean = false,
		val foregroundServiceType: Int = 0,
		val canUseFullScreenIntent: Boolean = false,
		val areNotificationsEnabled: Boolean = false,
	)

	private class PlaybackSession(
		val soundUri: Uri,
		val customVolumeFraction: Float?,
		val playbackContext: PlaybackContext,
		var job: Job? = null,
		var player: MediaPlayer? = null,
		var focusRequest: AudioFocusRequest? = null,
		var hasAudioFocus: Boolean = false,
		var isVolumeApplied: Boolean = false,
		var basePlayerGain: Float = 1f,
		var streamVolumeOverride: AlarmVolumeTarget.StreamVolumeOverride? = null,
	) {
		fun teardown(audioManager: AudioManager) {
			job?.cancel()
			job = null
			streamVolumeOverride?.let { restoreAlarmStreamVolume(audioManager, it) }
			streamVolumeOverride = null
			player?.let(::stopAndReleasePlayer)
			player = null
			focusRequest?.let { abandonFocusRequestSafely(audioManager, it) }
			focusRequest = null
			hasAudioFocus = false
		}
	}

	private sealed interface FocusOutcome {
		data class Granted(val request: AudioFocusRequest) : FocusOutcome
		data class Delayed(val request: AudioFocusRequest) : FocusOutcome
		data class Failed(
			val primaryResult: Int,
			val fallbackResult: Int,
			val retriesAttempted: Int,
		) : FocusOutcome
		data object Cancelled : FocusOutcome
	}

	private val appContext = context.applicationContext
	private val audioManager =
		appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

	private val _playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
	val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

	private var activeSession: PlaybackSession? = null
	private val mainScope = CoroutineScope(SupervisorJob() + mainDispatcher)

	internal var mediaPlayerFactory: () -> MediaPlayer = ::MediaPlayer

	fun play(
		soundUri: Uri,
		alarmVolume: Float? = null,
		playbackContext: PlaybackContext = PlaybackContext(),
	) {
		stop()
		val customFraction = when (val volumeTarget = resolveAlarmVolumeTarget(alarmVolume)) {
			AlarmVolumeTarget.Muted -> {
				_playbackState.value = PlaybackState.Muted(soundUri)
				return
			}
			AlarmVolumeTarget.SystemDefault -> null
			is AlarmVolumeTarget.Custom -> volumeTarget.fraction
		}
		val session = PlaybackSession(
			soundUri = soundUri,
			customVolumeFraction = customFraction,
			playbackContext = playbackContext,
		)
		activeSession = session
		val job = mainScope.launch(start = CoroutineStart.LAZY) {
			startAudibleSession(session)
		}
		session.job = job
		job.start()
	}

	fun stop() {
		val session = activeSession
		activeSession = null
		session?.teardown(audioManager)
		_playbackState.value = PlaybackState.Idle
	}

	fun destroy() {
		stop()
		mainScope.cancel()
	}

	private suspend fun startAudibleSession(session: PlaybackSession) {
		val prepareResult = withContext(ioDispatcher) {
			prepareAlarmMediaPlayer(
				player = mediaPlayerFactory(),
				context = appContext,
				soundUri = session.soundUri,
				errorListener = MediaPlayer.OnErrorListener { mp, what, extra ->
					onMediaPlayerError(session, mp, what, extra)
				},
				analytics = analytics,
			)
		}
		if (activeSession !== session) {
			if (prepareResult is PrepareResult.Ready) releasePlayerSafely(prepareResult.player)
			return
		}
		val player = when (prepareResult) {
			is PrepareResult.Ready -> prepareResult.player
			is PrepareResult.Failed -> {
				activeSession = null
				_playbackState.value = PlaybackState.Failed(prepareResult.message)
				return
			}
			PrepareResult.Cancelled -> return
		}

		session.player = player
		val focusOutcome = requestAudioFocusWithFallback(session)
		if (activeSession !== session) {
			when (focusOutcome) {
				is FocusOutcome.Granted -> abandonFocusRequestSafely(audioManager, focusOutcome.request)
				is FocusOutcome.Delayed -> abandonFocusRequestSafely(audioManager, focusOutcome.request)
				is FocusOutcome.Failed, FocusOutcome.Cancelled -> Unit
			}
			return
		}
		applyFocusOutcome(session, player, focusOutcome)
	}

	private suspend fun requestAudioFocusWithFallback(session: PlaybackSession): FocusOutcome {
		val listener = AudioManager.OnAudioFocusChangeListener { focusChange ->
			mainScope.launch { handleAudioFocusChange(session, focusChange) }
		}
		val primaryRequest = buildAlarmAudioFocusRequest(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE, listener)
		var primaryResult = audioManager.requestAudioFocus(primaryRequest)
		var retriesAttempted = 0
		while (primaryResult == AudioManager.AUDIOFOCUS_REQUEST_FAILED && retriesAttempted < MAX_AUDIO_FOCUS_RETRIES) {
			delay(AUDIO_FOCUS_RETRY_DELAY_MS.milliseconds)
			if (activeSession !== session) return FocusOutcome.Cancelled
			retriesAttempted++
			primaryResult = audioManager.requestAudioFocus(primaryRequest)
		}
		return when (primaryResult) {
			AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> FocusOutcome.Granted(primaryRequest)
			AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> FocusOutcome.Delayed(primaryRequest)
			else -> {
				val fallbackRequest = buildAlarmAudioFocusRequest(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT, listener)
				when (val fallbackResult = audioManager.requestAudioFocus(fallbackRequest)) {
					AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> FocusOutcome.Granted(fallbackRequest)
					AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> FocusOutcome.Delayed(fallbackRequest)
					else -> FocusOutcome.Failed(primaryResult, fallbackResult, retriesAttempted)
				}
			}
		}
	}

	private fun applyFocusOutcome(
		session: PlaybackSession,
		player: MediaPlayer,
		outcome: FocusOutcome,
	) {
		when (outcome) {
			is FocusOutcome.Granted -> {
				session.focusRequest = outcome.request
				session.hasAudioFocus = true
				startPlayerWithVolume(session, player)
			}
			is FocusOutcome.Delayed -> {
				session.focusRequest = outcome.request
				session.hasAudioFocus = false
			}
			is FocusOutcome.Failed -> {
				session.hasAudioFocus = false
				val fallbackError = startPlayerWithVolume(session, player)
				val properties = buildFocusFailureProperties(
					focusResult = outcome.primaryResult,
					fallbackFocusResult = outcome.fallbackResult,
					retriesAttempted = outcome.retriesAttempted,
					playbackContext = session.playbackContext,
					audioMode = audioManager.mode,
					fallbackPlaybackError = fallbackError,
				)
				mainScope.launch(ioDispatcher) {
					analytics.captureEvent("audio focus permanently failed - falling back", properties)
				}
			}
			FocusOutcome.Cancelled -> Unit
		}
	}

	private fun handleAudioFocusChange(session: PlaybackSession, focusChange: Int) {
		if (activeSession !== session) return
		analytics.captureEvent("audio focus changed", mapOf("focus_change" to focusChange))
		val player = session.player ?: return
		when (focusChange) {
			AudioManager.AUDIOFOCUS_GAIN -> {
				session.hasAudioFocus = true
				applySessionVolume(session, player)
				setPlayerVolumeSafely(player, session.basePlayerGain)
				val error = resumePlaybackAfterFocusGain(player)
				if (error != null) {
					analytics.captureEvent("play alarm delayed start failed", mapOf("message" to error))
					activeSession = null
					session.teardown(audioManager)
					_playbackState.value = PlaybackState.Failed(error)
				} else {
					_playbackState.value = PlaybackState.Playing(soundUri = session.soundUri, hasAudioFocus = true)
				}
			}
			AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
				session.hasAudioFocus = false
				setPlayerVolumeSafely(player, session.basePlayerGain * DUCK_VOLUME_MULTIPLIER)
				_playbackState.value = PlaybackState.Playing(soundUri = session.soundUri, hasAudioFocus = false)
			}
			AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
				session.hasAudioFocus = false
				pausePlayerSafely(player)
				_playbackState.value = PlaybackState.Paused(soundUri = session.soundUri)
			}
			AudioManager.AUDIOFOCUS_LOSS -> {
				session.hasAudioFocus = false
				applySessionVolume(session, player)
				setPlayerVolumeSafely(player, session.basePlayerGain)
				val error = resumePlaybackAfterFocusGain(player)
				if (error != null) {
					activeSession = null
					session.teardown(audioManager)
					_playbackState.value = PlaybackState.Failed(error)
				} else {
					_playbackState.value = PlaybackState.Playing(soundUri = session.soundUri, hasAudioFocus = false)
				}
			}
		}
	}

	private fun startPlayerWithVolume(session: PlaybackSession, player: MediaPlayer): String? {
		applySessionVolume(session, player)
		val error = startPlayerSafely(player)
		if (error == null) {
			_playbackState.value = PlaybackState.Playing(
				soundUri = session.soundUri,
				hasAudioFocus = session.hasAudioFocus,
			)
		} else {
			activeSession = null
			session.teardown(audioManager)
			_playbackState.value = PlaybackState.Failed(error)
		}
		return error
	}

	private fun applySessionVolume(session: PlaybackSession, player: MediaPlayer) {
		if (session.isVolumeApplied) return
		session.isVolumeApplied = true
		val customFraction = session.customVolumeFraction
		if (customFraction == null) {
			session.basePlayerGain = 1f
			setPlayerVolumeSafely(player, 1f)
		} else {
			val applied = applyAlarmStreamVolume(audioManager, customFraction)
			session.streamVolumeOverride = applied.streamVolumeOverride
			session.basePlayerGain = applied.playerGain
			setPlayerVolumeSafely(player, applied.playerGain)
		}
	}

	private fun onMediaPlayerError(
		session: PlaybackSession,
		mp: MediaPlayer,
		what: Int,
		extra: Int,
	): Boolean {
		mainScope.launch {
			analytics.captureEvent("play alarm error", mapOf("what" to what, "extra" to extra))
			releasePlayerSafely(mp)
			if (activeSession === session && session.player === mp) {
				activeSession = null
				session.player = null
				session.teardown(audioManager)
				_playbackState.value = PlaybackState.Failed("MediaPlayer error what=$what extra=$extra")
			}
		}
		return true
	}

	private companion object {
		const val MAX_AUDIO_FOCUS_RETRIES = 5
		const val AUDIO_FOCUS_RETRY_DELAY_MS = 250L
		const val DUCK_VOLUME_MULTIPLIER = 0.2f
	}
}
