package com.coolApps.MultipleAlarmClock.presentation.picker.missions

import androidx.annotation.StringRes
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType

enum class AlarmMission(
	val id: String,
	val analyticsName: String,
	@param:StringRes val titleRes: Int,
	@param:StringRes val descriptionRes: Int,
	val missionType: MissionType,
	val isComingSoon: Boolean = false,
) {
	RANDOM(
		id = "random",
		analyticsName = "Random",
		titleRes = R.string.mission_random_title,
		descriptionRes = R.string.mission_random_desc,
		missionType = MissionType.RANDOM,
	),
	SHAKE(
		id = "shake",
		analyticsName = "Shake",
		titleRes = R.string.mission_shake_title,
		descriptionRes = R.string.mission_shake_desc,
		missionType = MissionType.SHAKE,
	),
	TYPING(
		id = "typing",
		analyticsName = "Typing",
		titleRes = R.string.mission_typing_title,
		descriptionRes = R.string.mission_typing_desc,
		missionType = MissionType.TYPING,
	),
	MATH(
		id = "math",
		analyticsName = "Math",
		titleRes = R.string.mission_math_title,
		descriptionRes = R.string.mission_math_desc,
		missionType = MissionType.MATH,
	),
	ITEM_HUNT(
		id = "item_hunt",
		analyticsName = "Item hunt",
		titleRes = R.string.mission_item_hunt_title,
		descriptionRes = R.string.mission_item_hunt_desc,
		missionType = MissionType.ITEM_HUNT,
	),
	PUSH_UPS(
		id = "push_ups",
		analyticsName = "Push-ups",
		titleRes = R.string.mission_push_ups_title,
		descriptionRes = R.string.mission_push_ups_desc,
		missionType = MissionType.PUSH_UPS,
		isComingSoon = true,
	);

	companion object {
		fun fromType(type: MissionType): AlarmMission = when (type) {
			MissionType.RANDOM -> RANDOM
			MissionType.SHAKE -> SHAKE
			MissionType.TYPING -> TYPING
			MissionType.MATH -> MATH
			MissionType.ITEM_HUNT -> ITEM_HUNT
			MissionType.PUSH_UPS -> PUSH_UPS
		}

		fun fromSelectableType(type: MissionType?): AlarmMission? =
			type?.let(::fromType)?.takeUnless { it.isComingSoon }
	}
}
