package com.rakkibento.pos.data.local.dao

import androidx.room.*
import com.rakkibento.pos.data.local.entities.AuditLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AuditLogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(log: AuditLogEntity)

    @Query("SELECT * FROM audit_logs ORDER BY created_at DESC")
    fun getAllLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs WHERE user_id = :userId ORDER BY created_at DESC")
    fun getLogsByUser(userId: String): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs WHERE last_synced IS NULL OR last_updated > last_synced")
    suspend fun getUnsyncedLogs(): List<AuditLogEntity>

    @Query("UPDATE audit_logs SET last_synced = :currentTimeMillis WHERE log_id = :logId")
    suspend fun markAsSynced(logId: String, currentTimeMillis: Long)

    @Query("SELECT * FROM audit_logs WHERE log_id = :id")
    suspend fun getLogById(id: String): AuditLogEntity?
}
