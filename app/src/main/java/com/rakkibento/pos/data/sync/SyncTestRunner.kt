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
object SyncTestRunner {
    private const val TAG = "SyncTestRunner"

    fun startAutoSync(context: Context) {
        val database = AppDatabase.getDatabase(context)
        val syncManager = SyncManager(database, context)

        CoroutineScope(Dispatchers.IO).launch {
            Log.d(TAG, "Initiating automatic sync from Firestore to SQLite...")
            try {
                syncManager.syncAll()
                Log.d(TAG, "Automatic sync completed successfully.")
            } catch (e: Exception) {
                Log.e(TAG, "Error during automatic sync: ${e.message}", e)
            }
        }
    }
}
