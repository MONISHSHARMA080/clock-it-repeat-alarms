package com.coolApps.MultipleAlarmClock.presentation.util

import android.content.Context
import androidx.compose.runtime.Composable
import com.coolApps.MultipleAlarmClock.domain.model.AlarmControllerError

fun AlarmControllerError.getTitleForUser(context: Context): String = titleToDisplayUser.asString(context)

@Composable
fun AlarmControllerError.getTitleForUser(): String = titleToDisplayUser.asString()

fun AlarmControllerError.getErrorMessageForUser(context: Context): String = messageToDisplayUser.asString(context)

@Composable
fun AlarmControllerError.getErrorMessageForUser(): String = messageToDisplayUser.asString()

fun AlarmControllerError.getDetailedDebugString(contextForUiText: Context? = null): String {
	val className = this::class.simpleName.orEmpty()
	val notificationTitleForUser = if (contextForUiText == null) titleToDisplayUser else titleToDisplayUser.asString(contextForUiText)
	val messageForUser = if (contextForUiText == null) messageToDisplayUser else messageToDisplayUser.asString(contextForUiText)
	return "Error_Class:$className, errorMessage:$internalErrorMessage, notificationTitleForUser:$notificationTitleForUser, messageToDisplayUser:$messageForUser "
}
