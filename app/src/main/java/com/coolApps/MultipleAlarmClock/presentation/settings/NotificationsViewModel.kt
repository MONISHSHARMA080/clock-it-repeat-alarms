package com.coolApps.MultipleAlarmClock.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.coolApps.MultipleAlarmClock.domain.model.NotificationPreferences
import com.coolApps.MultipleAlarmClock.domain.repository.UserPreferencesRepository
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.NotificationChannelType
import com.coolApps.MultipleAlarmClock.util.NotificationHandler
import com.coolApps.MultipleAlarmClock.util.logD
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class NotificationsViewModel(
	private val userPreferencesRepository: UserPreferencesRepository,
	private val notificationHandler: NotificationHandler,
	private val analytics: Analytics,
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

	private val systemStatus = MutableStateFlow(readSystemNotificationStatus())

	val uiState: StateFlow<NotificationsUiState> = combine(
		userPreferencesRepository.notificationPreferencesStream,
		systemStatus,
	) { preferences, status ->
		NotificationsUiState(
			isPushNotificationsEnabled = preferences.isPushNotificationsEnabled,
			isTrialRemindersEnabled = preferences.isTrialRemindersEnabled,
			areAppNotificationsEnabled = status.areAppNotificationsEnabled,
			isAlarmChannelEnabled = status.isAlarmChannelEnabled,
			isPushChannelEnabled = status.isPushChannelEnabled,
			isTrialChannelEnabled = status.isTrialChannelEnabled,
		)
	}.stateIn(
		scope = viewModelScope,
		started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
		initialValue = NotificationsUiState(
			areAppNotificationsEnabled = systemStatus.value.areAppNotificationsEnabled,
			isAlarmChannelEnabled = systemStatus.value.isAlarmChannelEnabled,
			isPushChannelEnabled = systemStatus.value.isPushChannelEnabled,
			isTrialChannelEnabled = systemStatus.value.isTrialChannelEnabled,
		),
	)

	fun refreshSystemStatus() {
		systemStatus.value = readSystemNotificationStatus()
	}

	fun onPushNotificationsToggled(isEnabled: Boolean) {
		updatePreference("push notification") {
			userPreferencesRepository.setPushNotificationsOptedOut(isOptedOut = !isEnabled)
		}
	}

	fun onTrialRemindersToggled(isEnabled: Boolean) {
		updatePreference("trial reminder") {
			userPreferencesRepository.setTrialRemindersOptedOut(isOptedOut = !isEnabled)
		}
	}

	fun onSystemSettingsOpened(source: String) {
		analytics.captureEvent(
			EVENT_SYSTEM_SETTINGS_OPENED,
			mapOf(PROP_SOURCE to source),
		)
	}

	private fun updatePreference(
		label: String,
		update: suspend () -> NotificationPreferences,
	) {
		viewModelScope.launch(ioDispatcher) {
			try {
				val committed = update()
				analytics.syncNotificationPreferences(
					isPushNotificationsOptedOut = !committed.isPushNotificationsEnabled,
					isTrialRemindersOptedOut = !committed.isTrialRemindersEnabled,
				)
			} catch (e: IOException) {
				logD("Failed to update $label preference: ${e.message.orEmpty()}")
			}
		}
	}

	private fun readSystemNotificationStatus(): SystemNotificationStatus = SystemNotificationStatus(
		areAppNotificationsEnabled = notificationHandler.areAppNotificationsEnabled(),
		isAlarmChannelEnabled = notificationHandler.isChannelEnabled(
			NotificationChannelType.AlarmNotification.channelId,
		),
		isPushChannelEnabled = notificationHandler.isChannelEnabled(
			NotificationChannelType.PushNotification.channelId,
		),
		isTrialChannelEnabled = notificationHandler.isChannelEnabled(
			NotificationChannelType.TrialReminder.channelId,
		),
	)

	private data class SystemNotificationStatus(
		val areAppNotificationsEnabled: Boolean,
		val isAlarmChannelEnabled: Boolean,
		val isPushChannelEnabled: Boolean,
		val isTrialChannelEnabled: Boolean,
	)

	private companion object {
		const val STOP_TIMEOUT_MS = 5_000L
		const val EVENT_SYSTEM_SETTINGS_OPENED = "notification_system_settings_opened"
		const val PROP_SOURCE = "source"
	}
}
