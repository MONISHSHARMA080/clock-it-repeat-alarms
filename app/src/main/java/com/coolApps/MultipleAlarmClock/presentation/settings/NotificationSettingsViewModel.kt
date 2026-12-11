package com.coolApps.MultipleAlarmClock.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.coolApps.MultipleAlarmClock.domain.model.NotificationPreferences
import com.coolApps.MultipleAlarmClock.domain.model.OptionalNotificationCategory
import com.coolApps.MultipleAlarmClock.domain.repository.UserPreferencesRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class NotificationSettingsViewModel(
	private val userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

	val preferences: StateFlow<NotificationPreferences> =
		userPreferencesRepository.notificationPreferencesStream.stateIn(
			scope = viewModelScope,
			started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
			initialValue = NotificationPreferences(),
		)

	fun setCategoryEnabled(
		category: OptionalNotificationCategory,
		isEnabled: Boolean,
	) {
		viewModelScope.launch {
			userPreferencesRepository.setNotificationCategoryEnabled(
				category = category,
				isEnabled = isEnabled,
			)
		}
	}

	private companion object {
		const val STOP_TIMEOUT_MS = 5_000L
	}
}
