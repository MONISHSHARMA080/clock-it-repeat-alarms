package com.coolApps.MultipleAlarmClock.receiver

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AlarmVolumePolicyTest {

	@Test
	fun `isMutedAlarmVolume treats zero, negative, and NaN as muted while keeping null and positive audible`() {
		assertThat(isMutedAlarmVolume(null)).isFalse()
		assertThat(isMutedAlarmVolume(0f)).isTrue()
		assertThat(isMutedAlarmVolume(-0.25f)).isTrue()
		assertThat(isMutedAlarmVolume(Float.NaN)).isTrue()
		assertThat(isMutedAlarmVolume(0.5f)).isFalse()
		assertThat(isMutedAlarmVolume(1.5f)).isFalse()
	}

	@Test
	fun `computeTargetStreamVolume rounds up to keep stream step at or above requested fraction`() {
		assertThat(computeTargetStreamVolume(fraction = 0.5f, minStreamVolume = 0, maxStreamVolume = 7)).isEqualTo(4)
		assertThat(computeTargetStreamVolume(fraction = 0.45f, minStreamVolume = 0, maxStreamVolume = 7)).isEqualTo(4)
		assertThat(computeTargetStreamVolume(fraction = 0.05f, minStreamVolume = 1, maxStreamVolume = 7)).isEqualTo(1)
		assertThat(computeTargetStreamVolume(fraction = 0.05f, minStreamVolume = 0, maxStreamVolume = 7)).isEqualTo(1)
		assertThat(computeTargetStreamVolume(fraction = 1f, minStreamVolume = 1, maxStreamVolume = 7)).isEqualTo(7)
		assertThat(computeTargetStreamVolume(fraction = 0.5f, minStreamVolume = 0, maxStreamVolume = 0)).isNull()
	}

	@Test
	fun `computePlayerGain attenuates residual error from quantized stream steps or blocked stream changes`() {
		val quantizedGain = computePlayerGain(requestedFraction = 0.5f, appliedStreamVolume = 4, maxStreamVolume = 7)
		assertThat(quantizedGain * (4f / 7f)).isWithin(0.001f).of(0.5f)

		val roundedUpGain = computePlayerGain(requestedFraction = 0.45f, appliedStreamVolume = 4, maxStreamVolume = 7)
		assertThat(roundedUpGain * (4f / 7f)).isWithin(0.001f).of(0.45f)

		val dndBlockedGain = computePlayerGain(requestedFraction = 0.2f, appliedStreamVolume = 3, maxStreamVolume = 7)
		assertThat(dndBlockedGain * (3f / 7f)).isWithin(0.001f).of(0.2f)

		val quietGain = computePlayerGain(requestedFraction = 0.05f, appliedStreamVolume = 1, maxStreamVolume = 7)
		assertThat(quietGain * (1f / 7f)).isWithin(0.001f).of(0.05f)

		assertThat(computePlayerGain(requestedFraction = 1f, appliedStreamVolume = 7, maxStreamVolume = 7)).isEqualTo(1f)
		assertThat(computePlayerGain(requestedFraction = 0f, appliedStreamVolume = 3, maxStreamVolume = 7)).isEqualTo(0f)
	}
}
