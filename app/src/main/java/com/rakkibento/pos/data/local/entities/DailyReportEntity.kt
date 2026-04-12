package com.rakkibento.pos.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_reports")
data class DailyReportEntity(
    @PrimaryKey
    @ColumnInfo(name = "report_id") val reportId: String,
    @ColumnInfo(name = "report_date") val reportDate: String, // format: YYYY-MM-DD
    @ColumnInfo(name = "file_path") val filePath: String,
    @ColumnInfo(name = "total_sales") val totalSales: Double,
    @ColumnInfo(name = "google_drive_file_id") val googleDriveFileId: String? = null,
    @ColumnInfo(name = "generated_at") val generatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "last_updated") val lastUpdated: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "last_synced") val lastSynced: Long? = null,
    @ColumnInfo(name = "google_drive_last_backed_up") val googleDriveLastBackedUp: Long? = null
)
