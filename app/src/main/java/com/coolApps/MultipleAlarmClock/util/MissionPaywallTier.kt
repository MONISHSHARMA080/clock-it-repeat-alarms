package com.coolApps.MultipleAlarmClock.util

import com.coolApps.MultipleAlarmClock.domain.mission.MissionType
import java.util.Locale

enum class MissionPaywallTier(
	val variantKey: String,
	val freeMissions: Set<MissionType>,
) {
	ALL_FREE(
		variantKey = "all_free",
		freeMissions = MissionType.entries.toSet(),
	),
	RANDOM_AND_SHAKE_FREE(
		variantKey = "random_and_shake_free",
		freeMissions = setOf(MissionType.RANDOM, MissionType.SHAKE),
	),
	RANDOM_ONLY_FREE(
		variantKey = "random_only_free",
		freeMissions = setOf(MissionType.RANDOM),
	),
	MATH_ONLY_FREE(
		variantKey = "math_only_free",
		freeMissions = setOf(MissionType.MATH),
	),
	ALL_PREMIUM(
		variantKey = "all_premium",
		freeMissions = emptySet(),
	);

	fun isMissionPremium(mission: MissionType): Boolean = mission !in freeMissions

	companion object {
		fun fromVariant(variant: String?): MissionPaywallTier {
			val normalized = variant?.trim()?.lowercase(Locale.ROOT) ?: return ALL_FREE
			return entries.firstOrNull { it.variantKey == normalized } ?: ALL_FREE
		}
	}
}
