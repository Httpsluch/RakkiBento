package com.rakkibento.pos.ui.add_order

import android.content.SharedPreferences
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
    val ingredients: List<IngredientEntity> = emptyList(),
    val recipe: List<MenuRecipeEntity> = emptyList()
)

enum class ServiceType { DINE_IN, TAKE_OUT }
enum class PaymentMethod { CASH, E_WALLET, PAY_LATER }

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
    private val userSessionDao: UserSessionDao,
    private val auditLogDao: AuditLogDao,
    private val sharedPrefs: SharedPreferences
) : ViewModel() {

    private val _orderUiState = MutableStateFlow(OrderUiState())
    val orderUiState: StateFlow<OrderUiState> = _orderUiState.asStateFlow()

    private val allIngredientsFlow = ingredientDao.getAllActiveIngredients()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val allRecipesFlow = menuRecipeDao.getAllRecipes()
        .map { it.distinctBy { r -> "${r.itemId}_${r.ingredientId}" } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isPrinterConfigured = MutableStateFlow(sharedPrefs.getString("printer_address", null) != null)
    val isPrinterConfigured: StateFlow<Boolean> = _isPrinterConfigured.asStateFlow()

    private val preferenceChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        if (key == "printer_address") {
            _isPrinterConfigured.value = prefs.getString(key, null) != null
        }
    }

    init {
        loadNextOrderNumber()
        sharedPrefs.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    override fun onCleared() {
        super.onCleared()
        sharedPrefs.unregisterOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    fun loadNextOrderNumber() {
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
        allRecipesFlow,
        allIngredientsFlow,
        _orderUiState
    ) { items, recipes, ingredients, orderState ->
        val allCurrentItems = orderState.items + listOfNotNull(orderState.pendingItem)

        items.map { item ->
            val itemRecipes = recipes.filter { it.itemId == item.firebaseId }

            val itemIngredients = itemRecipes.mapNotNull { recipe ->
                ingredients.find { it.firebaseId == recipe.ingredientId }
            }

            val initialAvailable = calculateInitialAvailable(itemRecipes, ingredients)

            val remainingAvailable = calculateRemainingAvailable(
                itemRecipes, recipes, ingredients, allCurrentItems, item.firebaseId
            )

            // Implementation of reorder levels for MenuItem stock status.
            // Use remainingAvailable (not initialAvailable) so that stock reserved by
            // current/pending order items is reflected in the status shown in dropdowns.
            val stockStatus = when {
                initialAvailable <= 0 || remainingAvailable <= 0 -> StockStatus.NO_STOCK
                itemRecipes.any { recipe ->
                    val ingredient = ingredients.find { it.firebaseId == recipe.ingredientId }
                    ingredient != null && ingredient.stockQty <= ingredient.reorderLevel
                } -> StockStatus.LOW_STOCK
                else -> StockStatus.IN_STOCK
            }

            MenuItemUiModel(
                entity = item,
                stockStatus = stockStatus,
                availableQuantity = remainingAvailable,
                ingredients = itemIngredients,
                recipe = itemRecipes
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val ingredientUiModels: StateFlow<List<MenuItemUiModel>> = combine(
        allIngredientsFlow,
        allRecipesFlow,
        _orderUiState
    ) { ingredients, recipes, orderState ->
        val allCurrentItems = orderState.items + listOfNotNull(orderState.pendingItem)

        ingredients.map { ingredient ->
            val remaining = calculateRemainingAvailable(
                emptyList(), recipes, ingredients, allCurrentItems, ingredient.firebaseId
            )

            MenuItemUiModel(
                entity = MenuItemEntity(
                    firebaseId = ingredient.firebaseId,
                    name = ingredient.name,
                    price = ingredient.extraPrice, // Use dynamic extraPrice from database
                    category = "Extra",
                    imageUrl = null,
                    imagePath = null,
                    isActive = 1,
                    lastUpdated = ingredient.lastUpdated
                ),
                stockStatus = when {
                    remaining <= 0 -> StockStatus.NO_STOCK
                    remaining <= ingredient.reorderLevel -> StockStatus.LOW_STOCK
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


     // Computes combined ingredient requirements (recipe + extras) for one more unit of an item.
    private fun computeAdditionalRequiredPerUnit(
        orderItem: OrderItem,
        allRecipes: List<MenuRecipeEntity>
    ): Map<String, Double> {
        val required = mutableMapOf<String, Double>()
        // From the item's own recipe
        allRecipes.filter { it.itemId == orderItem.menuItem.firebaseId }.forEach { r ->
            required[r.ingredientId] = (required[r.ingredientId] ?: 0.0) + r.quantityRequired
        }
        // From extras — combined into the same map so shared ingredients accumulate
        orderItem.extras.forEach { extra ->
            val extraRecipes = allRecipes.filter { it.itemId == extra.menuItemId }
            if (extraRecipes.isNotEmpty()) {
                extraRecipes.forEach { er ->
                    required[er.ingredientId] = (required[er.ingredientId] ?: 0.0) + (extra.quantity * er.quantityRequired)
                }
            } else {
                // Direct ingredient extra (e.g. +1 Tonkatsu added as raw ingredient)
                required[extra.menuItemId] = (required[extra.menuItemId] ?: 0.0) + extra.quantity.toDouble()
            }
        }
        return required
    }


     // Calculates total ingredient consumption for the provided order items.
    private fun computeUsedStock(
        orderItems: List<OrderItem>,
        allRecipes: List<MenuRecipeEntity>
    ): Map<String, Double> {
        val usedStock = mutableMapOf<String, Double>()
        orderItems.forEach { item ->
            allRecipes.filter { it.itemId == item.menuItem.firebaseId }.forEach { r ->
                usedStock[r.ingredientId] = (usedStock[r.ingredientId] ?: 0.0) + (item.quantity * r.quantityRequired)
            }
            item.extras.forEach { extra ->
                val extraRecipes = allRecipes.filter { it.itemId == extra.menuItemId }
                if (extraRecipes.isNotEmpty()) {
                    extraRecipes.forEach { er ->
                        usedStock[er.ingredientId] = (usedStock[er.ingredientId] ?: 0.0) + (item.quantity * extra.quantity * er.quantityRequired)
                    }
                } else {
                    usedStock[extra.menuItemId] = (usedStock[extra.menuItemId] ?: 0.0) + (item.quantity * extra.quantity)
                }
            }
        }
        return usedStock
    }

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

     // Checks if there is enough stock to add one more unit of the given [orderItem], combining both main recipe and extras requirements.
    fun canAddMoreOf(orderItem: OrderItem, includePending: Boolean = true): Boolean {
        val ingredients = allIngredientsFlow.value.associateBy { it.firebaseId }
        val allRecipes = allRecipesFlow.value

        val itemsToCount = _orderUiState.value.items +
                (if (includePending) listOfNotNull(_orderUiState.value.pendingItem) else emptyList())

        val usedStock = computeUsedStock(itemsToCount, allRecipes)

        // Combined requirement for ONE more unit of this exact order item bundle
        val additionalRequired = computeAdditionalRequiredPerUnit(orderItem, allRecipes)

        // Items with no recipe/extras (e.g. purely category-based) are always addable
        if (additionalRequired.isEmpty()) return true

        return additionalRequired.all { (ingredientId, required) ->
            val ingredient = ingredients[ingredientId] ?: return@all true // If not an ingredient, assume infinite stock
            val available = ingredient.stockQty - (usedStock[ingredientId] ?: 0.0)
            available >= required
        }
    }

     // StateFlow mapping item IDs to whether they can be incremented based on stock.
    val itemCanAddMore: StateFlow<Map<String, Boolean>> = combine(
        _orderUiState,
        allIngredientsFlow,
        allRecipesFlow
    ) { orderState, ingredientList, allRecipes ->
        val ingredients = ingredientList.associateBy { it.firebaseId }
        val usedStock = computeUsedStock(orderState.items, allRecipes)

        orderState.items.associate { orderItem ->
            val additionalRequired = computeAdditionalRequiredPerUnit(orderItem, allRecipes)

            val canAdd = additionalRequired.isEmpty() || additionalRequired.all { (ingredientId, required) ->
                val ingredient = ingredients[ingredientId] ?: return@all true // If not an ingredient, assume infinite stock
                val available = ingredient.stockQty - (usedStock[ingredientId] ?: 0.0)
                available >= required
            }

            orderItem.id to canAdd
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun addItem(
        item: MenuItemEntity,
        sauceId: String? = null,
        riceOption: RiceOption = RiceOption.PLAIN_RICE,
        extras: List<ExtraItem> = emptyList(),
        notes: String? = null
    ) {
        viewModelScope.launch {
            val sortedExtras = extras.sortedBy { it.menuItemId }
            val dummyItem = OrderItem("", item, 1, sauceId, riceOption, sortedExtras, notes)

            // Fix: When confirming from customization dialog, ignore the pendingItem in stock check
            // because it is exactly what we are trying to add.
            if (!canAddMoreOf(dummyItem, includePending = false)) return@launch

            val existingItem = _orderUiState.value.items.find {
                it.menuItem.firebaseId == item.firebaseId &&
                        it.sauceId == sauceId &&
                        it.riceOption == riceOption &&
                        it.extras.sortedBy { e -> e.menuItemId } == sortedExtras &&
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
                            extras = sortedExtras,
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
            val sortedExtras = extras.sortedBy { it.menuItemId }
            val existingItem = state.items.findLast {
                it.menuItem.firebaseId == item.firebaseId &&
                        it.sauceId == sauceId &&
                        it.riceOption == riceOption &&
                        it.extras.sortedBy { e -> e.menuItemId } == sortedExtras &&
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
            // Fix: Calculate price separately so base price is not reduced incorrectly
            val basePrice = orderItem.menuItem.price
            val riceAdjustment = orderItem.riceOption.priceAdjustment
            val extrasTotal = orderItem.extras.sumOf { it.price * it.quantity }
            
            (basePrice + riceAdjustment + extrasTotal) * orderItem.quantity
        }
    }

    fun confirmOrder() {
        viewModelScope.launch {
            val state = _orderUiState.value
            val userId = state.currentUserId ?: return@launch
            val total = getTotal()
            val paymentMethod = state.paymentMethod ?: return@launch
            val now = System.currentTimeMillis()

            val orderStatus = if (paymentMethod == PaymentMethod.PAY_LATER) "pending" else "paid"

            try {
                var savedSale: SaleEntity? = null
                appDatabase.withTransaction {
                    var saleId: String
                    while (true) {
                        saleId = FirebaseUUIDGenerator.generateFirestoreId()
                        if (!saleDao.isSaleIdTaken(saleId)) break
                    }

                    // Recalculate order number inside transaction to ensure it's correct for the current day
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
                    val actualOrderNumber = count + 1

                    val sale = SaleEntity(
                        saleId = saleId,
                        receiptNo = "REC-${System.currentTimeMillis()}",
                        orderNumber = actualOrderNumber,
                        totalAmount = total,
                        paymentMethod = paymentMethod.name.lowercase(),
                        serviceType = state.serviceType.name.lowercase(),
                        status = orderStatus,
                        fulfillmentStatus = "processing",
                        userId = userId,
                        createdAt = now,
                        lastUpdated = now
                    )
                    saleDao.insertSale(sale)
                    savedSale = sale

                    val allRecipes = allRecipesFlow.value
                    val ingredients = allIngredientsFlow.value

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
                            } else if (ingredients.any { it.firebaseId == extra.menuItemId }) {
                                // Direct ingredient extra deduction (e.g. +1 pc Shanghai)
                                // Only deduct if it exists in the ingredients table to satisfy FK constraints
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

                    // Audit Log for the transaction
                    auditLogDao.insertOrUpdate(AuditLogEntity(
                        logId = FirebaseUUIDGenerator.generateFirestoreId(),
                        userId = userId,
                        action = "CREATE_ORDER",
                        description = "Created order #$actualOrderNumber with total PHP ${String.format("%.2f", total)}",
                        relatedTable = "sales",
                        relatedId = saleId,
                        lastUpdated = now
                    ))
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
