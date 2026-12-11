package com.coolApps.MultipleAlarmClock.presentation.trigger

import com.coolApps.MultipleAlarmClock.domain.mission.PoseFrame

sealed interface PushUpEvent {
	data class PoseDetected(val frame: PoseFrame) : PushUpEvent
	data object CameraSwitched : PushUpEvent
	data object FallbackRequested : PushUpEvent
}
