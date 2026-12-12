package com.coolApps.MultipleAlarmClock.presentation.home

import android.view.HapticFeedbackConstants
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewFontScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.ResultEffect
import com.coolApps.MultipleAlarmClock.BuildConfig
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.ads.AdManager
import com.coolApps.MultipleAlarmClock.data.local.AlarmData
import com.coolApps.MultipleAlarmClock.presentation.ads.AlarmListBannerAdCard
import com.coolApps.MultipleAlarmClock.util.logD
import com.coolApps.MultipleAlarmClock.util.openPlayStore
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

private const val MILLIS_PER_MINUTE = 60_000L
private const val MIN_TICK_DELAY_MS = 1_000L

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlarmContainer(
	onNavigateToEdit: (AlarmData) -> Unit,
	onNavigateToCreate: () -> Unit,
	onNavigateToSettings: () -> Unit,
	sharedTransitionScope: SharedTransitionScope,
	animatedVisibilityScope: AnimatedVisibilityScope,
	modifier: Modifier = Modifier,
) {
	val alarmContainerViewModel: AlarmContainerViewModel = metroViewModel()
	val snackBarHostState = remember { SnackbarHostState() }
	val view = LocalView.current
	ResultEffect<Boolean> { isNewAlarm ->
		if (isNewAlarm) {
			alarmContainerViewModel.onPositiveUserAction()
			logD("new_alarm event received in the alarm container and called, alarmContainerViewModel.onPositiveUserAction() ")
		}
	}

	val uiState by alarmContainerViewModel.alarmControllerUi.collectAsStateWithLifecycle()
	val items = uiState.items
	ReportDrawnWhen { items != null }
	val colorScheme = colorScheme
	val feedbackPrompt = uiState.feedbackPrompt
	val context = LocalContext.current
	val layoutDirection = LocalLayoutDirection.current

	var todayStartMs by remember { mutableLongStateOf(currentDayStartMillis()) }
	var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
	LifecycleResumeEffect(Unit) {
		todayStartMs = currentDayStartMillis()
		nowMs = System.currentTimeMillis()
		onPauseOrDispose {}
	}
	LaunchedEffect(todayStartMs) {
		val now = ZonedDateTime.now()
		val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
		val delayMs = Duration.between(now, nextMidnight).toMillis().coerceAtLeast(MIN_TICK_DELAY_MS)
		delay(delayMs)
		todayStartMs = currentDayStartMillis()
	}
	LaunchedEffect(Unit) {
		while (true) {
			val current = System.currentTimeMillis()
			nowMs = current
			val millisUntilNextMinute = MILLIS_PER_MINUTE - (current % MILLIS_PER_MINUTE)
			delay(millisUntilNextMinute.coerceAtLeast(MIN_TICK_DELAY_MS))
		}
	}

	val nextAlarm = remember(items, nowMs) { findNextUpcomingAlarm(items = items, nowMs = nowMs) }

	InAppReviewEffect(
		shouldShowReview = uiState.showReviewUi,
		reviewManager = alarmContainerViewModel.reviewManager,
		consumePrefetchedReviewInfo = alarmContainerViewModel::consumePrefetchedReviewInfo,
		onDismiss = alarmContainerViewModel::dismissReviewUi,
		onReviewComplete = alarmContainerViewModel::setInAppReviewConsumed,
	)
	AppUpdateEffect(
		snackBarHostState = snackBarHostState,
		onEvent = alarmContainerViewModel::captureEvent,
	)

	val onToggleAlarm = remember(alarmContainerViewModel) {
		{ alarmData: AlarmData, isChecked: Boolean ->
			if (isChecked) {
				alarmContainerViewModel.resetAlarm(alarmData)
				alarmContainerViewModel.onPositiveUserAction()
			} else {
				alarmContainerViewModel.stopAlarm(alarmData)
			}
		}
	}
	val itemFadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
	val itemPlacementSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()

	Scaffold(
		modifier = modifier,
		containerColor = colorScheme.surface,
		contentWindowInsets = WindowInsets.safeDrawing,
		topBar = {
			HomeTopBar(
				onNavigateToSettings = {
					view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
					onNavigateToSettings()
				},
			)
		},
	) { edgeToEdgePadding ->
		Box(modifier = Modifier.fillMaxSize()) {
			HomeSnackbarHost(
				hostState = snackBarHostState,
				modifier = Modifier
					.align(Alignment.BottomCenter)
					.padding(bottom = 112.dp, start = 16.dp, end = 16.dp)
					.widthIn(max = 560.dp)
					.zIndex(10f),
			)
			if (feedbackPrompt.isVisible) {
				InAppFeedbackPrompt(
					state = feedbackPrompt,
					onRatingSelected = { rating ->
						if (alarmContainerViewModel.selectFeedbackRating(rating)) {
							openPlayStore(context)
						}
					},
					onFeedbackSubmitted = alarmContainerViewModel::submitFeedback,
					onDismiss = alarmContainerViewModel::dismissFeedbackPrompt,
				)
			}

			LazyVerticalGrid(
				columns = GridCells.Adaptive(minSize = 360.dp),
				modifier = Modifier.fillMaxSize(),
				contentPadding = PaddingValues(
					start = edgeToEdgePadding.calculateStartPadding(layoutDirection) + 6.dp,
					top = edgeToEdgePadding.calculateTopPadding() + 8.dp,
					end = edgeToEdgePadding.calculateEndPadding(layoutDirection) + 6.dp,
					bottom = edgeToEdgePadding.calculateBottomPadding() + 155.dp,
				),
				horizontalArrangement = Arrangement.spacedBy(8.dp),
				verticalArrangement = Arrangement.spacedBy(4.dp),
			) {
				items?.let { list ->
					if (list.isNotEmpty()) {
						item(
							key = "next_alarm_hero",
							span = { GridItemSpan(maxLineSpan) },
							contentType = "next_alarm_hero",
						) {
							NextAlarmHeroCard(
								nextAlarm = nextAlarm,
								nowMs = nowMs,
								onOpenAlarm = onNavigateToEdit,
								modifier = Modifier
									.animateItem(
										fadeInSpec = itemFadeSpec,
										fadeOutSpec = itemFadeSpec,
										placementSpec = itemPlacementSpec,
									)
									.padding(bottom = 6.dp),
							)
						}
					}

					items(
						items = list,
						key = { it.key },
						span = { item ->
							GridItemSpan(if (item is AlarmListItem.Ad) maxLineSpan else 1)
						},
						contentType = { it::class },
					) { item ->
						val itemModifier = Modifier.animateItem(
							fadeInSpec = itemFadeSpec,
							fadeOutSpec = itemFadeSpec,
							placementSpec = itemPlacementSpec,
						)
						when (item) {
							is AlarmListItem.Alarm -> {
								AlarmCard(
									alarmData = item.alarmData,
									todayStartMs = todayStartMs,
									onEdit = onNavigateToEdit,
									onToggle = onToggleAlarm,
									onDelete = alarmContainerViewModel::deleteAlarm,
									sharedTransitionScope = sharedTransitionScope,
									animatedVisibilityScope = animatedVisibilityScope,
									modifier = itemModifier,
								)
							}
							is AlarmListItem.Ad -> {
								AlarmListBannerAdCard(
									adUnitId = BuildConfig.ADMOB_BANNER_HOME_AD_UNIT_ID,
									placement = AdManager.PLACEMENT_HOME_LIST,
									onAdLoaded = alarmContainerViewModel::onBannerAdLoaded,
									onAdImpression = alarmContainerViewModel::onBannerAdImpression,
									onAdFailedToLoad = alarmContainerViewModel::onBannerAdFailedToLoad,
									modifier = itemModifier,
								)
							}
						}
					}
				}
			}

			if (items?.isEmpty() == true) {
				EmptyAlarmsView(
					modifier = Modifier
						.fillMaxSize()
						.padding(edgeToEdgePadding)
						.padding(bottom = 100.dp),
				)
			}

			Box(
				modifier = Modifier
					.align(Alignment.BottomCenter)
					.padding(bottom = edgeToEdgePadding.calculateBottomPadding() + 20.dp),
			) {
				AnimatedVisibility(
					visible = items != null,
					enter = scaleIn(
						initialScale = 0.8f,
						animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
					) + fadeIn(
						animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
					),
					exit = scaleOut(
						targetScale = 0.8f,
						animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
					) + fadeOut(
						animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
					),
				) {
					AddAlarmButton(
						onClick = {
							view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
							onNavigateToCreate()
						},
					)
				}
			}
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HomeTopBar(
	onNavigateToSettings: () -> Unit,
	modifier: Modifier = Modifier,
) {
	Row(
		modifier = modifier
			.fillMaxWidth()
			.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
			.padding(start = 18.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
		horizontalArrangement = Arrangement.SpaceBetween,
		verticalAlignment = Alignment.CenterVertically,
	) {
		Text(
			text = stringResource(R.string.app_name),
			style = MaterialTheme.typography.headlineMediumEmphasized,
			color = colorScheme.onSurface,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
		)
		FilledTonalButton(
			onClick = onNavigateToSettings,
			shapes = ButtonDefaults.shapesFor(48.dp),
			contentPadding = PaddingValues(0.dp),
			modifier = Modifier.size(48.dp),
		) {
			Icon(
				imageVector = Icons.Outlined.Settings,
				contentDescription = stringResource(R.string.settings_content_description),
				modifier = Modifier.size(24.dp),
			)
		}
	}
}

@Composable
private fun HomeSnackbarHost(
	hostState: SnackbarHostState,
	modifier: Modifier = Modifier,
) {
	SnackbarHost(
		hostState = hostState,
		modifier = modifier,
	) { snackBarData ->
		Snackbar(
			snackbarData = snackBarData,
			shape = MaterialTheme.shapes.large,
			containerColor = colorScheme.inverseSurface,
			contentColor = colorScheme.inverseOnSurface,
			modifier = Modifier.fillMaxWidth(),
		)
	}
}

private fun currentDayStartMillis(): Long =
	LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmptyAlarmsView(modifier: Modifier = Modifier) {
	val infiniteTransition = rememberInfiniteTransition(label = "EmptyStateIconTransition")
	val dy by infiniteTransition.animateFloat(
		initialValue = -6f,
		targetValue = 6f,
		animationSpec = infiniteRepeatable(
			animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
			repeatMode = RepeatMode.Reverse,
		),
		label = "EmptyStateIconOffset",
	)

	Box(
		modifier = modifier,
		contentAlignment = Alignment.Center,
	) {
		Column(
			modifier = Modifier
				.widthIn(max = 420.dp)
				.padding(horizontal = 32.dp),
			verticalArrangement = Arrangement.Center,
			horizontalAlignment = Alignment.CenterHorizontally,
		) {
			Icon(
				imageVector = Icons.Outlined.Alarm,
				contentDescription = null,
				modifier = Modifier
					.size(120.dp)
					.graphicsLayer { translationY = dy.dp.toPx() },
				tint = colorScheme.primary.copy(alpha = 0.6f),
			)

			Spacer(modifier = Modifier.height(24.dp))

			Text(
				text = stringResource(R.string.empty_state_title),
				style = MaterialTheme.typography.headlineLarge,
				textAlign = TextAlign.Center,
				color = colorScheme.onSurface,
			)

			Spacer(modifier = Modifier.height(8.dp))

			Text(
				text = stringResource(R.string.empty_state_description1),
				style = MaterialTheme.typography.bodyLarge,
				textAlign = TextAlign.Center,
				color = colorScheme.onSurfaceVariant,
				modifier = Modifier.padding(horizontal = 16.dp),
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AddAlarmButton(
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val colorScheme = colorScheme

	Button(
		onClick = onClick,
		modifier = modifier
			.padding(bottom = 24.dp, end = 16.dp, start = 16.dp)
			.heightIn(min = 74.dp)
			.widthIn(min = 196.dp)
			.zIndex(5f),
		shapes = ButtonDefaults.shapesFor(74.dp),
		colors = ButtonDefaults.buttonColors(
			containerColor = colorScheme.tertiaryContainer,
			contentColor = colorScheme.onTertiaryContainer,
		),
		elevation = ButtonDefaults.buttonElevation(
			defaultElevation = 6.dp,
			pressedElevation = 8.dp,
		),
		contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
	) {
		Icon(
			imageVector = Icons.Default.AlarmAdd,
			contentDescription = null,
			modifier = Modifier.size(28.dp),
		)
		Spacer(modifier = Modifier.width(12.dp))
		Text(
			text = stringResource(R.string.add_alarm_button_text),
			style = MaterialTheme.typography.titleMedium,
			fontWeight = FontWeight.ExtraBold,
			letterSpacing = 0.2.sp,
			maxLines = 2,
			overflow = TextOverflow.Ellipsis,
		)
	}
}

@PreviewFontScale
@Composable
private fun AddAlarmButtonFontScalePreview() {
	MaterialTheme { AddAlarmButton(onClick = {}) }
}
