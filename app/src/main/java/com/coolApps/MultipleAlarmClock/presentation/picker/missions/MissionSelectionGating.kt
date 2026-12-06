package com.coolApps.MultipleAlarmClock.presentation.picker.missions

import androidx.compose.runtime.Immutable
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallTriggerType
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType

@Immutable
data class MissionSelectionGating(
	val premiumMissions: Set<MissionType> = emptySet(),
	val paywallTriggerType: PaywallTriggerType? = null,
	val onConsumePaywallTrigger: () -> Unit = {},
	val onShowPaywall: (PaywallTriggerType) -> Unit = {},
	val isSelectionCompleted: Boolean = false,
	val onConsumeSelectionCompleted: () -> Unit = {},
	val onClearPendingMission: () -> Unit = {},
)
