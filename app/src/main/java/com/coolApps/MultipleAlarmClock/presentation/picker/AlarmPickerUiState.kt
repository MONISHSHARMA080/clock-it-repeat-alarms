package com.coolApps.MultipleAlarmClock.presentation.picker

import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.data.local.AlarmDataValidationResult
import com.coolApps.MultipleAlarmClock.data.model.AlarmSound
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallTriggerType
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType
import com.coolApps.MultipleAlarmClock.presentation.util.Permissions.PermissionStep
import java.time.DayOfWeek
import java.time.Instant
import java.time.temporal.ChronoUnit

private const val DEFAULT_ALARM_WINDOW_MINUTES = 45L

sealed interface AlarmEditorMode {
	data class Create(val preset: AlarmData? = null) : AlarmEditorMode
	data class Edit(val alarm: AlarmData) : AlarmEditorMode
}

sealed interface AlarmCompletionAction {
	data class Saved(val alarmData: AlarmData) : AlarmCompletionAction
	data object Deleted : AlarmCompletionAction
}

private fun defaultUiAlarmData(): AlarmData {
	val base = Instant.now().truncatedTo(ChronoUnit.MINUTES)
	return AlarmData(
		startTime = base.plus(1, ChronoUnit.MINUTES).toEpochMilli(),
		endTime = base.plus(DEFAULT_ALARM_WINDOW_MINUTES, ChronoUnit.MINUTES).toEpochMilli(),
		message = "",
		frequencyInMin = 5,
		sound = null,
		isReadyToUse = true,
	)
}

data class AlarmPickerUiState(
	val alarmData: AlarmData = defaultUiAlarmData(),
	val validationResult: AlarmDataValidationResult = AlarmDataValidationResult.Success,
	val isLoading: Boolean = false,
	val areAllPermissionsGranted: Boolean = false,
	val initialAlarm: AlarmData? = null,
	val showPermissionDialog: Boolean = false,
	val missingSteps: List<PermissionStep> = emptyList(),
	val paywallTriggerType: PaywallTriggerType? = null,
	val pendingRepeatDay: DayOfWeek? = null,
	val pendingSound: AlarmSound? = null,
	val pendingRingDuration: Long? = null,
	val pendingMission: MissionType? = null,
	val completedAction: AlarmCompletionAction? = null,
	val soundSelectionCompletedGoBack: Boolean = false,
	val isMissionSelectionCompleted: Boolean = false,
)

internal fun AlarmPickerUiState.canSetAlarm(): Boolean =
	validationResult == AlarmDataValidationResult.Success || initialAlarm?.isReadyToUse == false
