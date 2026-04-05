package com.rakkibento.pos.utils

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.rakkibento.pos.data.local.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.collections.get
import kotlin.coroutines.resume

class ImageUploadWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val firebaseId = inputData.getString("firebase_id") ?: return@withContext Result.failure()
        val database = AppDatabase.getDatabase(applicationContext)
        val menuItem = database.menuItemDao().getMenuItemByFirebaseId(firebaseId)
            ?: return@withContext Result.failure()

        val localPath = menuItem.imagePath ?: return@withContext Result.success()

        try {
            val resultUrl = suspendCancellableCoroutine { continuation ->
                MediaManager.get().upload(localPath)
                    .option("public_id", "menu_items/$firebaseId")
                    .option("overwrite", true)
                    .option("invalidate", true)
                    .callback(object : UploadCallback {
                        override fun onStart(requestId: String) {}
                        override fun onProgress(requestId: String, bytes: Long, totalBytes: Long) {}
                        override fun onSuccess(requestId: String, resultData: Map<*, *>) {
                            continuation.resume(resultData["secure_url"] as? String)
                        }

                        override fun onError(requestId: String, error: ErrorInfo) {
                            Log.e("ImageUploadWorker", "Cloudinary error: ${error.description}")
                            continuation.resume(null)
                        }

                        override fun onReschedule(requestId: String, error: ErrorInfo) {
                            continuation.resume(null)
                        }
                    }).dispatch()
            }

            if (resultUrl != null) {
                database.menuItemDao()
                    .updateImageSynced(firebaseId, resultUrl, System.currentTimeMillis())
                Result.success()
            } else {
                Result.retry()
            }
        } catch (e: Exception) {
            Log.e("ImageUploadWorker", "Error uploading image", e)
            Result.retry()
        }
    }
}