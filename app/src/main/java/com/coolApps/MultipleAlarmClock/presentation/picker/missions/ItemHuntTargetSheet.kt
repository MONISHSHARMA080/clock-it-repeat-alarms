package com.coolApps.MultipleAlarmClock.presentation.picker.missions

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.domain.mission.HuntItem
import com.coolApps.MultipleAlarmClock.presentation.ExpressiveAlarmTheme
import com.coolApps.MultipleAlarmClock.presentation.mission.displayLabel
import com.coolApps.MultipleAlarmClock.presentation.mission.icon
import com.coolApps.MultipleAlarmClock.presentation.mission.titleRes
import kotlinx.coroutines.launch

private val SHEET_HORIZONTAL_PADDING = 20.dp
private val GRID_MIN_CELL_SIZE = 96.dp
private val GRID_MAX_HEIGHT = 360.dp
private val TILE_MIN_HEIGHT = 96.dp
private val TILE_ICON_BOX = 40.dp
private val TILE_ICON_SIZE = 22.dp
private val TILE_CHECK_SIZE = 20.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ItemHuntTargetSheet(
	initialTarget: HuntItem?,
	isLocked: Boolean,
	onConfirmTarget: (HuntItem) -> Unit,
	onDismiss: () -> Unit,
) {
	val sheetState = rememberBottomSheetState(
		initialValue = SheetValue.Hidden,
		enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
	)
	val scope = rememberCoroutineScope()
	var isConfirming by remember { mutableStateOf(false) }

	ModalBottomSheet(
		onDismissRequest = onDismiss,
		sheetState = sheetState,
		containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
	) {
		ItemHuntTargetPickerContent(
			initialTarget = initialTarget,
			isLocked = isLocked,
			onConfirmTarget = { item ->
				if (!isConfirming) {
					isConfirming = true
					scope.launch {
						try {
							sheetState.hide()
							onConfirmTarget(item)
						} finally {
							isConfirming = false
						}
					}
				}
			},
		)
	}
}

@Composable
private fun ItemHuntTargetPickerContent(
	initialTarget: HuntItem?,
	isLocked: Boolean,
	onConfirmTarget: (HuntItem) -> Unit,
) {
	val view = LocalView.current
	var selectedItem by rememberSaveable(initialTarget) { mutableStateOf(initialTarget) }

	Column(
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = SHEET_HORIZONTAL_PADDING)
			.padding(bottom = 20.dp),
	) {
		Text(
			text = stringResource(R.string.mission_item_hunt_pick_title),
			style = MaterialTheme.typography.headlineSmall,
			fontWeight = FontWeight.ExtraBold,
			color = MaterialTheme.colorScheme.onSurface,
		)
		Spacer(modifier = Modifier.height(4.dp))
		Text(
			text = stringResource(R.string.mission_item_hunt_pick_subtitle),
			style = MaterialTheme.typography.bodyMedium,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
		)
		Spacer(modifier = Modifier.height(16.dp))
		LazyVerticalGrid(
			columns = GridCells.Adaptive(minSize = GRID_MIN_CELL_SIZE),
			horizontalArrangement = Arrangement.spacedBy(10.dp),
			verticalArrangement = Arrangement.spacedBy(10.dp),
			contentPadding = PaddingValues(vertical = 4.dp),
			modifier = Modifier
				.fillMaxWidth()
				.weight(weight = 1f, fill = false)
				.heightIn(max = GRID_MAX_HEIGHT),
		) {
			items(items = HuntItem.entries, key = { it.name }) { item ->
				HuntItemTile(
					item = item,
					isSelected = selectedItem == item,
					onClick = {
						view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
						selectedItem = item
					},
				)
			}
		}
		Spacer(modifier = Modifier.height(18.dp))
		TargetConfirmButton(
			selectedItem = selectedItem,
			isLocked = isLocked,
			onClick = {
				selectedItem?.let { item ->
					view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
					onConfirmTarget(item)
				}
			},
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TargetConfirmButton(
	selectedItem: HuntItem?,
	isLocked: Boolean,
	onClick: () -> Unit,
) {
	val buttonHeight = ButtonDefaults.MediumContainerHeight
	val ctaText = when {
		selectedItem != null && isLocked -> stringResource(
			R.string.alarm_missions_unlock_mission,
			stringResource(AlarmMission.ITEM_HUNT.titleRes),
		)
		selectedItem != null -> stringResource(
			R.string.mission_item_hunt_confirm_target,
			stringResource(selectedItem.titleRes()),
		)
		else -> stringResource(R.string.mission_item_hunt_pick_cta_prompt)
	}
	Button(
		onClick = onClick,
		enabled = selectedItem != null,
		shapes = ButtonDefaults.shapesFor(buttonHeight),
		contentPadding = ButtonDefaults.contentPaddingFor(buttonHeight),
		modifier = Modifier.fillMaxWidth().height(buttonHeight),
	) {
		Text(text = ctaText, style = MaterialTheme.typography.titleMediumEmphasized)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HuntItemTile(
	item: HuntItem,
	isSelected: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val cornerRadius by animateDpAsState(
		targetValue = if (isSelected) 24.dp else 16.dp,
		animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
		label = "huntItemCorner",
	)
	val (containerColor, contentColor) = huntItemTileColors(isSelected)
	val border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
	val labelStyle = if (isSelected) {
		MaterialTheme.typography.labelMediumEmphasized
	} else {
		MaterialTheme.typography.labelMedium
	}

	Surface(
		onClick = onClick,
		shape = RoundedCornerShape(cornerRadius),
		color = containerColor,
		contentColor = contentColor,
		border = border,
		modifier = modifier
			.fillMaxWidth()
			.heightIn(min = TILE_MIN_HEIGHT)
			.semantics(mergeDescendants = true) {
				role = Role.RadioButton
				selected = isSelected
			},
	) {
		Box(modifier = Modifier.padding(8.dp)) {
			if (isSelected) TileCheckBadge(modifier = Modifier.align(Alignment.TopEnd))
			Column(
				horizontalAlignment = Alignment.CenterHorizontally,
				verticalArrangement = Arrangement.Center,
				modifier = Modifier.align(Alignment.Center),
			) {
				TileIconBadge(icon = item.icon(), isSelected = isSelected)
				Spacer(modifier = Modifier.height(6.dp))
				Text(
					text = item.displayLabel(),
					style = labelStyle,
					textAlign = TextAlign.Center,
					maxLines = 2,
					overflow = TextOverflow.Ellipsis,
				)
			}
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun huntItemTileColors(isSelected: Boolean): Pair<Color, Color> {
	val containerColor by animateColorAsState(
		targetValue = if (isSelected) {
			MaterialTheme.colorScheme.primaryContainer
		} else {
			MaterialTheme.colorScheme.surfaceContainerHigh
		},
		animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
		label = "huntItemContainer",
	)
	val contentColor by animateColorAsState(
		targetValue = if (isSelected) {
			MaterialTheme.colorScheme.onPrimaryContainer
		} else {
			MaterialTheme.colorScheme.onSurface
		},
		animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
		label = "huntItemContent",
	)
	return containerColor to contentColor
}

@Composable
private fun TileCheckBadge(modifier: Modifier = Modifier) {
	Surface(
		shape = CircleShape,
		color = MaterialTheme.colorScheme.primary,
		contentColor = MaterialTheme.colorScheme.onPrimary,
		modifier = modifier.size(TILE_CHECK_SIZE),
	) {
		Box(contentAlignment = Alignment.Center) {
			Icon(imageVector = Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(13.dp))
		}
	}
}

@Composable
private fun TileIconBadge(
	icon: ImageVector,
	isSelected: Boolean,
) {
	Surface(
		shape = CircleShape,
		color = if (isSelected) {
			MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
		} else {
			MaterialTheme.colorScheme.surfaceContainerHighest
		},
		modifier = Modifier.size(TILE_ICON_BOX),
	) {
		Box(contentAlignment = Alignment.Center) {
			Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(TILE_ICON_SIZE))
		}
	}
}

@Preview(showBackground = true)
@Composable
private fun ItemHuntTargetPickerPreview() {
	ExpressiveAlarmTheme(darkTheme = false) {
		ItemHuntTargetPickerContent(
			initialTarget = HuntItem.SINK,
			isLocked = false,
			onConfirmTarget = {},
		)
	}
}
