package com.coolApps.MultipleAlarmClock.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import com.coolApps.MultipleAlarmClock.data.background.ResetAlarmAfterBoot

class BootReceiver : BroadcastReceiver() {
	override fun onReceive(context: Context, intent: Intent) {
		val action = intent.action
		if (action in HANDLED_ACTIONS) {
			val inputData = Data.Builder()
				.putBoolean("isPackageReplaced", action == Intent.ACTION_MY_PACKAGE_REPLACED)
				.putBoolean("isBootCompleted", action == Intent.ACTION_BOOT_COMPLETED)
				.putBoolean("isTimeChanged", action == Intent.ACTION_TIME_CHANGED)
				.putBoolean("isTimezoneChanged", action == Intent.ACTION_TIMEZONE_CHANGED)
				.build()

			val workRequest = OneTimeWorkRequestBuilder<ResetAlarmAfterBoot>()
				.setInputData(inputData)
				.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
				.build()

			WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
				UNIQUE_WORK_NAME,
				ExistingWorkPolicy.REPLACE,
				workRequest,
			)
		}
	}

	private companion object {
		const val UNIQUE_WORK_NAME = "reset_alarms_after_boot"
		val HANDLED_ACTIONS = setOf(
			Intent.ACTION_BOOT_COMPLETED,
			Intent.ACTION_MY_PACKAGE_REPLACED,
			Intent.ACTION_TIME_CHANGED,
			Intent.ACTION_TIMEZONE_CHANGED,
		)
	}
}
