package com.coolApps.MultipleAlarmClock.presentation.onboarding.components

import androidx.annotation.StringRes
import com.coolApps.MultipleAlarmClock.R

internal enum class UserStruggle(
	@param:StringRes val titleRes: Int,
	val analyticsString: String,
) {
	WAKING_UP(
		titleRes = R.string.onboarding_struggle_waking_up,
		analyticsString = "Waking up on time",
	),
	BEING_ON_TIME(
		titleRes = R.string.onboarding_struggle_being_on_time,
		analyticsString = "Being on time",
	),
	HEAVY_SLEEPER(
		titleRes = R.string.onboarding_struggle_heavy_sleeper,
		analyticsString = "Heavy sleeper",
	),
	IGNORING_ALARMS(
		titleRes = R.string.onboarding_struggle_ignoring_alarms,
		analyticsString = "Ignoring alarms",
	),
	FORGETTING_THINGS(
		titleRes = R.string.onboarding_struggle_forgetting,
		analyticsString = "Forgetting things",
	),
}
