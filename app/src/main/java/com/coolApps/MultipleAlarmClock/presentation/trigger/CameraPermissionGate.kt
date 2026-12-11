package com.coolApps.MultipleAlarmClock.presentation.trigger

import android.Manifest
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.presentation.util.Permissions.openPermissionSettings
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale

private val PERMISSION_ICON_BOX = 72.dp
private val PERMISSION_ICON_SIZE = 34.dp
private val PERMISSION_CARD_MAX_WIDTH = 420.dp

@OptIn(ExperimentalPermissionsApi::class)
@Composable
internal fun CameraPermissionGate(
	@StringRes bodyRes: Int,
	onSwitchMission: () -> Unit,
	modifier: Modifier = Modifier,
	content: @Composable () -> Unit,
) {
	val context = LocalContext.current
	var isCameraRequested by rememberSaveable { mutableStateOf(false) }
	val cameraPermissionState = rememberPermissionState(Manifest.permission.CAMERA) {
		isCameraRequested = true
	}

	if (cameraPermissionState.status.isGranted) {
		Box(modifier = modifier) { content() }
		return
	}

	val isPermanentlyDenied = isCameraRequested && !cameraPermissionState.status.shouldShowRationale
	MissionScaffold(
		maxContentWidth = PERMISSION_CARD_MAX_WIDTH,
		verticalArrangement = Arrangement.Center,
		modifier = modifier,
	) {
		CameraPermissionBadge()
		Spacer(modifier = Modifier.height(20.dp))
		Text(
			text = stringResource(R.string.mission_item_hunt_camera_permission_title),
			style = MaterialTheme.typography.headlineSmall,
			fontWeight = FontWeight.Bold,
			textAlign = TextAlign.Center,
		)
		Spacer(modifier = Modifier.height(8.dp))
		Text(
			text = stringResource(bodyRes),
			style = MaterialTheme.typography.bodyMedium,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			textAlign = TextAlign.Center,
		)
		Spacer(modifier = Modifier.height(24.dp))
		CameraPermissionActions(
			isPermanentlyDenied = isPermanentlyDenied,
			onGrantCamera = {
				if (isPermanentlyDenied) {
					openPermissionSettings(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
				} else {
					cameraPermissionState.launchPermissionRequest()
				}
			},
			onSwitchMission = onSwitchMission,
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CameraPermissionActions(
	isPermanentlyDenied: Boolean,
	onGrantCamera: () -> Unit,
	onSwitchMission: () -> Unit,
) {
	val buttonHeight = ButtonDefaults.MediumContainerHeight
	val primaryLabelRes = if (isPermanentlyDenied) {
		R.string.permission_dialog_btn_open_settings
	} else {
		R.string.mission_item_hunt_grant_camera
	}
	Column(
		verticalArrangement = Arrangement.spacedBy(12.dp),
		modifier = Modifier.fillMaxWidth(),
	) {
		Button(
			onClick = onGrantCamera,
			shapes = ButtonDefaults.shapesFor(buttonHeight),
			modifier = Modifier.fillMaxWidth().height(buttonHeight),
		) {
			Text(text = stringResource(primaryLabelRes), style = MaterialTheme.typography.titleMediumEmphasized)
		}
		OutlinedButton(
			onClick = onSwitchMission,
			shapes = ButtonDefaults.shapesFor(buttonHeight),
			modifier = Modifier.fillMaxWidth().height(buttonHeight),
		) {
			Text(text = stringResource(R.string.mission_item_hunt_switch_mission), style = MaterialTheme.typography.titleMedium)
		}
	}
}

@Composable
private fun CameraPermissionBadge() {
	Surface(
		shape = RoundedCornerShape(24.dp),
		color = MaterialTheme.colorScheme.primaryContainer,
		modifier = Modifier.size(PERMISSION_ICON_BOX),
	) {
		Box(contentAlignment = Alignment.Center) {
			Icon(
				imageVector = Icons.Rounded.CameraAlt,
				contentDescription = null,
				tint = MaterialTheme.colorScheme.onPrimaryContainer,
				modifier = Modifier.size(PERMISSION_ICON_SIZE),
			)
		}
	}
}
