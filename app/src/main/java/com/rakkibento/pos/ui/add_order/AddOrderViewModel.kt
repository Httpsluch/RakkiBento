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

enum class RiceOption(val label: String, val priceAdjustment: Double) {
    PLAIN_RICE("Plain Rice (Default)", 0.0),
    CHOWFAN_FRIED_RICE("Chowfan Fried Rice", 20.0),
    NO_RICE("Ala Carte", -10.0)
}

data class ExtraItem(
    val menuItemId: String,
    val menuItemName: String,
    val quantity: Int,
    val price: Double
)

data class OrderItem(
    val id: String,
    val menuItem: MenuItemEntity,
    val quantity: Int,
    val sauceId: String? = null,
    val riceOption: RiceOption = RiceOption.PLAIN_RICE,
    val extras: List<ExtraItem> = emptyList(),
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
    val pendingItem: OrderItem? = null,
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
        val distinctRecipes = recipes.distinctBy { "${it.itemId}_${it.ingredientId}" }
        val allCurrentItems = orderState.items + listOfNotNull(orderState.pendingItem)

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
                itemRecipes, distinctRecipes, ingredients, allCurrentItems, item.firebaseId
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

    val ingredientUiModels: StateFlow<List<MenuItemUiModel>> = combine(
        ingredientDao.getAllActiveIngredients(),
        menuRecipeDao.getAllRecipes(),
        _orderUiState
    ) { ingredients, recipes, orderState ->
        val allCurrentItems = orderState.items + listOfNotNull(orderState.pendingItem)
        val distinctRecipes = recipes.distinctBy { "${it.itemId}_${it.ingredientId}" }

        ingredients.map { ingredient ->
            val remaining = calculateRemainingAvailable(
                emptyList(), distinctRecipes, ingredients, allCurrentItems, ingredient.firebaseId
            )
            
            MenuItemUiModel(
                entity = MenuItemEntity(
                    firebaseId = ingredient.firebaseId,
                    name = ingredient.name,
                    price = 20.0,
                    category = "Extra",
                    imageUrl = null,
                    imagePath = null,
                    isActive = 1,
                    lastUpdated = ingredient.lastUpdated
                ),
                stockStatus = when {
                    remaining <= 0 -> StockStatus.NO_STOCK
                    remaining < 10 -> StockStatus.LOW_STOCK
                    else -> StockStatus.IN_STOCK
                },
                availableQuantity = remaining,
                ingredients = emptyList()
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sauces: StateFlow<List<MenuItemUiModel>> = menuItems
        .map { list -> list.filter { it.entity.category?.startsWith("Sauce", ignoreCase = true) == true } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val extraMenuItems: StateFlow<List<MenuItemUiModel>> = menuItems
        .map { list -> list.filter { it.entity.category?.startsWith("Extra", ignoreCase = true) == true || it.entity.category?.startsWith("Add", ignoreCase = true) == true } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setUserId(userId: String) {
        _orderUiState.update { it.copy(currentUserId = userId) }
    }

    fun startCustomizing(item: MenuItemEntity) {
        _orderUiState.update { it.copy(pendingItem = OrderItem(
            id = "pending",
            menuItem = item,
            quantity = 1
        )) }
    }

    fun updatePendingExtras(extras: List<ExtraItem>) {
        _orderUiState.update { state ->
            state.pendingItem?.let { pending ->
                state.copy(pendingItem = pending.copy(extras = extras))
            } ?: state
        }
    }

    fun cancelCustomizing() {
        _orderUiState.update { it.copy(pendingItem = null) }
    }

    fun addItem(
        item: MenuItemEntity, 
        sauceId: String? = null,
        riceOption: RiceOption = RiceOption.PLAIN_RICE,
        extras: List<ExtraItem> = emptyList(),
        notes: String? = null
    ) {
        viewModelScope.launch {
            val currentModel = menuItems.value.find { it.entity.firebaseId == item.firebaseId }
            if (currentModel == null || currentModel.availableQuantity < 0) return@launch

            val existingItem = _orderUiState.value.items.find {
                it.menuItem.firebaseId == item.firebaseId && 
                it.sauceId == sauceId &&
                it.riceOption == riceOption &&
                it.extras == extras &&
                it.notes == notes
            }

            if (existingItem != null) {
                _orderUiState.update { state ->
                    val updatedItems = state.items.map {
                        if (it.id == existingItem.id) it.copy(quantity = it.quantity + 1) else it
                    }
                    state.copy(items = updatedItems, pendingItem = null)
                }
            } else {
                var newId: String
                while (true) {
                    newId = FirebaseUUIDGenerator.generateFirestoreId()
                    if (!saleItemDao.isSaleItemIdTaken(newId)) break
                }
                
                _orderUiState.update { state ->
                    state.copy(
                        items = state.items + OrderItem(
                            id = newId, 
                            menuItem = item, 
                            quantity = 1, 
                            sauceId = sauceId,
                            riceOption = riceOption,
                            extras = extras,
                            notes = notes
                        ),
                        pendingItem = null
                    )
                }
            }
        }
    }

    fun removeItem(
        item: MenuItemEntity, 
        sauceId: String? = null,
        riceOption: RiceOption = RiceOption.PLAIN_RICE,
        extras: List<ExtraItem> = emptyList(),
        notes: String? = null
    ) {
        _orderUiState.update { state ->
            val existingItem = state.items.findLast { 
                it.menuItem.firebaseId == item.firebaseId && 
                it.sauceId == sauceId &&
                it.riceOption == riceOption &&
                it.extras == extras &&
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
            pendingItem = null,
            paymentMethod = null,
            cashReceived = null,
            change = null,
            isOrderConfirmed = false,
            lastOrderResult = null,
            serviceType = ServiceType.DINE_IN
        ) }
        loadNextOrderNumber()
    }

    fun getTotal(): Double {
        return _orderUiState.value.items.sumOf { orderItem ->
            val basePrice = orderItem.menuItem.price + orderItem.riceOption.priceAdjustment
            val extrasTotal = orderItem.extras.sumOf { it.price * it.quantity }
            (basePrice + extrasTotal) * orderItem.quantity
        }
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
                    var saleId: String
                    while (true) {
                        saleId = FirebaseUUIDGenerator.generateFirestoreId()
                        if (!saleDao.isSaleIdTaken(saleId)) break
                    }

                    val sale = SaleEntity(
                        saleId = saleId,
                        receiptNo = "REC-${System.currentTimeMillis()}",
                        orderNumber = state.nextOrderNumber,
                        totalAmount = total,
                        paymentMethod = paymentMethod.name.lowercase(),
                        serviceType = state.serviceType.name.lowercase(),
                        status = "paid",
                        fulfillmentStatus = "processing",
                        userId = userId,
                        createdAt = now,
                        lastUpdated = now
                    )
                    saleDao.insertSale(sale)
                    savedSale = sale

                    val allRecipes = menuRecipeDao.getAllRecipes().first()
                        .distinctBy { "${it.itemId}_${it.ingredientId}" }

                    state.items.forEach { orderItem ->
                        val itemUnitPrice = orderItem.menuItem.price + orderItem.riceOption.priceAdjustment
                        val extrasPrice = orderItem.extras.sumOf { it.price * it.quantity }
                        val finalUnitPrice = itemUnitPrice + extrasPrice

                        val saleItem = SaleItemEntity(
                            saleItemId = orderItem.id,
                            saleId = saleId,
                            itemId = orderItem.menuItem.firebaseId,
                            quantity = orderItem.quantity.toDouble(),
                            unitPrice = finalUnitPrice,
                            subtotal = finalUnitPrice * orderItem.quantity,
                            notes = orderItem.notes
                        )
                        saleItemDao.insertSaleItems(listOf(saleItem))

                        val customizationList = mutableListOf<SaleItemCustomizationEntity>()
                        
                        orderItem.sauceId?.let { sauceId ->
                            val customizationId = FirebaseUUIDGenerator.generateFirestoreId()
                            customizationList.add(SaleItemCustomizationEntity(
                                customizationId = customizationId,
                                saleItemId = orderItem.id,
                                ingredientId = sauceId,
                                action = "sauce",
                                quantity = 1.0,
                                description = null
                            ))
                        }

                        // Add Rice customization
                        if (orderItem.riceOption != RiceOption.PLAIN_RICE) {
                            customizationList.add(SaleItemCustomizationEntity(
                                customizationId = FirebaseUUIDGenerator.generateFirestoreId(),
                                saleItemId = orderItem.id,
                                ingredientId = orderItem.riceOption.name,
                                action = "rice",
                                quantity = 1.0,
                                priceChange = orderItem.riceOption.priceAdjustment,
                                description = orderItem.riceOption.label
                            ))
                        }

                        // Add Extras customizations
                        orderItem.extras.forEach { extra ->
                            customizationList.add(SaleItemCustomizationEntity(
                                customizationId = FirebaseUUIDGenerator.generateFirestoreId(),
                                saleItemId = orderItem.id,
                                ingredientId = extra.menuItemId,
                                action = "extra",
                                quantity = extra.quantity.toDouble(),
                                priceChange = extra.price,
                                description = extra.menuItemName
                            ))
                        }
                        
                        if (customizationList.isNotEmpty()) {
                            saleItemCustomizationDao.insertCustomizations(customizationList)
                        }

                        // Deduct stock for main item
                        val itemRecipes = allRecipes.filter { it.itemId == orderItem.menuItem.firebaseId }
                        itemRecipes.forEach { recipe ->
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

                        // Deduct stock for extras
                        orderItem.extras.forEach { extra ->
                            val extraRecipes = allRecipes.filter { it.itemId == extra.menuItemId }
                            if (extraRecipes.isNotEmpty()) {
                                // If extra is its own menu item with a recipe
                                extraRecipes.forEach { recipe ->
                                    val totalDeduct = (recipe.quantityRequired * extra.quantity) * orderItem.quantity
                                    ingredientDao.updateStock(recipe.ingredientId, -totalDeduct, now)

                                    val movementId = FirebaseUUIDGenerator.generateFirestoreId()
                                    val movement = InventoryMovementEntity(
                                        movementId = movementId,
                                        ingredientId = recipe.ingredientId,
                                        movementType = "sale",
                                        quantity = -totalDeduct,
                                        referenceId = saleId,
                                        reason = "Extra: ${extra.menuItemName}",
                                        createdAt = now,
                                        lastUpdated = now
                                    )
                                    inventoryMovementDao.insertOrUpdate(movement)
                                }
                            } else {
                                // Direct ingredient extra deduction (e.g. +1 pc Shanghai)
                                // We deduct exactly what the user selected as quantity
                                val totalDeduct = extra.quantity.toDouble() * orderItem.quantity
                                ingredientDao.updateStock(extra.menuItemId, -totalDeduct, now)

                                val movementId = FirebaseUUIDGenerator.generateFirestoreId()
                                val movement = InventoryMovementEntity(
                                    movementId = movementId,
                                    ingredientId = extra.menuItemId,
                                    movementType = "sale",
                                    quantity = -totalDeduct,
                                    referenceId = saleId,
                                    reason = "Extra Ingredient: ${extra.menuItemName}",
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
        orderItems: List<OrderItem>,
        targetItemId: String? = null
    ): Int {
        // If it's a direct ingredient (no recipe), we look at its stock directly
        if (itemRecipes.isEmpty() && targetItemId != null) {
            val ingredient = ingredients.find { it.firebaseId == targetItemId } ?: return 999
            var totalUsed = 0.0
            orderItems.forEach { orderItem ->
                // Check if this ingredient is used in any item's recipes
                val otherItemRecipes = allRecipes.filter { it.itemId == orderItem.menuItem.firebaseId }
                val recipeForIng = otherItemRecipes.find { it.ingredientId == ingredient.firebaseId }
                if (recipeForIng != null) {
                    totalUsed += orderItem.quantity * recipeForIng.quantityRequired
                }

                // Check extras
                orderItem.extras.forEach { extra ->
                    if (extra.menuItemId == ingredient.firebaseId) {
                        totalUsed += (orderItem.quantity * extra.quantity).toDouble()
                    }
                }
            }
            return (ingredient.stockQty - totalUsed).toInt().coerceAtLeast(0)
        }

        if (itemRecipes.isEmpty()) return 999

        var minRemaining = Double.MAX_VALUE

        for (recipe in itemRecipes) {
            val ingredient = ingredients.find { it.firebaseId == recipe.ingredientId } ?: continue
            
            var totalUsedInOrder = 0.0
            orderItems.forEach { orderItem ->
                // Check main item usage
                val otherItemRecipes = allRecipes.filter { it.itemId == orderItem.menuItem.firebaseId }
                val recipeForIng = otherItemRecipes.find { it.ingredientId == ingredient.firebaseId }
                if (recipeForIng != null) {
                    totalUsedInOrder += orderItem.quantity * recipeForIng.quantityRequired
                }

                // Check extras usage
                orderItem.extras.forEach { extra ->
                    val extraRecipes = allRecipes.filter { it.itemId == extra.menuItemId }
                    val extraRecipeForIng = extraRecipes.find { it.ingredientId == ingredient.firebaseId }
                    if (extraRecipeForIng != null) {
                        totalUsedInOrder += (orderItem.quantity * extra.quantity) * extraRecipeForIng.quantityRequired
                    } else if (extra.menuItemId == ingredient.firebaseId) {
                        // Direct ingredient extra deduction 1:1
                        totalUsedInOrder += (orderItem.quantity * extra.quantity).toDouble()
                    }
                }
            }

            val remainingStock = ingredient.stockQty - totalUsedInOrder
            val canAddMore = remainingStock / recipe.quantityRequired
            
            if (canAddMore < minRemaining) {
                minRemaining = canAddMore
            }
        }

        return if (minRemaining == Double.MAX_VALUE) 999 else minRemaining.toInt().coerceAtLeast(0)
    }
}
