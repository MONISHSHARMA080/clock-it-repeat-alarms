package com.coolApps.MultipleAlarmClock.presentation.picker.missions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.coolApps.MultipleAlarmClock.R

private const val COMING_SOON_HERO_SPIN_DURATION_MS = 16000

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MissionComingSoonBadge(modifier: Modifier = Modifier) {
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
internal fun MissionComingSoonDialog(
	mission: AlarmMission?,
	onDismiss: () -> Unit,
	onConfirm: () -> Unit,
	modifier: Modifier = Modifier,
) {
	if (mission == null) return

	var showDialog by remember { mutableStateOf(false) }
	LaunchedEffect(mission) { showDialog = true }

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
			MissionComingSoonHero(mission = mission)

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
				text = stringResource(R.string.mission_coming_soon_title, stringResource(mission.titleRes)),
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
				modifier = Modifier.fillMaxWidth().height(ctaHeight),
			) {
				Text(
					text = stringResource(R.string.mission_coming_soon_cta),
					style = MaterialTheme.typography.titleMediumEmphasized,
				)
			}
		}
	}
}

@Composable
private fun MissionComingSoonHero(
	mission: AlarmMission,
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

	Box(
		modifier = modifier.size(124.dp),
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
}
