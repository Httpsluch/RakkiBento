package com.rakkibento.pos.utils

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.rakkibento.pos.data.local.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import androidx.core.net.toUri

class SalesPDFBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val database = AppDatabase.getDatabase(applicationContext)
        val dailyReportDao = database.dailyReportDao()

        // 1. Check if Google Account is connected using SharedPreferences
        val sharedPrefs = applicationContext.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        val driveConnected = sharedPrefs.getBoolean("google_drive_connected", false)
        val accessToken = sharedPrefs.getString("google_drive_access_token", null)
        
        if (!driveConnected || accessToken == null) {
            Log.d("SalesPDFBackupWorker", "Google Drive not connected or access token missing in SharedPreferences. Skipping backup.")
            return@withContext Result.success()
        }

        // 2. Get reports needing backup
        val pendingReports = dailyReportDao.getReportsNeedingDriveBackup()
        if (pendingReports.isEmpty()) {
            Log.d("SalesPDFBackupWorker", "No pending reports to back up.")
            return@withContext Result.success()
        }

        val driveHelper = GoogleDriveHelper(applicationContext)
        var allSuccess = true

        for (report in pendingReports) {
            var tempFile: File? = null
            try {
                val uploadFile: File? = when {
                    report.filePath.startsWith("content://") -> {
                        // Android Q+ saves PDFs as MediaStore content URIs.
                        // We must copy to a cache temp file before uploading.
                        val uri = report.filePath.toUri()
                        val fileName = "backup_${report.reportId}.pdf"
                        val tmp = File(applicationContext.cacheDir, fileName)
                        try {
                            applicationContext.contentResolver.openInputStream(uri)?.use { input ->
                                tmp.outputStream().use { output -> input.copyTo(output) }
                            }
                            tmp
                        } catch (e: Exception) {
                            Log.e(
                                "SalesPDFBackupWorker",
                                "Failed to copy content URI to temp file: ${report.filePath}",
                                e
                            )
                            null
                        }
                    }

                    else -> {
                        val f = File(report.filePath)
                        if (f.exists()) f else null
                    }
                }

                tempFile = if (report.filePath.startsWith("content://")) uploadFile else null

                if (uploadFile != null && uploadFile.exists()) {
                    // Drive file name is backup_date
                    val driveFileName = "backup_${report.reportDate}.pdf"
                    
                    val driveFileId = driveHelper.uploadFile(
                        localFile = uploadFile,
                        mimeType = "application/pdf",
                        accessToken = accessToken,
                        driveFileName = driveFileName
                    )
                    if (driveFileId != null) {
                        dailyReportDao.updateDriveFileId(report.reportId, driveFileId)
                        Log.d(
                            "SalesPDFBackupWorker",
                            "Backed up ${report.reportDate} → Drive ID: $driveFileId (Name: $driveFileName)"
                        )
                    } else {
                        Log.e(
                            "SalesPDFBackupWorker",
                            "Upload returned null for ${report.reportDate}"
                        )
                        allSuccess = false
                    }
                } else {
                    Log.e("SalesPDFBackupWorker", "File not found for report: ${report.filePath}")
                }
            } catch (e: Exception) {
                Log.e("SalesPDFBackupWorker", "Error backing up report ${report.reportId}", e)
                allSuccess = false
            } finally {
                // Clean up temp file after upload attempt
                tempFile?.delete()
            }
        }

        if (allSuccess) Result.success() else Result.retry()
    }
}
