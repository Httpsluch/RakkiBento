package com.rakkibento.pos.data.local.dao

import androidx.room.*
import com.rakkibento.pos.data.local.entities.ActivityLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityLogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(log: ActivityLogEntity)

    @Query("SELECT * FROM activity_logs ORDER BY created_at DESC")
    fun getAllLogs(): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE user_id = :userId ORDER BY created_at DESC")
    fun getLogsByUser(userId: String): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE last_synced IS NULL OR last_updated > last_synced")
    suspend fun getUnsyncedLogs(): List<ActivityLogEntity>

    @Query("UPDATE activity_logs SET last_synced = :currentTimeMillis WHERE log_id = :logId")
    suspend fun markAsSynced(logId: String, currentTimeMillis: Long)

    @Query("SELECT * FROM activity_logs WHERE log_id = :id")
    suspend fun getLogById(id: String): ActivityLogEntity?
}
