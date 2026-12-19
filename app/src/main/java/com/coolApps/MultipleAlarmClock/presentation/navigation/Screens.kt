package com.coolApps.MultipleAlarmClock.presentation.navigation

import androidx.navigation3.runtime.NavKey
import com.coolApps.MultipleAlarmClock.presentation.onboarding.v4.OnboardingStartVariant
import kotlinx.serialization.Serializable

@Serializable
sealed interface Screen : NavKey {
	val screenName: String
	val isOnboarding: Boolean get() = false

	@Serializable
	data class Onboarding(
		val variant: OnboardingStartVariant = OnboardingStartVariant.ClassicProblem,
	) : Screen {
		override val screenName: String
			get() = when (variant) {
				OnboardingStartVariant.ClassicProblem -> "OnboardingScreen"
				OnboardingStartVariant.RepeatingAlarmProblem -> "OnboardingScreen3"
				OnboardingStartVariant.Direct -> "OnboardingScreen4"
			}
		override val isOnboarding: Boolean get() = true
	}

	@Serializable
	data object AlarmContainer : Screen {
		override val screenName = "AlarmContainer"
	}

	@Serializable
	data class AlarmEditRoute(
		val alarmId: Int,
	) : Screen {
		override val screenName = "AlarmEditRoute"
	}

	@Serializable
	data object AlarmCreateRoute : Screen {
		override val screenName = "AlarmCreateRoute"
	}

	@Serializable
	data object SettingsScreen : Screen {
		override val screenName = "SettingsScreen"
	}

	@Serializable
	data object NotificationSettings : Screen {
		override val screenName = "NotificationSettingsScreen"
	}

	@Serializable
	data object CustomerCenter : Screen {
		override val screenName = "CustomerCenter"
	}

	@Serializable
	data object Paywall : Screen {
		override val screenName = "Paywall"
	}
}

@Serializable
sealed interface AlarmFlowRoute : NavKey {
	val screenName: String

	@Serializable
	data object AlarmPicker : AlarmFlowRoute {
		override val screenName = "AlarmPicker"
	}

	@Serializable
	data object AlarmSoundListScreen : AlarmFlowRoute {
		override val screenName = "AlarmSoundListScreen"
	}

	@Serializable
	data object AlarmMissionListScreen : AlarmFlowRoute {
		override val screenName = "AlarmMissionListScreen"
	}
}
