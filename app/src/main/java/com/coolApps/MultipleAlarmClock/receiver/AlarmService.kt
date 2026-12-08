package com.coolApps.MultipleAlarmClock.receiver

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.repository.AlarmSoundRepository
import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.coolApps.MultipleAlarmClock.di.MainDispatcher
import com.coolApps.MultipleAlarmClock.domain.repository.AlarmRepository
import com.coolApps.MultipleAlarmClock.presentation.trigger.AlarmActivityIntentData
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.NotificationChannelType
import com.coolApps.MultipleAlarmClock.util.NotificationHandler
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.android.ServiceKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.minutes

private const val ALARM_FOREGROUND_NOTIFICATION_ID = 1001

@Inject
@ContributesIntoMap(AppScope::class)
@ServiceKey
class AlarmService(
	private val analytics: Analytics,
	private val playAlarm: PlayAlarm,
	private val alarmRepository: AlarmRepository,
	private val alarmSoundRepository: AlarmSoundRepository,
	private val sessionManager: AlarmSessionManager,
	private val notificationHandler: NotificationHandler,
	@IoDispatcher ioDispatcher: CoroutineDispatcher,
	@MainDispatcher private val mainDispatcher: CoroutineDispatcher,
) : Service() {
	companion object {
		const val ACTION_START_ALARM = "ACTION_START_ALARM"
		const val ACTION_DISMISS_ALARM = "ACTION_DISMISS_ALARM"
		const val ACTION_REPOST_MISSION_NOTIFICATION = "ACTION_REPOST_MISSION_NOTIFICATION"
	}

	private val serviceScope = CoroutineScope(SupervisorJob() + ioDispatcher)
	private var playbackJob: Job? = null
	private var timeoutJob: Job? = null
	private var isInForeground = false

	@Volatile
	private var cachedLargeIcon: Bitmap? = null

	init {
		serviceScope.launch {
			playAlarm.playbackState.collect(sessionManager::updatePlaybackState)
		}
	}

	override fun onBind(intent: Intent?) = null

	override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
		super.onStartCommand(intent, flags, startId)
		notificationHandler.createNotificationChannel(NotificationChannelType.AlarmNotification)
		if (intent == null) {
			return stopServiceWithError("intent was null in AlarmService", emptyMap(), startId)
		}
		return when (intent.action) {
			ACTION_START_ALARM -> handleStartAlarm(intent, startId)
			ACTION_DISMISS_ALARM -> {
				val intentData = IntentCompat.getParcelableExtra(
					intent,
					EXTRA_ALARM_INTENT_DATA,
					AlarmActivityIntentData::class.java,
				)
				val targetKey = intentData?.ringKey ?: sessionManager.activeAlarm.value?.ringKey
					?: return stopServiceWithError("intentData parsed is null", mapOf("fun" to "handleDismissAlarm"), startId)
				dismissSession(targetKey, intentData?.toString().orEmpty(), startId)
			}
			ACTION_REPOST_MISSION_NOTIFICATION -> {
				val active = sessionManager.activeAlarm.value
				if (active == null || !active.intentData.hasMission) {
					stopServiceCleanly(startId)
				} else {
					startForegroundSafely(buildAlarmNotification(this, active.intentData, cachedLargeIcon), allowNotifyIfForeground = true)
					START_REDELIVER_INTENT
				}
			}
			else -> stopServiceWithError("Unknown action: ${intent.action}", emptyMap(), startId)
		}
	}

	private fun handleStartAlarm(intent: Intent, startId: Int): Int {
		val intentData = IntentCompat.getParcelableExtra(
			intent,
			EXTRA_ALARM_INTENT_DATA,
			AlarmActivityIntentData::class.java,
		) ?: return stopServiceWithError("intentData parsed is null", mapOf("fun" to "handleStartAlarm"), startId)

		val ringDurationMin = intentData.ringDurationInMin.coerceAtLeast(1L).toInt()
		val newlyActive = sessionManager.enqueue(
			intentData = intentData,
			startedElapsedRealtimeMs = SystemClock.elapsedRealtime(),
			ringDurationMinutes = ringDurationMin,
		)
		val isFirstAlarm = newlyActive != null
		analytics.captureEvent(
			"alarm notification sent",
			mapOf(
				"intentData" to intentData.toString(),
				"isFirstAlarm" to isFirstAlarm,
				"isQueuedBehindActive" to !isFirstAlarm,
				"class" to "AlarmService",
			),
		)

		return if (newlyActive != null) {
			startPlayingSession(newlyActive, startId)
		} else {
			if (!isInForeground) {
				val notification = sessionManager.activeAlarm.value?.let {
					buildAlarmNotification(this, it.intentData, cachedLargeIcon)
				} ?: buildFallbackAlarmNotification(this)
				startForegroundSafely(notification)
			}
			START_REDELIVER_INTENT
		}
	}

	private fun startPlayingSession(session: ActiveAlarmSession, startId: Int? = null): Int {
		playbackJob?.cancel()
		timeoutJob?.cancel()
		val notification = buildAlarmNotification(this, session.intentData, cachedLargeIcon)
		val startError = startForegroundSafely(notification)
		if (startError != null) {
			sessionManager.dismiss(session.ringKey, SystemClock.elapsedRealtime())
			val errorDetail = startError.message ?: startError.javaClass.simpleName
			return stopServiceWithError(
				errorMessage = "Failed to start foreground service: $errorDetail",
				properties = mapOf(
					"function" to "startPlayingSession",
					"exception" to startError.toString(),
				),
				startId = startId,
			)
		}

		scheduleTimeout(session)
		val ringKey = session.ringKey
		playbackJob = serviceScope.launch {
			val alarmData = alarmRepository.getAlarmById(session.intentData.alarmIdInDb)
			val soundUri = alarmData?.sound?.toUri() ?: alarmSoundRepository.getRandomAlarmUri()
			val alarmVolume = alarmData?.alarmVolume
			cachedLargeIcon = cachedLargeIcon ?: BitmapFactory.decodeResource(resources, R.mipmap.app_icon)
			val hasLiveMission = alarmData?.let { it.mission != null } ?: session.intentData.hasMission
			val liveDurationMin = (alarmData?.ringDurationInMin ?: session.intentData.ringDurationInMin)
				.coerceAtLeast(1L)
				.toInt()
			val updated = sessionManager.updateSession(ringKey) { existing ->
				existing.copy(
					intentData = existing.intentData.copy(
						hasMission = hasLiveMission,
						ringDurationInMin = liveDurationMin.toLong(),
					),
					ringDurationMinutes = liveDurationMin,
				)
			}
			withContext(mainDispatcher) {
				if (sessionManager.activeAlarm.value?.ringKey != ringKey) return@withContext
				updated?.let { liveSession ->
					startForegroundSafely(
						buildAlarmNotification(this@AlarmService, liveSession.intentData, cachedLargeIcon),
						allowNotifyIfForeground = true,
					)
				}
				if (updated != null && updated.ringDurationMinutes != session.ringDurationMinutes) {
					scheduleTimeout(updated)
				}
				playAlarm.play(soundUri, alarmVolume, buildPlaybackContext(this@AlarmService, isInForeground))
			}
		}
		return START_REDELIVER_INTENT
	}

	private fun scheduleTimeout(session: ActiveAlarmSession) {
		timeoutJob?.cancel()
		val elapsedMs = (SystemClock.elapsedRealtime() - session.startedElapsedRealtimeMs).coerceAtLeast(0L)
		val remainingMs = (session.ringDurationMinutes.minutes.inWholeMilliseconds - elapsedMs).coerceAtLeast(0L)
		timeoutJob = serviceScope.launch {
			delay(remainingMs)
			withContext(mainDispatcher) {
				if (sessionManager.activeAlarm.value?.ringKey == session.ringKey) {
					dismissSession(session.ringKey, session.intentData.toString())
				}
			}
		}
	}

	private fun dismissSession(ringKey: Pair<Int, Long>, intentDescription: String, startId: Int? = null): Int {
		val outcome = sessionManager.dismiss(ringKey, SystemClock.elapsedRealtime())
		analytics.captureEvent(
			"handling dismiss of alarm",
			mapOf(
				"intentData" to intentDescription,
				"isLastAlarm" to (outcome is AlarmSessionManager.DismissOutcome.QueueEmpty),
				"isPromotingQueuedAlarm" to (outcome is AlarmSessionManager.DismissOutcome.Promoted),
				"class" to "AlarmService",
			),
		)
		return when (outcome) {
			AlarmSessionManager.DismissOutcome.QueueEmpty -> stopServiceCleanly(startId)
			is AlarmSessionManager.DismissOutcome.Promoted -> startPlayingSession(outcome.session, startId)
			AlarmSessionManager.DismissOutcome.RemovedQueued -> START_REDELIVER_INTENT
		}
	}

	private fun stopServiceCleanly(startId: Int? = null): Int {
		playbackJob?.cancel()
		playbackJob = null
		timeoutJob?.cancel()
		timeoutJob = null
		playAlarm.stop()
		if (isInForeground) {
			stopForeground(STOP_FOREGROUND_REMOVE)
			isInForeground = false
		}
		if (startId != null) {
			stopSelf(startId)
		} else {
			stopSelf()
		}
		return START_NOT_STICKY
	}

	private fun stopServiceWithError(
		errorMessage: String,
		properties: Map<String, Any>,
		startId: Int? = null,
	): Int {
		analytics.captureEvent(
			"error occurred, so we are stopping the alarm(s)",
			mapOf("error" to errorMessage) + properties,
		)
		if (!isInForeground) {
			startForegroundSafely(buildFallbackAlarmNotification(this))
		}
		return stopServiceCleanly(startId)
	}

	private fun startForegroundSafely(
		notification: Notification,
		allowNotifyIfForeground: Boolean = false,
	): Throwable? {
		if (allowNotifyIfForeground && isInForeground) {
			getSystemService(NotificationManager::class.java).notify(ALARM_FOREGROUND_NOTIFICATION_ID, notification)
			return null
		}
		val candidateTypes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
			intArrayOf(
				ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED,
				ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED,
			)
		} else {
			intArrayOf(0)
		}
		var lastError: Throwable? = null
		for (type in candidateTypes) {
			val error = tryStartForeground(this, notification, type)
			if (error == null) {
				isInForeground = true
				return null
			}
			lastError = error
		}
		return lastError
	}

	override fun onDestroy() {
		try {
			playbackJob?.cancel()
			timeoutJob?.cancel()
			serviceScope.cancel()
			sessionManager.clear()
			playAlarm.destroy()
		} finally {
			super.onDestroy()
		}
	}
}

private fun buildPlaybackContext(service: Service, isInForeground: Boolean): PlayAlarm.PlaybackContext {
	val notificationManager = service.getSystemService(NotificationManager::class.java)
	return PlayAlarm.PlaybackContext(
		isForegroundService = isInForeground,
		foregroundServiceType = service.foregroundServiceType,
		canUseFullScreenIntent = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
			notificationManager.canUseFullScreenIntent(),
		areNotificationsEnabled = notificationManager.areNotificationsEnabled(),
	)
}

private fun tryStartForeground(
	service: Service,
	notification: Notification,
	foregroundServiceType: Int,
): Throwable? = try {
	ServiceCompat.startForeground(service, ALARM_FOREGROUND_NOTIFICATION_ID, notification, foregroundServiceType)
	null
} catch (e: ForegroundServiceStartNotAllowedException) {
	e
} catch (e: SecurityException) {
	e
}
