package com.coolApps.MultipleAlarmClock.util

import androidx.annotation.StringRes
import com.coolApps.MultipleAlarmClock.R
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

data class OfflineNotificationContent(
	val id: Int,
	@StringRes val titleRes: Int,
	@StringRes val messageRes: Int,
) {
	override fun toString(): String {
		return "OfflineNotificationContent(id=$id, titleRes=$titleRes, messageRes=$messageRes)"
	}
}

sealed class OfflineNotificationTimeSlot(
	val slotName: String,
	val defaultHour: Int,
	val defaultMinute: Int,
	val notifications: List<OfflineNotificationContent>,
) {
	data object Morning : OfflineNotificationTimeSlot(
		slotName = "morning",
		defaultHour = DEFAULT_MORNING_HOUR,
		defaultMinute = DEFAULT_MORNING_MINUTE,
		notifications = listOf(
			OfflineNotificationContent(1, R.string.offline_notification_morning_title_1, R.string.offline_notification_morning_msg_1),
			OfflineNotificationContent(2, R.string.offline_notification_morning_title_2, R.string.offline_notification_morning_msg_2),
			OfflineNotificationContent(3, R.string.offline_notification_morning_title_3, R.string.offline_notification_morning_msg_3),
			OfflineNotificationContent(4, R.string.offline_notification_morning_title_4, R.string.offline_notification_morning_msg_4),
		)
	)

	data object Evening : OfflineNotificationTimeSlot(
		slotName = "evening",
		defaultHour = DEFAULT_EVENING_HOUR,
		defaultMinute = DEFAULT_EVENING_MINUTE,
		notifications = listOf(
			OfflineNotificationContent(1, R.string.offline_notification_evening_title_1, R.string.offline_notification_evening_msg_1),
			OfflineNotificationContent(2, R.string.offline_notification_evening_title_2, R.string.offline_notification_evening_msg_2),
			OfflineNotificationContent(5, R.string.offline_notification_evening_title_5, R.string.offline_notification_evening_msg_5),
		)
	)

	data object Night : OfflineNotificationTimeSlot(
		slotName = "night",
		defaultHour = DEFAULT_NIGHT_HOUR,
		defaultMinute = DEFAULT_NIGHT_MINUTE,
		notifications = listOf(
			OfflineNotificationContent(1, R.string.offline_notification_night_title_1, R.string.offline_notification_night_msg_1),
			OfflineNotificationContent(2, R.string.offline_notification_night_title_2, R.string.offline_notification_night_msg_2),
		)
	)

	override fun toString(): String {
		return "OfflineNotificationTimeSlot(slotName='$slotName', defaultHour=$defaultHour, defaultMinute=$defaultMinute, notifications=$notifications)"
	}

	fun getRandomNotification(): OfflineNotificationContent {
		return notifications.random()
	}

	fun getNotificationById(id: Int): OfflineNotificationContent {
		return notifications.firstOrNull { it.id == id } ?: notifications.random()
	}

	fun calculateNextTriggerTime(fromMillis: Long = System.currentTimeMillis()): Long {
		val zoneId = ZoneId.systemDefault()
		val fromZdt = Instant.ofEpochMilli(fromMillis).atZone(zoneId)
		var candidate = fromZdt.toLocalDate()
			.atTime(LocalTime.of(defaultHour, defaultMinute))
			.atZone(zoneId)
		if (candidate.toInstant().toEpochMilli() <= fromMillis) {
			candidate = candidate.plusDays(1)
		}
		return candidate.toInstant().toEpochMilli()
	}

	companion object {
		const val DEFAULT_MORNING_HOUR = 8
		const val DEFAULT_MORNING_MINUTE = 0

		const val DEFAULT_EVENING_HOUR = 18
		const val DEFAULT_EVENING_MINUTE = 0

		const val DEFAULT_NIGHT_HOUR = 21
		const val DEFAULT_NIGHT_MINUTE = 0

		private const val SLOT_LOOKAHEAD_HOURS = 4
		private const val HOURS_IN_DAY = 24
		private const val MORNING_START_HOUR = 5
		private const val MORNING_END_HOUR = 11
		private const val EVENING_START_HOUR = 12
		private const val EVENING_END_HOUR = 19

		val allSlots: List<OfflineNotificationTimeSlot> = listOf(Morning, Evening, Night)

		fun fromSlotName(name: String?): OfflineNotificationTimeSlot {
			return when (name?.lowercase()) {
				"morning" -> Morning
				"evening" -> Evening
				"night" -> Night
				else -> getAppropriateSlotForCurrentTime()
			}
		}

		fun getAppropriateSlotForCurrentTime(nowMillis: Long = System.currentTimeMillis()): OfflineNotificationTimeSlot {
			val hour = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).hour
			val targetHour = (hour + SLOT_LOOKAHEAD_HOURS) % HOURS_IN_DAY
			return when (targetHour) {
				in MORNING_START_HOUR..MORNING_END_HOUR -> Morning
				in EVENING_START_HOUR..EVENING_END_HOUR -> Evening
				else -> Night
			}
		}

		fun getNextUpcomingSlot(nowMillis: Long = System.currentTimeMillis()): Pair<OfflineNotificationTimeSlot, Long> {
			return allSlots
				.map { slot -> slot to slot.calculateNextTriggerTime(nowMillis) }
				.minByOrNull { it.second } ?: (Morning to Morning.calculateNextTriggerTime(nowMillis))
		}
	}
}
