package com.coolApps.MultipleAlarmClock.presentation.picker.missions

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R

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

@Composable
internal fun MissionComingSoonDialog(
	mission: AlarmMission,
	onDismiss: () -> Unit,
	modifier: Modifier = Modifier,
) {
	AlertDialog(
		onDismissRequest = onDismiss,
		modifier = modifier,
		title = {
			Text(text = stringResource(R.string.mission_coming_soon_title, stringResource(mission.titleRes)))
		},
		text = {
			Text(text = stringResource(R.string.mission_coming_soon_body))
		},
		confirmButton = {
			TextButton(onClick = onDismiss) {
				Text(text = stringResource(R.string.mission_coming_soon_cta))
			}
		},
	)
}
