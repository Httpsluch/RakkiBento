package com.rakkibento.pos.ui.edit_menu

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.IngredientDao
import com.rakkibento.pos.data.local.dao.MenuItemDao
import com.rakkibento.pos.data.local.dao.MenuRecipeDao
import com.rakkibento.pos.data.local.entities.IngredientEntity
import com.rakkibento.pos.data.local.entities.MenuItemEntity
import com.rakkibento.pos.data.local.entities.MenuRecipeEntity
import com.rakkibento.pos.utils.FirebaseUUIDGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val ingredientDao: IngredientDao
) : ViewModel() {

    private val _menuItem = MutableStateFlow<MenuItemEntity?>(null)
    val menuItem: StateFlow<MenuItemEntity?> = _menuItem.asStateFlow()

    private val _recipes = MutableStateFlow<List<MenuRecipeEntity>>(emptyList())
    val recipes: StateFlow<List<MenuRecipeEntity>> = _recipes.asStateFlow()

    val allActiveIngredients: StateFlow<List<IngredientEntity>> = ingredientDao.getAllActiveIngredients()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun loadMenuItem(firebaseId: String) {
        viewModelScope.launch {
            _menuItem.value = menuItemDao.getMenuItemByFirebaseId(firebaseId)
            // Fix: Deduplicate recipes by ingredientId to avoid showing duplicates in UI
            val allRecipes = menuRecipeDao.getRecipesForItem(firebaseId)
            _recipes.value = allRecipes.distinctBy { it.ingredientId }
        }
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

                val updatedItem = currentItem.copy(
                    name = name,
                    price = price,
                    category = category,
                    imagePath = localPath,
                    lastUpdated = System.currentTimeMillis()
                )

                menuItemDao.updateMenuItem(updatedItem)

                // Clean up strategy: Delete all existing recipes for this item and re-insert
                // This ensures any glitched duplicates are removed from the database
                val existingRecipes = menuRecipeDao.getRecipesForItem(firebaseId)
                existingRecipes.forEach { menuRecipeDao.deleteRecipe(it) }

                // Insert the new list of unique ingredients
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

    fun archiveMenuItem() {
        viewModelScope.launch {
            _menuItem.value?.let {
                menuItemDao.archiveMenuItem(it.firebaseId)
            }
        }
    }

    fun activateMenuItem() {
        viewModelScope.launch {
            _menuItem.value?.let {
                menuItemDao.activateMenuItem(it.firebaseId)
            }
        }
    }
}
