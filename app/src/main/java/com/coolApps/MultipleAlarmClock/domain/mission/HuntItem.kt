package com.coolApps.MultipleAlarmClock.domain.mission

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable
enum class HuntItem(
	val acceptedLabels: Set<String>,
) {
	SINK(acceptedLabels = setOf("sink")),
	CUP(acceptedLabels = setOf("cup", "tableware", "saucer", "coffee", "cappuccino")),
	CHAIR(acceptedLabels = setOf("chair", "armrest")),
	SHOE(acceptedLabels = setOf("shoe", "sneakers")),
	CURTAIN(acceptedLabels = setOf("curtain")),
	DESK(acceptedLabels = setOf("desk")),
	COUCH(acceptedLabels = setOf("couch", "loveseat")),
	KITCHEN(acceptedLabels = setOf("kitchen", "countertop", "cookware and bakeware", "cutlery")),
	SHELF(acceptedLabels = setOf("shelf", "drawer", "cabinetry")),
	PLANT(acceptedLabels = setOf("plant", "flowerpot", "flower")),
	BAG(acceptedLabels = setOf("bag", "handbag")),
	COMPUTER(acceptedLabels = setOf("computer", "television"));

	companion object {
		fun pickRandom(
			random: Random = Random.Default,
			exclude: Set<HuntItem> = emptySet(),
		): HuntItem {
			val candidates = entries.filter { it !in exclude }.ifEmpty { entries }
			return candidates[random.nextInt(candidates.size)]
		}
	}
}

fun HuntItem?.forMission(mission: MissionType?): HuntItem? = takeIf { mission == MissionType.ITEM_HUNT }
