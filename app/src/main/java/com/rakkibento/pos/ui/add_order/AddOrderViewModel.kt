package com.rakkibento.pos.ui.add_order

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.rakkibento.pos.data.local.AppDatabase
import com.rakkibento.pos.data.local.dao.*
import com.rakkibento.pos.data.local.entities.*
import com.rakkibento.pos.utils.FirebaseUUIDGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

data class OrderItem(
    val id: String,
    val menuItem: MenuItemEntity,
    val quantity: Int,
    val excludedIngredients: Map<String, String?> = emptyMap(),
    val sauceId: String? = null,
    val notes: String? = null
)

data class MenuItemUiModel(
    val entity: MenuItemEntity,
    val stockStatus: StockStatus,
    val availableQuantity: Int,
    val ingredients: List<IngredientEntity> = emptyList()
)

enum class ServiceType { DINE_IN, TAKE_OUT }
enum class PaymentMethod { CASH, E_WALLET }

data class OrderUiState(
    val items: List<OrderItem> = emptyList(),
    val serviceType: ServiceType = ServiceType.DINE_IN,
    val paymentMethod: PaymentMethod? = null,
    val cashReceived: Double? = null,
    val change: Double? = null,
    val isOrderConfirmed: Boolean = false,
    val lastOrderResult: SaleEntity? = null,
    val currentUserId: String? = null,
    val nextOrderNumber: Int = 1
)

class AddOrderViewModel(
    private val appDatabase: AppDatabase,
    private val menuItemDao: MenuItemDao,
    private val menuRecipeDao: MenuRecipeDao,
    private val ingredientDao: IngredientDao,
    private val saleDao: SaleDao,
    private val saleItemDao: SaleItemDao,
    private val saleItemCustomizationDao: SaleItemCustomizationDao,
    private val inventoryMovementDao: InventoryMovementDao,
    private val userSessionDao: UserSessionDao
) : ViewModel() {

    private val _orderUiState = MutableStateFlow(OrderUiState())
    val orderUiState: StateFlow<OrderUiState> = _orderUiState.asStateFlow()

    init {
        loadNextOrderNumber()
    }

    private fun loadNextOrderNumber() {
        viewModelScope.launch {
            val calendar = Calendar.getInstance()
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val startOfDay = calendar.timeInMillis
            
            calendar.set(Calendar.HOUR_OF_DAY, 23)
            calendar.set(Calendar.MINUTE, 59)
            calendar.set(Calendar.SECOND, 59)
            calendar.set(Calendar.MILLISECOND, 999)
            val endOfDay = calendar.timeInMillis

            val count = saleDao.getSalesCountForDay(startOfDay, endOfDay)
            _orderUiState.update { it.copy(nextOrderNumber = count + 1) }
        }
    }

    val menuItems: StateFlow<List<MenuItemUiModel>> = combine(
        menuItemDao.getAllActiveMenuItems(),
        menuRecipeDao.getAllRecipes(),
        ingredientDao.getAllActiveIngredients(),
        _orderUiState
    ) { items, recipes, ingredients, orderState ->
        // Use a composite key to deduplicate recipes that might have been synced multiple times
        val distinctRecipes = recipes.distinctBy { "${it.itemId}_${it.ingredientId}" }

        items.map { item ->
            val itemRecipes = distinctRecipes.filter { it.itemId == item.firebaseId }
            
            val itemIngredients = itemRecipes.mapNotNull { recipe ->
                ingredients.find { it.firebaseId == recipe.ingredientId }
            }

            val initialAvailable = calculateInitialAvailable(itemRecipes, ingredients)
            val stockStatus = when {
                initialAvailable <= 0 -> StockStatus.NO_STOCK
                initialAvailable < 10 -> StockStatus.LOW_STOCK
                else -> StockStatus.IN_STOCK
            }

            val remainingAvailable = calculateRemainingAvailable(
                itemRecipes, distinctRecipes, ingredients, orderState.items
            )

            MenuItemUiModel(
                entity = item,
                stockStatus = stockStatus,
                availableQuantity = remainingAvailable,
                ingredients = itemIngredients
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val sauces: StateFlow<List<MenuItemEntity>> = menuItemDao.getAllActiveMenuItems()
        .map { list -> list.filter { it.category?.equals("Sauces", ignoreCase = true) == true } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setUserId(userId: String) {
        _orderUiState.update { it.copy(currentUserId = userId) }
    }

    fun addItem(item: MenuItemEntity, excludedIngredients: Map<String, String?> = emptyMap(), sauceId: String? = null, notes: String? = null) {
        viewModelScope.launch {
            val currentModel = menuItems.value.find { it.entity.firebaseId == item.firebaseId }
            if (currentModel == null || currentModel.availableQuantity <= 0) return@launch

            val existingItem = _orderUiState.value.items.find {
                it.menuItem.firebaseId == item.firebaseId && 
                it.excludedIngredients == excludedIngredients &&
                it.sauceId == sauceId &&
                it.notes == notes
            }

            if (existingItem != null) {
                _orderUiState.update { state ->
                    val updatedItems = state.items.map {
                        if (it.id == existingItem.id) it.copy(quantity = it.quantity + 1) else it
                    }
                    state.copy(items = updatedItems)
                }
            } else {
                var newId: String
                while (true) {
                    newId = FirebaseUUIDGenerator.generateFirestoreId()
                    if (!saleItemDao.isSaleItemIdTaken(newId)) break
                }
                
                _orderUiState.update { state ->
                    state.copy(items = state.items + OrderItem(
                        id = newId, 
                        menuItem = item, 
                        quantity = 1, 
                        excludedIngredients = excludedIngredients,
                        sauceId = sauceId,
                        notes = notes
                    ))
                }
            }
        }
    }

    fun removeItem(item: MenuItemEntity, excludedIngredients: Map<String, String?> = emptyMap(), sauceId: String? = null, notes: String? = null) {
        _orderUiState.update { state ->
            val existingItem = state.items.findLast { 
                it.menuItem.firebaseId == item.firebaseId && 
                it.excludedIngredients == excludedIngredients &&
                it.sauceId == sauceId &&
                it.notes == notes
            } ?: return@update state

            if (existingItem.quantity <= 1) {
                state.copy(items = state.items.filter { it.id != existingItem.id })
            } else {
                val updatedItems = state.items.map {
                    if (it.id == existingItem.id) it.copy(quantity = it.quantity - 1) else it
                }
                state.copy(items = updatedItems)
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
        _orderUiState.update { it.copy(
            items = emptyList(),
            paymentMethod = null,
            cashReceived = null,
            change = null,
            isOrderConfirmed = false,
            lastOrderResult = null
        ) }
        loadNextOrderNumber()
    }

    fun getTotal(): Double {
        return _orderUiState.value.items.sumOf { it.menuItem.price * it.quantity }
    }

    fun confirmOrder() {
        viewModelScope.launch {
            val state = _orderUiState.value
            val userId = state.currentUserId ?: return@launch
            val total = getTotal()
            val paymentMethod = state.paymentMethod ?: return@launch
            val now = System.currentTimeMillis()

            try {
                var savedSale: SaleEntity? = null
                appDatabase.withTransaction {
                    // 1. Generate Sale ID
                    var saleId: String
                    while (true) {
                        saleId = FirebaseUUIDGenerator.generateFirestoreId()
                        if (!saleDao.isSaleIdTaken(saleId)) break
                    }

                    // 2. Insert Sale
                    val sale = SaleEntity(
                        saleId = saleId,
                        receiptNo = "REC-${System.currentTimeMillis()}",
                        orderNumber = state.nextOrderNumber,
                        totalAmount = total,
                        paymentMethod = paymentMethod.name.lowercase(),
                        status = "paid",
                        fulfillmentStatus = "processing",
                        userId = userId,
                        createdAt = now,
                        lastUpdated = now
                    )
                    saleDao.insertSale(sale)
                    savedSale = sale

                    // Treat recipes for same item+ingredient as duplicates (fix for sync issues)
                    val allRecipes = menuRecipeDao.getAllRecipes().first()
                        .distinctBy { "${it.itemId}_${it.ingredientId}" }

                    // 3. Process Sale Items
                    state.items.forEach { orderItem ->
                        val saleItem = SaleItemEntity(
                            saleItemId = orderItem.id,
                            saleId = saleId,
                            itemId = orderItem.menuItem.firebaseId,
                            quantity = orderItem.quantity.toDouble(),
                            unitPrice = orderItem.menuItem.price,
                            subtotal = orderItem.menuItem.price * orderItem.quantity,
                            notes = orderItem.notes
                        )
                        saleItemDao.insertSaleItems(listOf(saleItem))

                        // 4. Process Customizations
                        val customizationList = mutableListOf<SaleItemCustomizationEntity>()
                        
                        orderItem.excludedIngredients.forEach { (ingId, desc) ->
                            val customizationId = FirebaseUUIDGenerator.generateFirestoreId()
                            customizationList.add(SaleItemCustomizationEntity(
                                customizationId = customizationId,
                                saleItemId = orderItem.id,
                                ingredientId = ingId,
                                action = "remove",
                                quantity = 1.0,
                                description = desc
                            ))
                        }
                        
                        // Add Sauce as customization if selected (free)
                        orderItem.sauceId?.let { sauceId ->
                            val customizationId = FirebaseUUIDGenerator.generateFirestoreId()
                            customizationList.add(SaleItemCustomizationEntity(
                                customizationId = customizationId,
                                saleItemId = orderItem.id,
                                ingredientId = sauceId, // Using ingredientId field for MenuItemId of Sauce
                                action = "sauce",
                                quantity = 1.0,
                                description = null
                            ))
                        }
                        
                        if (customizationList.isNotEmpty()) {
                            saleItemCustomizationDao.insertCustomizations(customizationList)
                        }

                        // 5. Update Inventory
                        val itemRecipes = allRecipes.filter { it.itemId == orderItem.menuItem.firebaseId }

                        itemRecipes.forEach { recipe ->
                            if (!orderItem.excludedIngredients.containsKey(recipe.ingredientId)) {
                                val totalDeduct = recipe.quantityRequired * orderItem.quantity
                                ingredientDao.updateStock(recipe.ingredientId, -totalDeduct, now)

                                val movementId = FirebaseUUIDGenerator.generateFirestoreId()
                                val movement = InventoryMovementEntity(
                                    movementId = movementId,
                                    ingredientId = recipe.ingredientId,
                                    movementType = "sale",
                                    quantity = -totalDeduct,
                                    referenceId = saleId,
                                    reason = "Sale: ${orderItem.menuItem.name}",
                                    createdAt = now,
                                    lastUpdated = now
                                )
                                inventoryMovementDao.insertOrUpdate(movement)
                            }
                        }
                    }
                }
                
                _orderUiState.update { it.copy(
                    isOrderConfirmed = true,
                    lastOrderResult = savedSale
                ) }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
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
        return if (minPortions == Double.MAX_VALUE) 999 else minPortions.toInt()
    }

    private fun calculateRemainingAvailable(
        itemRecipes: List<MenuRecipeEntity>,
        allRecipes: List<MenuRecipeEntity>,
        ingredients: List<IngredientEntity>,
        orderItems: List<OrderItem>
    ): Int {
        if (itemRecipes.isEmpty()) return 999

        var minRemaining = Double.MAX_VALUE

        for (recipe in itemRecipes) {
            val ingredient = ingredients.find { it.firebaseId == recipe.ingredientId } ?: continue
            
            var totalUsedInOrder = 0.0
            orderItems.forEach { orderItem ->
                if (!orderItem.excludedIngredients.containsKey(ingredient.firebaseId)) {
                    val otherItemRecipes = allRecipes.filter { it.itemId == orderItem.menuItem.firebaseId }
                    val recipeForIng = otherItemRecipes.find { it.ingredientId == ingredient.firebaseId }
                    if (recipeForIng != null) {
                        totalUsedInOrder += orderItem.quantity * recipeForIng.quantityRequired
                    }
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
