package com.coolApps.MultipleAlarmClock.presentation

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.coolApps.MultipleAlarmClock.data.ads.MobileAdsInitializer
import com.coolApps.MultipleAlarmClock.data.preferences.OnboardingFlow
import com.coolApps.MultipleAlarmClock.presentation.navigation.NavigationStack
import com.coolApps.MultipleAlarmClock.presentation.navigation.NavigationViewModel
import com.coolApps.MultipleAlarmClock.presentation.navigation.Screen
import com.coolApps.MultipleAlarmClock.util.logD
import com.coolApps.MultipleAlarmClock.util.parseAlarmAppDeepLink
import com.coolApps.MultipleAlarmClock.util.parseAlarmAppTargetScreen
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.android.ActivityKey
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory

@Inject
@ContributesIntoMap(AppScope::class, binding<Activity>())
@ActivityKey
class MainActivity(
	private val metroViewModelFactory: MetroViewModelFactory,
	private val mobileAdsInitializer: MobileAdsInitializer,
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
		if (savedInstanceState == null) {
			intent?.let(navViewModel::capturePushNotificationOpened)
		}
		deepLinkScreen = parseDeepLinkIntent(intent)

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
		mobileAdsInitializer.scheduleAfterFirstFrame(window.decorView)
	}

	override fun onNewIntent(intent: Intent) {
		super.onNewIntent(intent)
		setIntent(intent)
		navViewModel.capturePushNotificationOpened(intent)
		parseDeepLinkIntent(intent)?.let { deepLinkScreen = it }
	}

	fun parseDeepLinkIntent(intent: Intent?): Screen? {
		if (intent == null) return null
		val viewScreen = if (intent.action == Intent.ACTION_VIEW) {
			parseAlarmAppDeepLink(intent.data)
		} else {
			null
		}
		val screen = viewScreen
			?: parseAlarmAppDeepLink(intent.getStringExtra(EXTRA_LINK)?.toUri())
			?: parseAlarmAppTargetScreen(intent.getStringExtra(EXTRA_TARGET_SCREEN))
		if (screen != null) {
			logD("Deep link resolved=$screen data=${intent.data}")
		}
		return screen
	}

	private companion object {
		const val EXTRA_LINK = "link"
		const val EXTRA_TARGET_SCREEN = "target_screen"
	}
}
