package com.coolApps.MultipleAlarmClock.util

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

private const val HASH_MULTIPLIER = 31

sealed class UiText {
	class StringResource(
		@StringRes val resId: Int,
		val args: Array<Any> = emptyArray(),
	) : UiText() {
		override fun equals(other: Any?): Boolean =
			other is StringResource && resId == other.resId && args.contentEquals(other.args)

		override fun hashCode(): Int = HASH_MULTIPLIER * resId + args.contentHashCode()

		override fun toString(): String = "StringResource(resId=$resId, args=${args.contentToString()})"
	}

	@Composable
	fun asString(): String = when (this) {
		is StringResource -> stringResource(resId, *args)
	}

	fun asString(context: Context): String = when (this) {
		is StringResource -> context.getString(resId, *args)
	}
}
