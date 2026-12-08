package com.coolApps.MultipleAlarmClock.domain.mission

data class PushUpSample(
	val isNear: Boolean,
	val isPhoneFlatFaceUp: Boolean,
	val timestampMs: Long,
)
