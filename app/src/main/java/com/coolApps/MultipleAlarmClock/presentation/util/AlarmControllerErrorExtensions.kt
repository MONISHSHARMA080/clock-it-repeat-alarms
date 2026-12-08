package com.coolApps.MultipleAlarmClock.presentation.util

import android.content.Context
import com.coolApps.MultipleAlarmClock.domain.model.AlarmControllerError

fun AlarmControllerError.getDetailedDebugString(contextForUiText: Context? = null): String {
	val className = this::class.simpleName.orEmpty()
	val notificationTitleForUser = if (contextForUiText == null) {
		titleToDisplayUser
	} else {
		titleToDisplayUser.asString(contextForUiText)
	}
	val messageToDisplayUser = if (contextForUiText == null) {
		messageToDisplayUser
	} else {
		messageToDisplayUser.asString(contextForUiText)
	}
	return "Error_Class:$className, errorMessage:$internalErrorMessage, notificationTitleForUser:$notificationTitleForUser, messageToDisplayUser:$messageToDisplayUser "
}
