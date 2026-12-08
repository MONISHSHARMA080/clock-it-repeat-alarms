package com.coolApps.MultipleAlarmClock.presentation.settings

import androidx.lifecycle.ViewModel
import com.coolApps.MultipleAlarmClock.data.billing.EntitlementManager
import com.coolApps.MultipleAlarmClock.util.Analytics
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.StateFlow

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class SettingsViewModel(
	private val analytics: Analytics,
	entitlementManager: EntitlementManager,
) : ViewModel() {

	val isPremium: StateFlow<Boolean> = entitlementManager.isPremium

	fun submitFeedback(feedback: String) {
		analytics.captureEvent(
			"feedback given",
			mapOf("feedback" to feedback),
		)
	}

	fun captureEvent(title: String, properties: Map<String, Any>) {
		analytics.captureEvent(title, properties)
	}
}