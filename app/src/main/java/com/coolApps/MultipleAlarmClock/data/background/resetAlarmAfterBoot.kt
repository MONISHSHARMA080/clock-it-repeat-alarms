package com.coolApps.MultipleAlarmClock.data.background

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.coolApps.MultipleAlarmClock.ErrorHandling.ErrorHandler
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.di.AssistedWorkerFactory
import com.coolApps.MultipleAlarmClock.di.WorkerKey
import com.coolApps.MultipleAlarmClock.domain.repository.AlarmRepository
import com.coolApps.MultipleAlarmClock.domain.usecase.RescheduleAlarmUseCase
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.TrialReminderScheduler
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.awaitCustomerInfo
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import com.coolApps.MultipleAlarmClock.util.Result as ResultsCustom

@AssistedInject
class ResetAlarmAfterBoot(
	@Assisted appContext: Context,
	@Assisted workerParams: WorkerParameters,
	private val analytics: Analytics,
	private val rescheduleAlarm: RescheduleAlarmUseCase,
	private val alarmRepository: AlarmRepository,
	private val errorHandler: ErrorHandler,
) : CoroutineWorker(appContext, workerParams) {

	@AssistedFactory
	@WorkerKey(ResetAlarmAfterBoot::class)
	@ContributesIntoMap(AppScope::class)
	fun interface Factory : AssistedWorkerFactory {
		override fun create(appContext: Context, workerParams: WorkerParameters): ResetAlarmAfterBoot
	}

	override suspend fun doWork(): Result {
		val allAlarmsInDb = alarmRepository.getAllAlarms()
		val enabledAlarms: List<AlarmData> = allAlarmsInDb.filter { it.isReadyToUse }

		analytics.captureEvent(
			"resetting Alarm after boot or app update",
			mapOf(
				"enabledAlarms" to enabledAlarms.toString(),
				"allAlarmsInDb" to allAlarmsInDb.toString(),
				"isPackageReplaced" to inputData.getBoolean("isPackageReplaced", false),
				"isBootCompleted" to inputData.getBoolean("isBootCompleted", false),
				"isTimeChanged" to inputData.getBoolean("isTimeChanged", false),
				"isTimezoneChanged" to inputData.getBoolean("isTimezoneChanged", false),
				"class" to "ResetAlarmAfterBoot",
			)
		)

		val isFinalAttempt = runAttemptCount >= MAX_RETRIES
		val results = coroutineScope {
			enabledAlarms.map { alarmData ->
				async { rescheduleAlarm(alarmData, disableOnFailure = isFinalAttempt, requireCurrentlyEnabled = true) }
			}.awaitAll()
		}
		val hasError = results.any { it.isErr() }

		results.forEach { result ->
			result.fold(
				onSuccess = {},
				onError = { error ->
					errorHandler.handleError(ResultsCustom.Failure(error))
				}
			)
		}

		rescheduleTrialReminderIfNeeded()

		return when {
			!hasError -> Result.success()
			runAttemptCount < MAX_RETRIES -> Result.retry()
			else -> Result.failure()
		}
	}

	private suspend fun rescheduleTrialReminderIfNeeded() {
		try {
			val customerInfo = Purchases.sharedInstance.awaitCustomerInfo()
			TrialReminderScheduler.scheduleIfOnTrial(applicationContext, customerInfo)
		} catch (e: CancellationException) {
			throw e
		} catch (e: PurchasesException) {
			Log.w(TAG, SKIP_TRIAL_REMINDER_LOG, e)
		} catch (e: UninitializedPropertyAccessException) {
			Log.w(TAG, SKIP_TRIAL_REMINDER_LOG, e)
		} catch (e: IllegalStateException) {
			Log.w(TAG, SKIP_TRIAL_REMINDER_LOG, e)
		} catch (e: SecurityException) {
			Log.w(TAG, SKIP_TRIAL_REMINDER_LOG, e)
		}
	}

	private companion object {
		const val TAG = "ResetAlarmAfterBoot"
		const val SKIP_TRIAL_REMINDER_LOG = "Skipping trial reminder reschedule"
		const val MAX_RETRIES = 3
	}
}
