package com.coolApps.MultipleAlarmClock.data.mission

interface ItemHuntEnvironment {
	fun isCameraHardwareAvailable(): Boolean
	fun isCameraPermissionGranted(): Boolean
	fun prepareModel()
}
