package com.coolApps.MultipleAlarmClock.presentation.trigger

import com.coolApps.MultipleAlarmClock.domain.mission.DEFAULT_ITEM_HUNT_RESHUFFLES
import com.coolApps.MultipleAlarmClock.domain.mission.HuntItem
import com.coolApps.MultipleAlarmClock.domain.mission.PoseFrame
import com.coolApps.MultipleAlarmClock.domain.mission.PushUpPhase

sealed interface AlarmRingingUiState {
	data object Loading : AlarmRingingUiState
	data class NormalRinging(val message: String) : AlarmRingingUiState
	data class ShakeMission(
		val message: String,
		val currentShakes: Int,
		val targetShakes: Int,
		val shakeTick: Int = 0,
	) : AlarmRingingUiState
	data class MathMission(
		val message: String,
		val currentProblemIndex: Int,
		val totalProblems: Int,
		val expression: String,
		val input: String = "",
		val isWrongAnswer: Boolean = false,
		val correctCount: Int = 0,
		val errorAttemptCount: Int = 0,
	) : AlarmRingingUiState
	data class TypingMission(
		val message: String,
		val currentPhraseIndex: Int,
		val totalPhrases: Int,
		val targetPhrase: String,
		val input: String = "",
		val matchedTick: Int = 0,
		val errorAttemptCount: Int = 0,
	) : AlarmRingingUiState
	data class PushUpMission(
		val message: String,
		val currentReps: Int,
		val targetReps: Int,
		val phase: PushUpPhase = PushUpPhase.POSITION_BODY,
		val poseFrame: PoseFrame? = null,
		val repTick: Int = 0,
	) : AlarmRingingUiState
	data class ItemHuntMission(
		val message: String,
		val targetItem: HuntItem,
		val detectedLabel: String? = null,
		val matchConfidence: Float = 0f,
		val reshufflesRemaining: Int = DEFAULT_ITEM_HUNT_RESHUFFLES,
		val isMatched: Boolean = false,
	) : AlarmRingingUiState
	data object Dismissed : AlarmRingingUiState
}
