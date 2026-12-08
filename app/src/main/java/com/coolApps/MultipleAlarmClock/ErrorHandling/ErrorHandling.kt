package com.coolApps.MultipleAlarmClock.ErrorHandling

import com.coolApps.MultipleAlarmClock.domain.model.AlarmControllerError
import com.coolApps.MultipleAlarmClock.domain.model.toDebugString
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.NotificationChannelType
import com.coolApps.MultipleAlarmClock.util.NotificationHandler
import com.coolApps.MultipleAlarmClock.util.Result
import dev.zacsweers.metro.Inject

@Inject
class ErrorHandler(val notificationHandler: NotificationHandler, val analytics: Analytics) {

	fun handleError(error: Result.Failure<AlarmControllerError>) {
		val resolvedMessage = error.errorClass.messageToDisplayUser.asString(notificationHandler.context)
		val resolvedTitle = error.errorClass.titleToDisplayUser.asString(notificationHandler.context)
		notifyUserAboutError(
			displayMessage = resolvedMessage,
			displayTitle = resolvedTitle,
			internalErrorMessage = error.errorClass.internalErrorMessage,
			errorClassName = error.errorClass.toDebugString(),
		)
	}

	fun handleError(
		displayMessage: String,
		displayTitle: String,
		internalErrorMessage: String,
		errorClassName: String,
	) {
		notifyUserAboutError(
			displayMessage = displayMessage,
			displayTitle = displayTitle,
			internalErrorMessage = internalErrorMessage,
			errorClassName = errorClassName,
		)
	}

	private fun notifyUserAboutError(
		displayMessage: String,
		displayTitle: String,
		internalErrorMessage: String,
		errorClassName: String,
	) {
		val notification = notificationHandler.build(
			notificationChannel = NotificationChannelType.ErrorChannel,
			notificationTitle = displayTitle,
			notificationText = displayMessage,
		)
		notificationHandler.show(notification)

		analytics.captureEvent(
			"Error occurred",
			mapOf(
				"error message displayed to user" to displayMessage,
				"internal error message" to internalErrorMessage,
				"error class name" to errorClassName,
			),
		)
	}
}
