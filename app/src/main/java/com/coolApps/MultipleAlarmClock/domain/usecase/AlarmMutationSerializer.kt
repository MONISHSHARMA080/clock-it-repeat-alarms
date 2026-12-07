package com.coolApps.MultipleAlarmClock.domain.usecase

import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@SingleIn(AppScope::class)
@Inject
class AlarmMutationSerializer(
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
	private val mutex = Mutex()

	suspend fun <T> withExclusiveAccess(block: suspend () -> T): T =
		withContext(ioDispatcher) {
			mutex.withLock {
				block()
			}
		}
}
