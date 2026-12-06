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
	TYPING;

	companion object {
		val playableMissions: List<MissionType> = listOf(SHAKE, MATH, TYPING)

		fun fromFlagValue(raw: String): MissionType? {
			val normalized = raw.trim().uppercase()
			return entries.firstOrNull { it.name == normalized }
		}
	}
}

fun MissionType.resolveForRing(
	random: Random = Random.Default,
	exclude: Set<MissionType> = emptySet(),
): MissionType {
	if (this != MissionType.RANDOM) return this
	val candidates = MissionType.playableMissions.filterNot { it in exclude }
	return (candidates.ifEmpty { MissionType.playableMissions }).random(random)
}

fun isTypingMatch(input: String, target: String): Boolean =
	input.trim().equals(target.trim(), ignoreCase = true)
