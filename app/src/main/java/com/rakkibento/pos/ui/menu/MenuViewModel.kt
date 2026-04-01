package com.rakkibento.pos.ui.menu

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.rakkibento.pos.data.local.dao.*
import com.rakkibento.pos.data.local.entities.*
import com.rakkibento.pos.utils.FirebaseUUIDGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class MenuViewModel(
    private val menuItemDao: MenuItemDao,
    private val menuRecipeDao: MenuRecipeDao,
    private val ingredientDao: IngredientDao,
    private val auditLogDao: AuditLogDao,
    private val userSessionDao: UserSessionDao
) : ViewModel() {

    val menuItems: StateFlow<List<MenuItemEntity>> = combine(
        menuItemDao.getAllMenuItems(),
        menuRecipeDao.getAllRecipes(),
        ingredientDao.getAllActiveIngredients()
    ) { items, recipes, ingredients ->
        items.map { item ->
            val itemRecipes = recipes.filter { it.itemId == item.firebaseId }
            item.stockStatus = calculateStockStatus(itemRecipes, ingredients)
            item
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val allActiveIngredients: StateFlow<List<IngredientEntity>> = ingredientDao.getAllActiveIngredients()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun deleteMenuItems(ids: List<String>) {
        viewModelScope.launch {
            val userId = userSessionDao.getActiveSessions().firstOrNull()?.firebaseUid ?: ""
            val now = System.currentTimeMillis()
            ids.forEach { id ->
                val item = menuItemDao.getMenuItemByFirebaseId(id)
                menuItemDao.archiveMenuItem(id)
                
                auditLogDao.insertOrUpdate(AuditLogEntity(
                    logId = FirebaseUUIDGenerator.generateFirestoreId(),
                    userId = userId,
                    action = "ARCHIVE_MENU_ITEM",
                    description = "Archived menu item: ${item?.name ?: id}",
                    relatedTable = "menu_items",
                    relatedId = id,
                    lastUpdated = now
                ))
            }
        }
    }

    fun activateMenuItems(ids: List<String>) {
        viewModelScope.launch {
            val userId = userSessionDao.getActiveSessions().firstOrNull()?.firebaseUid ?: ""
            val now = System.currentTimeMillis()
            ids.forEach { id ->
                val item = menuItemDao.getMenuItemByFirebaseId(id)
                menuItemDao.activateMenuItem(id)
                
                auditLogDao.insertOrUpdate(AuditLogEntity(
                    logId = FirebaseUUIDGenerator.generateFirestoreId(),
                    userId = userId,
                    action = "ACTIVATE_MENU_ITEM",
                    description = "Activated menu item: ${item?.name ?: id}",
                    relatedTable = "menu_items",
                    relatedId = id,
                    lastUpdated = now
                ))
            }
        }
    }

    fun addMenuWithImage(
        context: Context,
        name: String,
        price: Double,
        category: String,
        imageUri: Uri?,
        ingredients: List<Pair<String, Double>>,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                // 1. Check if name exists
                val items = menuItems.value
                if (items.any { it.name.equals(name, ignoreCase = true) }) {
                    onError("Menu item with this name already exists.")
                    return@launch
                }

                var firebaseId: String
                while (true) {
                    firebaseId = FirebaseUUIDGenerator.generateFirestoreId()
                    if (!menuItemDao.isMenuItemIdTaken(firebaseId)) break
                }
                
                // 2. Handle Image
                var localPath: String? = null

                if (imageUri != null) {
                    // Save locally first
                    val fileName = "menu_$firebaseId.jpg"
                    val file = File(context.filesDir, "menu_images/$fileName")
                    file.parentFile?.let { if (!it.exists()) it.mkdirs() }
                    
                    context.contentResolver.openInputStream(imageUri)?.use { input ->
                        FileOutputStream(file).use { output ->
                            input.copyTo(output)
                        }
                    }
                    localPath = file.absolutePath
                }

                val now = System.currentTimeMillis()
                val newItem = MenuItemEntity(
                    firebaseId = firebaseId,
                    name = name,
                    price = price,
                    category = category,
                    imageUrl = null, 
                    imagePath = localPath,
                    isActive = 1,
                    lastUpdated = now
                )

                menuItemDao.insertOrUpdate(newItem)

                // 3. Add Recipes
                ingredients.forEach { (ingId, qty) ->
                    var recipeId: String
                    while (true) {
                        recipeId = FirebaseUUIDGenerator.generateFirestoreId()
                        if (!menuRecipeDao.isRecipeIdTaken(recipeId)) break
                    }

                    menuRecipeDao.insertOrUpdate(MenuRecipeEntity(
                        firebaseId = recipeId,
                        itemId = firebaseId,
                        ingredientId = ingId,
                        quantityRequired = qty
                    ))
                }

                // Audit Log
                val userId = userSessionDao.getActiveSessions().firstOrNull()?.firebaseUid ?: ""
                auditLogDao.insertOrUpdate(AuditLogEntity(
                    logId = FirebaseUUIDGenerator.generateFirestoreId(),
                    userId = userId,
                    action = "ADD_MENU_ITEM",
                    description = "Added new menu item: $name (PHP $price)",
                    relatedTable = "menu_items",
                    relatedId = firebaseId,
                    lastUpdated = now
                ))

                // 4. Upload to Cloudinary if image exists
                if (localPath != null) {
                    MediaManager.get().upload(localPath)
                        .option("public_id", "menu_items/$firebaseId")
                        .option("overwrite", true)
                        .callback(object : UploadCallback {
                            override fun onStart(requestId: String) {}
                            override fun onProgress(requestId: String, bytes: Long, totalBytes: Long) {}
                            override fun onSuccess(requestId: String, resultData: Map<*, *>) {
                                val url = resultData["secure_url"] as? String
                                viewModelScope.launch {
                                    val currentItem = menuItemDao.getMenuItemByFirebaseId(firebaseId)
                                    currentItem?.let {
                                        menuItemDao.updateMenuItem(it.copy(imageUrl = url))
                                    }
                                }
                            }
                            override fun onError(requestId: String, error: ErrorInfo) {
                                Log.e("MenuViewModel", "Cloudinary upload error: ${error.description}")
                            }
                            override fun onReschedule(requestId: String, error: ErrorInfo) {}
                        }).dispatch()
                }

                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Failed to add menu item")
            }
        }
    }

    private fun calculateStockStatus(
        recipes: List<MenuRecipeEntity>,
        ingredients: List<IngredientEntity>
    ): StockStatus {
        if (recipes.isEmpty()) return StockStatus.IN_STOCK

        var minPortions = Double.MAX_VALUE

        for (recipe in recipes) {
            val ingredient = ingredients.find { it.firebaseId == recipe.ingredientId }
            if (ingredient == null || ingredient.stockQty <= 0) {
                return StockStatus.NO_STOCK
            }
            val portions = ingredient.stockQty / recipe.quantityRequired
            if (portions < minPortions) {
                minPortions = portions
            }
        }

        return when {
            minPortions <= 0 -> StockStatus.NO_STOCK
            minPortions < 10 -> StockStatus.LOW_STOCK
            else -> StockStatus.IN_STOCK
        }
    }
}
