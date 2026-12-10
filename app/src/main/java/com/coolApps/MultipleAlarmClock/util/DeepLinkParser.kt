package com.coolApps.MultipleAlarmClock.util

import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import com.coolApps.MultipleAlarmClock.presentation.navigation.Screen
import com.coolApps.MultipleAlarmClock.presentation.onboarding.v4.OnboardingStartVariant
import java.util.Locale

object DeepLinkParser {
	private const val SCHEME = "alarmapp"
	private const val EXTRA_LINK = "link"
	private const val EXTRA_TARGET_SCREEN = "target_screen"

	fun parseIntent(intent: Intent?): Screen? {
		if (intent == null) return null
		val uriScreen = if (intent.action == Intent.ACTION_VIEW) parseUri(intent.data) else null
		if (uriScreen != null) return uriScreen

		val extraLink = intent.getStringExtra(EXTRA_LINK)
		val linkScreen = parseUriString(extraLink)
		if (linkScreen != null) return linkScreen

		return parseTargetScreen(intent.getStringExtra(EXTRA_TARGET_SCREEN))
	}

	fun parseUriString(rawUri: String?): Screen? {
		if (rawUri.isNullOrBlank()) return null
		return parseUri(rawUri.trim().toUri())
	}

	fun parseUri(uri: Uri?): Screen? {
		if (uri == null || uri.scheme != SCHEME) return null
		logD("Deep link data=$uri")
		return parseHostOrRoute(uri.host)
	}

	fun parseTargetScreen(targetScreen: String?): Screen? {
		if (targetScreen.isNullOrBlank()) return null
		return parseHostOrRoute(targetScreen.trim())
	}

	fun toUri(screen: Screen): Uri = when (screen) {
		is Screen.AlarmContainer -> "$SCHEME://home".toUri()
		is Screen.SettingsScreen -> "$SCHEME://settings".toUri()
		is Screen.NotificationsScreen -> "$SCHEME://notifications".toUri()
		is Screen.AlarmEditRoute, is Screen.AlarmCreateRoute -> "$SCHEME://create".toUri()
		is Screen.Onboarding -> "$SCHEME://onboarding".toUri()
		is Screen.CustomerCenter -> "$SCHEME://customercenter".toUri()
	}

	private fun parseHostOrRoute(route: String?): Screen? = when (route?.lowercase(Locale.ROOT)) {
		"home" -> Screen.AlarmContainer
		"settings" -> Screen.SettingsScreen
		"notifications" -> Screen.NotificationsScreen
		"create" -> Screen.AlarmCreateRoute
		"customercenter" -> Screen.CustomerCenter
		"onboarding" -> Screen.Onboarding(OnboardingStartVariant.ClassicProblem)
		"onboarding3" -> Screen.Onboarding(OnboardingStartVariant.RepeatingAlarmProblem)
		"onboarding4" -> Screen.Onboarding(OnboardingStartVariant.Direct)
		else -> null
	}
}
