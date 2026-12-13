package com.coolApps.MultipleAlarmClock.presentation.util.Permissions

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.util.logD
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlarmPermissionDialog(
	missingSteps: List<PermissionStep>,
	onAllCriticalGranted: () -> Unit,
	onDismiss: () -> Unit,
	onTrackEvent: (String, Map<String, Any>) -> Unit,
	modifier: Modifier = Modifier,
) {
	val context = LocalContext.current
	val latestOnAllCriticalGranted by rememberUpdatedState(onAllCriticalGranted)
	val latestOnTrackEvent by rememberUpdatedState(onTrackEvent)

	val initialSteps = remember(missingSteps) {
		missingSteps.ifEmpty { PermissionUtils.getRequiredPermissionSteps(context) }
	}
	val isCameraRequired = remember(initialSteps) { PermissionStep.Camera in initialSteps }
	var currentMissingSteps by remember(isCameraRequired) {
		mutableStateOf(PermissionUtils.getRequiredPermissionSteps(context, includeCamera = isCameraRequired))
	}

	var isNotificationRequested by rememberSaveable { mutableStateOf(false) }
	var isCameraRequested by rememberSaveable { mutableStateOf(false) }
	val notificationPermState = rememberPermissionState(Manifest.permission.POST_NOTIFICATIONS) {
		isNotificationRequested = true
	}
	val cameraPermState = rememberPermissionState(Manifest.permission.CAMERA) {
		isCameraRequested = true
	}

	val isNotificationPermanentlyDenied = isNotificationRequested &&
		!notificationPermState.status.isGranted &&
		!notificationPermState.status.shouldShowRationale
	val isCameraPermanentlyDenied = isCameraRequested &&
		!cameraPermState.status.isGranted &&
		!cameraPermState.status.shouldShowRationale

	var areAllCriticalGranted by remember(isCameraRequired) {
		mutableStateOf(PermissionUtils.allRequiredPermissionsGranted(context, includeCamera = isCameraRequired))
	}

	fun refreshPermissionState() {
		currentMissingSteps = PermissionUtils.getRequiredPermissionSteps(context, includeCamera = isCameraRequired)
		areAllCriticalGranted = PermissionUtils.allRequiredPermissionsGranted(context, includeCamera = isCameraRequired)
	}

	LifecycleResumeEffect(isCameraRequired) {
		refreshPermissionState()
		onPauseOrDispose {}
	}

	LaunchedEffect(
		key1 = notificationPermState.status.isGranted,
		key2 = cameraPermState.status.isGranted,
	) {
		if (notificationPermState.status.isGranted || cameraPermState.status.isGranted) {
			refreshPermissionState()
		}
	}

	LaunchedEffect(areAllCriticalGranted) {
		if (areAllCriticalGranted) {
			latestOnAllCriticalGranted()
		}
	}

	LaunchedEffect(Unit) {
		latestOnTrackEvent(
			"permission_dialog_shown",
			mapOf(
				"permission name" to initialSteps.map { it.id },
				"permission count" to initialSteps.size,
			),
		)
	}

	val confirmContainerColor by animateColorAsState(
		targetValue = if (areAllCriticalGranted) {
			MaterialTheme.colorScheme.primary
		} else {
			MaterialTheme.colorScheme.surfaceContainerHighest
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "confirmContainerColor",
	)
	val confirmContentColor by animateColorAsState(
		targetValue = if (areAllCriticalGranted) {
			MaterialTheme.colorScheme.onPrimary
		} else {
			MaterialTheme.colorScheme.onSurface
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "confirmContentColor",
	)

	AlertDialog(
		onDismissRequest = onDismiss,
		modifier = modifier.widthIn(max = 480.dp),
		shape = RoundedCornerShape(32.dp),
		containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
		tonalElevation = 6.dp,
		icon = {
			Surface(
				shape = RoundedCornerShape(22.dp),
				color = MaterialTheme.colorScheme.primaryContainer,
				modifier = Modifier.size(60.dp),
			) {
				Box(contentAlignment = Alignment.Center) {
					Icon(
						imageVector = Icons.Default.Security,
						contentDescription = null,
						tint = MaterialTheme.colorScheme.onPrimaryContainer,
						modifier = Modifier.size(30.dp),
					)
				}
			}
		},
		title = {
			Column(
				modifier = Modifier.fillMaxWidth(),
				horizontalAlignment = Alignment.CenterHorizontally,
			) {
				Text(
					text = stringResource(R.string.permission_dialog_title),
					style = MaterialTheme.typography.headlineSmall,
					fontWeight = FontWeight.ExtraBold,
					textAlign = TextAlign.Center,
					color = MaterialTheme.colorScheme.onSurface,
				)
			}
		},
		text = {
			Column(
				modifier = Modifier.verticalScroll(rememberScrollState()),
				verticalArrangement = Arrangement.spacedBy(4.dp),
			) {
				initialSteps.forEachIndexed { index, step ->
					val isGranted = when (step) {
						PermissionStep.PostNotification -> notificationPermState.status.isGranted || step !in currentMissingSteps
						PermissionStep.Camera -> cameraPermState.status.isGranted || step !in currentMissingSteps
						PermissionStep.ExactAlarm,
						PermissionStep.FullScreenIntent -> step !in currentMissingSteps
					}
					val isPermanentlyDenied = when (step) {
						PermissionStep.PostNotification -> isNotificationPermanentlyDenied
						PermissionStep.Camera -> isCameraPermanentlyDenied
						PermissionStep.ExactAlarm,
						PermissionStep.FullScreenIntent -> false
					}
					val topCorner = if (index == 0) 20.dp else 8.dp
					val bottomCorner = if (index == initialSteps.lastIndex) 20.dp else 8.dp

					fun handleRuntimePermissionClick(
						isGrantedNow: Boolean,
						isDeniedPermanently: Boolean,
						launchRequest: () -> Unit,
					) {
						when {
							isGrantedNow -> refreshPermissionState()
							isDeniedPermanently -> openPermissionSettings(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
							else -> launchRequest()
						}
					}

					PermissionStepRow(
						step = step,
						isGranted = isGranted,
						isPermanentlyDenied = isPermanentlyDenied,
						topCorner = topCorner,
						bottomCorner = bottomCorner,
						onAction = {
							when (step) {
								PermissionStep.PostNotification -> handleRuntimePermissionClick(
									isGrantedNow = notificationPermState.status.isGranted,
									isDeniedPermanently = isNotificationPermanentlyDenied,
									launchRequest = notificationPermState::launchPermissionRequest,
								)
								PermissionStep.Camera -> handleRuntimePermissionClick(
									isGrantedNow = cameraPermState.status.isGranted,
									isDeniedPermanently = isCameraPermanentlyDenied,
									launchRequest = cameraPermState::launchPermissionRequest,
								)
								PermissionStep.ExactAlarm,
								PermissionStep.FullScreenIntent -> {
									step.action?.let { openPermissionSettings(context, it) }
								}
							}
						},
					)
				}
			}
		},
		confirmButton = {
			FilledTonalButton(
				onClick = { if (areAllCriticalGranted) onAllCriticalGranted() else onDismiss() },
				shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
				colors = ButtonDefaults.filledTonalButtonColors(
					containerColor = confirmContainerColor,
					contentColor = confirmContentColor,
				),
			) {
				Text(
					text = stringResource(
						if (areAllCriticalGranted) R.string.permission_dialog_btn_done else R.string.permission_dialog_btn_cancel,
					),
					fontWeight = FontWeight.Bold,
				)
			}
		},
	)
}

internal fun openPermissionSettings(context: Context, primaryAction: String) {
	val packageUri = Uri.fromParts("package", context.packageName, null)
	val candidates = listOf(
		Intent(primaryAction).apply { data = packageUri },
		Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply { data = packageUri },
		Intent(Settings.ACTION_SETTINGS),
	)
	for (intent in candidates) {
		try {
			context.startActivity(intent)
			return
		} catch (e: ActivityNotFoundException) {
			logD("Settings intent ${intent.action.orEmpty()} unavailable: ${e.message.orEmpty()}")
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PermissionStepRow(
	step: PermissionStep,
	isGranted: Boolean,
	isPermanentlyDenied: Boolean,
	topCorner: Dp = 20.dp,
	bottomCorner: Dp = 20.dp,
	onAction: () -> Unit,
) {
	val containerColor by animateColorAsState(
		targetValue = if (isGranted) {
			MaterialTheme.colorScheme.secondaryContainer
		} else {
			MaterialTheme.colorScheme.surfaceContainerLowest
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "permContainerColor",
	)

	val statusEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
	val statusSpatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
	val statusSizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
	val actionLabelRes = if (isPermanentlyDenied || step.action != null) {
		R.string.permission_dialog_btn_open_settings
	} else {
		R.string.permission_dialog_btn_allow
	}

	Surface(
		modifier = Modifier.fillMaxWidth(),
		shape = RoundedCornerShape(
			topStart = topCorner,
			topEnd = topCorner,
			bottomStart = bottomCorner,
			bottomEnd = bottomCorner,
		),
		color = containerColor,
	) {
		Column(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 16.dp, vertical = 14.dp),
		) {
			Row(
				modifier = Modifier.fillMaxWidth(),
				verticalAlignment = Alignment.CenterVertically,
			) {
				Column(modifier = Modifier.weight(1f)) {
					Text(
						text = stringResource(step.titleRes),
						style = MaterialTheme.typography.titleMedium,
						color = MaterialTheme.colorScheme.onSurface,
						fontWeight = FontWeight.Bold,
					)
					Spacer(modifier = Modifier.height(3.dp))
					Text(
						text = stringResource(step.rationaleRes),
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant,
					)
				}

				AnimatedVisibility(
					visible = isGranted,
					enter = fadeIn(animationSpec = statusEffectsSpec) +
						scaleIn(animationSpec = statusSpatialSpec, initialScale = 0.8f) +
						expandHorizontally(animationSpec = statusSizeSpec),
					exit = fadeOut(animationSpec = statusEffectsSpec) +
						scaleOut(animationSpec = statusSpatialSpec, targetScale = 0.8f) +
						shrinkHorizontally(animationSpec = statusSizeSpec),
				) {
					GrantedBadge(modifier = Modifier.padding(start = 12.dp))
				}
			}

			AnimatedVisibility(
				visible = !isGranted,
				enter = fadeIn(animationSpec = statusEffectsSpec) +
					expandVertically(animationSpec = statusSizeSpec),
				exit = fadeOut(animationSpec = statusEffectsSpec) +
					shrinkVertically(animationSpec = statusSizeSpec),
			) {
				PermissionActionButton(
					labelRes = actionLabelRes,
					onClick = onAction,
				)
			}
		}
	}
}

@Composable
private fun GrantedBadge(modifier: Modifier = Modifier) {
	Surface(
		shape = CircleShape,
		color = MaterialTheme.colorScheme.primaryContainer,
		modifier = modifier.size(36.dp),
	) {
		Box(contentAlignment = Alignment.Center) {
			Icon(
				imageVector = Icons.Default.CheckCircle,
				contentDescription = stringResource(R.string.permission_dialog_done_desc),
				tint = MaterialTheme.colorScheme.primary,
				modifier = Modifier.size(22.dp),
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PermissionActionButton(
	@StringRes labelRes: Int,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	Box(
		modifier = modifier
			.fillMaxWidth()
			.padding(top = 12.dp),
		contentAlignment = Alignment.CenterEnd,
	) {
		Button(
			onClick = onClick,
			shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
			contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
			colors = ButtonDefaults.buttonColors(
				containerColor = MaterialTheme.colorScheme.primary,
				contentColor = MaterialTheme.colorScheme.onPrimary,
			),
		) {
			Text(
				text = stringResource(labelRes),
				style = MaterialTheme.typography.labelLarge,
				fontWeight = FontWeight.Bold,
				textAlign = TextAlign.Center,
			)
		}
	}
}
