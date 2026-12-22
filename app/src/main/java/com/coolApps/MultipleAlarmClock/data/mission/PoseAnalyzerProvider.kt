package com.coolApps.MultipleAlarmClock.data.mission

import com.coolApps.MultipleAlarmClock.domain.mission.PoseFrame

interface PoseAnalyzerProvider {
	fun create(
		isFrontCamera: Boolean,
		onPoseDetected: (PoseFrame) -> Unit,
		onDetectorFailure: () -> Unit,
	): PoseAnalyzerHandle
}
