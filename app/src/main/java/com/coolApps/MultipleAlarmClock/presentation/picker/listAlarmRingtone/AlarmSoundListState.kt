package com.coolApps.MultipleAlarmClock.presentation.picker.listAlarmRingtone

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.coolApps.MultipleAlarmClock.data.model.AlarmSound

@Immutable
data class AlarmSoundListState(
	val sounds: List<AlarmSound>,
	val selectedSound: AlarmSound? = null,
	val previewingUri: Uri? = null,
	val isPreviewingRandom: Boolean = false,
	val isSelectionCompleted: Boolean = false,
	val shouldShowBannerAd: Boolean = false,
)
