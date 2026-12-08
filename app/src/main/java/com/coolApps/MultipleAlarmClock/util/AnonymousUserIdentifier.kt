package com.coolApps.MultipleAlarmClock.util

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.coolApps.MultipleAlarmClock.domain.repository.UserPreferencesRepository
import com.coolApps.MultipleAlarmClock.di.ApplicationContext
import com.coolApps.MultipleAlarmClock.di.ApplicationScope
import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.google.android.gms.appset.AppSet
import com.google.android.gms.appset.AppSetIdInfo
import com.posthog.PostHog
import com.revenuecat.purchases.Purchases
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Instant
import java.util.UUID

@Inject
@SingleIn(AppScope::class)
class AnonymousUserIdentifier(
	@ApplicationContext private val context: Context,
	private val userPreferencesRepository: UserPreferencesRepository,
	@ApplicationScope private val coroutineScope: CoroutineScope,
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
	fun identify() {
		val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
		AppSet.getClient(context).appSetIdInfo.addOnCompleteListener { task ->
			val info: AppSetIdInfo? = if (task.isSuccessful) task.result else null
			val userId = resolveAnonymousId(prefs, info)
			coroutineScope.launch(ioDispatcher) {
				identifyInPostHog(userId, info)
				linkRevenueCat(userId, prefs)
			}
		}
	}

	private fun resolveAnonymousId(prefs: SharedPreferences, info: AppSetIdInfo?): String {
		val existingId = info?.id ?: prefs.getString(KEY_ANONYMOUS_USER_ID, null)
		if (existingId != null) return existingId
		val generatedId = UUID.randomUUID().toString()
		prefs.edit { putString(KEY_ANONYMOUS_USER_ID, generatedId) }
		return generatedId
	}

	private suspend fun identifyInPostHog(userId: String, info: AppSetIdInfo?) {
		val installedAtIso = resolveInstalledAtIso()
		val userProperties = buildUserProperties(info)
		PostHog.identify(
			distinctId = userId,
			userProperties = userProperties,
			userPropertiesSetOnce = mapOf(PROP_INSTALLED_AT to installedAtIso),
		)
	}

	private suspend fun resolveInstalledAtIso(): String {
		val storedInstallMs = try {
			userPreferencesRepository.getSettings().installEpochTimeMs
		} catch (e: IOException) {
			logD("Failed to read installEpochTimeMs: ${e.message.orEmpty()}")
			0L
		}
		val installEpochMs = if (storedInstallMs > 0L) storedInstallMs else getFirstInstallTimeMs(context)
		return if (installEpochMs > 0L) {
			Instant.ofEpochMilli(installEpochMs).toString()
		} else {
			Instant.now().toString()
		}
	}

	private fun buildUserProperties(info: AppSetIdInfo?): Map<String, Any> {
		if (info == null) return mapOf(PROP_ID_SOURCE to ID_SOURCE_UUID_FALLBACK)
		val scope = if (info.scope == AppSetIdInfo.SCOPE_APP) SCOPE_APP else SCOPE_DEVELOPER
		return mapOf(
			PROP_APP_SET_ID_SCOPE to scope,
			PROP_ID_SOURCE to ID_SOURCE_APP_SET_ID,
		)
	}

	private fun linkRevenueCat(userId: String, prefs: SharedPreferences) {
		if (!Purchases.isConfigured) {
			logD("RevenueCat not configured, skipping link")
			return
		}
		val purchases = Purchases.sharedInstance
		purchases.setPostHogUserId(userId)

		val rcId = purchases.appUserID
		val aliasKey = "$KEY_RC_ALIASED_PREFIX$rcId"
		if (!prefs.getBoolean(aliasKey, false)) {
			PostHog.alias(rcId)
			prefs.edit { putBoolean(aliasKey, true) }
		}
	}

	private companion object {
		const val PREFS_NAME = "alarm_app_prefs"
		const val KEY_ANONYMOUS_USER_ID = "anonymous_user_id"
		const val KEY_RC_ALIASED_PREFIX = "rc_aliased_"
		const val PROP_APP_SET_ID_SCOPE = "app_set_id_scope"
		const val PROP_ID_SOURCE = "id_source"
		const val PROP_INSTALLED_AT = "installed_at"
		const val ID_SOURCE_APP_SET_ID = "app_set_id"
		const val ID_SOURCE_UUID_FALLBACK = "uuid_fallback"
		const val SCOPE_APP = "app"
		const val SCOPE_DEVELOPER = "developer"
	}
}
