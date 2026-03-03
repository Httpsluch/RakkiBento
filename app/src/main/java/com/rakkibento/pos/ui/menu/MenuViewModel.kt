package com.rakkibento.pos.ui.menu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.IngredientDao
import com.rakkibento.pos.data.local.dao.MenuItemDao
import com.rakkibento.pos.data.local.dao.MenuRecipeDao
import com.rakkibento.pos.data.local.entities.IngredientEntity
import com.rakkibento.pos.data.local.entities.MenuItemEntity
import com.rakkibento.pos.data.local.entities.MenuRecipeEntity
import com.rakkibento.pos.data.local.entities.StockStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MenuViewModel(
    private val menuItemDao: MenuItemDao,
    private val menuRecipeDao: MenuRecipeDao,
    private val ingredientDao: IngredientDao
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

    fun deleteMenuItems(ids: List<String>) {
        viewModelScope.launch {
            ids.forEach { id ->
                menuItemDao.archiveMenuItem(id)
            }
        }
    }

    fun activateMenuItems(ids: List<String>) {
        viewModelScope.launch {
            ids.forEach { id ->
                menuItemDao.activateMenuItem(id)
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
