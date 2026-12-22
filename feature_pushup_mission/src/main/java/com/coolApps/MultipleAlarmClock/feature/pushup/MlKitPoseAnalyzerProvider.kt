package com.coolApps.MultipleAlarmClock.feature.pushup

import com.coolApps.MultipleAlarmClock.data.mission.PoseAnalyzerHandle
import com.coolApps.MultipleAlarmClock.data.mission.PoseAnalyzerProvider
import com.coolApps.MultipleAlarmClock.domain.mission.PoseFrame

class MlKitPoseAnalyzerProvider : PoseAnalyzerProvider {
	override fun create(
		isFrontCamera: Boolean,
		onPoseDetected: (PoseFrame) -> Unit,
		onDetectorFailure: () -> Unit,
	): PoseAnalyzerHandle = PushUpPoseFrameAnalyzer(
		isFrontCamera = isFrontCamera,
		onPoseDetected = onPoseDetected,
		onDetectorFailure = onDetectorFailure,
	)
}
