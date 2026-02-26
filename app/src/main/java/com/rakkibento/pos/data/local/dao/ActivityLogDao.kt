package com.rakkibento.pos.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.rakkibento.pos.data.local.entities.ActivityLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityLogDao {
    @Insert
    suspend fun insertLog(log: ActivityLogEntity)

    @Query("SELECT * FROM activity_logs ORDER BY created_at DESC")
    fun getAllLogs(): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE user_id = :userId ORDER BY created_at DESC")
    fun getLogsByUser(userId: String): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE last_synced IS NULL")
    suspend fun getUnsyncedLogs(): List<ActivityLogEntity>

    @Query("UPDATE activity_logs SET last_synced = :currentTimeMillis WHERE log_id = :logId")
    suspend fun markAsSynced(logId: String, currentTimeMillis: Long)
}
