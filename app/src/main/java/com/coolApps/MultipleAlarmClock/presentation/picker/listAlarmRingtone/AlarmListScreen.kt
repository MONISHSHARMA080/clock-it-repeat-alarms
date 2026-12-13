package com.coolApps.MultipleAlarmClock.presentation.picker.listAlarmRingtone

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.data.ads.BannerAdEvent
import com.coolApps.MultipleAlarmClock.data.ads.BannerPlacement
import com.coolApps.MultipleAlarmClock.presentation.ads.ExpressiveBannerAdCard
import com.coolApps.MultipleAlarmClock.data.model.AlarmSound

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ListAlarmSoundScreen(
	state: AlarmSoundListState,
	onPreviewSound: (AlarmSound?) -> Unit,
	onConsumeSelectionComplete: () -> Unit,
	onBack: () -> Unit,
	onProceed: (AlarmSound?) -> Unit,
	modifier: Modifier = Modifier,
	onBannerEvent: (BannerPlacement, BannerAdEvent) -> Unit = { _, _ -> },
	showTopBar: Boolean = true,
) {
	val view = LocalView.current
	val latestOnConsumeSelectionComplete by rememberUpdatedState(onConsumeSelectionComplete)
	val latestOnBack by rememberUpdatedState(onBack)

	LaunchedEffect(state.isSelectionCompleted) {
		if (state.isSelectionCompleted) {
			latestOnConsumeSelectionComplete()
			latestOnBack()
		}
	}

	val selectedUri = state.selectedSound?.soundUri
	var soundToSelect by remember(selectedUri) { mutableStateOf(state.selectedSound) }
	var isSoundToSelectRandom by remember(selectedUri) { mutableStateOf(selectedUri == null) }

	val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

	Scaffold(
		containerColor = MaterialTheme.colorScheme.surface,
		contentWindowInsets = if (showTopBar) WindowInsets.safeDrawing else WindowInsets(0),
		modifier = modifier
			.let { if (showTopBar) it.nestedScroll(scrollBehavior.nestedScrollConnection) else it },
		topBar = {
			if (showTopBar) {
				LargeTopAppBar(
					title = {
						Text(
							text = stringResource(R.string.alarm_sound_title),
							fontWeight = FontWeight.ExtraBold
						)
					},
					navigationIcon = {
						IconButton(
							onClick = {
								view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
								onBack()
							}
						) {
							Icon(
								imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
								contentDescription = stringResource(R.string.alarm_picker_back_desc)
							)
						}
					},
					colors = TopAppBarDefaults.topAppBarColors(
						containerColor = MaterialTheme.colorScheme.surface,
						scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
					),
					scrollBehavior = scrollBehavior
				)
			}
		},
		bottomBar = {
			val buttonHeight = 58.dp
			Box(
				modifier = Modifier
					.fillMaxWidth()
					.then(if (showTopBar) Modifier.navigationBarsPadding() else Modifier)
					.padding(horizontal = 20.dp, vertical = 16.dp),
				contentAlignment = Alignment.Center
			) {
				Button(
					onClick = {
						view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
						onProceed(if (isSoundToSelectRandom) null else soundToSelect)
					},
					colors = ButtonDefaults.buttonColors(
						containerColor = MaterialTheme.colorScheme.primary,
						contentColor = MaterialTheme.colorScheme.onPrimary
					),
					shapes = ButtonDefaults.shapesFor(buttonHeight),
					modifier = Modifier
						.widthIn(max = 600.dp)
						.fillMaxWidth()
						.height(buttonHeight)
				) {
					Text(
						text = stringResource(R.string.alarm_missions_select_button),
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.ExtraBold
					)
				}
			}
		}
	) { padding ->
		Box(
			modifier = Modifier
				.fillMaxSize()
				.padding(padding),
			contentAlignment = Alignment.TopCenter
		) {
			LazyColumn(
				modifier = Modifier
					.widthIn(max = 640.dp)
					.fillMaxSize(),
				contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
				verticalArrangement = Arrangement.spacedBy(3.dp)
			) {
				item(key = "random_sound") {
					Column(modifier = Modifier.fillMaxWidth()) {
						SoundCard(
							sound = null,
							selected = isSoundToSelectRandom,
							isPlaying = state.isPreviewingRandom,
							isStandalone = true,
							topCorner = 24.dp,
							bottomCorner = 24.dp,
							onClick = {
								view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
								isSoundToSelectRandom = true
								soundToSelect = null
								onPreviewSound(null)
							},
							imageVector = Icons.Rounded.Shuffle
						)
						if (state.shouldShowBannerAd) {
							ExpressiveBannerAdCard(
								placement = BannerPlacement.SOUND_LIST,
								onBannerEvent = onBannerEvent,
								outerPadding = PaddingValues(top = 12.dp),
							)
						}
						Spacer(Modifier.height(20.dp))
					}
				}

				itemsIndexed(
					items = state.sounds,
					key = { _, it -> it.soundUri }
				) { index, sound ->
					val isFirst = index == 0
					val isLast = index == state.sounds.lastIndex
					val baseTopCorner = if (isFirst) 24.dp else 6.dp
					val baseBottomCorner = if (isLast) 24.dp else 6.dp
					val isSelected = !isSoundToSelectRandom && soundToSelect?.soundUri == sound.soundUri

					SoundCard(
						sound = sound,
						selected = isSelected,
						isPlaying = state.previewingUri == sound.soundUri && !state.isPreviewingRandom,
						isStandalone = false,
						topCorner = baseTopCorner,
						bottomCorner = baseBottomCorner,
						onClick = {
							view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
							isSoundToSelectRandom = false
							soundToSelect = sound
							onPreviewSound(sound)
						}
					)
				}
			}
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SoundCard(
	sound: AlarmSound?,
	selected: Boolean,
	isPlaying: Boolean,
	isStandalone: Boolean = false,
	topCorner: Dp = 20.dp,
	bottomCorner: Dp = 20.dp,
	onClick: () -> Unit,
	imageVector: ImageVector = Icons.Rounded.Audiotrack
) {
	val interactionSource = remember { MutableInteractionSource() }
	val isPressed by interactionSource.collectIsPressedAsState()

	val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
	val floatSpatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
	val colorEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()

	val pressedCorner = 16.dp
	val selectedMinCorner = 22.dp
	val selectedBadgeCorner = 24.dp
	val unselectedBadgeCorner = 14.dp
	val selectedVerticalMargin = 4.dp

	val transition = updateTransition(
		targetState = selected,
		label = "sound_card_selection"
	)

	val animatedTopCorner by transition.animateDp(
		transitionSpec = { spatialSpec },
		label = "topCorner"
	) { isSelected ->
		when {
			isPressed -> pressedCorner
			isSelected -> maxOf(topCorner, selectedMinCorner)
			else -> topCorner
		}
	}
	val animatedBottomCorner by transition.animateDp(
		transitionSpec = { spatialSpec },
		label = "bottomCorner"
	) { isSelected ->
		when {
			isPressed -> pressedCorner
			isSelected -> maxOf(bottomCorner, selectedMinCorner)
			else -> bottomCorner
		}
	}

	val scale by animateFloatAsState(
		targetValue = if (isPressed) 0.98f else 1f,
		animationSpec = floatSpatialSpec,
		label = "cardScale"
	)

	val containerColor by transition.animateColor(
		transitionSpec = { colorEffectsSpec },
		label = "containerColor"
	) { isSelected ->
		if (isSelected) {
			MaterialTheme.colorScheme.secondaryContainer
		} else {
			MaterialTheme.colorScheme.surfaceContainerLow
		}
	}
	val contentColor by transition.animateColor(
		transitionSpec = { colorEffectsSpec },
		label = "contentColor"
	) { isSelected ->
		if (isSelected) {
			MaterialTheme.colorScheme.onSecondaryContainer
		} else {
			MaterialTheme.colorScheme.onSurface
		}
	}

	val badgeCorner by transition.animateDp(
		transitionSpec = { spatialSpec },
		label = "badgeCorner"
	) { isSelected ->
		if (isSelected) selectedBadgeCorner else unselectedBadgeCorner
	}

	val badgeColor by transition.animateColor(
		transitionSpec = { colorEffectsSpec },
		label = "badgeColor"
	) { isSelected ->
		if (isSelected) {
			MaterialTheme.colorScheme.secondary
		} else {
			MaterialTheme.colorScheme.surfaceContainerHighest
		}
	}

	val badgeContentColor by transition.animateColor(
		transitionSpec = { colorEffectsSpec },
		label = "badgeContentColor"
	) { isSelected ->
		if (isSelected) {
			MaterialTheme.colorScheme.onSecondary
		} else {
			MaterialTheme.colorScheme.onSurfaceVariant
		}
	}

	val verticalMargin by transition.animateDp(
		transitionSpec = { spatialSpec },
		label = "verticalMargin"
	) { isSelected ->
		if (isSelected && !isStandalone) selectedVerticalMargin else 0.dp
	}

	Surface(
		onClick = onClick,
		interactionSource = interactionSource,
		shape = RoundedCornerShape(
			topStart = animatedTopCorner.coerceAtLeast(0.dp),
			topEnd = animatedTopCorner.coerceAtLeast(0.dp),
			bottomStart = animatedBottomCorner.coerceAtLeast(0.dp),
			bottomEnd = animatedBottomCorner.coerceAtLeast(0.dp)
		),
		color = containerColor,
		contentColor = contentColor,
		modifier = Modifier
			.fillMaxWidth()
			.padding(vertical = verticalMargin.coerceAtLeast(0.dp))
			.semantics {
				this.selected = selected
				role = Role.RadioButton
			}
			.graphicsLayer {
				scaleX = scale
				scaleY = scale
			}
	) {
		Row(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 18.dp, vertical = 16.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			Surface(
				color = badgeColor,
				contentColor = badgeContentColor,
				shape = RoundedCornerShape(badgeCorner)
			) {
				Box(
					modifier = Modifier.size(48.dp),
					contentAlignment = Alignment.Center
				) {
					Crossfade(
						targetState = isPlaying,
						modifier = Modifier.fillMaxSize(),
						animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
						label = "icon_swap"
					) { isPlayingState ->
						Box(
							modifier = Modifier.fillMaxSize(),
							contentAlignment = Alignment.Center
						) {
							if (isPlayingState) {
								EqualizerBars(
									color = LocalContentColor.current
								)
							} else {
								Icon(
									imageVector = imageVector,
									contentDescription = null,
								)
							}
						}
					}
				}
			}

			Spacer(Modifier.width(16.dp))

			Column(modifier = Modifier.weight(1f)) {
				Text(
					text = sound?.title ?: stringResource(R.string.Sound_screen_Random),
					style = MaterialTheme.typography.titleMedium,
					fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
					color = contentColor
				)
				Spacer(Modifier.height(2.dp))
				Text(
					text = when {
						sound == null -> stringResource(R.string.Sound_screen_Random_sound)
						isPlaying -> stringResource(R.string.Sound_screen_selected)
						else -> stringResource(R.string.Sound_screen_preview)
					},
					style = MaterialTheme.typography.bodyMedium,
					color = contentColor.copy(alpha = 0.78f)
				)
			}

			AnimatedVisibility(
				visible = selected,
				enter = scaleIn(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) +
						fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
				exit = scaleOut(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) +
						fadeOut(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec())
			) {
				Surface(
					color = MaterialTheme.colorScheme.secondary,
					contentColor = MaterialTheme.colorScheme.onSecondary,
					shape = CircleShape,
					modifier = Modifier.size(32.dp)
				) {
					Box(contentAlignment = Alignment.Center) {
						Icon(
							imageVector = Icons.Rounded.Check,
							contentDescription = null,
							modifier = Modifier.size(18.dp)
						)
					}
				}
			}
		}
	}
}

@Composable
private fun EqualizerBars(modifier: Modifier = Modifier, color: Color) {
	val infiniteTransition = rememberInfiniteTransition(label = "eq")
	val heights = listOf(
		infiniteTransition.animateFloat(
			initialValue = 4f, targetValue = 14f, label = "bar1",
			animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse)
		),
		infiniteTransition.animateFloat(
			initialValue = 14f, targetValue = 4f, label = "bar2",
			animationSpec = infiniteRepeatable(tween(700, delayMillis = 120, easing = FastOutSlowInEasing), RepeatMode.Reverse)
		),
		infiniteTransition.animateFloat(
			initialValue = 8f, targetValue = 14f, label = "bar3",
			animationSpec = infiniteRepeatable(tween(700, delayMillis = 60, easing = FastOutSlowInEasing), RepeatMode.Reverse)
		),
	)
	Row(
		modifier = modifier.height(14.dp),
		horizontalArrangement = Arrangement.spacedBy(2.5.dp),
		verticalAlignment = Alignment.Bottom
	) {
		heights.forEach { height ->
			Box(
				modifier = Modifier
					.width(3.dp)
					.height(height.value.dp)
					.clip(RoundedCornerShape(2.dp))
					.background(color)
			)
		}
	}
}
