package com.rakkibento.pos.utils

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.rakkibento.pos.data.local.AppDatabase
import com.rakkibento.pos.data.local.entities.AuditLogEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

class DatabaseExportWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    companion object {
        const val KEY_USER_ID = "user_id"
        const val KEY_ERROR = "error"
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val userId = inputData.getString(KEY_USER_ID) ?: "unknown"
        val db = AppDatabase.getDatabase(context)
        val auditLogDao = db.auditLogDao()

        try {
            val dbName = "rakki_bento_db"
            val dbFile = context.getDatabasePath(dbName)
            val shmFile = File(dbFile.path + "-shm")
            val walFile = File(dbFile.path + "-wal")

            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val folderName = "RakkiBento_Backups"
            
            // 1. Export standard SQLite files
            val filesToExport = listOf(dbFile, shmFile, walFile).filter { it.exists() }
            for (file in filesToExport) {
                val exportName = "${file.name}_$timestamp"
                saveFileToPublicDirectory(file, exportName, folderName)
            }

            // 2. Export all tables to a single CSV file
            val csvFile = exportAllTablesToCsv(db)
            if (csvFile != null) {
                val csvExportName = "rakki_bento_all_tables_$timestamp.csv"
                saveFileToPublicDirectory(csvFile, csvExportName, folderName, "text/csv")
                
                // Keep a copy in cache for the BackupWorker, then it will be cleaned up there.
                val backupCopy = File(context.cacheDir, "latest_db_export.csv")
                csvFile.copyTo(backupCopy, overwrite = true)
                csvFile.delete() 
            }

            auditLogDao.insertOrUpdate(
                AuditLogEntity(
                    logId = FirebaseUUIDGenerator.generateFirestoreId(),
                    userId = userId,
                    action = "EXPORT_DATABASE",
                    description = "Database and Table CSV exported successfully to Documents/RakkiBento_Backups.",
                    relatedTable = "database",
                    relatedId = "rakki_bento_db",
                    lastUpdated = System.currentTimeMillis()
                )
            )

            // 3. Trigger Google Drive Backup
            val backupRequest = OneTimeWorkRequestBuilder<DatabaseBackupWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueue(backupRequest)

            Result.success()
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(workDataOf(KEY_ERROR to (e.message ?: "Unknown error")))
        }
    }

    private fun exportAllTablesToCsv(db: AppDatabase): File? {
        val tempFile = File(context.cacheDir, "all_tables_temp.csv")
        return try {
            FileOutputStream(tempFile).use { output ->
                val sqliteDb = db.openHelper.readableDatabase
                
                val tableCursor = sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'android_metadata' AND name NOT LIKE 'sqlite_sequence' AND name NOT LIKE 'room_master_table'")
                
                tableCursor.use { cursor ->
                    while (cursor.moveToNext()) {
                        val tableName = cursor.getString(0)
                        output.write("\n--- TABLE: $tableName ---\n".toByteArray())
                        
                        val dataCursor = sqliteDb.query("SELECT * FROM $tableName")
                        dataCursor.use { dCursor ->
                            val columnNames = dCursor.columnNames
                            output.write(columnNames.joinToString(",") { "\"$it\"" }.plus("\n").toByteArray())
                            
                            while (dCursor.moveToNext()) {
                                val row = (0 until dCursor.columnCount).joinToString(",") { index ->
                                    val value = try {
                                        when (dCursor.getType(index)) {
                                            Cursor.FIELD_TYPE_STRING -> dCursor.getString(index)
                                            Cursor.FIELD_TYPE_INTEGER -> dCursor.getLong(index).toString()
                                            Cursor.FIELD_TYPE_FLOAT -> dCursor.getDouble(index).toString()
                                            Cursor.FIELD_TYPE_BLOB -> "[BLOB]"
                                            else -> ""
                                        }
                                    } catch (e: Exception) { "" }
                                    "\"${value?.replace("\"", "'") ?: ""}\""
                                }
                                output.write(row.plus("\n").toByteArray())
                            }
                        }
                    }
                }
            }
            tempFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun saveFileToPublicDirectory(sourceFile: File, fileName: String, folderName: String, mimeType: String = "application/octet-stream") {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS + "/$folderName")
            }
            val uri = context.contentResolver.insert(MediaStore.Files.getContentUri("external"), contentValues)
            uri?.let {
                context.contentResolver.openOutputStream(it).use { output ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(output!!)
                    }
                }
            }
        } else {
            val targetDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), folderName)
            if (!targetDir.exists()) targetDir.mkdirs()
            val targetFile = File(targetDir, fileName)
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            }
        }
    }
}
