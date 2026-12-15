package com.coolApps.MultipleAlarmClock.presentation.picker

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R

private val INTERVAL_PRESET_MINUTES = listOf(1L, 2L, 5L, 10L, 15L, 30L, 60L)
private const val MINUTES_PER_HOUR = 60L

@Composable
internal fun IntervalPresetChips(
	selectedMinutes: Long,
	onSelectMinutes: (Long) -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current

	LazyRow(
		modifier = modifier
			.fillMaxWidth()
			.padding(bottom = 10.dp),
		contentPadding = PaddingValues(horizontal = 16.dp),
		horizontalArrangement = Arrangement.spacedBy(8.dp),
	) {
		items(items = INTERVAL_PRESET_MINUTES, key = { it }) { preset ->
			val isSelected = selectedMinutes == preset
			val chipLabel = if (preset == MINUTES_PER_HOUR) {
				stringResource(R.string.alarm_picker_interval_chip_hour, 1)
			} else {
				stringResource(R.string.alarm_picker_interval_chip_min, preset)
			}
			FilterChip(
				selected = isSelected,
				onClick = {
					view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
					onSelectMinutes(preset)
				},
				label = {
					Text(
						text = chipLabel,
						style = typography.labelMedium,
						fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
					)
				},
			)
		}
	}
}
