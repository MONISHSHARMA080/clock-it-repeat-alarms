package com.coolApps.MultipleAlarmClock.presentation.picker

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DatePickerModal(
	onDateSelect: (LocalDate) -> Unit,
	onDismiss: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val todayUtcStart = remember {
		LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
	}
	val datePickerState = rememberDatePickerState(
		selectableDates = remember(todayUtcStart) {
			object : SelectableDates {
				override fun isSelectableDate(utcTimeMillis: Long): Boolean =
					utcTimeMillis >= todayUtcStart
			}
		},
	)
	val buttonShapes = ButtonDefaults.shapesFor(40.dp)

	DatePickerDialog(
		onDismissRequest = onDismiss,
		modifier = modifier,
		shape = RoundedCornerShape(32.dp),
		confirmButton = {
			Button(
				onClick = {
					datePickerState.selectedDateMillis?.let { utcMillis ->
						onDateSelect(Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate())
					}
					onDismiss()
				},
				shapes = buttonShapes,
			) {
				Text(
					text = stringResource(R.string.common_ok),
					style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
				)
			}
		},
		dismissButton = {
			FilledTonalButton(
				onClick = onDismiss,
				shapes = buttonShapes,
			) {
				Text(
					text = stringResource(R.string.alarm_picker_cancel),
					style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
				)
			}
		},
	) {
		DatePicker(state = datePickerState)
	}
}
