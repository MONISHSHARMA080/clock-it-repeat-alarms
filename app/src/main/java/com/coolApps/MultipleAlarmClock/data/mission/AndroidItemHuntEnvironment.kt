package com.coolApps.MultipleAlarmClock.data.mission

import android.content.Context
import android.content.pm.PackageManager
import com.coolApps.MultipleAlarmClock.di.ApplicationContext
import com.coolApps.MultipleAlarmClock.presentation.logD
import com.coolApps.MultipleAlarmClock.presentation.util.Permissions.PermissionUtils
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class AndroidItemHuntEnvironment(
	@ApplicationContext private val context: Context,
) : ItemHuntEnvironment {

	override fun isCameraHardwareAvailable(): Boolean =
		context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

	override fun isCameraPermissionGranted(): Boolean =
		PermissionUtils.isCameraGranted(context)

	override fun prepareModel() {
		ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS).use { labeler ->
			val request = ModuleInstallRequest.newBuilder()
				.addApi(labeler)
				.build()
			ModuleInstall.getClient(context)
				.installModules(request)
				.addOnFailureListener { error ->
					logD("[AndroidItemHuntEnvironment] ML Kit model prefetch failed: ${error.message.orEmpty()}")
				}
		}
	}
}
