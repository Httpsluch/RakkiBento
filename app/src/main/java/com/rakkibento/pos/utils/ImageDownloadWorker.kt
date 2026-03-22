package com.rakkibento.pos.utils

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.rakkibento.pos.data.local.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL

class ImageDownloadWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val imageUrl = inputData.getString("image_url") ?: return@withContext Result.failure()
        val firebaseId = inputData.getString("firebase_id") ?: return@withContext Result.failure()

        try {
            val database = AppDatabase.getDatabase(applicationContext)
            val menuItemDao = database.menuItemDao()
            val menuItem = menuItemDao.getMenuItemByFirebaseId(firebaseId) ?: return@withContext Result.failure()

            // Define local file destination - consistent with MenuViewModel and EditMenuViewModel
            val fileName = "menu_$firebaseId.jpg"
            val file = File(applicationContext.filesDir, "menu_images/$fileName")
            
            // Create directory if it doesn't exist
            file.parentFile?.let { if (!it.exists()) it.mkdirs() }

            // Download if file doesn't exist
            if (!file.exists()) {
                Log.d("ImageDownloadWorker", "Downloading image for $firebaseId from $imageUrl")
                val url = URL(imageUrl)
                url.openStream().use { input ->
                    FileOutputStream(file).use { output ->
                        input.copyTo(output)
                    }
                }
            } else {
                Log.d("ImageDownloadWorker", "Image for $firebaseId already exists locally.")
            }

            // Update database with local path
            menuItemDao.updateMenuItem(menuItem.copy(imagePath = file.absolutePath))

            Result.success()
        } catch (e: Exception) {
            Log.e("ImageDownloadWorker", "Error downloading image: ${e.message}", e)
            Result.retry()
        }
    }
}
