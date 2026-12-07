package com.coolApps.MultipleAlarmClock.util

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

sealed class UiText {
	class StringResource(
		@StringRes val resId: Int,
		val args: Array<Any> = emptyArray(),
	) : UiText()

	@Composable
	fun asString(): String = when (this) {
		is StringResource -> stringResource(resId, *args)
	}

	fun asString(context: Context): String = when (this) {
		is StringResource -> context.getString(resId, *args)
	}
}
