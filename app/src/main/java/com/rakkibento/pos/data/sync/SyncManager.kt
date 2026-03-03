package com.rakkibento.pos.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import com.rakkibento.pos.data.local.AppDatabase
import com.rakkibento.pos.data.local.dao.SaleDao
import com.rakkibento.pos.data.local.entities.*
import com.rakkibento.pos.utils.ImageDownloadWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.util.Date

enum class SyncStatus {
    IDLE, SYNCING, PAUSED, ERROR
}

class SyncManager(private val database: AppDatabase, private val context: Context) {
    private val firestore = Firebase.firestore
    private val TAG = "SyncManager"

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.IDLE)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true
            else -> false
        }
    }

    suspend fun syncAll() {
        if (!isNetworkAvailable()) {
            Log.d(TAG, "Syncing is paused. No internet connection.")
            _syncStatus.value = SyncStatus.PAUSED
            throw Exception("No internet connection")
        }

        _syncStatus.value = SyncStatus.SYNCING
        Log.d(TAG, "Starting full two-way synchronization...")
        try {
            syncUsers()
            syncUserSessions()
            syncIngredients()
            syncMenuItems()
            syncSettings()
            syncSales()
            syncInventoryMovements()
            syncActivityLogs()
            syncDailyReports()

            // Mark database as synced in settings
            database.settingDao().markDatabaseAsSynced(System.currentTimeMillis())

            _syncStatus.value = SyncStatus.IDLE
            Log.d(TAG, "Full synchronization completed successfully.")
        } catch (e: Exception) {
            _syncStatus.value = SyncStatus.ERROR
            Log.e(TAG, "Full synchronization failed: ${e.message}", e)
            throw e
        }
    }

    private suspend fun syncSales() {
        val saleDao = database.saleDao()
        val salesCollection = firestore.collection("sales")
        val unsyncedSales = saleDao.getUnsyncedSales() 

        for (sale in unsyncedSales) {
            val saleItems = saleDao.getSaleItemsForSale(sale.saleId)
            val saleItemsWithCustomizations = saleItems.map { item ->
                val customizations = saleDao.getCustomizationsForSaleItem(item.saleItemId)
                mapOf(
                    "itemDetails" to item,
                    "customizations" to customizations
                )
            }

            val saleMap = mapOf(
                "saleDetails" to sale,
                "items" to saleItemsWithCustomizations
            )

            salesCollection.document(sale.saleId).set(saleMap, SetOptions.merge()).await()
            saleDao.markAsSynced(sale.saleId, System.currentTimeMillis()) 
        }
    }

    private suspend fun syncInventoryMovements() {
        val inventoryDao = database.inventoryMovementDao()
        val inventoryCollection = firestore.collection("inventory_movements")
        val unsyncedMovements = inventoryDao.getUnsyncedMovements() 

        for (movement in unsyncedMovements) {
            inventoryCollection.document(movement.movementId).set(movement, SetOptions.merge()).await()
            inventoryDao.markAsSynced(movement.movementId, System.currentTimeMillis()) 
        }
    }

    private suspend fun syncActivityLogs() {
        val activityLogDao = database.activityLogDao()
        val logsCollection = firestore.collection("activity_logs")
        val unsyncedLogs = activityLogDao.getUnsyncedLogs() 

        for (log in unsyncedLogs) {
            logsCollection.document(log.logId).set(log, SetOptions.merge()).await()
            activityLogDao.markAsSynced(log.logId, System.currentTimeMillis()) 
        }
    }

    private suspend fun syncDailyReports() {
        val dailyReportDao = database.dailyReportDao()
        val reportsCollection = firestore.collection("daily_reports")
        val unsyncedReports = dailyReportDao.getUnsyncedReports() 

        for (report in unsyncedReports) {
            reportsCollection.document(report.reportId).set(report, SetOptions.merge()).await()
            dailyReportDao.markAsSynced(report.reportId, System.currentTimeMillis()) 
        }
    }
    private suspend fun syncUsers() {
        val userDao = database.userDao()
        val usersCollection = firestore.collection("users")
        
        val snapshot = usersCollection.get().await()
        val remoteDocs = snapshot.documents.associateBy { it.id }

        // 1. Handle Remote to Local and Conflicts
        for ((uid, doc) in remoteDocs) {
            val remoteLastUpdated = getLongFromDoc(doc, "last_updated") ?: 0L
            val local = userDao.getUserByFirebaseId(uid)

            if (local == null || remoteLastUpdated > local.lastUpdated) {
                userDao.insertOrUpdate(UserEntity(
                    firebaseUid = uid,
                    username = doc.getString("username") ?: "",
                    email = doc.getString("email") ?: "",
                    passwordHash = doc.getString("password_hash") ?: "",
                    role = doc.getString("role") ?: "staff",
                    isActive = if (doc.getBoolean("is_active") == true) 1 else 0,
                    createdAt = getLongFromDoc(doc, "created_at") ?: System.currentTimeMillis(),
                    lastLogin = getLongFromDoc(doc, "last_login"),
                    lastUpdated = remoteLastUpdated,
                    lastSynced = System.currentTimeMillis()
                ))
            }
        }

        // 2. Handle Local to Remote
        val unsynced = userDao.getUnsyncedUsers()
        for (user in unsynced) {
            val remoteDoc = remoteDocs[user.firebaseUid]
            val remoteLastUpdated = remoteDoc?.let { getLongFromDoc(it, "last_updated") } ?: 0L
            
            if (user.lastUpdated > remoteLastUpdated) {
                val userMap = hashMapOf(
                    "firebase_uid" to user.firebaseUid,
                    "username" to user.username,
                    "email" to user.email,
                    "password_hash" to user.passwordHash,
                    "role" to user.role,
                    "is_active" to (user.isActive == 1),
                    "created_at" to Timestamp(Date(user.createdAt)),
                    "last_login" to user.lastLogin?.let { Timestamp(Date(it)) },
                    "last_updated" to Timestamp(Date(user.lastUpdated))
                )
                usersCollection.document(user.firebaseUid).set(userMap, SetOptions.merge()).await()
                userDao.updateLastSynced(user.firebaseUid, System.currentTimeMillis())
            }
        }
    }

    private suspend fun syncUserSessions() {
        val sessionDao = database.userSessionDao()
        val sessionsCollection = firestore.collection("user_sessions")
        
        val unsynced = sessionDao.getUnsyncedSessions()
        for (session in unsynced) {
            val sessionMap = hashMapOf(
                "userId" to session.firebaseUid,
                "login_time" to Timestamp(Date(session.loginTime)),
                "logout_time" to session.logoutTime?.let { Timestamp(Date(it)) },
                "device_id" to session.deviceId,
                "last_updated" to Timestamp(Date(session.lastUpdated))
            )
            sessionsCollection.document(session.sessionId).set(sessionMap, SetOptions.merge()).await()
            sessionDao.updateLastSynced(session.sessionId, System.currentTimeMillis())
        }
    }

    private suspend fun syncIngredients() {
        val ingredientDao = database.ingredientDao()
        val ingredientsCollection = firestore.collection("ingredients")

        val snapshot = ingredientsCollection.get().await()
        val remoteDocs = snapshot.documents.associateBy { it.id }

        for ((id, doc) in remoteDocs) {
            val remoteLastUpdated = getLongFromDoc(doc, "last_updated") ?: 0L
            val local = ingredientDao.getIngredientByFirebaseId(id)

            if (local == null || remoteLastUpdated > local.lastUpdated) {
                ingredientDao.insertOrUpdate(IngredientEntity(
                    firebaseId = id,
                    name = doc.getString("name") ?: "",
                    unit = doc.getString("unit") ?: "",
                    stockQty = doc.getDouble("stock_qty") ?: 0.0,
                    reorderLevel = doc.getDouble("reorder_level") ?: 0.0,
                    isActive = if (doc.getBoolean("is_active") == true) 1 else 0,
                    lastUpdated = remoteLastUpdated,
                    lastSynced = System.currentTimeMillis()
                ))
            }
        }

        val unsynced = ingredientDao.getUnsyncedIngredients()
        for (ing in unsynced) {
            val remoteDoc = remoteDocs[ing.firebaseId]
            val remoteLastUpdated = remoteDoc?.let { getLongFromDoc(it, "last_updated") } ?: 0L

            if (ing.lastUpdated > remoteLastUpdated) {
                val map = hashMapOf(
                    "name" to ing.name,
                    "unit" to ing.unit,
                    "stock_qty" to ing.stockQty,
                    "reorder_level" to ing.reorderLevel,
                    "is_active" to (ing.isActive == 1),
                    "last_updated" to Timestamp(Date(ing.lastUpdated))
                )
                ingredientsCollection.document(ing.firebaseId).set(map, SetOptions.merge()).await()
                ingredientDao.updateLastSynced(ing.firebaseId, System.currentTimeMillis())
            }
        }
    }

    private suspend fun syncMenuItems() {
        val itemDao = database.menuItemDao()
        val recipeDao = database.menuRecipeDao()
        val itemsCollection = firestore.collection("menu_items")

        val snapshot = itemsCollection.get().await()
        val remoteDocs = snapshot.documents.associateBy { it.id }

        for ((id, doc) in remoteDocs) {
            val remoteLastUpdated = getLongFromDoc(doc, "last_updated") ?: 0L
            val local = itemDao.getMenuItemByFirebaseId(id)
            
            val imageUrl = doc.getString("image_url")

            if (local == null || remoteLastUpdated > local.lastUpdated) {
                val updatedItem = MenuItemEntity(
                    firebaseId = id,
                    name = doc.getString("name") ?: "",
                    category = doc.getString("category"),
                    price = doc.getDouble("price") ?: 0.0,
                    isActive = if (doc.getBoolean("is_active") == true) 1 else 0,
                    sortOrder = doc.getLong("sort_order")?.toInt(),
                    imageUrl = imageUrl,
                    imagePath = local?.imagePath, 
                    lastUpdated = remoteLastUpdated,
                    lastSynced = System.currentTimeMillis()
                )
                itemDao.insertOrUpdate(updatedItem)
                
                if (!imageUrl.isNullOrBlank()) {
                   triggerImageDownload(id, imageUrl)
                }

                val recipesSnapshot = itemsCollection.document(id).collection("recipes").get().await()
                for (recipeDoc in recipesSnapshot.documents) {
                    recipeDao.insertOrUpdate(MenuRecipeEntity(
                        firebaseId = recipeDoc.id,
                        itemId = id,
                        ingredientId = recipeDoc.getString("ingredient_id") ?: "",
                        quantityRequired = recipeDoc.getDouble("quantity_required") ?: 0.0
                    ))
                }
            }
        }

        val unsynced = itemDao.getUnsyncedMenuItems()
        for (item in unsynced) {
            val remoteDoc = remoteDocs[item.firebaseId]
            val remoteLastUpdated = remoteDoc?.let { getLongFromDoc(it, "last_updated") } ?: 0L

            if (item.lastUpdated > remoteLastUpdated) {
                val map = hashMapOf(
                    "name" to item.name,
                    "category" to item.category,
                    "price" to item.price,
                    "is_active" to (item.isActive == 1),
                    "sort_order" to item.sortOrder,
                    "image_url" to item.imageUrl,
                    "last_updated" to Timestamp(Date(item.lastUpdated))
                )
                itemsCollection.document(item.firebaseId).set(map, SetOptions.merge()).await()
                
                val recipes = recipeDao.getRecipesForItem(item.firebaseId)
                for (recipe in recipes) {
                    val recipeMap = hashMapOf(
                        "ingredient_id" to recipe.ingredientId,
                        "quantity_required" to recipe.quantityRequired
                    )
                    itemsCollection.document(item.firebaseId).collection("recipes")
                        .document(recipe.firebaseId).set(recipeMap).await()
                }
                itemDao.updateLastSynced(item.firebaseId, System.currentTimeMillis())
            }
        }
    }

    private fun triggerImageDownload(firebaseId: String, imageUrl: String) {
        val workManager = WorkManager.getInstance(context)
        val inputData = Data.Builder()
            .putString("firebase_id", firebaseId)
            .putString("image_url", imageUrl)
            .build()

        val downloadRequest = OneTimeWorkRequestBuilder<ImageDownloadWorker>()
            .setInputData(inputData)
            .build()

        workManager.enqueue(downloadRequest)
    }

    private suspend fun syncSettings() {
        val settingDao = database.settingDao()
        val settingsCollection = firestore.collection("settings")

        val snapshot = settingsCollection.get().await()
        val remoteDocs = snapshot.documents.associateBy { it.id }

        for ((key, doc) in remoteDocs) {
            if (key == "last_sync_timestamp") continue 

            val remoteLastUpdated = getLongFromDoc(doc, "last_updated") ?: 0L
            val local = settingDao.getSetting(key)

            if (local == null || remoteLastUpdated > local.lastUpdated) {
                settingDao.saveSetting(SettingEntity(
                    key = key,
                    value = doc.getString("value"),
                    lastUpdated = remoteLastUpdated,
                    lastSynced = System.currentTimeMillis()
                ))
            }
        }

        val unsynced = settingDao.getUnsyncedSettings()
        for (setting in unsynced) {
            if (setting.key == "last_sync_timestamp") continue

            val remoteDoc = remoteDocs[setting.key]
            val remoteLastUpdated = remoteDoc?.let { getLongFromDoc(it, "last_updated") } ?: 0L

            if (setting.lastUpdated > remoteLastUpdated) {
                val map = hashMapOf(
                    "value" to setting.value,
                    "last_updated" to Timestamp(Date(setting.lastUpdated))
                )
                settingsCollection.document(setting.key).set(map, SetOptions.merge()).await()
                settingDao.updateLastSynced(setting.key, System.currentTimeMillis())
            }
        }
    }

    private fun getLongFromDoc(doc: DocumentSnapshot, field: String): Long? {
        return when (val value = doc.get(field)) {
            is Timestamp -> value.toDate().time
            is Long -> value
            is Double -> value.toLong()
            else -> null
        }
    }
}
