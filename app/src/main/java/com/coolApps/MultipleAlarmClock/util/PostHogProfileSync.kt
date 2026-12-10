package com.coolApps.MultipleAlarmClock.util

import com.coolApps.MultipleAlarmClock.data.billing.EntitlementManager
import com.coolApps.MultipleAlarmClock.di.ApplicationScope
import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.coolApps.MultipleAlarmClock.domain.model.NotificationPreferences
import com.coolApps.MultipleAlarmClock.domain.model.toPostHogUserProperties
import com.coolApps.MultipleAlarmClock.domain.repository.UserPreferencesRepository
import com.google.firebase.installations.FirebaseInstallations
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.io.IOException

@SingleIn(AppScope::class)
@Inject
class PostHogProfileSync(
	private val analytics: Analytics,
	private val userPreferencesRepository: UserPreferencesRepository,
	private val entitlementManager: EntitlementManager,
	@ApplicationScope private val coroutineScope: CoroutineScope,
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
	fun start() {
		coroutineScope.launch(ioDispatcher) {
			if (!analytics.awaitIdentified()) return@launch
			FirebaseInstallations.getInstance().id
				.addOnSuccessListener { fid -> if (!fid.isNullOrBlank()) analytics.setFcmToken(fid) }
				.addOnFailureListener { e -> logD("Failed to fetch Firebase installation ID: ${e.message.orEmpty()}") }

			launch { observeNotificationPreferences() }
			launch { observeTrialStatus() }
		}
	}

	private suspend fun observeNotificationPreferences() {
		try {
			userPreferencesRepository.notificationPreferencesStream
				.distinctUntilChanged()
				.collect { prefs -> analytics.syncUserProperties(prefs.toPostHogUserProperties()) }
		} catch (e: IOException) {
			logD("Failed reading notification preferences stream: ${e.message.orEmpty()}")
		}
	}

	private suspend fun observeTrialStatus() {
		entitlementManager.trialStatus
			.filterNotNull()
			.distinctUntilChanged()
			.collect { status -> syncTrialStatus(status) }
	}

	private suspend fun syncTrialStatus(status: EntitlementManager.TrialStatus) {
		when (status) {
			EntitlementManager.TrialStatus.Inactive -> analytics.syncUserProperties(
				userProperties = mapOf(
					NotificationPreferences.PROP_IS_TRIAL_ACTIVE to false,
					NotificationPreferences.PROP_TRIAL_WILL_RENEW to false,
				),
				unsetProperties = listOf(NotificationPreferences.PROP_TRIAL_EXPIRATION_AT),
			)

			is EntitlementManager.TrialStatus.Active -> {
				val trialProps = mapOf(
					NotificationPreferences.PROP_IS_TRIAL_ACTIVE to true,
					NotificationPreferences.PROP_TRIAL_WILL_RENEW to status.isAutoRenewing,
					NotificationPreferences.PROP_TRIAL_EXPIRATION_AT to status.expirationAtIso,
				)
				val shouldEmitTrialStarted = try {
					status.isAutoRenewing &&
						status.expirationTimeMs > System.currentTimeMillis() &&
						userPreferencesRepository.markTrialStartedReported(status.expirationTimeMs)
				} catch (e: IOException) {
					logD("Failed marking trial_started reported: ${e.message.orEmpty()}")
					false
				}
				if (shouldEmitTrialStarted) {
					analytics.captureEvent(
						event = NotificationPreferences.EVENT_TRIAL_STARTED,
						properties = trialProps,
						userProperties = trialProps,
					)
				} else {
					analytics.syncUserProperties(userProperties = trialProps)
				}
			}
		}
	}
}
