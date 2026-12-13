package com.coolApps.MultipleAlarmClock.data.repository

import com.coolApps.MultipleAlarmClock.di.IoDispatcher
import com.coolApps.MultipleAlarmClock.domain.model.BillingError
import com.coolApps.MultipleAlarmClock.domain.repository.BillingRepository
import com.coolApps.MultipleAlarmClock.util.Result
import com.coolApps.MultipleAlarmClock.util.logD
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.awaitOfferings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class BillingRepositoryImpl(
	@IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : BillingRepository {

	override suspend fun getOfferingForPlacement(placementId: String): Result<Offering?, BillingError> =
		withContext(ioDispatcher) {
			if (!Purchases.isConfigured) {
				return@withContext Result.Failure(BillingError.NotConfigured)
			}
			try {
				val offerings = Purchases.sharedInstance.awaitOfferings()
				val serving = offerings.getCurrentOfferingForPlacement(placementId)
					?: offerings.current
				Result.Success(serving)
			} catch (e: PurchasesException) {
				logD("[$TAG] Failed to fetch offerings for placement=$placementId: $e")
				Result.Failure(
					BillingError.FetchFailed(
						placementId = placementId,
						message = e.message,
						cause = e,
					),
				)
			}
		}

	private companion object {
		const val TAG = "BillingRepository"
	}
}
