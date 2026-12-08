package com.coolApps.MultipleAlarmClock.data.background

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.coolApps.MultipleAlarmClock.data.local.AlarmDao
import com.coolApps.MultipleAlarmClock.di.AssistedWorkerFactory
import com.coolApps.MultipleAlarmClock.di.WorkerKey
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.OfflineNotificationScheduler
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import kotlin.time.Duration.Companion.days

@AssistedInject
class EngagementWorker(
	@Assisted appContext: Context,
	@Assisted workerParams: WorkerParameters,
	private val alarmDao: AlarmDao,
	private val analytics: Analytics,
) : CoroutineWorker(appContext, workerParams) {

	@AssistedFactory
	@WorkerKey(EngagementWorker::class)
	@ContributesIntoMap(AppScope::class)
	fun interface Factory : AssistedWorkerFactory {
		override fun create(appContext: Context, workerParams: WorkerParameters): EngagementWorker
	}

	override suspend fun doWork(): Result {
		val now = System.currentTimeMillis()
		val config = analytics.getEngagementConfig()

		if (!config.enabled) {
			return Result.success()
		}

		val nextAlarm = alarmDao.getNextUpcomingAlarm(now)
		if (nextAlarm != null) {
			return Result.success()
		}

		val lastAlarmEnd = alarmDao.getLastCompletedAlarmTime(now) ?: return Result.success()
		val eligibleAt = lastAlarmEnd + config.inactiveDays.days.inWholeMilliseconds

		if (now < eligibleAt) {
			return Result.success()
		}

		OfflineNotificationScheduler.scheduleNotification(
			context = applicationContext,
			slot = config.notificationTimeSlot,
		)

		analytics.captureEvent(
			"engagement_notification_scheduled",
			mapOf(
				"inactive_days" to config.inactiveDays,
				"notificaton_time_slot" to config.notificationTimeSlot,
			),
		)

		return Result.success()
	}
}
