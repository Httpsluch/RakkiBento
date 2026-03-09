package com.rakkibento.pos.ui.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.IngredientDao
import com.rakkibento.pos.data.local.entities.IngredientEntity
import com.rakkibento.pos.utils.FirebaseUUIDGenerator.generateFirestoreId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch


class InventoryViewModel(
    private val ingredientDao: IngredientDao
) : ViewModel() {

    val ingredients: StateFlow<List<IngredientEntity>> =
        ingredientDao.getAllActiveIngredients()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    fun restockIngredient(firebaseId: String, quantity: Double) {
        if (quantity <= 0) return
        
        viewModelScope.launch {
            ingredientDao.updateStock(firebaseId, quantity)
            val ingredient = ingredientDao.getIngredientByFirebaseId(firebaseId)
            ingredient?.let {
                ingredientDao.updateIngredient(it.copy(lastUpdated = System.currentTimeMillis()))
            }
        }
    }

    fun addIngredient(name: String, quantity: Double, reorder: Double) {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) return
        if (quantity <= 0) return
        if (reorder <= 0) return

        viewModelScope.launch {
            val existingIngredient = ingredients.value.find { it.name.equals(trimmedName, ignoreCase = true) }
            if (existingIngredient != null) return@launch

            var newId: String
            while (true) {
                newId = generateFirestoreId()
                if (!ingredientDao.isIngredientIdTaken(newId)) break
            }
            
            val newIngredient = IngredientEntity(
                firebaseId = newId,
                name = trimmedName,
                unit = "pcs",
                stockQty = quantity,
                reorderLevel = reorder,
                isActive = 1,
                lastUpdated = System.currentTimeMillis()
            )
            ingredientDao.insertOrUpdate(newIngredient)
        }
    }

    fun updateIngredient(firebaseId: String, name: String, unit: String, reorder: Double) {
        viewModelScope.launch {
            val existing = ingredientDao.getIngredientByFirebaseId(firebaseId) ?: return@launch
            val updated = existing.copy(
                name = name,
                unit = unit,
                reorderLevel = reorder,
                lastUpdated = System.currentTimeMillis()
            )
            ingredientDao.updateIngredient(updated)
        }
    }
}
