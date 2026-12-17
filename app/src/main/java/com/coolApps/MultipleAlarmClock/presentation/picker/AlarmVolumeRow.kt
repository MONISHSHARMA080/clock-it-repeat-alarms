package com.coolApps.MultipleAlarmClock.presentation.picker

import android.content.Context
import android.media.AudioManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Label
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.coolApps.MultipleAlarmClock.R
import kotlin.math.roundToInt

private const val INACTIVE_VOLUME_ALPHA = 0.5f
private const val MIN_WAVY_PROGRESS = 0.05f
private const val PERCENT_MAX = 100
private val VolumeLabelMinWidth = 24.dp
private val WavyTrackThumbGap = 10.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlarmVolumeRow(
	volume: Float?,
	shape: Shape,
	onVolumeChange: (Float) -> Unit,
	onUseSystemVolume: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val context = LocalContext.current
	val isCustomVolume = volume != null
	val systemVolume = remember(context) { systemAlarmVolumeFraction(context) }
	val displayedVolume = (volume ?: systemVolume).coerceIn(minimumValue = 0f, maximumValue = 1f)
	val sliderAccentColor by animateColorAsState(
		targetValue = if (isCustomVolume) {
			colorScheme.primary
		} else {
			colorScheme.secondary.copy(alpha = INACTIVE_VOLUME_ALPHA)
		},
		animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
		label = "volumeSliderAccentColor",
	)
	val sliderColors = SliderDefaults.colors(
		thumbColor = sliderAccentColor,
		activeTrackColor = sliderAccentColor,
		activeTickColor = sliderAccentColor,
	)
	val sliderState = rememberSyncedSliderState(displayedVolume = displayedVolume)
	val interactionSource = remember { MutableInteractionSource() }

	SegmentedSettingRow(shape = shape, modifier = modifier) {
		Column(modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 2.dp)) {
			AlarmVolumeHeader(isCustomVolume = isCustomVolume, onUseSystemVolume = onUseSystemVolume)
			Slider(
				state = sliderState,
				onValueChange = onVolumeChange,
				interactionSource = interactionSource,
				colors = sliderColors,
				thumb = { state ->
					AlarmVolumeThumb(
						sliderState = state,
						interactionSource = interactionSource,
						colors = sliderColors,
					)
				},
				track = { state ->
					AlarmVolumeTrack(
						sliderState = state,
						colors = sliderColors,
					)
				},
				modifier = Modifier.fillMaxWidth(),
			)
		}
	}
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlarmVolumeTrack(
	sliderState: SliderState,
	colors: SliderColors,
	modifier: Modifier = Modifier,
) {
	LinearWavyProgressIndicator(
		progress = { sliderState.coercedValueAsFraction },
		modifier = modifier
			.fillMaxWidth()
			.clearAndSetSemantics {},
		color = colors.activeTrackColor,
		trackColor = colors.inactiveTrackColor,
		gapSize = WavyTrackThumbGap,
		stopSize = 0.dp,
		amplitude = { progress -> if (progress <= MIN_WAVY_PROGRESS) 0f else 1f },
		waveSpeed = if (sliderState.isDragging) {
			WavyProgressIndicatorDefaults.LinearDeterminateWavelength
		} else {
			0.dp
		},
	)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun rememberSyncedSliderState(displayedVolume: Float): SliderState {
	val sliderState = rememberSliderState(value = displayedVolume)
	val resetMotionSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
	if (sliderState.isDragging) {
		SideEffect {
			if (sliderState.value != displayedVolume) {
				sliderState.value = displayedVolume
			}
		}
	} else {
		LaunchedEffect(displayedVolume) {
			if (sliderState.value != displayedVolume) {
				animate(
					initialValue = sliderState.value,
					targetValue = displayedVolume,
					animationSpec = resetMotionSpec,
				) { value, _ ->
					sliderState.value = value
				}
			}
		}
	}
	return sliderState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlarmVolumeThumb(
	sliderState: SliderState,
	interactionSource: MutableInteractionSource,
	colors: SliderColors,
	modifier: Modifier = Modifier,
) {
	Label(
		label = {
			PlainTooltip(shape = CircleShape) {
				val volumePercent = (sliderState.value * PERCENT_MAX).roundToInt()
				Text(
					text = stringResource(R.string.alarm_picker_volume_percent, volumePercent),
					style = typography.labelLarge,
					textAlign = TextAlign.Center,
					maxLines = 1,
					softWrap = false,
					modifier = Modifier.widthIn(min = VolumeLabelMinWidth),
				)
			}
		},
		interactionSource = interactionSource,
		modifier = modifier,
	) {
		SliderDefaults.Thumb(
			interactionSource = interactionSource,
			colors = colors,
		)
	}
}

@Composable
private fun AlarmVolumeHeader(
	isCustomVolume: Boolean,
	onUseSystemVolume: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val view = LocalView.current
	Row(
		modifier = modifier.fillMaxWidth(),
		verticalAlignment = Alignment.CenterVertically,
	) {
		ExpressiveSettingIconBadge(
			icon = Icons.AutoMirrored.Rounded.VolumeUp,
			contentColor = colorScheme.onSurface,
		)
		Spacer(modifier = Modifier.width(14.dp))
		Text(
			text = stringResource(R.string.alarm_picker_alarm_volume),
			color = colorScheme.onSurface,
			style = typography.titleSmall,
			modifier = Modifier.weight(1f),
		)
		IconButton(
			onClick = {
				view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
				onUseSystemVolume()
			},
			enabled = isCustomVolume,
		) {
			Icon(
				imageVector = Icons.Rounded.Close,
				contentDescription = stringResource(R.string.alarm_picker_reset_volume_desc),
				modifier = Modifier.size(20.dp),
			)
		}
	}
}

private fun systemAlarmVolumeFraction(context: Context): Float {
	val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0f
	val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
	return if (maxVolume > 0) {
		audioManager.getStreamVolume(AudioManager.STREAM_ALARM).toFloat() / maxVolume
	} else {
		0f
	}
}
