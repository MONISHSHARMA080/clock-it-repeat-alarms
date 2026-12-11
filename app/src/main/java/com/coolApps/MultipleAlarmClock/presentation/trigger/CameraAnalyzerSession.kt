package com.coolApps.MultipleAlarmClock.presentation.trigger

import androidx.camera.core.ImageAnalysis

internal data class CameraAnalyzerSession(
	val analyzer: ImageAnalysis.Analyzer,
	val release: () -> Unit,
)
