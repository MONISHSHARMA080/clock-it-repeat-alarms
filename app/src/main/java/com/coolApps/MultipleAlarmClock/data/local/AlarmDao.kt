package com.coolApps.MultipleAlarmClock.data.local

import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AlarmDao {

	@Insert
	suspend fun insert(alarmData: AlarmData): Long

	@Delete
	suspend fun deleteAlarm(alarm: AlarmData): Int

	@Query("SELECT * FROM AlarmData")
	suspend fun getAllAlarms(): List<AlarmData>

	@Query("SELECT * FROM AlarmData ORDER BY startTime ASC, endTime ASC")
	fun getAllAlarmsFlow(): Flow<List<AlarmData>>

	/**-1L when update occurs and rest is the row ID*/
	@Upsert
	suspend fun updateOrInsert(alarmData: AlarmData): Long

	@Update
	suspend fun updateAlarm(alarmData: AlarmData): Int

	@Query("SELECT * FROM AlarmData WHERE id = :id")
	suspend fun getAlarmById(id: Int): AlarmData?
}
