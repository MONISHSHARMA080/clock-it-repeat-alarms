package com.coolApps.MultipleAlarmClock.receiver

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import com.coolApps.MultipleAlarmClock.di.TestAlarmApp
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.google.common.truth.Truth.assertThat
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = TestAlarmApp::class)
class PlayAlarmTest {

	private fun extractFocusListener(request: AudioFocusRequest?): AudioManager.OnAudioFocusChangeListener =
		checkNotNull(
			ReflectionHelpers.callInstanceMethod<AudioManager.OnAudioFocusChangeListener>(
				checkNotNull(request),
				"getOnAudioFocusChangeListener",
			),
		)

	private val alarmUri: Uri = Uri.parse("content://media/internal/audio/media/42")

	private class Harness(
		val playAlarm: PlayAlarm,
		val audioManager: AudioManager,
		val players: MutableList<MediaPlayer>,
		val setExternalStreamVolume: (Int) -> Unit,
	)

	private fun createHarness(
		dispatcher: kotlinx.coroutines.CoroutineDispatcher,
		initialStreamVolume: Int = 3,
		minStreamVolume: Int = 1,
		maxStreamVolume: Int = 7,
		setStreamVolumeThrows: Throwable? = null,
		startThrows: Throwable? = null,
		focusRequestHandler: (AudioFocusRequest) -> Int = { AudioManager.AUDIOFOCUS_REQUEST_GRANTED },
	): Harness {
		var streamVolume = initialStreamVolume
		val audioManager: AudioManager = mockk(relaxed = true)
		every { audioManager.getStreamVolume(AudioManager.STREAM_ALARM) } answers { streamVolume }
		every { audioManager.getStreamMinVolume(AudioManager.STREAM_ALARM) } returns minStreamVolume
		every { audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM) } returns maxStreamVolume
		every { audioManager.setStreamVolume(AudioManager.STREAM_ALARM, any(), any()) } answers {
			if (setStreamVolumeThrows != null) throw setStreamVolumeThrows
			streamVolume = secondArg()
		}
		every { audioManager.requestAudioFocus(any<AudioFocusRequest>()) } answers {
			focusRequestHandler(firstArg())
		}
		every { audioManager.abandonAudioFocusRequest(any()) } returns AudioManager.AUDIOFOCUS_REQUEST_GRANTED

		val appContext: Context = mockk(relaxed = true)
		every { appContext.applicationContext } returns appContext
		every { appContext.getSystemService(Context.AUDIO_SERVICE) } returns audioManager

		val analytics: Analytics = mockk(relaxed = true) {
			every { captureEvent(any(), any()) } just Runs
		}

		val players = mutableListOf<MediaPlayer>()
		val playAlarm = PlayAlarm(
			context = appContext,
			analytics = analytics,
			ioDispatcher = dispatcher,
			mainDispatcher = dispatcher,
		).apply {
			mediaPlayerFactory = {
				var playing = false
				mockk<MediaPlayer>(relaxed = true).also { mp ->
					every { mp.isPlaying } answers { playing }
					every { mp.start() } answers {
						if (startThrows != null) throw startThrows
						playing = true
					}
					every { mp.pause() } answers { playing = false }
					every { mp.stop() } answers { playing = false }
					players.add(mp)
				}
			}
		}

		return Harness(
			playAlarm = playAlarm,
			audioManager = audioManager,
			players = players,
			setExternalStreamVolume = { streamVolume = it },
		)
	}

	@Test
	fun `volume zero emits muted without starting player, requesting focus, or mutating stream volume`() = runTest {
		val dispatcher = StandardTestDispatcher(testScheduler)
		val harness = createHarness(dispatcher = dispatcher, initialStreamVolume = 3)

		harness.playAlarm.play(alarmUri, alarmVolume = 0f)
		advanceUntilIdle()

		assertThat(harness.playAlarm.playbackState.value).isEqualTo(PlayAlarm.PlaybackState.Muted(alarmUri))
		assertThat(harness.players).isEmpty()
		verify(exactly = 0) { harness.audioManager.requestAudioFocus(any<AudioFocusRequest>()) }
		verify(exactly = 0) { harness.audioManager.setStreamVolume(any(), any(), any()) }

		harness.playAlarm.stop()
		assertThat(harness.playAlarm.playbackState.value).isEqualTo(PlayAlarm.PlaybackState.Idle)
	}

	@Test
	fun `custom volume above stream raises stream, applies residual player gain, and restores lower stream on stop`() = runTest {
		val dispatcher = StandardTestDispatcher(testScheduler)
		val harness = createHarness(dispatcher = dispatcher, initialStreamVolume = 3, maxStreamVolume = 7)

		harness.playAlarm.play(alarmUri, alarmVolume = 0.5f)
		advanceUntilIdle()

		assertThat(harness.playAlarm.playbackState.value)
			.isEqualTo(PlayAlarm.PlaybackState.Playing(soundUri = alarmUri, hasAudioFocus = true))
		verify { harness.audioManager.setStreamVolume(AudioManager.STREAM_ALARM, 4, 0) }
		val expectedGain = 0.5f / (4f / 7f)
		val leftGain = slot<Float>()
		val rightGain = slot<Float>()
		verify { harness.players.single().setVolume(capture(leftGain), capture(rightGain)) }
		assertThat(leftGain.captured).isWithin(0.001f).of(expectedGain)
		assertThat(rightGain.captured).isWithin(0.001f).of(expectedGain)

		harness.playAlarm.stop()
		verify { harness.audioManager.setStreamVolume(AudioManager.STREAM_ALARM, 3, 0) }
		verify { harness.audioManager.abandonAudioFocusRequest(any()) }
		assertThat(harness.playAlarm.playbackState.value).isEqualTo(PlayAlarm.PlaybackState.Idle)
	}

	@Test
	fun `custom volume below stream attenuates via MediaPlayer without mutating stream on play or destroy`() = runTest {
		val dispatcher = StandardTestDispatcher(testScheduler)
		val harness = createHarness(dispatcher = dispatcher, initialStreamVolume = 5, maxStreamVolume = 7)

		harness.playAlarm.play(alarmUri, alarmVolume = 0.2f)
		advanceUntilIdle()

		assertThat(harness.playAlarm.playbackState.value)
			.isEqualTo(PlayAlarm.PlaybackState.Playing(soundUri = alarmUri, hasAudioFocus = true))
		verify(exactly = 0) { harness.audioManager.setStreamVolume(any(), any(), any()) }
		val expectedGain = 0.2f / (5f / 7f)
		val leftGain = slot<Float>()
		verify { harness.players.single().setVolume(capture(leftGain), any()) }
		assertThat(leftGain.captured).isWithin(0.001f).of(expectedGain)

		harness.playAlarm.destroy()
		verify(exactly = 0) { harness.audioManager.setStreamVolume(any(), any(), any()) }
	}

	@Test
	fun `manual user volume change during ringing is not overwritten on stop`() = runTest {
		val dispatcher = StandardTestDispatcher(testScheduler)
		val harness = createHarness(dispatcher = dispatcher, initialStreamVolume = 2, maxStreamVolume = 7)

		harness.playAlarm.play(alarmUri, alarmVolume = 0.8f)
		advanceUntilIdle()
		verify { harness.audioManager.setStreamVolume(AudioManager.STREAM_ALARM, 6, 0) }

		harness.setExternalStreamVolume(1)
		harness.playAlarm.stop()

		verify(exactly = 1) { harness.audioManager.setStreamVolume(AudioManager.STREAM_ALARM, any(), 0) }
	}

	@Test
	fun `custom volume falls back to MediaPlayer attenuation when setStreamVolume throws SecurityException`() = runTest {
		val dispatcher = StandardTestDispatcher(testScheduler)
		val harness = createHarness(
			dispatcher = dispatcher,
			initialStreamVolume = 3,
			maxStreamVolume = 7,
			setStreamVolumeThrows = SecurityException("DND restricted"),
		)

		harness.playAlarm.play(alarmUri, alarmVolume = 0.8f)
		advanceUntilIdle()

		assertThat(harness.playAlarm.playbackState.value)
			.isEqualTo(PlayAlarm.PlaybackState.Playing(soundUri = alarmUri, hasAudioFocus = true))
		verify { harness.players.single().setVolume(1f, 1f) }

		harness.playAlarm.stop()
		verify(exactly = 1) { harness.audioManager.setStreamVolume(AudioManager.STREAM_ALARM, any(), 0) }
	}

	@Test
	fun `system default volume leaves STREAM_ALARM untouched and plays at full player gain`() = runTest {
		val dispatcher = StandardTestDispatcher(testScheduler)
		val harness = createHarness(dispatcher = dispatcher, initialStreamVolume = 3)

		harness.playAlarm.play(alarmUri, alarmVolume = null)
		advanceUntilIdle()

		assertThat(harness.playAlarm.playbackState.value)
			.isEqualTo(PlayAlarm.PlaybackState.Playing(soundUri = alarmUri, hasAudioFocus = true))
		verify(exactly = 0) { harness.audioManager.setStreamVolume(any(), any(), any()) }
		verify { harness.players.single().setVolume(1f, 1f) }
	}

	@Test
	fun `delayed focus waits to apply volume and start until AUDIOFOCUS_GAIN arrives`() = runTest {
		val dispatcher = StandardTestDispatcher(testScheduler)
		var capturedRequest: AudioFocusRequest? = null
		val harness = createHarness(
			dispatcher = dispatcher,
			initialStreamVolume = 3,
			focusRequestHandler = { request ->
				capturedRequest = request
				AudioManager.AUDIOFOCUS_REQUEST_DELAYED
			},
		)

		harness.playAlarm.play(alarmUri, alarmVolume = 0.5f)
		advanceUntilIdle()

		assertThat(harness.playAlarm.playbackState.value).isEqualTo(PlayAlarm.PlaybackState.Idle)
		verify(exactly = 0) { harness.audioManager.setStreamVolume(any(), any(), any()) }
		verify(exactly = 0) { harness.players.single().start() }

		val listener = extractFocusListener(capturedRequest)
		listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
		advanceUntilIdle()

		verify { harness.audioManager.setStreamVolume(AudioManager.STREAM_ALARM, 4, 0) }
		verify(exactly = 1) { harness.players.single().start() }
		assertThat(harness.playAlarm.playbackState.value)
			.isEqualTo(PlayAlarm.PlaybackState.Playing(soundUri = alarmUri, hasAudioFocus = true))
	}

	@Test
	fun `transient ducking attenuates player gain and AUDIOFOCUS_GAIN restores base gain`() = runTest {
		val dispatcher = StandardTestDispatcher(testScheduler)
		var capturedRequest: AudioFocusRequest? = null
		val harness = createHarness(
			dispatcher = dispatcher,
			initialStreamVolume = 3,
			focusRequestHandler = { request ->
				capturedRequest = request
				AudioManager.AUDIOFOCUS_REQUEST_GRANTED
			},
		)

		harness.playAlarm.play(alarmUri, alarmVolume = null)
		advanceUntilIdle()

		val listener = extractFocusListener(capturedRequest)
		listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
		advanceUntilIdle()

		verify { harness.players.single().setVolume(0.2f, 0.2f) }
		assertThat(harness.playAlarm.playbackState.value)
			.isEqualTo(PlayAlarm.PlaybackState.Playing(soundUri = alarmUri, hasAudioFocus = false))

		listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
		advanceUntilIdle()

		verify(exactly = 2) { harness.players.single().setVolume(1f, 1f) }
		assertThat(harness.playAlarm.playbackState.value)
			.isEqualTo(PlayAlarm.PlaybackState.Playing(soundUri = alarmUri, hasAudioFocus = true))
	}

	@Test
	fun `transient focus loss pauses playback and AUDIOFOCUS_GAIN resumes it`() = runTest {
		val dispatcher = StandardTestDispatcher(testScheduler)
		var capturedRequest: AudioFocusRequest? = null
		val harness = createHarness(
			dispatcher = dispatcher,
			focusRequestHandler = { request ->
				capturedRequest = request
				AudioManager.AUDIOFOCUS_REQUEST_GRANTED
			},
		)

		harness.playAlarm.play(alarmUri, alarmVolume = null)
		advanceUntilIdle()

		val listener = extractFocusListener(capturedRequest)
		listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
		advanceUntilIdle()

		verify(exactly = 1) { harness.players.single().pause() }
		assertThat(harness.playAlarm.playbackState.value).isEqualTo(PlayAlarm.PlaybackState.Paused(alarmUri))

		listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
		advanceUntilIdle()

		verify(exactly = 2) { harness.players.single().start() }
		assertThat(harness.playAlarm.playbackState.value)
			.isEqualTo(PlayAlarm.PlaybackState.Playing(soundUri = alarmUri, hasAudioFocus = true))
	}

	@Test
	fun `permanent focus loss keeps alarm audible without focus instead of pausing permanently`() = runTest {
		val dispatcher = StandardTestDispatcher(testScheduler)
		var capturedRequest: AudioFocusRequest? = null
		val harness = createHarness(
			dispatcher = dispatcher,
			focusRequestHandler = { request ->
				capturedRequest = request
				AudioManager.AUDIOFOCUS_REQUEST_GRANTED
			},
		)

		harness.playAlarm.play(alarmUri, alarmVolume = null)
		advanceUntilIdle()

		val listener = extractFocusListener(capturedRequest)
		listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
		advanceUntilIdle()

		verify(exactly = 0) { harness.players.single().pause() }
		assertThat(harness.playAlarm.playbackState.value)
			.isEqualTo(PlayAlarm.PlaybackState.Playing(soundUri = alarmUri, hasAudioFocus = false))
	}

	@Test
	fun `start failure restores stream volume, releases player, and abandons focus`() = runTest {
		val dispatcher = StandardTestDispatcher(testScheduler)
		val harness = createHarness(
			dispatcher = dispatcher,
			initialStreamVolume = 3,
			maxStreamVolume = 7,
			startThrows = IllegalStateException("audio sink dead"),
		)

		harness.playAlarm.play(alarmUri, alarmVolume = 0.5f)
		advanceUntilIdle()

		assertThat(harness.playAlarm.playbackState.value)
			.isEqualTo(PlayAlarm.PlaybackState.Failed("audio sink dead"))
		verify { harness.audioManager.setStreamVolume(AudioManager.STREAM_ALARM, 4, 0) }
		verify { harness.audioManager.setStreamVolume(AudioManager.STREAM_ALARM, 3, 0) }
		verify { harness.players.single().release() }
		verify { harness.audioManager.abandonAudioFocusRequest(any()) }
	}

	@Test
	fun `stale focus callback from stopped session does not affect a subsequent session`() = runTest {
		val dispatcher = StandardTestDispatcher(testScheduler)
		val requests = mutableListOf<AudioFocusRequest>()
		val harness = createHarness(
			dispatcher = dispatcher,
			focusRequestHandler = { request ->
				requests.add(request)
				AudioManager.AUDIOFOCUS_REQUEST_DELAYED
			},
		)

		harness.playAlarm.play(alarmUri, alarmVolume = null)
		advanceUntilIdle()
		val firstListener = extractFocusListener(requests.first())

		val secondUri = Uri.parse("content://media/internal/audio/media/99")
		harness.playAlarm.play(secondUri, alarmVolume = null)
		advanceUntilIdle()

		firstListener.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
		advanceUntilIdle()

		verify(exactly = 0) { harness.players.last().start() }
		assertThat(harness.playAlarm.playbackState.value).isEqualTo(PlayAlarm.PlaybackState.Idle)
	}

	@Test
	fun `permanent focus failure falls back to audible playback with configured volume`() = runTest {
		val dispatcher = StandardTestDispatcher(testScheduler)
		val harness = createHarness(
			dispatcher = dispatcher,
			initialStreamVolume = 3,
			focusRequestHandler = { AudioManager.AUDIOFOCUS_REQUEST_FAILED },
		)

		harness.playAlarm.play(alarmUri, alarmVolume = 0.5f)
		advanceUntilIdle()

		assertThat(harness.playAlarm.playbackState.value)
			.isEqualTo(PlayAlarm.PlaybackState.Playing(soundUri = alarmUri, hasAudioFocus = false))
		verify { harness.audioManager.setStreamVolume(AudioManager.STREAM_ALARM, 4, 0) }
		verify(exactly = 1) { harness.players.single().start() }
	}
}
