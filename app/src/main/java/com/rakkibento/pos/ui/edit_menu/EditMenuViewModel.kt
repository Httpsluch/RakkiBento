package com.rakkibento.pos.ui.edit_menu

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.*
import com.rakkibento.pos.data.local.entities.*
import com.rakkibento.pos.utils.FirebaseUUIDGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback

class EditMenuViewModel(
    private val menuItemDao: MenuItemDao,
    private val menuRecipeDao: MenuRecipeDao,
    private val ingredientDao: IngredientDao,
    private val auditLogDao: AuditLogDao,
    private val userSessionDao: UserSessionDao
) : ViewModel() {

    private val _menuItem = MutableStateFlow<MenuItemEntity?>(null)
    val menuItem: StateFlow<MenuItemEntity?> = _menuItem.asStateFlow()

    private val _recipes = MutableStateFlow<List<MenuRecipeEntity>>(emptyList())
    val recipes: StateFlow<List<MenuRecipeEntity>> = _recipes.asStateFlow()

    private val _pendingIsActive = MutableStateFlow<Int?>(null)
    val pendingIsActive: StateFlow<Int?> = _pendingIsActive.asStateFlow()

    val allActiveIngredients: StateFlow<List<IngredientEntity>> = ingredientDao.getAllActiveIngredients()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun loadMenuItem(firebaseId: String) {
        viewModelScope.launch {
            val item = menuItemDao.getMenuItemByFirebaseId(firebaseId)
            _menuItem.value = item
            _pendingIsActive.value = item?.isActive
            val allRecipes = menuRecipeDao.getRecipesForItem(firebaseId)
            _recipes.value = allRecipes.distinctBy { it.ingredientId }
        }
    }

    fun togglePendingActive() {
        _pendingIsActive.value = if (_pendingIsActive.value == 1) 0 else 1
    }

    fun updateMenuWithImage(
        context: Context,
        firebaseId: String,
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
                val currentItem = _menuItem.value ?: return@launch
                val newIsActive = _pendingIsActive.value ?: currentItem.isActive
                
                var localPath = currentItem.imagePath

                if (imageUri != null) {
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
                val updatedItem = currentItem.copy(
                    name = name,
                    price = price,
                    category = category,
                    imagePath = localPath,
                    isActive = newIsActive,
                    lastUpdated = now
                )

                menuItemDao.updateMenuItem(updatedItem)

                val existingRecipes = menuRecipeDao.getRecipesForItem(firebaseId)
                existingRecipes.forEach { menuRecipeDao.deleteRecipe(it) }

                ingredients.forEach { (ingId, qty) ->
                    var newRecipeId: String
                    while (true) {
                        newRecipeId = FirebaseUUIDGenerator.generateFirestoreId()
                        if (!menuRecipeDao.isRecipeIdTaken(newRecipeId)) break
                    }
                    
                    menuRecipeDao.insertOrUpdate(MenuRecipeEntity(
                        firebaseId = newRecipeId,
                        itemId = firebaseId,
                        ingredientId = ingId,
                        quantityRequired = qty
                    ))
                }

                // Audit Log
                val userId = userSessionDao.getActiveSessions().firstOrNull()?.firebaseUid ?: ""
                
                // If status changed, log the status update too
                if (currentItem.isActive != newIsActive) {
                    val statusAction = if (newIsActive == 1) "ACTIVATE_MENU_ITEM" else "ARCHIVE_MENU_ITEM"
                    val statusDesc = if (newIsActive == 1) "Activated menu item: $name" else "Archived menu item: $name"
                    auditLogDao.insertOrUpdate(AuditLogEntity(
                        logId = FirebaseUUIDGenerator.generateFirestoreId(),
                        userId = userId,
                        action = statusAction,
                        description = statusDesc,
                        relatedTable = "menu_items",
                        relatedId = firebaseId,
                        lastUpdated = now
                    ))
                }

                auditLogDao.insertOrUpdate(AuditLogEntity(
                    logId = FirebaseUUIDGenerator.generateFirestoreId(),
                    userId = userId,
                    action = "UPDATE_MENU_ITEM",
                    description = "Updated menu item: $name (Price: PHP $price, Category: $category)",
                    relatedTable = "menu_items",
                    relatedId = firebaseId,
                    lastUpdated = now
                ))

                if (imageUri != null && localPath != null) {
                    MediaManager.get().upload(localPath)
                        .option("public_id", "menu_items/$firebaseId")
                        .option("overwrite", true)
                        .option("invalidate", true)
                        .callback(object : UploadCallback {
                            override fun onStart(requestId: String) {}
                            override fun onProgress(requestId: String, bytes: Long, totalBytes: Long) {}
                            override fun onSuccess(requestId: String, resultData: Map<*, *>) {
                                val url = resultData["secure_url"] as? String
                                viewModelScope.launch {
                                    val freshItem = menuItemDao.getMenuItemByFirebaseId(firebaseId)
                                    freshItem?.let {
                                        menuItemDao.updateMenuItem(it.copy(imageUrl = url))
                                    }
                                }
                            }
                            override fun onError(requestId: String, error: ErrorInfo) {
                                Log.e("EditMenuViewModel", "Cloudinary upload error: ${error.description}")
                            }
                            override fun onReschedule(requestId: String, error: ErrorInfo) {}
                        }).dispatch()
                }

                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Failed to update menu item")
            }
        }
    }
}
