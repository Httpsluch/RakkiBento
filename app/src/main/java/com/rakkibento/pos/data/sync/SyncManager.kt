package com.rakkibento.pos.data.sync

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.rakkibento.pos.data.local.AppDatabase
import com.rakkibento.pos.data.local.entities.*
import kotlinx.coroutines.tasks.await
import java.util.Date

class SyncManager(private val database: AppDatabase) {
    private val firestore = FirebaseFirestore.getInstance()
    private val TAG = "SyncManager"

    suspend fun syncAll() {
        Log.d(TAG, "Starting full two-way synchronization...")
        try {
            syncUsers()
            syncUserSessions()
            syncIngredients()
            syncMenuItems()
            syncSettings()
            Log.d(TAG, "Full synchronization completed successfully.")
        } catch (e: Exception) {
            Log.e(TAG, "Full synchronization failed: ${e.message}", e)
        }
    }

    private suspend fun syncUsers() {
        val userDao = database.userDao()
        val usersCollection = firestore.collection("users")
        
        // Get all remote users
        val snapshot = usersCollection.get().await()
        val remoteDocs = snapshot.documents.associateBy { it.id }

        // 1. Handle Remote to Local and Conflicts
        for ((uid, doc) in remoteDocs) {
            val remoteLastUpdated = getLongFromDoc(doc, "last_updated") ?: 0L
            val local = userDao.getUserByFirebaseId(uid)

            if (local == null || remoteLastUpdated > local.lastUpdated) {
                // Remote is newer or doesn't exist locally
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
            } else if (local.lastUpdated > remoteLastUpdated) {
                // Local is newer, will be handled in step 2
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
        
        // Sessions are device-specific, mostly push local sessions to cloud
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

        // Remote to Local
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

        // Local to Remote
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

        // Remote to Local
        for ((id, doc) in remoteDocs) {
            val remoteLastUpdated = getLongFromDoc(doc, "last_updated") ?: 0L
            val local = itemDao.getMenuItemByFirebaseId(id)
            
            if (local == null || remoteLastUpdated > local.lastUpdated) {
                itemDao.insertOrUpdate(MenuItemEntity(
                    firebaseId = id,
                    name = doc.getString("name") ?: "",
                    category = doc.getString("category"),
                    price = doc.getDouble("price") ?: 0.0,
                    isActive = if (doc.getBoolean("is_active") == true) 1 else 0,
                    sortOrder = doc.getLong("sort_order")?.toInt(),
                    imagePath = null,
                    lastUpdated = remoteLastUpdated,
                    lastSynced = System.currentTimeMillis()
                ))

                // Pull Recipes subcollection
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

        // Local to Remote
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
                    "last_updated" to Timestamp(Date(item.lastUpdated))
                )
                itemsCollection.document(item.firebaseId).set(map, SetOptions.merge()).await()
                
                // Push Recipes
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

    private suspend fun syncSettings() {
        val settingDao = database.settingDao()
        val settingsCollection = firestore.collection("settings")

        val snapshot = settingsCollection.get().await()
        val remoteDocs = snapshot.documents.associateBy { it.id }

        // Remote to Local
        for ((key, doc) in remoteDocs) {
            // Skip sync timestamp itself to avoid loop or weirdness, or sync it too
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

        // Local to Remote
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
