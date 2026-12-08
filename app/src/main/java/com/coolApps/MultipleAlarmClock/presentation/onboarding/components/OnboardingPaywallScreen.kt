package com.coolApps.MultipleAlarmClock.presentation.onboarding.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.billing.EntitlementManager.RevenueCatEntitlements
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallEvent
import com.coolApps.MultipleAlarmClock.presentation.onboarding.ButtonState
import com.coolApps.MultipleAlarmClock.presentation.settings.rememberPaywallOptions
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.ui.revenuecatui.Paywall

@Composable
fun OnboardingPaywallScreen(
	isHardPaywall: Boolean,
	onBackPress: () -> Unit,
	onFinished: () -> Unit,
	offering: Offering?,
	onButtonStateChange: (ButtonState) -> Unit,
	onEvent: (PaywallEvent) -> Unit,
	modifier: Modifier = Modifier,
) {
	val latestOnButtonStateChange by rememberUpdatedState(onButtonStateChange)
	val latestOnFinished by rememberUpdatedState(onFinished)

	LaunchedEffect(Unit) {
		latestOnButtonStateChange(ButtonState.Hidden)
	}
	BackHandler(onBack = if (isHardPaywall) onBackPress else onFinished)

	if (offering == null) {
		LaunchedEffect(Unit) { latestOnFinished() }
		return
	}

	val paywallOptions = rememberPaywallOptions(
		offering = offering,
		onEvent = onEvent,
		onDismissRequest = { if (!isHardPaywall) onFinished() },
		onPurchaseSuccess = onFinished,
		onRestoreSuccess = { customerInfo ->
			if (customerInfo.entitlements[RevenueCatEntitlements.PREMIUM]?.isActive == true) {
				onFinished()
			}
		},
	)

	Box(modifier = modifier.fillMaxSize()) {
		Paywall(options = paywallOptions)

		if (!isHardPaywall) {
			FilledTonalIconButton(
				onClick = onFinished,
				colors = IconButtonDefaults.filledTonalIconButtonColors(),
				modifier = Modifier
					.statusBarsPadding()
					.padding(16.dp),
			) {
				Icon(
					imageVector = Icons.Rounded.Close,
					contentDescription = stringResource(R.string.common_close),
				)
			}
		}
	}
}
