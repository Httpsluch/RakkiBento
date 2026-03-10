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

data class MenuItemUiModel(
    val entity: MenuItemEntity,
    val stockStatus: StockStatus,
    val availableQuantity: Int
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

    val menuItems: StateFlow<List<MenuItemUiModel>> = combine(
        menuItemDao.getAllActiveMenuItems(),
        menuRecipeDao.getAllRecipes(),
        ingredientDao.getAllActiveIngredients(),
        _orderUiState
    ) { items, recipes, ingredients, orderState ->
        items.map { item ->
            val itemRecipes = recipes.filter { it.itemId == item.firebaseId }
            
            // Calculate how many MORE can be added based on current order
            val initialAvailable = calculateInitialAvailable(itemRecipes, ingredients)
            val stockStatus = when {
                initialAvailable <= 0 -> StockStatus.NO_STOCK
                initialAvailable < 10 -> StockStatus.LOW_STOCK
                else -> StockStatus.IN_STOCK
            }

            // How many MORE can be added, accounting for what's already in the order
            val remainingAvailable = calculateRemainingAvailable(
                itemRecipes, recipes, ingredients, orderState.items
            )

            MenuItemUiModel(
                entity = item,
                stockStatus = stockStatus,
                availableQuantity = remainingAvailable
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    fun addItem(item: MenuItemEntity) {
        val currentModel = menuItems.value.find { it.entity.firebaseId == item.firebaseId }
        if (currentModel == null || currentModel.availableQuantity <= 0) return
        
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

    private fun calculateInitialAvailable(
        itemRecipes: List<MenuRecipeEntity>,
        ingredients: List<IngredientEntity>
    ): Int {
        if (itemRecipes.isEmpty()) return 999
        var minPortions = Double.MAX_VALUE
        for (recipe in itemRecipes) {
            val ingredient = ingredients.find { it.firebaseId == recipe.ingredientId }
            if (ingredient == null || ingredient.stockQty <= 0) return 0
            val portions = ingredient.stockQty / recipe.quantityRequired
            if (portions < minPortions) minPortions = portions
        }
        return minPortions.toInt()
    }

    private fun calculateRemainingAvailable(
        itemRecipes: List<MenuRecipeEntity>,
        allRecipes: List<MenuRecipeEntity>,
        ingredients: List<IngredientEntity>,
        orderItems: Map<String, OrderItem>
    ): Int {
        if (itemRecipes.isEmpty()) return 999

        var minRemaining = Double.MAX_VALUE

        for (recipe in itemRecipes) {
            val ingredient = ingredients.find { it.firebaseId == recipe.ingredientId } ?: continue
            
            // Total amount of this ingredient used by the current order
            var totalUsedInOrder = 0.0
            orderItems.values.forEach { orderItem ->
                val otherItemRecipes = allRecipes.filter { it.itemId == orderItem.menuItem.firebaseId }
                val recipeForIng = otherItemRecipes.find { it.ingredientId == ingredient.firebaseId }
                if (recipeForIng != null) {
                    totalUsedInOrder += orderItem.quantity * recipeForIng.quantityRequired
                }
            }

            val remainingStock = ingredient.stockQty - totalUsedInOrder
            val canAddMore = remainingStock / recipe.quantityRequired
            
            if (canAddMore < minRemaining) {
                minRemaining = canAddMore
            }
        }

        return if (minRemaining == Double.MAX_VALUE) 999 else minRemaining.toInt()
    }
}
