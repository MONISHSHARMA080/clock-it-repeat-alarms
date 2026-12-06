package com.coolApps.MultipleAlarmClock.receiver

import com.coolApps.MultipleAlarmClock.presentation.trigger.AlarmActivityIntentData

data class ActiveAlarmSession(
	val intentData: AlarmActivityIntentData,
	val startedElapsedRealtimeMs: Long,
	val ringDurationMinutes: Int,
) {
	val ringKey: Pair<Int, Long>
		get() = intentData.ringKey
}
