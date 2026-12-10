package com.coolApps.MultipleAlarmClock.util

import com.coolApps.MultipleAlarmClock.data.billing.EntitlementManager
import com.coolApps.MultipleAlarmClock.di.ApplicationScope
import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.coolApps.MultipleAlarmClock.domain.model.PostHogNotificationProps
import com.coolApps.MultipleAlarmClock.domain.model.TrialStatus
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
import kotlinx.coroutines.supervisorScope
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

@SingleIn(AppScope::class)
@Inject
class PostHogProfileSync(
	private val analytics: Analytics,
	private val userPreferencesRepository: UserPreferencesRepository,
	private val entitlementManager: EntitlementManager,
	@ApplicationScope private val coroutineScope: CoroutineScope,
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
	private val started = AtomicBoolean(false)

	fun start() {
		if (!started.compareAndSet(false, true)) return
		coroutineScope.launch(ioDispatcher) {
			if (!analytics.awaitIdentified()) return@launch
			syncPushInstallationId()
			supervisorScope {
				launch { observeNotificationPreferences() }
				launch { observeTrialStatus() }
			}
		}
	}

	private fun syncPushInstallationId() {
		FirebaseInstallations.getInstance().id
			.addOnSuccessListener { fid ->
				if (!fid.isNullOrBlank()) {
					analytics.setFcmToken(fid)
				}
			}
			.addOnFailureListener { error ->
				logD("Failed to fetch Firebase installation ID: ${error.message.orEmpty()}")
			}
	}

	private suspend fun observeNotificationPreferences() {
		try {
			userPreferencesRepository.notificationPreferencesStream
				.distinctUntilChanged()
				.collect { prefs ->
					analytics.syncUserProperties(prefs.toPostHogUserProperties())
				}
		} catch (e: IOException) {
			logD("Failed reading notification preferences stream: ${e.message.orEmpty()}")
		}
	}

	private suspend fun observeTrialStatus() {
		entitlementManager.trialStatus
			.filterNotNull()
			.distinctUntilChanged()
			.collect { status ->
				syncTrialStatus(status)
			}
	}

	private suspend fun syncTrialStatus(status: TrialStatus) {
		when (status) {
			TrialStatus.Inactive -> {
				analytics.syncUserProperties(
					userProperties = mapOf(
						PostHogNotificationProps.IS_TRIAL_ACTIVE to false,
						PostHogNotificationProps.TRIAL_WILL_RENEW to false,
					),
					unsetProperties = listOf(PostHogNotificationProps.TRIAL_EXPIRATION_AT),
				)
			}

			is TrialStatus.Active -> {
				val trialProps = mapOf(
					PostHogNotificationProps.IS_TRIAL_ACTIVE to true,
					PostHogNotificationProps.TRIAL_WILL_RENEW to status.isAutoRenewing,
					PostHogNotificationProps.TRIAL_EXPIRATION_AT to status.expirationAtIso,
				)
				val shouldEmitTrialStarted = status.isAutoRenewing &&
					status.expirationTimeMs > System.currentTimeMillis() &&
					tryMarkTrialStartedReported(status.expirationTimeMs)

				if (shouldEmitTrialStarted) {
					analytics.captureEvent(
						event = PostHogNotificationProps.EVENT_TRIAL_STARTED,
						properties = trialProps,
						userProperties = trialProps,
					)
				} else {
					analytics.syncUserProperties(userProperties = trialProps)
				}
			}
		}
	}

	private suspend fun tryMarkTrialStartedReported(expirationTimeMs: Long): Boolean = try {
		userPreferencesRepository.markTrialStartedReported(expirationTimeMs)
	} catch (e: IOException) {
		logD("Failed marking trial_started reported: ${e.message.orEmpty()}")
		false
	}
}
