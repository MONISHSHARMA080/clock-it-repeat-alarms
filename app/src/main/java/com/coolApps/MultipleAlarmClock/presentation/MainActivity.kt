package com.coolApps.MultipleAlarmClock.presentation

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.coolApps.MultipleAlarmClock.BuildConfig
import com.coolApps.MultipleAlarmClock.data.background.EngagementScheduler
import com.coolApps.MultipleAlarmClock.data.preferences.OnboardingFlow
import com.coolApps.MultipleAlarmClock.presentation.navigation.NavigationStack
import com.coolApps.MultipleAlarmClock.presentation.navigation.NavigationViewModel
import com.coolApps.MultipleAlarmClock.presentation.navigation.Screen
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.NotificationHandler
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.android.ActivityKey
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory
import kotlinx.coroutines.launch

@Inject
@ContributesIntoMap(AppScope::class, binding<Activity>())
@ActivityKey
class MainActivity(
	private val analytics: Analytics,
	private val notificationHandler: NotificationHandler,
	private val metroViewModelFactory: MetroViewModelFactory,
) : ComponentActivity() {

	private val navViewModel: NavigationViewModel by viewModels { metroViewModelFactory }
	private var deepLinkScreen by mutableStateOf<Screen?>(null)

	override fun onCreate(savedInstanceState: Bundle?) {
		val splashScreen = installSplashScreen()
		super.onCreate(savedInstanceState)
		splashScreen.setKeepOnScreenCondition {
			val isFirstLaunch = navViewModel.firstLaunchState.value
			isFirstLaunch == null ||
				(isFirstLaunch && navViewModel.onboardingFlow.value == OnboardingFlow.ONBOARDING_FLOW_UNSPECIFIED)
		}
		deepLinkScreen = parseDeepLinkIntent(intent)

		lifecycleScope.launch {
			notificationHandler.createNotificationChannels()
			EngagementScheduler.ensureScheduled(this@MainActivity, analytics.getEngagementConfig())
		}

		enableEdgeToEdge()
		setContent {
			CompositionLocalProvider(LocalMetroViewModelFactory provides metroViewModelFactory) {
				ExpressiveAlarmTheme {
					NavigationStack(
						navViewModel = navViewModel,
						deepLinkScreen = deepLinkScreen,
						onConsumeDeepLink = { deepLinkScreen = null },
					)
				}
			}
		}
	}

	override fun onNewIntent(intent: Intent) {
		super.onNewIntent(intent)
		setIntent(intent)
		parseDeepLinkIntent(intent)?.let { deepLinkScreen = it }
	}

	fun parseDeepLinkIntent(intent: Intent?): Screen? {
		if (intent == null || intent.action != Intent.ACTION_VIEW) return null
		val data: Uri = intent.data ?: return null
		if (data.scheme != "alarmapp") return null
		logD("Deep link data=$data")
		return when (data.host) {
			"home" -> Screen.AlarmContainer
			"settings" -> Screen.SettingsScreen
			"create" -> Screen.AlarmCreateRoute
			"onboarding" -> Screen.OnboardingScreen
			"onboarding3" -> Screen.OnboardingScreen3
			"onboarding4" -> Screen.OnboardingScreen4
			else -> null
		}
	}
}

fun logD(message: String) {
	if (BuildConfig.DEBUG) Log.d("AAAAA", message)
}
