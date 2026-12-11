package com.coolApps.MultipleAlarmClock.domain.mission

import kotlinx.serialization.Serializable
import kotlin.random.Random

const val DEFAULT_SHAKES = 20
const val DEFAULT_MATH_PROBLEMS = 3
const val DEFAULT_TYPING_PHRASES = 1
const val DEFAULT_PUSH_UPS = 10
const val DEFAULT_ITEM_HUNT_RESHUFFLES = 3

@Serializable
enum class MissionType {
	RANDOM,
	SHAKE,
	MATH,
	TYPING,
	ITEM_HUNT,
	PUSH_UPS,
}

fun MissionType?.requiresCamera(): Boolean =
	this == MissionType.ITEM_HUNT || this == MissionType.PUSH_UPS

fun MissionType.resolveForRing(
	random: Random = Random.Default,
	exclude: Set<ActiveMission> = emptySet(),
): ActiveMission = when (this) {
	MissionType.SHAKE -> ActiveMission.SHAKE
	MissionType.MATH -> ActiveMission.MATH
	MissionType.TYPING -> ActiveMission.TYPING
	MissionType.ITEM_HUNT -> ActiveMission.ITEM_HUNT
	MissionType.PUSH_UPS -> ActiveMission.PUSH_UPS
	MissionType.RANDOM -> {
		val candidates = ActiveMission.entries.filterNot { it in exclude }
		(candidates.ifEmpty { ActiveMission.entries }).random(random)
	}
}

fun isTypingMatch(input: String, target: String): Boolean =
	input.trim().equals(target.trim(), ignoreCase = true)
