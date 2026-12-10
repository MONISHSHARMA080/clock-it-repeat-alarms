package com.coolApps.MultipleAlarmClock.presentation.settings

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coolApps.MultipleAlarmClock.BuildConfig
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.paywall.PaywallTriggerType
import com.coolApps.MultipleAlarmClock.util.openPlayStore
import dev.zacsweers.metrox.viewmodel.metroViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
	onNavigateBack: () -> Unit,
	onShowPaywall: (PaywallTriggerType) -> Unit,
	onNavigateToCustomerCenter: () -> Unit,
	onNavigateToNotifications: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var feedbackText by rememberSaveable { mutableStateOf("") }

	val settingsViewModel: SettingsViewModel = metroViewModel()
	val isPro by settingsViewModel.isPremium.collectAsStateWithLifecycle()
	val context = LocalContext.current
	val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
	val view = LocalView.current

	Scaffold(
		modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
		containerColor = MaterialTheme.colorScheme.surface,
		contentWindowInsets = WindowInsets.safeDrawing,
		topBar = {
			SettingsTopBar(
				title = stringResource(R.string.settings_title),
				scrollBehavior = scrollBehavior,
				onNavigateBack = onNavigateBack,
			)
		},
	) { paddingValues ->
		Box(
			modifier = Modifier
				.fillMaxSize()
				.padding(paddingValues),
			contentAlignment = Alignment.TopCenter,
		) {
			LazyColumn(
				modifier = Modifier
					.widthIn(max = 640.dp)
					.fillMaxSize(),
				contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 36.dp),
				verticalArrangement = Arrangement.spacedBy(24.dp),
			) {
				item {
					PremiumSection(
						isPro = isPro,
						onShowPaywall = onShowPaywall,
						onNavigateToCustomerCenter = onNavigateToCustomerCenter,
					)
				}
				item {
					SettingsSection(title = stringResource(R.string.settings_section_notifications)) {
						SettingsListItem(
							icon = Icons.Outlined.Notifications,
							title = stringResource(R.string.settings_notifications_title),
							subtitle = stringResource(R.string.settings_notifications_subtitle),
							onClick = {
								view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
								onNavigateToNotifications()
							},
							trailing = { SettingsChevronBadge() },
						)
					}
				}
				item {
					FeedbackSection(
						feedbackText = feedbackText,
						onFeedbackChange = { feedbackText = it },
						onSubmitFeedback = {
							settingsViewModel.submitFeedback(feedbackText)
							feedbackText = ""
						},
					)
				}
				item {
					AboutSection(
						onRateApp = {
							openPlayStore(context)
							settingsViewModel.captureEvent(
								"Rate App Clicked",
								mapOf("screen" to "Setting"),
							)
						},
					)
				}
			}
		}
	}
}

@Composable
private fun PremiumSection(
	isPro: Boolean,
	onShowPaywall: (PaywallTriggerType) -> Unit,
	onNavigateToCustomerCenter: () -> Unit,
) {
	SettingsSection(title = stringResource(R.string.settings_section_premium)) {
		SettingsListItem(
			icon = Icons.Outlined.WorkspacePremium,
			title = if (isPro) {
				stringResource(R.string.settings_premium_active)
			} else {
				stringResource(R.string.settings_premium_go_pro)
			},
			subtitle = if (isPro) {
				stringResource(R.string.settings_premium_manage_subscription)
			} else {
				stringResource(R.string.settings_premium_unlock_features)
			},
			onClick = {
				if (isPro) {
					onNavigateToCustomerCenter()
				} else {
					onShowPaywall(PaywallTriggerType.PremiumFeature)
				}
			},
			isEmphasized = !isPro,
			trailing = { SettingsChevronBadge(isEmphasized = !isPro) },
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FeedbackSection(
	feedbackText: String,
	onFeedbackChange: (String) -> Unit,
	onSubmitFeedback: () -> Unit,
) {
	SettingsSection(title = stringResource(R.string.settings_section_feedback)) {
		Surface(
			modifier = Modifier.fillMaxWidth(),
			shape = RoundedCornerShape(24.dp),
			color = MaterialTheme.colorScheme.surfaceContainerLow,
			tonalElevation = 0.dp,
		) {
			Column(
				modifier = Modifier
					.fillMaxWidth()
					.padding(20.dp),
				verticalArrangement = Arrangement.spacedBy(14.dp),
			) {
				FeedbackHeader()
				FeedbackTextField(
					feedbackText = feedbackText,
					onFeedbackChange = onFeedbackChange,
				)
				Row(
					modifier = Modifier.fillMaxWidth(),
					horizontalArrangement = Arrangement.End,
				) {
					FilledTonalButton(
						onClick = onSubmitFeedback,
						enabled = feedbackText.isNotBlank(),
						shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
					) {
						Icon(
							imageVector = Icons.AutoMirrored.Outlined.Send,
							contentDescription = null,
							modifier = Modifier.size(18.dp),
						)
						Spacer(modifier = Modifier.width(8.dp))
						Text(
							text = stringResource(R.string.settings_feedback_send),
							fontWeight = FontWeight.Bold,
						)
					}
				}
			}
		}
	}
}

@Composable
private fun FeedbackHeader() {
	Row(
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(14.dp),
	) {
		SettingsIconBox(
			icon = Icons.AutoMirrored.Outlined.Send,
			containerColor = MaterialTheme.colorScheme.secondaryContainer,
			iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
			boxSize = 44.dp,
			cornerRadius = 12.dp,
			iconSize = 22.dp,
		)
		Column(modifier = Modifier.weight(1f)) {
			Text(
				text = stringResource(R.string.settings_feedback_improve_app),
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.Bold,
				color = MaterialTheme.colorScheme.onSurface,
			)
			Spacer(Modifier.height(2.dp))
			Text(
				text = stringResource(R.string.feedback_description),
				style = MaterialTheme.typography.bodyMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
			)
		}
	}
}

@Composable
private fun FeedbackTextField(
	feedbackText: String,
	onFeedbackChange: (String) -> Unit,
) {
	OutlinedTextField(
		value = feedbackText,
		onValueChange = { text ->
			if (text.length <= MAX_FEEDBACK_LENGTH) {
				onFeedbackChange(text)
			}
		},
		modifier = Modifier
			.fillMaxWidth()
			.heightIn(min = 120.dp),
		placeholder = {
			Text(text = stringResource(R.string.feedback_placeholder))
		},
		shape = RoundedCornerShape(16.dp),
		maxLines = 6,
		supportingText = {
			Text(
				text = stringResource(
					R.string.feedback_char_count,
					feedbackText.length,
					MAX_FEEDBACK_LENGTH,
				),
				modifier = Modifier.fillMaxWidth(),
				textAlign = TextAlign.End,
			)
		},
		colors = OutlinedTextFieldDefaults.colors(
			focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
			unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
			focusedBorderColor = MaterialTheme.colorScheme.primary,
			unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
		),
	)
}

@Composable
private fun AboutSection(
	onRateApp: () -> Unit,
) {
	SettingsSection(title = stringResource(R.string.about_section_title)) {
		val appName = stringResource(R.string.app_name)
		val rateAppTitle = stringResource(R.string.rate_app_title, appName)
		val appVersion = stringResource(
			R.string.settings_version_format,
			BuildConfig.VERSION_NAME,
			BuildConfig.VERSION_CODE,
		)

		Column(
			modifier = Modifier.fillMaxWidth(),
			verticalArrangement = Arrangement.spacedBy(3.dp),
		) {
			SettingsListItem(
				icon = Icons.Outlined.Star,
				title = rateAppTitle,
				subtitle = stringResource(R.string.rate_app_subtitle),
				onClick = onRateApp,
				trailing = { SettingsChevronBadge() },
				topCorner = 24.dp,
				bottomCorner = 6.dp,
			)
			SettingsListItem(
				icon = Icons.Outlined.Info,
				title = stringResource(R.string.about_version_title),
				trailing = {
					Surface(
						shape = RoundedCornerShape(50),
						color = MaterialTheme.colorScheme.secondaryContainer,
						contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
					) {
						Text(
							text = appVersion,
							style = MaterialTheme.typography.labelMedium,
							fontWeight = FontWeight.Bold,
							modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
						)
					}
				},
				topCorner = 6.dp,
				bottomCorner = 24.dp,
			)
		}
	}
}

private const val MAX_FEEDBACK_LENGTH = 500
