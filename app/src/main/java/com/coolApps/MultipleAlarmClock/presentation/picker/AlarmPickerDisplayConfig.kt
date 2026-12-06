package com.coolApps.MultipleAlarmClock.presentation.picker

import androidx.compose.runtime.Immutable

@Immutable
data class AlarmPickerDisplayConfig(
	val isEditMode: Boolean = false,
	val alarmId: Int? = null,
	val shouldShowTopBar: Boolean = true,
	val cancelLabel: String? = null,
	val shouldAnimateScroll: Boolean = !isEditMode,
)
