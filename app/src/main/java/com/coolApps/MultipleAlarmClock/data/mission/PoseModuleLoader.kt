package com.coolApps.MultipleAlarmClock.data.mission

import android.content.Context
import com.coolApps.MultipleAlarmClock.domain.mission.PoseFrame
import com.coolApps.MultipleAlarmClock.util.logD
import com.google.android.play.core.splitinstall.SplitInstallManagerFactory
import com.google.android.play.core.splitinstall.SplitInstallRequest
import java.util.ServiceConfigurationError
import java.util.ServiceLoader

private const val PUSHUP_FEATURE_MODULE_NAME = "feature_pushup_mission"
private const val POSE_LOADER_TAG = "PoseModuleLoader"

object PoseModuleLoader {
	fun createAnalyzer(
		context: Context,
		isFrontCamera: Boolean,
		onPoseDetected: (PoseFrame) -> Unit,
		onDetectorFailure: () -> Unit,
	): PoseAnalyzerHandle? {
		val provider = loadProvider()
		if (provider == null) {
			requestInstall(context)
			return null
		}
		return provider.create(
			isFrontCamera = isFrontCamera,
			onPoseDetected = onPoseDetected,
			onDetectorFailure = onDetectorFailure,
		)
	}

	fun requestInstall(context: Context) {
		val manager = SplitInstallManagerFactory.create(context.applicationContext)
		if (PUSHUP_FEATURE_MODULE_NAME in manager.installedModules) {
			return
		}
		val request = SplitInstallRequest.newBuilder()
			.addModule(PUSHUP_FEATURE_MODULE_NAME)
			.build()
		manager.startInstall(request).addOnFailureListener { error ->
			logD("[$POSE_LOADER_TAG] Failed to request $PUSHUP_FEATURE_MODULE_NAME install: $error")
		}
	}

	private fun loadProvider(): PoseAnalyzerProvider? = try {
		ServiceLoader
			.load(PoseAnalyzerProvider::class.java, PoseAnalyzerProvider::class.java.classLoader)
			.firstOrNull()
	} catch (error: ServiceConfigurationError) {
		logD("[$POSE_LOADER_TAG] Failed to load PoseAnalyzerProvider: $error")
		null
	}
}
