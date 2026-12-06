package com.coolApps.MultipleAlarmClock.domain.mission

import kotlinx.serialization.Serializable
import kotlin.random.Random

const val DEFAULT_SHAKES = 20
const val DEFAULT_MATH_PROBLEMS = 3
const val DEFAULT_TYPING_PHRASES = 1

@Serializable
enum class MissionType {
	RANDOM,
	SHAKE,
	MATH,
	TYPING,
}

fun MissionType.resolveForRing(
	random: Random = Random.Default,
	exclude: Set<ActiveMission> = emptySet(),
): ActiveMission = when (this) {
	MissionType.SHAKE -> ActiveMission.SHAKE
	MissionType.MATH -> ActiveMission.MATH
	MissionType.TYPING -> ActiveMission.TYPING
	MissionType.RANDOM -> {
		val candidates = ActiveMission.entries.filterNot { it in exclude }
		(candidates.ifEmpty { ActiveMission.entries }).random(random)
	}
}

fun isTypingMatch(input: String, target: String): Boolean =
	input.trim().equals(target.trim(), ignoreCase = true)
