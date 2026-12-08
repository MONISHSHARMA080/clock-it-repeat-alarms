package com.coolApps.MultipleAlarmClock.receiver

import com.coolApps.MultipleAlarmClock.presentation.trigger.AlarmActivityIntentData
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Inject
@SingleIn(AppScope::class)
class AlarmSessionManager {
	sealed interface DismissOutcome {
		data object QueueEmpty : DismissOutcome
		data class PromotedNext(val session: ActiveAlarmSession) : DismissOutcome
		data object RemovedQueued : DismissOutcome
	}

	private val lock = Any()
	private val queue = LinkedHashMap<Pair<Int, Long>, ActiveAlarmSession>()
	private val _activeAlarm = MutableStateFlow<ActiveAlarmSession?>(null)
	val activeAlarm: StateFlow<ActiveAlarmSession?> = _activeAlarm.asStateFlow()
	private val _playbackState = MutableStateFlow<PlayAlarm.PlaybackState>(PlayAlarm.PlaybackState.Idle)
	val playbackState: StateFlow<PlayAlarm.PlaybackState> = _playbackState.asStateFlow()

	fun updatePlaybackState(state: PlayAlarm.PlaybackState) {
		_playbackState.value = state
	}

	fun enqueue(
		intentData: AlarmActivityIntentData,
		startedElapsedRealtimeMs: Long,
		ringDurationMinutes: Int,
	): ActiveAlarmSession? = synchronized(lock) {
		val key = intentData.ringKey
		if (queue.containsKey(key)) return@synchronized null
		val isQueueEmpty = queue.isEmpty()
		val session = ActiveAlarmSession(
			intentData = intentData,
			startedElapsedRealtimeMs = startedElapsedRealtimeMs,
			ringDurationMinutes = ringDurationMinutes.coerceAtLeast(1),
		)
		queue[key] = session
		if (isQueueEmpty) {
			_activeAlarm.value = session
			session
		} else {
			null
		}
	}

	fun updateSession(
		ringKey: Pair<Int, Long>,
		transform: (ActiveAlarmSession) -> ActiveAlarmSession,
	): ActiveAlarmSession? = synchronized(lock) {
		val existing = queue[ringKey] ?: return@synchronized null
		val updated = transform(existing)
		queue[ringKey] = updated
		if (_activeAlarm.value?.ringKey == ringKey) {
			_activeAlarm.value = updated
		}
		updated
	}

	fun dismiss(
		ringKey: Pair<Int, Long>,
		nowElapsedRealtimeMs: Long,
	): DismissOutcome = synchronized(lock) {
		val isHead = _activeAlarm.value?.ringKey == ringKey
		queue.remove(ringKey)
		val nextHead = queue.values.firstOrNull()
		if (nextHead == null) {
			_activeAlarm.value = null
			return@synchronized DismissOutcome.QueueEmpty
		}
		if (isHead) {
			val promoted = nextHead.copy(startedElapsedRealtimeMs = nowElapsedRealtimeMs)
			queue[promoted.ringKey] = promoted
			_activeAlarm.value = promoted
			DismissOutcome.PromotedNext(promoted)
		} else {
			DismissOutcome.RemovedQueued
		}
	}

	fun clear() = synchronized(lock) {
		queue.clear()
		_activeAlarm.value = null
		_playbackState.value = PlayAlarm.PlaybackState.Idle
	}
}
