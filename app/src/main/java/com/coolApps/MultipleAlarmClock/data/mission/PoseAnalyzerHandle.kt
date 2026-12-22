package com.coolApps.MultipleAlarmClock.data.mission

import androidx.camera.core.ImageAnalysis

interface PoseAnalyzerHandle {
	val analyzer: ImageAnalysis.Analyzer

	fun release()
}
