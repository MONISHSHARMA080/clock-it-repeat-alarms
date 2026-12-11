package com.coolApps.MultipleAlarmClock.domain.repository

import com.coolApps.MultipleAlarmClock.data.preferences.OnboardingFlow
import com.coolApps.MultipleAlarmClock.data.preferences.Settings
import com.coolApps.MultipleAlarmClock.domain.model.NotificationPreferences
import com.coolApps.MultipleAlarmClock.domain.model.OptionalNotificationCategory
import kotlinx.coroutines.flow.Flow

interface UserPreferencesRepository {
	val firstLaunchStream: Flow<Boolean>
	val notificationPreferencesStream: Flow<NotificationPreferences>
	suspend fun getSettings(): Settings
	suspend fun assignOnboardingFlowIfUnset(flow: OnboardingFlow): OnboardingFlow
	suspend fun markOnboardingFinished(installEpochTimeMs: Long)
	suspend fun recordReviewAttempt(timestampMs: Long)
	suspend fun recordFeedbackPromptAttempt(
		timestampMs: Long,
		alsoMarkReviewAttempted: Boolean = false,
	)
	suspend fun setNotificationCategoryEnabled(
		category: OptionalNotificationCategory,
		isEnabled: Boolean,
	)
	suspend fun markTrialStartedReported(expirationTimeMs: Long): Boolean
}
