package com.rakkibento.pos.data.sync

import android.content.Context
import android.util.Log
import com.rakkibento.pos.data.local.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * A temporary helper class to automatically trigger synchronization
 * for testing purposes.
 */
object SyncAutoRunner {
    private const val TAG = "SyncTestRunner"

    fun startAutoSync(context: Context) {
        val database = AppDatabase.getDatabase(context)
        val syncManager = SyncManager(database, context)
        val settingDao = database.settingDao()

        CoroutineScope(Dispatchers.IO).launch {
            Log.d(TAG, "Initiating automatic sync from Firestore to SQLite...")
            try {
                // Prepare local setting for sync (last_updated > last_synced)
                // This ensures the last sync time is recorded and synced to Firestore
                val currentTimestamp = System.currentTimeMillis()
                settingDao.prepareForSync(currentTimestamp)

                syncManager.syncAll()

                Log.d(TAG, "Automatic sync completed successfully.")
            } catch (e: Exception) {
                Log.e(TAG, "Error during automatic sync: ${e.message}", e)
            }
        }
    }
}
