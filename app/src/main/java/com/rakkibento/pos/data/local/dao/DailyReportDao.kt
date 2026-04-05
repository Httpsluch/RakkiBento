package com.rakkibento.pos.data.local.dao

import androidx.room.*
import com.rakkibento.pos.data.local.entities.DailyReportEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyReportDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(report: DailyReportEntity)

    @Query("SELECT * FROM daily_reports ORDER BY report_date DESC")
    fun getAllReports(): Flow<List<DailyReportEntity>>

    @Query("SELECT * FROM daily_reports WHERE report_date = :date")
    suspend fun getReportByDate(date: String): DailyReportEntity?

    @Query("SELECT * FROM daily_reports WHERE last_synced IS NULL OR last_updated > last_synced")
    suspend fun getUnsyncedReports(): List<DailyReportEntity>

    @Query("SELECT * FROM daily_reports WHERE google_drive_file_id IS NULL")
    suspend fun getReportsNeedingDriveBackup(): List<DailyReportEntity>

    @Query("UPDATE daily_reports SET last_synced = :timestamp WHERE report_id = :reportId")
    suspend fun markAsSynced(reportId: String, timestamp: Long)

    @Query("UPDATE daily_reports SET google_drive_file_id = :fileId WHERE report_id = :reportId")
    suspend fun updateDriveFileId(reportId: String, fileId: String)

    @Query("SELECT * FROM daily_reports WHERE report_id = :id")
    suspend fun getReportById(id: String): DailyReportEntity?
}
