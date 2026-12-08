@file:Suppress("OneTopLevelClassOrObjectPerFile")

package com.coolApps.MultipleAlarmClock.domain.model

import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.util.UiText

sealed interface AlarmControllerError {
	val messageToDisplayUser: UiText
	val titleToDisplayUser: UiText
	val internalErrorMessage: String get() = ""
}

sealed interface ScheduleAlarmError : StartAlarmSeriesHandlerError, ResetAlarmError
sealed interface StartAlarmSeriesHandlerError : AlarmControllerError
sealed interface CancelAlarmError : CancelAlarmHandlerError, DeleteAlarmHandlerError
sealed interface CancelAlarmHandlerError : AlarmControllerError
sealed interface DeleteAlarmHandlerError : AlarmControllerError
sealed interface ResetAlarmError : AlarmControllerError

object AlarmControllerErrorSet {

	data class Unknown(
		override val messageToDisplayUser: UiText = defaultErrorToDisplayUser,
		override val titleToDisplayUser: UiText = defaultErrorTitle,
		override val internalErrorMessage: String = "",
	) : ScheduleAlarmError, CancelAlarmError {
		override fun toString() = toDebugString()
	}

	data class DatabaseOperationFailed(
		override val messageToDisplayUser: UiText = UiText.StringResource(R.string.error_database_failure),
		override val titleToDisplayUser: UiText = dbErrorTitle,
		override val internalErrorMessage: String = "",
	) : CancelAlarmHandlerError, DeleteAlarmHandlerError, StartAlarmSeriesHandlerError, ResetAlarmError {
		override fun toString() = toDebugString()
	}

	data class ValidationFailed(
		override val messageToDisplayUser: UiText = defaultErrorToDisplayUser,
		override val titleToDisplayUser: UiText = alarmErrorTitle,
		override val internalErrorMessage: String = "",
	) : ScheduleAlarmError, CancelAlarmError {
		override fun toString() = toDebugString()
	}

	data class PendingIntentNotFound(
		override val messageToDisplayUser: UiText = UiText.StringResource(R.string.error_alarm_schedule_failed),
		override val titleToDisplayUser: UiText = alarmErrorTitle,
		override val internalErrorMessage: String = "",
	) : ScheduleAlarmError {
		override fun toString() = toDebugString()
	}
}

private val alarmErrorTitle = UiText.StringResource(R.string.error_title_alarm)
private val dbErrorTitle = UiText.StringResource(R.string.error_title_database)
private val defaultErrorTitle = UiText.StringResource(R.string.error_title_generic)
private val defaultErrorToDisplayUser = UiText.StringResource(R.string.error_generic)

fun AlarmControllerError.toDebugString(): String {
	val className = when (this) {
		is AlarmControllerErrorSet.DatabaseOperationFailed -> "DatabaseOperationFailed"
		is AlarmControllerErrorSet.PendingIntentNotFound -> "PendingIntentNotFound"
		is AlarmControllerErrorSet.Unknown -> "Unknown"
		is AlarmControllerErrorSet.ValidationFailed -> "ValidationFailed"
	}
	return "Error_Class:$className, errorMessage:$internalErrorMessage"
}
