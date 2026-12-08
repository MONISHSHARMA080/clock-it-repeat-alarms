package com.coolApps.MultipleAlarmClock.presentation.picker

import androidx.compose.runtime.Immutable
import com.coolApps.MultipleAlarmClock.data.local.AlarmData

@Immutable
data class AlarmPickerNavigation(
	val onAlarmSaved: (AlarmData) -> Unit,
	val onCancel: () -> Unit,
	val onNavigateToSoundList: () -> Unit,
	val onNavigateToMissionList: () -> Unit,
	val onAlarmDeleted: () -> Unit = {},
)
