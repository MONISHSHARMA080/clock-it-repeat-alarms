package com.coolApps.MultipleAlarmClock.presentation.trigger

import com.coolApps.MultipleAlarmClock.domain.mission.DetectedLabel

sealed interface ItemHuntEvent {
	data class LabelsDetected(val labels: List<DetectedLabel>) : ItemHuntEvent
	data object Reshuffle : ItemHuntEvent
	data object FallbackRequested : ItemHuntEvent
}
