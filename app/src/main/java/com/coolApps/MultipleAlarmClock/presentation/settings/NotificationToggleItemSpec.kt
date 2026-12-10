package com.coolApps.MultipleAlarmClock.presentation.settings

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp

internal data class NotificationToggleItemSpec(
	val icon: ImageVector,
	@param:StringRes val titleRes: Int,
	@param:StringRes val subtitleRes: Int,
	val isChecked: Boolean,
	val mutedChannelId: String?,
	val topCorner: Dp,
	val bottomCorner: Dp,
)
