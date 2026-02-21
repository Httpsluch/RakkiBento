package com.rakkibento.pos.data.local.dao

import androidx.room.*
import com.rakkibento.pos.data.local.entities.DailyReportEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyReportDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: DailyReportEntity)

    @Query("SELECT * FROM daily_reports ORDER BY report_date DESC")
    fun getAllReports(): Flow<List<DailyReportEntity>>

    @Query("SELECT * FROM daily_reports WHERE report_date = :date")
    suspend fun getReportByDate(date: String): DailyReportEntity?

    @Query("SELECT * FROM daily_reports WHERE synced = 0")
    suspend fun getUnsyncedReports(): List<DailyReportEntity>
}
