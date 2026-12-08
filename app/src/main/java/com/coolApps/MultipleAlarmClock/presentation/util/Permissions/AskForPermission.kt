package com.coolApps.MultipleAlarmClock.presentation.util.Permissions

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.presentation.logD

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlarmPermissionDialog(
	missingSteps: List<PermissionStep>,
	onAllCriticalGranted: () -> Unit,
	onDismiss: () -> Unit,
	onTrackEvent: (String, Map<String, Any>) -> Unit,
	modifier: Modifier = Modifier,
) {
	val context = LocalContext.current
	val activity = LocalActivity.current
	val latestOnAllCriticalGranted by rememberUpdatedState(onAllCriticalGranted)
	val latestOnTrackEvent by rememberUpdatedState(onTrackEvent)

	val initialSteps = remember(missingSteps) {
		missingSteps.ifEmpty { PermissionUtils.getRequiredPermissionSteps(context) }
	}
	var currentMissingSteps by remember {
		mutableStateOf(PermissionUtils.getRequiredPermissionSteps(context))
	}
	var hasRequestedNotification by rememberSaveable { mutableStateOf(false) }

	val notificationLauncher = rememberLauncherForActivityResult(
		contract = ActivityResultContracts.RequestPermission(),
	) {
		hasRequestedNotification = true
		currentMissingSteps = PermissionUtils.getRequiredPermissionSteps(context)
	}

	val isNotificationGranted = PermissionStep.PostNotification !in currentMissingSteps
	val isNotificationPermanentlyDenied = hasRequestedNotification &&
		!isNotificationGranted &&
		activity != null &&
		!ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
	val areAllCriticalGranted = currentMissingSteps.isEmpty()

	LifecycleResumeEffect(Unit) {
		currentMissingSteps = PermissionUtils.getRequiredPermissionSteps(context)
		onPauseOrDispose {}
	}

	LaunchedEffect(areAllCriticalGranted) {
		if (areAllCriticalGranted) latestOnAllCriticalGranted()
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
			Text(
				text = stringResource(R.string.permission_dialog_title),
				style = MaterialTheme.typography.headlineSmall,
				fontWeight = FontWeight.ExtraBold,
				textAlign = TextAlign.Center,
				color = MaterialTheme.colorScheme.onSurface,
				modifier = Modifier.fillMaxWidth(),
			)
		},
		text = {
			Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
				initialSteps.forEachIndexed { index, step ->
					val isGranted = step !in currentMissingSteps
					PermissionStepRow(
						step = step,
						isGranted = isGranted,
						isPermanentlyDenied = step == PermissionStep.PostNotification && isNotificationPermanentlyDenied,
						topCorner = if (index == 0) 20.dp else 8.dp,
						bottomCorner = if (index == initialSteps.lastIndex) 20.dp else 8.dp,
						onAction = {
							when (step) {
								PermissionStep.PostNotification -> {
									if (isNotificationPermanentlyDenied) {
										openPermissionSettings(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
									} else {
										notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
									}
								}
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
				shapes = ButtonDefaults.shapes(),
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

private fun openPermissionSettings(context: Context, primaryAction: String) {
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
	onAction: () -> Unit,
	topCorner: Dp = 20.dp,
	bottomCorner: Dp = 20.dp,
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
		Row(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 16.dp, vertical = 14.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.SpaceBetween,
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
			Spacer(Modifier.width(12.dp))

			AnimatedContent(
				targetState = isGranted,
				transitionSpec = {
					(fadeIn(animationSpec = statusEffectsSpec) +
						scaleIn(animationSpec = statusSpatialSpec, initialScale = 0.8f))
						.togetherWith(
							fadeOut(animationSpec = statusEffectsSpec) +
								scaleOut(animationSpec = statusSpatialSpec, targetScale = 0.8f),
						)
				},
				label = "permissionStepStatusTransition",
			) { granted ->
				if (granted) {
					Surface(
						shape = CircleShape,
						color = MaterialTheme.colorScheme.primaryContainer,
						modifier = Modifier.size(36.dp),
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
				} else {
					Button(
						onClick = onAction,
						shapes = ButtonDefaults.shapes(),
						contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
						colors = ButtonDefaults.buttonColors(
							containerColor = MaterialTheme.colorScheme.primary,
							contentColor = MaterialTheme.colorScheme.onPrimary,
						),
					) {
						Text(
							text = stringResource(
								when {
									isPermanentlyDenied || step.action != null -> R.string.permission_dialog_btn_open_settings
									else -> R.string.permission_dialog_btn_allow
								},
							),
							style = MaterialTheme.typography.labelLarge,
							fontWeight = FontWeight.Bold,
						)
					}
				}
			}
		}
	}
}
