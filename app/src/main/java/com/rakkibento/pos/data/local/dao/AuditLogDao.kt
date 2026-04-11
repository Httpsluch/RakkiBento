package com.rakkibento.pos.data.local.dao

import androidx.paging.PagingSource
import androidx.room.*
import com.rakkibento.pos.data.local.entities.AuditLogEntity

@Dao
interface AuditLogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(log: AuditLogEntity)

    @Query("""
        SELECT * FROM audit_logs 
        WHERE (:startDate IS NULL OR created_at >= :startDate) 
        AND (:endDate IS NULL OR created_at <= :endDate) 
        ORDER BY 
            CASE WHEN :sortColumn = 'MODULE' AND :isDesc = 1 THEN related_table END DESC,
            CASE WHEN :sortColumn = 'MODULE' AND :isDesc = 0 THEN related_table END ASC,
            CASE WHEN :sortColumn = 'ACTION' AND :isDesc = 1 THEN `action` END DESC,
            CASE WHEN :sortColumn = 'ACTION' AND :isDesc = 0 THEN `action` END ASC,
            CASE WHEN :sortColumn = 'DATE' AND :isDesc = 1 THEN created_at END DESC,
            CASE WHEN :sortColumn = 'DATE' AND :isDesc = 0 THEN created_at END ASC,
            CASE WHEN :sortColumn = 'DESCRIPTION' AND :isDesc = 1 THEN description END DESC,
            CASE WHEN :sortColumn = 'DESCRIPTION' AND :isDesc = 0 THEN description END ASC,
            created_at DESC
    """)
    fun getFilteredLogs(
        startDate: Long?, 
        endDate: Long?, 
        sortColumn: String, 
        isDesc: Int
    ): PagingSource<Int, AuditLogEntity>

    @Query("SELECT * FROM audit_logs WHERE last_synced IS NULL OR last_updated > last_synced")
    suspend fun getUnsyncedLogs(): List<AuditLogEntity>

    @Query("UPDATE audit_logs SET last_synced = :currentTimeMillis WHERE log_id = :logId")
    suspend fun markAsSynced(logId: String, currentTimeMillis: Long)

    @Query("SELECT * FROM audit_logs WHERE log_id = :id")
    suspend fun getLogById(id: String): AuditLogEntity?

    @Query("SELECT * FROM audit_logs ORDER BY created_at DESC")
    suspend fun getAllLogs(): List<AuditLogEntity>
}
