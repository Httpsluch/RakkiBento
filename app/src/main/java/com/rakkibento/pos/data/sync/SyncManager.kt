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

    private val SETTINGS_EXCLUDED_FROM_SYNC = setOf(
        "last_sync_timestamp",
        "google_drive_access_token"
    )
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

        val syncTasks = listOf(
            ::syncUsers to "Users",
            ::syncUserSessions to "Sessions",
            ::syncIngredients to "Ingredients",
            ::syncMenuItems to "Menu Items",
            ::syncSettings to "Settings",
            ::syncSales to "Sales",
            ::syncInventoryMovements to "Inventory Movements",
            ::syncAuditLogs to "Audit Logs",
            ::syncDailyReports to "Daily Reports"
        )

        var hasError = false
        for ((task, name) in syncTasks) {
            try {
                Log.d(TAG, "Syncing $name...")
                task()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to sync $name: ${e.message}")
                hasError = true
            }
        }

        try {
            database.settingDao().markDatabaseAsSynced(System.currentTimeMillis())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to mark database as synced: ${e.message}")
        }

        _syncStatus.value = if (hasError) SyncStatus.ERROR else SyncStatus.IDLE
        if (hasError) {
            throw Exception("Sync completed with errors. Check logs for details.")
        }
        Log.d(TAG, "Full synchronization completed successfully.")
    }

    private suspend fun syncUsers() {
        val userDao = database.userDao()
        val usersCollection = firestore.collection("users")

        val snapshot = usersCollection.get().await()
        val remoteDocs = snapshot.documents.associateBy { it.id }

        // 1. Handle Remote to Local
        for ((uid, doc) in remoteDocs) {
            val remoteLastUpdated = getLongFromDoc(doc, "last_updated") ?: getLongFromDoc(doc, "lastUpdated") ?: 0L
            val local = userDao.getUserByFirebaseId(uid)

            if (local == null || remoteLastUpdated > local.lastUpdated) {
                userDao.insertOrUpdate(UserEntity(
                    firebaseUid = uid,
                    username = doc.getString("username") ?: "",
                    email = doc.getString("email") ?: "",
                    passwordHash = (doc.getString("password_hash") ?: doc.getString("passwordHash")) ?: "",
                    salt = doc.getString("salt"),
                    role = doc.getString("role") ?: "staff",
                    isActive = if ((doc.getBoolean("is_active") ?: doc.getBoolean("isActive")) == true) 1 else 0,
                    createdAt = getLongFromDoc(doc, "created_at") ?: getLongFromDoc(doc, "createdAt") ?: System.currentTimeMillis(),
                    lastLogin = getLongFromDoc(doc, "last_login") ?: getLongFromDoc(doc, "lastLogin"),
                    lastUpdated = remoteLastUpdated,
                    lastSynced = System.currentTimeMillis()
                ))
            }
        }

        // 2. Handle Local to Remote
        val unsynced = userDao.getUnsyncedUsers()
        for (user in unsynced) {
            val userMap = hashMapOf(
                "firebase_uid" to user.firebaseUid,
                "username" to user.username,
                "email" to user.email,
                "password_hash" to user.passwordHash,
                "salt" to user.salt,
                "role" to user.role,
                "is_active" to (user.isActive == 1),
                "created_at" to user.createdAt,
                "last_login" to user.lastLogin,
                "last_updated" to user.lastUpdated
            )
            usersCollection.document(user.firebaseUid).set(userMap, SetOptions.merge()).await()
            userDao.updateLastSynced(user.firebaseUid, System.currentTimeMillis())
        }
    }

    private suspend fun syncUserSessions() {
        val sessionDao = database.userSessionDao()
        val sessionsCollection = firestore.collection("user_sessions")

        val unsynced = sessionDao.getUnsyncedSessions()
        for (session in unsynced) {
            val sessionMap = hashMapOf(
                "firebase_uid" to session.firebaseUid,
                "login_time" to session.loginTime,
                "logout_time" to session.logoutTime,
                "device_id" to session.deviceId,
                "last_updated" to session.lastUpdated
            )
            sessionsCollection.document(session.sessionId).set(sessionMap, SetOptions.merge()).await()
            sessionDao.updateLastSynced(session.sessionId, System.currentTimeMillis())
        }
    }


    private suspend fun syncSales() {
        val saleDao = database.saleDao()
        val saleItemDao = database.saleItemDao()
        val customizationDao = database.saleItemCustomizationDao()
        val salesCollection = firestore.collection("sales")

        // 1. Remote to Local
        val snapshot = salesCollection.get().await()
        for (doc in snapshot.documents) {
            val saleId = doc.id
            val saleDetails = (doc.get("sale_details") ?: doc.get("saleDetails")) as? Map<*, *> ?: continue
            val remoteLastUpdated = getLongFromMap(saleDetails, "last_updated") ?: getLongFromMap(saleDetails, "lastUpdated") ?: 0L

            val local = saleDao.getSaleById(saleId)
            if (local == null || remoteLastUpdated > local.lastUpdated) {
                val saleEntity = SaleEntity(
                    saleId = saleId,
                    receiptNo = (saleDetails["receipt_no"] ?: saleDetails["receiptNo"]) as? String ?: "",
                    orderNumber = ((saleDetails["order_number"] ?: saleDetails["orderNumber"]) as? Number)?.toInt() ?: 0,
                    totalAmount = (getDoubleFromMap(saleDetails, "total_amount") ?: getDoubleFromMap(saleDetails, "totalAmount")) ?: 0.0,
                    paymentMethod = (saleDetails["payment_method"] ?: saleDetails["paymentMethod"]) as? String ?: "",
                    status = (saleDetails["status"] ?: "paid") as String,
                    fulfillmentStatus = (saleDetails["fulfillment_status"] ?: saleDetails["fulfillmentStatus"]) as? String ?: "processing",
                    createdAt = getLongFromMap(saleDetails, "created_at") ?: getLongFromMap(saleDetails, "createdAt") ?: System.currentTimeMillis(),
                    userId = (saleDetails["user_id"] ?: saleDetails["userId"]) as? String ?: "",
                    lastUpdated = remoteLastUpdated,
                    lastSynced = System.currentTimeMillis()
                )
                saleDao.insertSale(saleEntity)

                // Sync Sale Items and Customizations
                val items = doc.get("items") as? List<*> ?: continue
                for (itemObj in items) {
                    val itemMap = itemObj as? Map<*, *> ?: continue
                    val details = (itemMap["item_details"] ?: itemMap["itemDetails"]) as? Map<*, *> ?: continue

                    val saleItem = SaleItemEntity(
                        saleItemId = (details["sale_item_id"] ?: details["saleItemId"]) as? String ?: "",
                        saleId = saleId,
                        itemId = (details["item_id"] ?: details["itemId"]) as? String ?: "",
                        quantity = getDoubleFromMap(details, "quantity") ?: 0.0,
                        unitPrice = getDoubleFromMap(details, "unit_price") ?: getDoubleFromMap(details, "unitPrice") ?: 0.0,
                        subtotal = getDoubleFromMap(details, "subtotal") ?: 0.0,
                        notes = details["notes"] as? String
                    )
                    saleItemDao.insertSaleItems(listOf(saleItem))

                    val customizations = itemMap["customizations"] as? List<*> ?: continue
                    val customEntities = customizations.mapNotNull { custObj ->
                        val c = custObj as? Map<*, *> ?: return@mapNotNull null
                        SaleItemCustomizationEntity(
                            customizationId = (c["customization_id"] ?: c["customizationId"]) as? String ?: "",
                            saleItemId = saleItem.saleItemId,
                            ingredientId = (c["ingredient_id"] ?: c["ingredientId"]) as? String ?: "",
                            action = c["action"] as? String ?: "",
                            quantity = getDoubleFromMap(c, "quantity") ?: 0.0,
                            priceChange = getDoubleFromMap(c, "price_change") ?: getDoubleFromMap(c, "priceChange") ?: 0.0,
                            description = c["description"] as? String
                        )
                    }
                    if (customEntities.isNotEmpty()) {
                        customizationDao.insertCustomizations(customEntities)
                    }
                }
            }
        }

        // 2. Local to Remote
        val unsyncedSales = saleDao.getUnsyncedSales()
        for (sale in unsyncedSales) {
            val saleItems = saleDao.getSaleItemsForSale(sale.saleId)
            val saleItemsWithCustomizations = saleItems.map { item ->
                val customizations = saleDao.getCustomizationsForSaleItem(item.saleItemId)
                mapOf(
                    "item_details" to mapOf(
                        "sale_item_id" to item.saleItemId,
                        "sale_id" to item.saleId,
                        "item_id" to item.itemId,
                        "quantity" to item.quantity,
                        "unit_price" to item.unitPrice,
                        "subtotal" to item.subtotal,
                        "notes" to item.notes
                    ),
                    "customizations" to customizations.map { c ->
                        mapOf(
                            "customization_id" to c.customizationId,
                            "sale_item_id" to c.saleItemId,
                            "ingredient_id" to c.ingredientId,
                            "action" to c.action,
                            "quantity" to c.quantity,
                            "price_change" to c.priceChange,
                            "description" to c.description
                        )
                    }
                )
            }

            val saleMap = mapOf(
                "sale_details" to mapOf(
                    "sale_id" to sale.saleId,
                    "receipt_no" to sale.receiptNo,
                    "order_number" to sale.orderNumber,
                    "total_amount" to sale.totalAmount,
                    "payment_method" to sale.paymentMethod,
                    "status" to sale.status,
                    "fulfillment_status" to sale.fulfillmentStatus,
                    "created_at" to sale.createdAt,
                    "user_id" to sale.userId,
                    "last_updated" to sale.lastUpdated
                ),
                "items" to saleItemsWithCustomizations
            )

            salesCollection.document(sale.saleId).set(saleMap, SetOptions.merge()).await()
            saleDao.markAsSynced(sale.saleId, System.currentTimeMillis())
        }
    }

    private suspend fun syncInventoryMovements() {
        val inventoryDao = database.inventoryMovementDao()
        val inventoryCollection = firestore.collection("inventory_movements")

        // 1. Remote to Local
        val snapshot = inventoryCollection.get().await()
        for (doc in snapshot.documents) {
            val remoteLastUpdated = getLongFromDoc(doc, "last_updated") ?: getLongFromDoc(doc, "lastUpdated") ?: 0L
            val local = inventoryDao.getMovementById(doc.id)

            if (local == null || remoteLastUpdated > local.lastUpdated) {
                inventoryDao.insertOrUpdate(InventoryMovementEntity(
                    movementId = doc.id,
                    ingredientId = (doc.getString("ingredient_id") ?: doc.getString("ingredientId")) ?: "",
                    movementType = (doc.getString("movement_type") ?: doc.getString("movementType")) ?: "",
                    quantity = getDoubleFromDoc(doc, "quantity") ?: 0.0,
                    referenceId = (doc.getString("reference_id") ?: doc.getString("referenceId")),
                    reason = doc.getString("reason"),
                    createdAt = getLongFromDoc(doc, "created_at") ?: getLongFromDoc(doc, "createdAt") ?: System.currentTimeMillis(),
                    lastUpdated = remoteLastUpdated,
                    lastSynced = System.currentTimeMillis()
                ))
            }
        }

        // 2. Local to Remote
        val unsyncedMovements = inventoryDao.getUnsyncedMovements()
        for (movement in unsyncedMovements) {
            val map = hashMapOf(
                "ingredient_id" to movement.ingredientId,
                "movement_type" to movement.movementType,
                "quantity" to movement.quantity,
                "reference_id" to movement.referenceId,
                "reason" to movement.reason,
                "created_at" to movement.createdAt,
                "last_updated" to movement.lastUpdated
            )
            inventoryCollection.document(movement.movementId).set(map, SetOptions.merge()).await()
            inventoryDao.markAsSynced(movement.movementId, System.currentTimeMillis())
        }
    }

    private suspend fun syncAuditLogs() {
        val auditLogDao = database.auditLogDao()
        val logsCollection = firestore.collection("audit_logs")

        // 1. Remote to Local
        val snapshot = logsCollection.get().await()
        for (doc in snapshot.documents) {
            val remoteLastUpdated = getLongFromDoc(doc, "last_updated") ?: getLongFromDoc(doc, "lastUpdated") ?: 0L
            val local = auditLogDao.getLogById(doc.id)

            if (local == null || remoteLastUpdated > local.lastUpdated) {
                auditLogDao.insertOrUpdate(AuditLogEntity(
                    logId = doc.id,
                    userId = (doc.getString("user_id") ?: doc.getString("userId")) ?: "",
                    action = doc.getString("action") ?: "",
                    description = doc.getString("description"),
                    relatedTable = (doc.getString("related_table") ?: doc.getString("relatedTable")),
                    relatedId = (doc.getString("related_id") ?: doc.getString("relatedId")),
                    createdAt = getLongFromDoc(doc, "created_at") ?: getLongFromDoc(doc, "createdAt") ?: System.currentTimeMillis(),
                    lastUpdated = remoteLastUpdated,
                    lastSynced = System.currentTimeMillis()
                ))
            }
        }

        // 2. Local to Remote
        val unsyncedLogs = auditLogDao.getUnsyncedLogs()
        for (log in unsyncedLogs) {
            val map = hashMapOf(
                "user_id" to log.userId,
                "action" to log.action,
                "description" to log.description,
                "related_table" to log.relatedTable,
                "related_id" to log.relatedId,
                "created_at" to log.createdAt,
                "last_updated" to log.lastUpdated
            )
            logsCollection.document(log.logId).set(map, SetOptions.merge()).await()
            auditLogDao.markAsSynced(log.logId, System.currentTimeMillis())
        }
    }

    private suspend fun syncDailyReports() {
        val dailyReportDao = database.dailyReportDao()
        val reportsCollection = firestore.collection("daily_reports")

        // 1. Remote to Local
        val snapshot = reportsCollection.get().await()
        for (doc in snapshot.documents) {
            val remoteLastUpdated = getLongFromDoc(doc, "last_updated") ?: getLongFromDoc(doc, "lastUpdated") ?: 0L
            val local = dailyReportDao.getReportById(doc.id)

            if (local == null || remoteLastUpdated > local.lastUpdated) {
                dailyReportDao.insertOrUpdate(DailyReportEntity(
                    reportId = doc.id,
                    reportDate = (doc.getString("report_date") ?: doc.getString("reportDate")) ?: "",
                    filePath = (doc.getString("file_path") ?: doc.getString("filePath")) ?: "",
                    totalSales = getDoubleFromDoc(doc, "total_sales") ?: getDoubleFromDoc(doc, "totalSales") ?: 0.0,
                    googleDriveFileId = (doc.getString("google_drive_file_id") ?: doc.getString("googleDriveFileId")),
                    generatedAt = getLongFromDoc(doc, "generated_at") ?: getLongFromDoc(doc, "generatedAt") ?: System.currentTimeMillis(),
                    lastUpdated = remoteLastUpdated,
                    lastSynced = System.currentTimeMillis()
                ))
            }
        }

        // 2. Local to Remote
        val unsyncedReports = dailyReportDao.getUnsyncedReports()
        for (report in unsyncedReports) {
            val map = hashMapOf(
                "report_date" to report.reportDate,
                "file_path" to report.filePath,
                "total_sales" to report.totalSales,
                "google_drive_file_id" to report.googleDriveFileId,
                "generated_at" to report.generatedAt,
                "last_updated" to report.lastUpdated
            )
            reportsCollection.document(report.reportId).set(map, SetOptions.merge()).await()
            dailyReportDao.markAsSynced(report.reportId, System.currentTimeMillis())
        }
    }
    private suspend fun syncIngredients() {
        val ingredientDao = database.ingredientDao()
        val ingredientsCollection = firestore.collection("ingredients")

        val snapshot = ingredientsCollection.get().await()
        val remoteDocs = snapshot.documents.associateBy { it.id }

        for ((id, doc) in remoteDocs) {
            val remoteLastUpdated = getLongFromDoc(doc, "last_updated") ?: getLongFromDoc(doc, "lastUpdated") ?: 0L
            val local = ingredientDao.getIngredientByFirebaseId(id)

            if (local == null || remoteLastUpdated > local.lastUpdated) {
                ingredientDao.insertOrUpdate(IngredientEntity(
                    firebaseId = id,
                    name = doc.getString("name") ?: "",
                    unit = doc.getString("unit") ?: "",
                    stockQty = getDoubleFromDoc(doc, "stock_qty") ?: getDoubleFromDoc(doc, "stockQty") ?: 0.0,
                    reorderLevel = getDoubleFromDoc(doc, "reorder_level") ?: getDoubleFromDoc(doc, "reorderLevel") ?: 0.0,
                    extraPrice = getDoubleFromDoc(doc, "extra_price") ?: getDoubleFromDoc(doc, "extraPrice") ?: 0.0,
                    isActive = if ((doc.getBoolean("is_active") ?: doc.getBoolean("isActive")) == true) 1 else 0,
                    lastUpdated = remoteLastUpdated,
                    lastSynced = System.currentTimeMillis()
                ))
            }
        }

        val unsynced = ingredientDao.getUnsyncedIngredients()
        for (ing in unsynced) {
            val map = hashMapOf(
                "name" to ing.name,
                "unit" to ing.unit,
                "stock_qty" to ing.stockQty,
                "reorder_level" to ing.reorderLevel,
                "extra_price" to ing.extraPrice,
                "is_active" to (ing.isActive == 1),
                "last_updated" to ing.lastUpdated
            )
            ingredientsCollection.document(ing.firebaseId).set(map, SetOptions.merge()).await()
            ingredientDao.updateLastSynced(ing.firebaseId, System.currentTimeMillis())
        }
    }

    private suspend fun syncMenuItems() {
        val itemDao = database.menuItemDao()
        val recipeDao = database.menuRecipeDao()
        val itemsCollection = firestore.collection("menu_items")

        val snapshot = itemsCollection.get().await()
        val remoteDocs = snapshot.documents.associateBy { it.id }

        for ((id, doc) in remoteDocs) {
            val remoteLastUpdated = getLongFromDoc(doc, "last_updated") ?: getLongFromDoc(doc, "lastUpdated") ?: 0L
            val local = itemDao.getMenuItemByFirebaseId(id)

            val imageUrl = doc.getString("image_url") ?: doc.getString("imageUrl")

            if (local == null || remoteLastUpdated > local.lastUpdated) {
                val updatedItem = MenuItemEntity(
                    firebaseId = id,
                    name = doc.getString("name") ?: "",
                    category = doc.getString("category"),
                    price = getDoubleFromDoc(doc, "price") ?: 0.0,
                    isActive = if ((doc.getBoolean("is_active") ?: doc.getBoolean("isActive")) == true) 1 else 0,
                    sortOrder = (doc.getLong("sort_order") ?: doc.getLong("sortOrder"))?.toInt(),
                    imageUrl = imageUrl,
                    imagePath = local?.imagePath,
                    lastUpdated = remoteLastUpdated,
                    lastSynced = System.currentTimeMillis()
                )
                itemDao.insertOrUpdate(updatedItem)

                if (!imageUrl.isNullOrBlank() && (local == null || local.imageUrl != imageUrl)) {
                    triggerImageDownload(id, imageUrl)
                }

                val recipesSnapshot = itemsCollection.document(id).collection("recipes").get().await()
                for (recipeDoc in recipesSnapshot.documents) {
                    recipeDao.insertOrUpdate(MenuRecipeEntity(
                        firebaseId = recipeDoc.id,
                        itemId = id,
                        ingredientId = (recipeDoc.getString("ingredient_id") ?: recipeDoc.getString("ingredientId")) ?: "",
                        quantityRequired = getDoubleFromDoc(recipeDoc, "quantity_required") ?: getDoubleFromDoc(recipeDoc, "quantityRequired") ?: 0.0
                    ))
                }
            }
        }

        val unsynced = itemDao.getUnsyncedMenuItems()
        for (item in unsynced) {
            val map = hashMapOf(
                "name" to item.name,
                "category" to item.category,
                "price" to item.price,
                "is_active" to (item.isActive == 1),
                "sort_order" to item.sortOrder,
                "image_url" to item.imageUrl,
                "last_updated" to item.lastUpdated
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

    private suspend fun syncSettings() {
        val settingDao = database.settingDao()
        val settingsCollection = firestore.collection("settings")

        val snapshot = settingsCollection.get().await()
        val remoteDocs = snapshot.documents.associateBy { it.id }

        for ((key, doc) in remoteDocs) {
            if (key in SETTINGS_EXCLUDED_FROM_SYNC) continue

            val remoteLastUpdated = getLongFromDoc(doc, "last_updated") ?: getLongFromDoc(doc, "lastUpdated") ?: 0L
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

            val map = hashMapOf(
                "value" to setting.value,
                "last_updated" to setting.lastUpdated
            )
            settingsCollection.document(setting.key).set(map, SetOptions.merge()).await()
            settingDao.updateLastSynced(setting.key, System.currentTimeMillis())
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


    private fun getLongFromDoc(doc: DocumentSnapshot, field: String): Long? {
        return when (val value = doc.get(field)) {
            is Timestamp -> value.toDate().time
            is Number -> value.toLong()
            else -> null
        }
    }

    private fun getDoubleFromDoc(doc: DocumentSnapshot, field: String): Double? {
        return when (val value = doc.get(field)) {
            is Number -> value.toDouble()
            else -> null
        }
    }

    private fun getLongFromMap(map: Map<*, *>, key: String): Long? {
        return when (val value = map[key]) {
            is Timestamp -> value.toDate().time
            is Number -> value.toLong()
            else -> null
        }
    }

    private fun getDoubleFromMap(map: Map<*, *>, key: String): Double? {
        return when (val value = map[key]) {
            is Number -> value.toDouble()
            else -> null
        }
    }
}
