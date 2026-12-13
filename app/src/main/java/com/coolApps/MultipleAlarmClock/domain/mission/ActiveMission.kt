package com.coolApps.MultipleAlarmClock.domain.mission

enum class ActiveMission(val isCameraRequired: Boolean = false) {
	SHAKE,
	MATH,
	TYPING,
	ITEM_HUNT(isCameraRequired = true),
	PUSH_UPS(isCameraRequired = true),
	;

	companion object {
		val cameraMissions: List<ActiveMission> = entries.filter { it.isCameraRequired }
	}
}
