package com.coolApps.MultipleAlarmClock.domain.usecase

import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.coolApps.MultipleAlarmClock.domain.model.AlarmControllerError
import com.coolApps.MultipleAlarmClock.util.Result
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@SingleIn(AppScope::class)
@Inject
class AlarmMutationSerializer(
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
	private val mutex = Mutex()

	suspend fun <T, E : AlarmControllerError> runExclusive(
		mapException: (Throwable) -> E,
		block: suspend () -> Result<T, E>,
	): Result<T, E> = withContext(ioDispatcher) {
		mutex.withLock {
			withContext(NonCancellable) {
				Result.runCatching(mapException) { block() }.fold(
					onSuccess = { it },
					onError = { Result.Failure(it) },
				)
			}
		}
	}
}
