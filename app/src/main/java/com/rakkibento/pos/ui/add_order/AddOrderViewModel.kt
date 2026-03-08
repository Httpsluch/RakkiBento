package com.rakkibento.pos.ui.add_order

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.IngredientDao
import com.rakkibento.pos.data.local.dao.MenuItemDao
import com.rakkibento.pos.data.local.dao.MenuRecipeDao
import com.rakkibento.pos.data.local.entities.IngredientEntity
import com.rakkibento.pos.data.local.entities.MenuItemEntity
import com.rakkibento.pos.data.local.entities.MenuRecipeEntity
import com.rakkibento.pos.data.local.entities.StockStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class OrderItem(
    val menuItem: MenuItemEntity,
    val quantity: Int
)

enum class ServiceType { DINE_IN, TAKE_OUT }
enum class PaymentMethod { CASH, QR_CODE }

data class OrderUiState(
    val items: Map<String, OrderItem> = emptyMap(),
    val serviceType: ServiceType = ServiceType.DINE_IN,
    val paymentMethod: PaymentMethod? = null,
    val cashReceived: Double? = null,
    val change: Double? = null
)

class AddOrderViewModel(
    private val menuItemDao: MenuItemDao,
    private val menuRecipeDao: MenuRecipeDao,
    private val ingredientDao: IngredientDao
) : ViewModel() {

    private val _orderUiState = MutableStateFlow(OrderUiState())
    val orderUiState: StateFlow<OrderUiState> = _orderUiState.asStateFlow()

    val menuItems: StateFlow<List<MenuItemEntity>> = combine(
        menuItemDao.getAllActiveMenuItems(),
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

    fun addItem(item: MenuItemEntity) {
        if (item.stockStatus == StockStatus.NO_STOCK) return
        
        _orderUiState.update { state ->
            val currentItem = state.items[item.firebaseId]
            val newQuantity = (currentItem?.quantity ?: 0) + 1
            state.copy(items = state.items + (item.firebaseId to OrderItem(item, newQuantity)))
        }
    }

    fun removeItem(item: MenuItemEntity) {
        _orderUiState.update { state ->
            val currentItem = state.items[item.firebaseId] ?: return@update state
            if (currentItem.quantity <= 1) {
                state.copy(items = state.items - item.firebaseId)
            } else {
                state.copy(items = state.items + (item.firebaseId to currentItem.copy(quantity = currentItem.quantity - 1)))
            }
        }
    }

    fun setServiceType(type: ServiceType) {
        _orderUiState.update { it.copy(serviceType = type) }
    }

    fun setPaymentMethod(method: PaymentMethod) {
        _orderUiState.update { it.copy(paymentMethod = method) }
    }

    fun setPaymentDetails(received: Double, change: Double) {
        _orderUiState.update { it.copy(cashReceived = received, change = change) }
    }

    fun clearOrder() {
        _orderUiState.value = OrderUiState()
    }

    fun getTotal(): Double {
        return _orderUiState.value.items.values.sumOf { it.menuItem.price * it.quantity }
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
