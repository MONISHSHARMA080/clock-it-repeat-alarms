package com.coolApps.MultipleAlarmClock

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.RingtoneManager
import androidx.test.platform.app.InstrumentationRegistry
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.presentation.trigger.AlarmActivityIntentData
import com.coolApps.MultipleAlarmClock.receiver.ActiveAlarmSession
import com.coolApps.MultipleAlarmClock.receiver.AlarmService
import com.coolApps.MultipleAlarmClock.receiver.EXTRA_ALARM_INTENT_DATA
import com.coolApps.MultipleAlarmClock.receiver.PlayAlarm
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue
import java.io.FileInputStream
import java.time.Instant
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val ALARM_FOREGROUND_NOTIFICATION_ID = 1001
private const val DISMISS_ACTION_TITLE = "Dismiss"
private const val POLL_INTERVAL_MS = 250L
private const val MILLIS_PER_SECOND = 1_000L
private const val MILLIS_PER_MINUTE = 60_000L
private const val PERMISSION_TIMEOUT_SECONDS = 10L
private const val DISMISS_TIMEOUT_SECONDS = 15L
private const val NOTIFICATION_TIMEOUT_SECONDS = 8L
private const val PLAYBACK_TIMEOUT_SECONDS = 10L
private const val SINGLE_RING_WINDOW_SECONDS = 30L

internal class AlarmInstrumentationHarness {
	private val instrumentation = InstrumentationRegistry.getInstrumentation()
	val context: Context = instrumentation.targetContext
	private val alarmApp: AlarmApp = checkNotNull(context.applicationContext as? AlarmApp) {
		"Expected applicationContext to be AlarmApp"
	}

	val graph = alarmApp.graph
	private val realTimeDispatcher: CoroutineDispatcher = graph.defaultDispatcher
	val alarmManager: AlarmManager = checkNotNull(context.getSystemService(AlarmManager::class.java)) {
		"AlarmManager service unavailable"
	}
	val audioManager: AudioManager = checkNotNull(context.getSystemService(AudioManager::class.java)) {
		"AudioManager service unavailable"
	}
	val notificationManager: NotificationManager =
		checkNotNull(context.getSystemService(NotificationManager::class.java)) {
			"NotificationManager service unavailable"
		}

	suspend fun grantAlarmPermissions() {
		val uiAutomation = instrumentation.uiAutomation
		uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
		uiAutomation.executeShellCommand(
			"appops set ${context.packageName} USE_FULL_SCREEN_INTENT allow"
		).use { descriptor ->
			FileInputStream(descriptor.fileDescriptor).use { stream ->
				val outputSize = stream.readBytes().size
				assertThat(outputSize).isAtLeast(0)
			}
		}
		awaitCondition(PERMISSION_TIMEOUT_SECONDS.seconds) {
			notificationManager.areNotificationsEnabled()
		}
	}

	fun resolveFirstDeviceAlarmSoundUri(): String {
		val ringtoneManager = RingtoneManager(context).apply {
			setType(RingtoneManager.TYPE_ALARM)
		}
		val resolvedUri = ringtoneManager.cursor?.use { cursor ->
			if (cursor.count > 0) ringtoneManager.getRingtoneUri(0) else null
		}
		return (resolvedUri ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)).toString()
	}

	fun buildSeriesWindow(
		leadSeconds: Long,
		frequencyInMin: Long,
		totalRings: Int,
	): Pair<Long, Long> {
		val startTime = System.currentTimeMillis() + leadSeconds * MILLIS_PER_SECOND
		val endTime = if (totalRings <= 1) {
			startTime + SINGLE_RING_WINDOW_SECONDS * MILLIS_PER_SECOND
		} else {
			startTime + (totalRings - 1) * frequencyInMin * MILLIS_PER_MINUTE
		}
		val zoneId = ZoneId.systemDefault()
		val startDate = Instant.ofEpochMilli(startTime).atZone(zoneId).toLocalDate()
		val endDate = Instant.ofEpochMilli(endTime).atZone(zoneId).toLocalDate()
		assumeTrue("Skipping test near midnight boundary where start and end cross dates", startDate == endDate)
		return startTime to endTime
	}

	suspend fun startSeries(alarm: AlarmData): AlarmData =
		graph.startAlarmSeriesUseCase(alarm).fold(
			onSuccess = { scheduled -> scheduled },
			onError = { error -> error("Failed to start alarm series: $error") },
		)

	suspend fun awaitRingAndVerify(
		alarmId: Int,
		expectedTriggerTime: Long,
		expectMission: Boolean,
		expectedSoundUri: String?,
		timeout: Duration,
	): Pair<ActiveAlarmSession, Notification> = withContext(realTimeDispatcher) {
		val session = withTimeout(timeout) {
			graph.alarmSessionManager.activeAlarm.first { active ->
				active != null &&
					active.intentData.alarmIdInDb == alarmId &&
					active.intentData.alarmTriggerTime == expectedTriggerTime
			}
		}
		val activeSession = checkNotNull(session)
		assertThat(activeSession.intentData.hasMission).isEqualTo(expectMission)

		val notification = withTimeout(NOTIFICATION_TIMEOUT_SECONDS.seconds) {
			var found: Notification? = null
			while (found == null) {
				found = notificationManager.activeNotifications
					.firstOrNull { sbn -> sbn.id == ALARM_FOREGROUND_NOTIFICATION_ID }
					?.notification
				if (found == null) delay(POLL_INTERVAL_MS.milliseconds)
			}
			found
		}
		assertThat(notification.fullScreenIntent).isNotNull()

		val hasDismissAction = notification.actions
			.orEmpty()
			.any { action -> action.title?.toString() == DISMISS_ACTION_TITLE }
		assertThat(hasDismissAction).isEqualTo(!expectMission)
		if (expectMission) {
			val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
			assertThat(isOngoing).isTrue()
		}

		val playbackState = withTimeout(PLAYBACK_TIMEOUT_SECONDS.seconds) {
			graph.alarmSessionManager.playbackState.first { state -> state !is PlayAlarm.PlaybackState.Idle }
		}
		assertThat(playbackState).isInstanceOf(PlayAlarm.PlaybackState.Playing::class.java)
		val playing = checkNotNull(playbackState as? PlayAlarm.PlaybackState.Playing)
		if (expectedSoundUri != null) {
			assertThat(playing.soundUri.toString()).isEqualTo(expectedSoundUri)
		}
		activeSession to notification
	}

	suspend fun dismissViaNotificationAction(notification: Notification) {
		val dismissAction = checkNotNull(
			notification.actions.orEmpty().firstOrNull { action ->
				action.title?.toString() == DISMISS_ACTION_TITLE
			}
		) { "Expected Dismiss action on alarm notification" }
		dismissAction.actionIntent.send()
		awaitCondition(DISMISS_TIMEOUT_SECONDS.seconds) {
			graph.alarmSessionManager.activeAlarm.value == null &&
				graph.alarmSessionManager.playbackState.value is PlayAlarm.PlaybackState.Idle &&
				notificationManager.activeNotifications.none { sbn -> sbn.id == ALARM_FOREGROUND_NOTIFICATION_ID }
		}
	}

	suspend fun verifyMissionSwipeReposts(
		notification: Notification,
		expectedRingKey: Pair<Int, Long>,
	) {
		val deleteIntent = checkNotNull(notification.deleteIntent) {
			"Expected deleteIntent for mission notification repost"
		}
		deleteIntent.send()
		awaitCondition(NOTIFICATION_TIMEOUT_SECONDS.seconds) {
			graph.alarmSessionManager.activeAlarm.value?.ringKey == expectedRingKey &&
				notificationManager.activeNotifications.any { sbn -> sbn.id == ALARM_FOREGROUND_NOTIFICATION_ID }
		}
	}

	suspend fun awaitCondition(
		timeout: Duration,
		predicate: suspend () -> Boolean,
	) {
		withContext(realTimeDispatcher) {
			withTimeout(timeout) {
				while (!predicate()) {
					delay(POLL_INTERVAL_MS.milliseconds)
				}
			}
		}
	}

	suspend fun dismissActiveAlarm(intentData: AlarmActivityIntentData) {
		val dismissIntent = Intent(context, AlarmService::class.java).apply {
			action = AlarmService.ACTION_DISMISS_ALARM
			putExtra(EXTRA_ALARM_INTENT_DATA, intentData)
		}
		context.startService(dismissIntent)
		awaitCondition(DISMISS_TIMEOUT_SECONDS.seconds) {
			graph.alarmSessionManager.activeAlarm.value == null &&
				graph.alarmSessionManager.playbackState.value is PlayAlarm.PlaybackState.Idle
		}
	}

	suspend fun cleanupAllAlarms() {
		graph.alarmSessionManager.activeAlarm.value?.let { active ->
			dismissActiveAlarm(active.intentData)
		}
		graph.alarmRepository.getAllAlarms().forEach { alarm ->
			graph.cancelAlarmUseCase(alarm)
			graph.deleteAlarmUseCase(alarm)
		}
	}
}
