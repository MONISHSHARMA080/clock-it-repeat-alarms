package com.coolApps.MultipleAlarmClock.presentation.picker.missions

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.domain.mission.HuntItem
import com.coolApps.MultipleAlarmClock.domain.mission.MissionType
import com.coolApps.MultipleAlarmClock.domain.mission.forMission
import com.coolApps.MultipleAlarmClock.presentation.ExpressiveAlarmTheme
import com.coolApps.MultipleAlarmClock.presentation.mission.displayLabel
import com.coolApps.MultipleAlarmClock.presentation.mission.icon

private val DEFAULT_CHECK_BADGE_SIZE = 30.dp
private val DEFAULT_CHECK_ICON_SIZE = 16.dp
private const val COMING_SOON_STAGE_ALPHA = 0.62f
private const val COMING_SOON_HERO_SPIN_DURATION_MS = 16000

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlarmMissionListScreen(
	onBack: () -> Unit,
	onTrackEvent: (String, Map<String, Any>) -> Unit,
	config: MissionPickerConfig = MissionPickerConfig(),
	onConfirmMission: (MissionType?, HuntItem?) -> Unit = { _, _ -> },
) {
	val view = LocalView.current
	val initialAlarmMission = remember(config.initialMission) {
		config.initialMission?.let(AlarmMission::fromType)?.takeUnless { it.isComingSoon }
	}
	var selectedMission by rememberSaveable(initialAlarmMission) { mutableStateOf(initialAlarmMission) }
	var selectedHuntItem by rememberSaveable(config.initialItemHuntTarget) { mutableStateOf(config.initialItemHuntTarget) }
	var isTargetSheetVisible by rememberSaveable { mutableStateOf(false) }
	var comingSoonMission by rememberSaveable { mutableStateOf<AlarmMission?>(null) }
	val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

	fun confirmSelection(mission: AlarmMission?, huntItem: HuntItem? = null) {
		if (mission == null) {
			onConfirmMission(null, null)
			return
		}
		if (mission.isComingSoon) {
			comingSoonMission = mission
			return
		}
		onTrackEvent("mission_select_clicked", missionSelectEventProps(mission, huntItem))
		onConfirmMission(mission.missionType, huntItem.forMission(mission.missionType))
	}

	if (isTargetSheetVisible) {
		ItemHuntTargetSheet(
			initialTarget = selectedHuntItem,
			isLocked = MissionType.ITEM_HUNT in config.premiumMissions,
			onConfirmTarget = { item ->
				selectedHuntItem = item
				selectedMission = AlarmMission.ITEM_HUNT
				isTargetSheetVisible = false
				confirmSelection(mission = AlarmMission.ITEM_HUNT, huntItem = item)
			},
			onDismiss = { isTargetSheetVisible = false },
		)
	}

	comingSoonMission?.let { mission ->
		MissionComingSoonDialog(
			mission = mission,
			onDismiss = { comingSoonMission = null },
			onConfirm = {
				view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
				comingSoonMission = null
			},
		)
	}

	Scaffold(
		containerColor = MaterialTheme.colorScheme.surface,
		contentWindowInsets = if (config.shouldShowTopBar) WindowInsets.safeDrawing else WindowInsets(0),
		modifier = Modifier.missionTopBarNestedScroll(config.shouldShowTopBar, scrollBehavior),
		topBar = {
			if (config.shouldShowTopBar) {
				MissionListTopBar(
					scrollBehavior = scrollBehavior,
					onBack = {
						view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
						onBack()
					},
				)
			}
		},
		bottomBar = {
			MissionSelectBottomBar(
				selectedMission = selectedMission,
				selectedHuntItem = selectedHuntItem,
				isSelectedLocked = selectedMission?.missionType in config.premiumMissions,
				hasInitialMission = config.initialMission != null,
				onEditHuntTarget = {
					view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
					isTargetSheetVisible = true
				},
				onConfirmClick = {
					view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
					if (selectedMission == AlarmMission.ITEM_HUNT && selectedHuntItem == null) {
						isTargetSheetVisible = true
					} else {
						confirmSelection(mission = selectedMission, huntItem = selectedHuntItem)
					}
				},
				shouldShowTopBar = config.shouldShowTopBar,
			)
		},
	) { padding ->
		MissionGridContent(
			selectedMission = selectedMission,
			shouldShowSubtitle = !config.shouldShowTopBar,
			premiumMissions = config.premiumMissions,
			onMissionClick = { mission ->
				view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
				when {
					mission.isComingSoon -> {
						onTrackEvent("mission_coming_soon_clicked", missionSelectEventProps(mission, huntItem = null))
						comingSoonMission = mission
					}
					selectedMission == mission -> selectedMission = null
					mission == AlarmMission.ITEM_HUNT -> isTargetSheetVisible = true
					else -> selectedMission = mission
				}
			},
			modifier = Modifier.padding(padding),
		)
	}
}

private fun missionSelectEventProps(
	mission: AlarmMission,
	huntItem: HuntItem?,
): Map<String, Any> {
	val base = mapOf<String, Any>("mission_id" to mission.id, "mission_name" to mission.analyticsName)
	return if (mission == AlarmMission.ITEM_HUNT && huntItem != null) {
		base + ("hunt_item" to huntItem.name)
	} else {
		base
	}
}

@Composable
private fun MissionGridContent(
	selectedMission: AlarmMission?,
	shouldShowSubtitle: Boolean,
	premiumMissions: Set<MissionType>,
	onMissionClick: (AlarmMission) -> Unit,
	modifier: Modifier = Modifier,
) {
	Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
		LazyVerticalGrid(
			columns = GridCells.Adaptive(minSize = 152.dp),
			modifier = Modifier.widthIn(max = 640.dp).fillMaxSize(),
			contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
			horizontalArrangement = Arrangement.spacedBy(12.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp),
		) {
			if (shouldShowSubtitle) {
				item(key = "missions_subtitle", span = { GridItemSpan(maxLineSpan) }) {
					Text(
						text = stringResource(R.string.alarm_missions_subtitle),
						style = MaterialTheme.typography.bodyMedium,
						color = MaterialTheme.colorScheme.onSurfaceVariant,
						modifier = Modifier.padding(bottom = 4.dp),
					)
				}
			}
			items(items = AlarmMission.entries, key = { it.id }) { mission ->
				MissionCard(
					mission = mission,
					isSelected = !mission.isComingSoon && selectedMission == mission,
					isPremiumLocked = !mission.isComingSoon && mission.missionType in premiumMissions,
					onClick = { onMissionClick(mission) },
				)
			}
		}
	}
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MissionListTopBar(
	scrollBehavior: TopAppBarScrollBehavior,
	onBack: () -> Unit,
) {
	LargeFlexibleTopAppBar(
		title = { Text(text = stringResource(R.string.alarm_missions_title), fontWeight = FontWeight.ExtraBold) },
		subtitle = {
			Text(
				text = stringResource(R.string.alarm_missions_subtitle),
				maxLines = 2,
				overflow = TextOverflow.Ellipsis,
			)
		},
		navigationIcon = {
			IconButton(onClick = onBack) {
				Icon(
					imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
					contentDescription = stringResource(R.string.alarm_missions_back_desc),
				)
			}
		},
		colors = TopAppBarDefaults.topAppBarColors(
			containerColor = MaterialTheme.colorScheme.surface,
			scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
		),
		scrollBehavior = scrollBehavior,
	)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MissionSelectBottomBar(
	selectedMission: AlarmMission?,
	selectedHuntItem: HuntItem?,
	isSelectedLocked: Boolean,
	hasInitialMission: Boolean,
	onEditHuntTarget: () -> Unit,
	onConfirmClick: () -> Unit,
	shouldShowTopBar: Boolean = true,
) {
	val buttonHeight = ButtonDefaults.MediumContainerHeight
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = Modifier
			.fillMaxWidth()
			.then(if (shouldShowTopBar) Modifier.navigationBarsPadding() else Modifier)
			.padding(horizontal = 20.dp, vertical = 16.dp),
	) {
		if (selectedMission == AlarmMission.ITEM_HUNT && selectedHuntItem != null) {
			HuntTargetSummaryChip(item = selectedHuntItem, onClick = onEditHuntTarget)
			Spacer(modifier = Modifier.height(10.dp))
		}
		Button(
			onClick = onConfirmClick,
			enabled = selectedMission != null || hasInitialMission,
			shapes = ButtonDefaults.shapesFor(buttonHeight),
			contentPadding = ButtonDefaults.contentPaddingFor(buttonHeight),
			colors = ButtonDefaults.buttonColors(
				containerColor = MaterialTheme.colorScheme.primary,
				contentColor = MaterialTheme.colorScheme.onPrimary,
			),
			modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().height(buttonHeight),
		) {
			val ctaTextEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
			val ctaLabel = resolveMissionCtaLabel(
				selectedMission = selectedMission,
				selectedHuntItem = selectedHuntItem,
				isSelectedLocked = isSelectedLocked,
				hasInitialMission = hasInitialMission,
			)
			AnimatedContent(
				targetState = ctaLabel,
				transitionSpec = { fadeIn(ctaTextEffectsSpec) togetherWith fadeOut(ctaTextEffectsSpec) },
				label = "select_mission_cta_label",
			) { label ->
				Text(text = label, style = MaterialTheme.typography.titleMediumEmphasized)
			}
		}
	}
}

@Composable
@ReadOnlyComposable
private fun resolveMissionCtaLabel(
	selectedMission: AlarmMission?,
	selectedHuntItem: HuntItem?,
	isSelectedLocked: Boolean,
	hasInitialMission: Boolean,
): String = when {
	selectedMission == AlarmMission.ITEM_HUNT ->
		itemHuntCtaLabel(selectedItem = selectedHuntItem, isLocked = isSelectedLocked)
	selectedMission != null && isSelectedLocked ->
		stringResource(R.string.alarm_missions_unlock_mission, stringResource(selectedMission.titleRes))
	selectedMission != null ->
		stringResource(R.string.alarm_missions_select_mission, stringResource(selectedMission.titleRes))
	hasInitialMission -> stringResource(R.string.alarm_missions_clear_button)
	else -> stringResource(R.string.alarm_missions_select_button)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HuntTargetSummaryChip(
	item: HuntItem,
	onClick: () -> Unit,
) {
	Surface(
		onClick = onClick,
		shape = CircleShape,
		color = MaterialTheme.colorScheme.secondaryContainer,
		contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
	) {
		Row(
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(8.dp),
			modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
		) {
			Icon(imageVector = item.icon(), contentDescription = null, modifier = Modifier.size(18.dp))
			Text(
				text = stringResource(R.string.mission_item_hunt_target_chip, item.displayLabel()),
				style = MaterialTheme.typography.labelLargeEmphasized,
			)
			Icon(imageVector = Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MissionCard(
	mission: AlarmMission,
	isSelected: Boolean,
	isPremiumLocked: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier
) {
	val interactionSource = remember { MutableInteractionSource() }
	val isPressed by interactionSource.collectIsPressedAsState()

	val fastSpatialDpSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
	val fastSpatialFloatSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
	val defaultSpatialFloatSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
	val colorEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()

	val pressedCorner = 16.dp
	val selectedCorner = 32.dp
	val unselectedCorner = 24.dp
	val selectedBackdropScale = 1.08f
	val selectedBackdropRotation = 8f

	val transition = updateTransition(
		targetState = isSelected,
		label = "mission_card_selection"
	)

	val cornerRadius by transition.animateDp(
		transitionSpec = { fastSpatialDpSpec },
		label = "missionCardCorner"
	) { isCardSelected ->
		when {
			isPressed -> pressedCorner
			isCardSelected -> selectedCorner
			else -> unselectedCorner
		}
	}
	val scale by animateFloatAsState(
		targetValue = if (isPressed) 0.97f else 1f,
		animationSpec = fastSpatialFloatSpec,
		label = "missionCardScale"
	)
	val backdropScale by transition.animateFloat(
		transitionSpec = { defaultSpatialFloatSpec },
		label = "missionBackdropScale"
	) { isCardSelected ->
		if (isCardSelected) selectedBackdropScale else 1f
	}
	val backdropRotation by transition.animateFloat(
		transitionSpec = { defaultSpatialFloatSpec },
		label = "missionBackdropRotation"
	) { isCardSelected ->
		if (isCardSelected) selectedBackdropRotation else 0f
	}
	val containerColor by transition.animateColor(
		transitionSpec = { colorEffectsSpec },
		label = "missionCardContainer"
	) { isCardSelected ->
		if (isCardSelected) {
			MaterialTheme.colorScheme.primaryContainer
		} else {
			MaterialTheme.colorScheme.surfaceContainerLow
		}
	}
	val contentColor by transition.animateColor(
		transitionSpec = { colorEffectsSpec },
		label = "missionCardContent"
	) { isCardSelected ->
		if (isCardSelected) {
			MaterialTheme.colorScheme.onPrimaryContainer
		} else {
			MaterialTheme.colorScheme.onSurface
		}
	}
	val stageColor by transition.animateColor(
		transitionSpec = { colorEffectsSpec },
		label = "missionStageColor"
	) { isCardSelected ->
		if (isCardSelected) {
			MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f)
		} else {
			MaterialTheme.colorScheme.surfaceContainerHigh
		}
	}

	val accentShape = mission.expressiveBackdropShape()
	val baseAccentColor = mission.expressiveAccentContainerColor()
	val accentBackdropColor by transition.animateColor(
		transitionSpec = { colorEffectsSpec },
		label = "missionAccentBackdropColor"
	) { isCardSelected ->
		if (isCardSelected) {
			baseAccentColor
		} else {
			baseAccentColor.copy(alpha = 0.65f)
		}
	}
	val checkBadgeShape = MaterialShapes.Cookie9Sided.toShape()

	Surface(
		onClick = onClick,
		interactionSource = interactionSource,
		shape = RoundedCornerShape(cornerRadius),
		color = containerColor,
		contentColor = contentColor,
		border = if (isSelected) {
			BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
		} else {
			null
		},
		modifier = modifier
			.fillMaxWidth()
			.semantics {
				selected = isSelected
				role = if (mission.isComingSoon) Role.Button else Role.RadioButton
			}
			.graphicsLayer {
				scaleX = scale
				scaleY = scale
			}
	) {
		Column(
			modifier = Modifier
				.fillMaxWidth()
				.padding(12.dp)
		) {
			Box(
				modifier = Modifier
					.fillMaxWidth()
					.height(120.dp)
					.clip(RoundedCornerShape(18.dp))
					.background(stageColor),
				contentAlignment = Alignment.Center
			) {
				Box(
					modifier = Modifier
						.size(92.dp)
						.graphicsLayer {
							scaleX = backdropScale
							scaleY = backdropScale
							rotationZ = backdropRotation
							alpha = if (mission.isComingSoon) COMING_SOON_STAGE_ALPHA else 1f
						}
						.background(accentBackdropColor, accentShape)
				)

				MissionIllustration(
					mission = mission,
					isSelected = isSelected,
					modifier = Modifier
						.fillMaxSize()
						.graphicsLayer {
							alpha = if (mission.isComingSoon) COMING_SOON_STAGE_ALPHA else 1f
						}
				)

				if (isPremiumLocked) {
					Surface(
						color = MaterialTheme.colorScheme.tertiaryContainer,
						contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
						shape = CircleShape,
						modifier = Modifier
							.align(Alignment.TopStart)
							.padding(8.dp)
							.size(28.dp)
					) {
						Box(contentAlignment = Alignment.Center) {
							Icon(
								imageVector = Icons.Rounded.Lock,
								contentDescription = stringResource(R.string.mission_premium_badge_desc),
								modifier = Modifier.size(14.dp)
							)
						}
					}
				}

				if (mission.isComingSoon) {
					MissionComingSoonBadge(
						modifier = Modifier
							.align(Alignment.TopEnd)
							.padding(8.dp),
					)
				}

				SelectionCheckBadge(
					isVisible = isSelected,
					shape = checkBadgeShape,
					modifier = Modifier
						.align(Alignment.TopEnd)
						.padding(8.dp),
				)
			}

			Spacer(modifier = Modifier.height(12.dp))

			Text(
				text = stringResource(mission.titleRes),
				style = if (isSelected) {
					MaterialTheme.typography.titleMediumEmphasized
				} else {
					MaterialTheme.typography.titleMedium
				},
				color = contentColor,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis
			)

			Spacer(modifier = Modifier.height(4.dp))

			Text(
				text = stringResource(mission.descriptionRes),
				style = MaterialTheme.typography.bodySmall,
				color = contentColor.copy(alpha = 0.78f),
				maxLines = 2,
				minLines = 2,
				overflow = TextOverflow.Ellipsis
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MissionComingSoonBadge(modifier: Modifier = Modifier) {
	Surface(
		shape = CircleShape,
		color = MaterialTheme.colorScheme.tertiaryContainer,
		contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
		modifier = modifier,
	) {
		Text(
			text = stringResource(R.string.mission_coming_soon_badge),
			style = MaterialTheme.typography.labelSmallEmphasized,
			maxLines = 1,
			modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MissionComingSoonDialog(
	mission: AlarmMission,
	onDismiss: () -> Unit,
	onConfirm: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var showDialog by remember { mutableStateOf(false) }
	LaunchedEffect(Unit) { showDialog = true }

	Dialog(
		onDismissRequest = onDismiss,
		properties = DialogProperties(
			dismissOnBackPress = true,
			dismissOnClickOutside = true,
			usePlatformDefaultWidth = false,
			decorFitsSystemWindows = false,
		),
	) {
		BoxWithConstraints(
			modifier = modifier
				.fillMaxSize()
				.padding(horizontal = 24.dp, vertical = 24.dp),
			contentAlignment = Alignment.Center,
		) {
			val dialogMaxWidth = if (maxWidth < 600.dp) 420.dp else 460.dp
			AnimatedVisibility(
				visible = showDialog,
				enter = scaleIn(
					animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
					initialScale = 0.88f,
				) + fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
			) {
				MissionComingSoonDialogCard(
					mission = mission,
					onConfirm = onConfirm,
					modifier = Modifier
						.widthIn(max = dialogMaxWidth)
						.fillMaxWidth()
						.wrapContentHeight(),
				)
			}
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MissionComingSoonDialogCard(
	mission: AlarmMission,
	onConfirm: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val heroBackdropShape = mission.expressiveBackdropShape()
	val heroBackdropColor = mission.expressiveAccentContainerColor()
	val infiniteTransition = rememberInfiniteTransition(label = "coming_soon_hero_spin")
	val heroRotation = infiniteTransition.animateFloat(
		initialValue = 0f,
		targetValue = 360f,
		animationSpec = infiniteRepeatable(
			animation = tween(durationMillis = COMING_SOON_HERO_SPIN_DURATION_MS, easing = LinearEasing),
			repeatMode = RepeatMode.Restart,
		),
		label = "coming_soon_rotation",
	)

	Surface(
		modifier = modifier,
		shape = RoundedCornerShape(32.dp),
		color = MaterialTheme.colorScheme.surfaceContainerHigh,
		tonalElevation = 6.dp,
	) {
		Column(
			modifier = Modifier
				.fillMaxWidth()
				.padding(24.dp)
				.verticalScroll(rememberScrollState()),
			horizontalAlignment = Alignment.CenterHorizontally,
		) {
			Box(
				modifier = Modifier.size(124.dp),
				contentAlignment = Alignment.Center,
			) {
				Box(
					modifier = Modifier
						.fillMaxSize()
						.graphicsLayer { rotationZ = heroRotation.value }
						.background(heroBackdropColor, heroBackdropShape),
				)
				MissionIllustration(
					mission = mission,
					isSelected = true,
					modifier = Modifier.size(width = 112.dp, height = 96.dp),
				)
			}

			Spacer(modifier = Modifier.height(16.dp))

			Surface(
				shape = CircleShape,
				color = MaterialTheme.colorScheme.tertiaryContainer,
				contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
			) {
				Text(
					text = stringResource(R.string.mission_coming_soon_badge),
					style = MaterialTheme.typography.labelMediumEmphasized,
					modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
				)
			}

			Spacer(modifier = Modifier.height(12.dp))

			Text(
				text = stringResource(
					R.string.mission_coming_soon_title,
					stringResource(mission.titleRes),
				),
				style = MaterialTheme.typography.headlineSmallEmphasized,
				color = MaterialTheme.colorScheme.onSurface,
				textAlign = TextAlign.Center,
			)

			Spacer(modifier = Modifier.height(8.dp))

			Text(
				text = stringResource(R.string.mission_coming_soon_body),
				style = MaterialTheme.typography.bodyMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				textAlign = TextAlign.Center,
			)

			Spacer(modifier = Modifier.height(24.dp))

			val ctaHeight = ButtonDefaults.MediumContainerHeight
			Button(
				onClick = onConfirm,
				shapes = ButtonDefaults.shapesFor(ctaHeight),
				contentPadding = ButtonDefaults.contentPaddingFor(ctaHeight),
				modifier = Modifier
					.fillMaxWidth()
					.height(ctaHeight),
			) {
				Text(
					text = stringResource(R.string.mission_coming_soon_cta),
					style = MaterialTheme.typography.titleMediumEmphasized,
				)
			}
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SelectionCheckBadge(
	isVisible: Boolean,
	modifier: Modifier = Modifier,
	shape: Shape = CircleShape,
	size: Dp = DEFAULT_CHECK_BADGE_SIZE,
	iconSize: Dp = DEFAULT_CHECK_ICON_SIZE,
) {
	AnimatedVisibility(
		visible = isVisible,
		enter = scaleIn(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) +
			fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
		exit = scaleOut(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) +
			fadeOut(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
		modifier = modifier,
	) {
		Surface(
			color = MaterialTheme.colorScheme.primary,
			contentColor = MaterialTheme.colorScheme.onPrimary,
			shape = shape,
			modifier = Modifier.size(size),
		) {
			Box(contentAlignment = Alignment.Center) {
				Icon(
					imageVector = Icons.Rounded.Check,
					contentDescription = null,
					modifier = Modifier.size(iconSize),
				)
			}
		}
	}
}

@Preview(showBackground = true)
@Composable
private fun AlarmMissionListScreenLightPreview() {
	ExpressiveAlarmTheme(darkTheme = false) {
		AlarmMissionListScreen(
			onBack = {},
			onTrackEvent = { _, _ -> }
		)
	}
}

@Preview(showBackground = true)
@Composable
private fun AlarmMissionListScreenDarkPreview() {
	ExpressiveAlarmTheme(darkTheme = true) {
		AlarmMissionListScreen(
			onBack = {},
			onTrackEvent = { _, _ -> }
		)
	}
}

@OptIn(ExperimentalMaterial3Api::class)
private fun Modifier.missionTopBarNestedScroll(
	shouldShowTopBar: Boolean,
	scrollBehavior: TopAppBarScrollBehavior,
): Modifier = if (shouldShowTopBar) nestedScroll(scrollBehavior.nestedScrollConnection) else this
