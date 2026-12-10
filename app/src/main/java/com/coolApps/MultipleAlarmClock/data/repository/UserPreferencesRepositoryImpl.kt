package com.coolApps.MultipleAlarmClock.data.repository

import androidx.datastore.core.DataStore
import com.coolApps.MultipleAlarmClock.data.preferences.OnboardingFlow
import com.coolApps.MultipleAlarmClock.data.preferences.Settings
import com.coolApps.MultipleAlarmClock.domain.model.NotificationPreferences
import com.coolApps.MultipleAlarmClock.domain.repository.UserPreferencesRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class UserPreferencesRepositoryImpl(
	private val dataStore: DataStore<Settings>,
) : UserPreferencesRepository {

	override val firstLaunchStream: Flow<Boolean> = dataStore.data.map { it.isFirstLaunch }

	override val notificationPreferencesStream: Flow<NotificationPreferences> = dataStore.data.map { prefs ->
		prefs.toNotificationPreferences()
	}

	override suspend fun getSettings(): Settings = dataStore.data.first()

	override suspend fun assignOnboardingFlowIfUnset(flow: OnboardingFlow): OnboardingFlow {
		return dataStore.updateData { prefs ->
			if (
				prefs.onboardingFlow == OnboardingFlow.ONBOARDING_FLOW_UNSPECIFIED ||
				prefs.onboardingFlow == OnboardingFlow.UNRECOGNIZED
			) {
				prefs.toBuilder().setOnboardingFlow(flow).build()
			} else {
				prefs
			}
		}.onboardingFlow
	}

	override suspend fun markOnboardingFinished(installEpochTimeMs: Long) {
		dataStore.updateData { prefs ->
			prefs.toBuilder().apply {
				isFirstLaunch = false
				if (prefs.installEpochTimeMs == 0L) {
					this.installEpochTimeMs = installEpochTimeMs
				}
			}.build()
		}
	}

	override suspend fun recordReviewAttempt(timestampMs: Long) {
		dataStore.updateData { prefs ->
			prefs.toBuilder().setLastReviewAttemptedAt(timestampMs).build()
		}
	}

	override suspend fun recordFeedbackPromptAttempt(
		timestampMs: Long,
		alsoMarkReviewAttempted: Boolean,
	) {
		dataStore.updateData { prefs ->
			prefs.toBuilder().apply {
				lastFeedbackPromptAttemptedAt = timestampMs
				if (alsoMarkReviewAttempted) {
					lastReviewAttemptedAt = timestampMs
				}
			}.build()
		}
	}

	override suspend fun setPushNotificationsOptedOut(isOptedOut: Boolean): NotificationPreferences {
		return dataStore.updateData { prefs ->
			prefs.toBuilder().setPushNotificationsOptedOut(isOptedOut).build()
		}.toNotificationPreferences()
	}

	override suspend fun setTrialRemindersOptedOut(isOptedOut: Boolean): NotificationPreferences {
		return dataStore.updateData { prefs ->
			prefs.toBuilder().setTrialRemindersOptedOut(isOptedOut).build()
		}.toNotificationPreferences()
	}

	override suspend fun recordTrackedTrialPurchaseIfNew(purchaseEpochMs: Long): Boolean {
		var isNewlyRecorded = false
		dataStore.updateData { prefs ->
			if (prefs.lastTrackedTrialPurchaseMs == purchaseEpochMs) {
				isNewlyRecorded = false
				prefs
			} else {
				isNewlyRecorded = true
				prefs.toBuilder().setLastTrackedTrialPurchaseMs(purchaseEpochMs).build()
			}
		}
		return isNewlyRecorded
	}

	private fun Settings.toNotificationPreferences(): NotificationPreferences = NotificationPreferences(
		isPushNotificationsEnabled = !pushNotificationsOptedOut,
		isTrialRemindersEnabled = !trialRemindersOptedOut,
	)
}
