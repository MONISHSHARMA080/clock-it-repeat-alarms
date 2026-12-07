package com.coolApps.MultipleAlarmClock.domain.usecase

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Inject
@SingleIn(AppScope::class)
class AlarmLifecycleLock {
	private val mutex = Mutex()

	suspend fun <T> withLock(action: suspend () -> T): T =
		mutex.withLock {
			withContext(NonCancellable) {
				action()
			}
		}
}
