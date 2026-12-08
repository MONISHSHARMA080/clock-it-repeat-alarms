package com.coolApps.MultipleAlarmClock.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.coolApps.MultipleAlarmClock.data.billing.EntitlementManager
import com.coolApps.MultipleAlarmClock.presentation.logD
import com.coolApps.MultipleAlarmClock.receiver.ScheduledNotificationReceiver
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.PeriodType
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

object TrialReminderScheduler {

	private const val TRIAL_REMINDER_REQUEST_CODE = 99882
	private val ONE_DAY_MS = 1.days.inWholeMilliseconds
	private val ONE_HOUR_MS = 1.hours.inWholeMilliseconds
	private val ONE_MINUTE_MS = 1.minutes.inWholeMilliseconds
	private const val PREMIUM_ENTITLEMENT = EntitlementManager.RevenueCatEntitlements.PREMIUM

	fun scheduleIfOnTrial(
		context: Context,
		customerInfo: CustomerInfo,
	) {
		val appContext = context.applicationContext
		val entitlement = customerInfo.entitlements.active[PREMIUM_ENTITLEMENT]

		if (entitlement == null ||
			entitlement.periodType != PeriodType.TRIAL ||
			!entitlement.willRenew
		) {
			cancelReminder(appContext)
			return
		}

		val expiresAt = entitlement.expirationDate?.time
		if (expiresAt == null) {
			cancelReminder(appContext)
			return
		}
		val trialDurationMs = expiresAt - entitlement.latestPurchaseDate.time
		val reminderAt = expiresAt - reminderOffsetMs(trialDurationMs)

		if (reminderAt <= System.currentTimeMillis()) {
			cancelReminder(appContext)
			return
		}
		scheduleAlarm(appContext, reminderAt)
	}

	private fun reminderOffsetMs(trialDurationMs: Long): Long = when {
		trialDurationMs >= ONE_DAY_MS -> ONE_DAY_MS
		trialDurationMs >= ONE_HOUR_MS -> ONE_HOUR_MS
		else -> ONE_MINUTE_MS
	}

	fun cancelReminder(context: Context) {
		logD("in cancel reminder")
		val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
		val pendingIntent = buildPendingIntent(context, PendingIntent.FLAG_NO_CREATE) ?: return
		alarmManager.cancel(pendingIntent)
		pendingIntent.cancel()
	}

	private fun scheduleAlarm(context: Context, triggerAtMillis: Long) {
		val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
		logD("in TrialReminderScheduler.scheduleAlarm, and trigger time is $triggerAtMillis")
		val pendingIntent = buildPendingIntent(context, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
		alarmManager.setAndAllowWhileIdle(
			AlarmManager.RTC_WAKEUP,
			triggerAtMillis,
			pendingIntent,
		)
	}

	private fun buildPendingIntent(context: Context, extraFlags: Int): PendingIntent? {
		val intent = Intent(context, ScheduledNotificationReceiver::class.java).apply {
			action = ScheduledNotificationReceiver.ACTION_TRIAL_REMINDER
		}
		return PendingIntent.getBroadcast(
			context,
			TRIAL_REMINDER_REQUEST_CODE,
			intent,
			extraFlags or PendingIntent.FLAG_IMMUTABLE,
		)
	}
}
