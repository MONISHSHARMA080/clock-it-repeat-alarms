package com.coolApps.MultipleAlarmClock.presentation.onboarding.components

import androidx.annotation.StringRes
import com.coolApps.MultipleAlarmClock.R

internal enum class UserStruggle(
	@param:StringRes val titleRes: Int,
	@param:StringRes val descriptionRes: Int,
	val analyticsString: String,
) {
	WAKING_UP(
		titleRes = R.string.onboarding_struggle_waking_up,
		descriptionRes = R.string.onboarding_struggle_waking_up_desc,
		analyticsString = "Waking up on time",
	),
	BEING_ON_TIME(
		titleRes = R.string.onboarding_struggle_being_on_time,
		descriptionRes = R.string.onboarding_struggle_being_on_time_desc,
		analyticsString = "Being on time",
	),
	HEAVY_SLEEPER(
		titleRes = R.string.onboarding_struggle_heavy_sleeper,
		descriptionRes = R.string.onboarding_struggle_heavy_sleeper_desc,
		analyticsString = "Heavy sleeper",
	),
	IGNORING_ALARMS(
		titleRes = R.string.onboarding_struggle_ignoring_alarms,
		descriptionRes = R.string.onboarding_struggle_ignoring_alarms_desc,
		analyticsString = "Ignoring alarms",
	),
	FORGETTING_THINGS(
		titleRes = R.string.onboarding_struggle_forgetting,
		descriptionRes = R.string.onboarding_struggle_forgetting_desc,
		analyticsString = "Forgetting things",
	),
}
