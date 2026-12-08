package com.coolApps.MultipleAlarmClock.data.repository

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import androidx.core.net.toUri
import com.coolApps.MultipleAlarmClock.data.model.AlarmSound
import com.coolApps.MultipleAlarmClock.di.ApplicationContext
import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlin.random.Random

@Inject
class AlarmSoundRepository(
	@ApplicationContext private val context: Context,
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
	fun getAlarmSoundsStream(): Flow<List<AlarmSound>> = flow {
		emit(withContext(ioDispatcher) { queryRingtones() })
	}

	private fun queryRingtones(): List<AlarmSound> {
		val ringtoneManager = RingtoneManager(context).apply { setType(RingtoneManager.TYPE_ALARM) }
		val cursor = ringtoneManager.cursor
		val sounds = mutableListOf<AlarmSound>()
		cursor.use { alarmCursor ->
			while (alarmCursor.moveToNext()) {
				val position = alarmCursor.position
				val title = ringtoneManager.getRingtone(position)?.getTitle(context) ?: "Unknown"
				sounds += AlarmSound(title = title, soundUri = ringtoneManager.getRingtoneUri(position))
			}
		}
		return sounds
	}

	suspend fun getRandomAlarmUri(): Uri = withContext(ioDispatcher) {
		val ringtoneManager = RingtoneManager(context).apply { setType(RingtoneManager.TYPE_ALARM) }
		val randomUri = ringtoneManager.cursor?.use { cursor ->
			if (cursor.count > 0) ringtoneManager.getRingtoneUri(Random.nextInt(cursor.count)) else null
		}
		randomUri ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
	}

	suspend fun resolveSound(uriString: String?): AlarmSound? {
		if (uriString == null) return null
		return withContext(ioDispatcher) {
			val uri = uriString.toUri()
			val title = RingtoneManager.getRingtone(context, uri)?.getTitle(context) ?: return@withContext null
			AlarmSound(title = title, soundUri = uri)
		}
	}
}
