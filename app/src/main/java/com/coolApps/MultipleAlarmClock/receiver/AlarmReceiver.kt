package com.coolApps.MultipleAlarmClock.receiver

import android.app.ForegroundServiceStartNotAllowedException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.BadParcelableException
import androidx.core.content.IntentCompat
import com.coolApps.MultipleAlarmClock.ErrorHandling.ErrorHandler
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.di.ApplicationScope
import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.coolApps.MultipleAlarmClock.domain.usecase.ScheduleNextAlarmInSeriesUseCase
import com.coolApps.MultipleAlarmClock.presentation.trigger.AlarmActivityIntentData
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.Result
import com.coolApps.MultipleAlarmClock.util.logD
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.android.BroadcastReceiverKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Inject
@ContributesIntoMap(AppScope::class)
@BroadcastReceiverKey
class AlarmReceiver(
	private val scheduleNextAlarmInSeries: ScheduleNextAlarmInSeriesUseCase,
	private val errorHandler: ErrorHandler,
	private val analytics: Analytics,
	@ApplicationScope private val applicationScope: CoroutineScope,
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : BroadcastReceiver() {

	override fun onReceive(context: Context, intent: Intent) {
		startAlarmService(context, intent)

		val pendingResult = goAsync()
		applicationScope.launch(ioDispatcher) {
			try {
				val intentData = IntentCompat.getParcelableExtra(
					intent,
					"intentData",
					AlarmActivityIntentData::class.java,
				) ?: return@launch
				val result = scheduleNextAlarmInSeries(
					alarmId = intentData.alarmIdInDb,
					alarmTriggerTime = intentData.alarmTriggerTime,
				)
				if (result is Result.Failure) {
					errorHandler.handleError(result)
				}
			} catch (e: CancellationException) {
				throw e
			} catch (e: BadParcelableException) {
				reportReceiverError(e)
			} catch (e: IllegalStateException) {
				reportReceiverError(e)
			} finally {
				pendingResult.finish()
			}
		}
	}

	private fun startAlarmService(context: Context, intent: Intent) {
		try {
			val serviceIntent = Intent(context, AlarmService::class.java).apply {
				putExtras(intent)
				action = AlarmService.ACTION_START_ALARM
			}
			context.startForegroundService(serviceIntent)
		} catch (e: ForegroundServiceStartNotAllowedException) {
			reportFgsStartFailure(context, e)
		} catch (e: SecurityException) {
			reportFgsStartFailure(context, e)
		} catch (e: IllegalStateException) {
			reportFgsStartFailure(context, e)
		}
	}

	private fun reportFgsStartFailure(context: Context, error: Throwable) {
		logD("[$TAG] Failed to start AlarmService: $error")
		analytics.captureEvent(
			"alarm_service_start_failed",
			mapOf(
				"exception" to error.toString(),
				"stackTrace" to error.stackTraceToString(),
			)
		)
		errorHandler.handleError(
			displayMessage = context.getString(R.string.error_generic),
			displayTitle = context.getString(R.string.error_title_generic),
			internalErrorMessage = "Failed to start AlarmService: $error",
			errorClassName = TAG,
		)
	}

	private fun reportReceiverError(error: Throwable) {
		logD("[$TAG] Error in onReceive: $error")
		analytics.captureEvent(
			"Error in AlarmReceiver",
			mapOf(
				"exception" to error.toString(),
				"stackTrace" to error.stackTraceToString(),
			)
		)
	}

	private companion object {
		const val TAG = "AlarmReceiver"
	}
}
