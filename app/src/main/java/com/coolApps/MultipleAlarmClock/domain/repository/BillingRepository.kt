package com.coolApps.MultipleAlarmClock.domain.repository

import com.coolApps.MultipleAlarmClock.domain.model.BillingError
import com.coolApps.MultipleAlarmClock.util.Result
import com.revenuecat.purchases.Offering

interface BillingRepository {
	suspend fun getOfferingForPlacement(placementId: String): Result<Offering?, BillingError>
}
