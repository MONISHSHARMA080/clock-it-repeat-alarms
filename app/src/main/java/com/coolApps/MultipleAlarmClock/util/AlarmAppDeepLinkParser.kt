package com.coolApps.MultipleAlarmClock.util

import android.net.Uri
import com.coolApps.MultipleAlarmClock.presentation.navigation.Screen
import com.coolApps.MultipleAlarmClock.presentation.onboarding.v4.OnboardingStartVariant

private const val ALARM_APP_SCHEME = "alarmapp"

private val ALARM_APP_HOST_TO_SCREEN: Map<String, Screen> = mapOf(
	"home" to Screen.AlarmContainer,
	"settings" to Screen.SettingsScreen,
	"notifications" to Screen.NotificationSettings,
	"create" to Screen.AlarmCreateRoute,
	"customercenter" to Screen.CustomerCenter,
	"paywall" to Screen.Paywall,
	"onboarding" to Screen.Onboarding(OnboardingStartVariant.ClassicProblem),
	"onboarding3" to Screen.Onboarding(OnboardingStartVariant.RepeatingAlarmProblem),
	"onboarding4" to Screen.Onboarding(OnboardingStartVariant.Direct),
)

fun parseAlarmAppDeepLink(uri: Uri?): Screen? {
	if (uri == null || uri.scheme?.lowercase() != ALARM_APP_SCHEME) return null
	return ALARM_APP_HOST_TO_SCREEN[uri.host?.lowercase()]
}

fun parseAlarmAppTargetScreen(target: String?): Screen? {
	if (target.isNullOrBlank()) return null
	return ALARM_APP_HOST_TO_SCREEN[target.trim().lowercase()]
}
