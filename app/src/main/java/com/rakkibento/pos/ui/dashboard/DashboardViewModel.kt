package com.rakkibento.pos.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.rakkibento.pos.data.local.AppDatabase
import com.rakkibento.pos.data.local.dao.*
import com.rakkibento.pos.data.local.entities.InventoryMovementEntity
import com.rakkibento.pos.data.local.entities.AuditLogEntity
import com.rakkibento.pos.ui.orders.OrderDetails
import com.rakkibento.pos.ui.orders.OrderItemDetails
import com.rakkibento.pos.ui.orders.CustomizationDetails
import com.rakkibento.pos.utils.FirebaseUUIDGenerator
import com.rakkibento.pos.utils.PasswordHasher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class PopularDish(
    val name: String,
    val totalOrders: Int
)

class DashboardViewModel(
    private val appDatabase: AppDatabase,
    private val saleDao: SaleDao,
    private val saleItemDao: SaleItemDao,
    private val menuItemDao: MenuItemDao,
    private val ingredientDao: IngredientDao,
    private val menuRecipeDao: MenuRecipeDao,
    private val inventoryMovementDao: InventoryMovementDao,
    private val auditLogDao: AuditLogDao,
    private val userDao: UserDao,
    private val settingDao: SettingDao
) : ViewModel() {
    private val allSales = saleDao.getAllSales()

    private fun getStartOfToday(): Long {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    val managerPin: StateFlow<String?> = settingDao.observeSetting("manager_pin")
        .map { it?.value }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val isPrinterConfigured: StateFlow<Boolean> = settingDao.observeSetting("printer_address")
        .map { it?.value != null }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val preparingCount = allSales.map { list ->
        val startOfToday = getStartOfToday()
        list.count { it.fulfillmentStatus == "processing" && it.createdAt >= startOfToday }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val completedCount = allSales.map { list ->
        val startOfToday = getStartOfToday()
        list.count { it.fulfillmentStatus == "completed" && it.createdAt >= startOfToday }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalOrdersCount = allSales.map { list ->
        val startOfToday = getStartOfToday()
        list.count { it.fulfillmentStatus != "canceled" && it.createdAt >= startOfToday }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val processingOrders: StateFlow<List<OrderDetails>> = allSales.map { list ->
        val startOfToday = getStartOfToday()

        list.filter { it.fulfillmentStatus == "processing" && it.createdAt >= startOfToday }
            .map { sale ->
                val saleItems = saleDao.getSaleItemsForSale(sale.saleId)
                val itemDetailsList = saleItems.map { item ->
                    val menuItem = menuItemDao.getMenuItemByFirebaseId(item.itemId)
                    val customizations = saleDao.getCustomizationsForSaleItem(item.saleItemId)
                    
                    val customizationDetailsList = customizations.map { cust ->
                        if (cust.action == "sauce") {
                            val sauceItem = menuItemDao.getMenuItemByFirebaseId(cust.ingredientId)
                            CustomizationDetails(cust, null, sauceItem)
                        } else {
                            val ingredient = ingredientDao.getIngredientByFirebaseId(cust.ingredientId)
                            CustomizationDetails(cust, ingredient)
                        }
                    }
                    
                    OrderItemDetails(item, menuItem, customizationDetailsList)
                }
                OrderDetails(sale, itemDetailsList)
            }
            .sortedBy { it.sale.orderNumber }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val popularDishes: StateFlow<List<PopularDish>> = allSales.map { list ->
        val startOfToday = getStartOfToday()

        val todaySales = list.filter { it.fulfillmentStatus != "canceled" && it.createdAt >= startOfToday }
        
        val itemCounts = mutableMapOf<String, Int>()
        
        todaySales.forEach { sale ->
            val saleItems = saleDao.getSaleItemsForSale(sale.saleId)
            saleItems.forEach { item ->
                val count = itemCounts.getOrDefault(item.itemId, 0)
                itemCounts[item.itemId] = count + item.quantity.toInt()
            }
        }

        val filteredDishes = mutableListOf<PopularDish>()
        itemCounts.forEach { (itemId, count) ->
            val menuItem = menuItemDao.getMenuItemByFirebaseId(itemId)
            // Only include Bento Bowls and Donburi Bowls
            if (menuItem != null && (menuItem.category == "Bento Bowls" || menuItem.category == "Donburi Bowls")) {
                filteredDishes.add(PopularDish(menuItem.name, count))
            }
        }

        filteredDishes
            .sortedByDescending { it.totalOrders }
            .take(5)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    suspend fun verifyManagerPassword(password: String): Boolean {
        val allStaff = userDao.getAllStaff().first()
        val managersAndAdmins = allStaff.filter { 
            it.role.lowercase() == "manager" || it.role.lowercase() == "admin" 
        }
        
        return managersAndAdmins.any { user ->
            PasswordHasher.checkPassword(password, user.passwordHash)
        }
    }

    fun completeOrder(saleId: String, paymentMethod: String? = null) {
        viewModelScope.launch {
            val sale = saleDao.getSaleById(saleId) ?: return@launch
            val now = System.currentTimeMillis()
            val updatedSale = sale.copy(
                fulfillmentStatus = "completed",
                status = "paid",
                paymentMethod = paymentMethod ?: sale.paymentMethod,
                finishedAt = now,
                lastUpdated = now,
                lastSynced = null
            )
            
            appDatabase.withTransaction {
                saleDao.updateSale(updatedSale)
                
                auditLogDao.insertOrUpdate(AuditLogEntity(
                    logId = FirebaseUUIDGenerator.generateFirestoreId(),
                    userId = sale.userId, // Assuming the original user who created the order or current user
                    action = "COMPLETE_ORDER",
                    description = "Completed order #${sale.orderNumber}",
                    relatedTable = "sales",
                    relatedId = saleId,
                    lastUpdated = now
                ))
            }
        }
    }

    fun cancelOrder(saleId: String, reason: String, hasBeenPrepared: Boolean) {
        viewModelScope.launch {
            val sale = saleDao.getSaleById(saleId) ?: return@launch
            val now = System.currentTimeMillis()

            appDatabase.withTransaction {
                saleDao.updateSale(sale.copy(
                    fulfillmentStatus = "canceled",
                    status = "voided",
                    cancelReason = reason,
                    finishedAt = now,
                    lastUpdated = now,
                    lastSynced = null
                ))

                // Revert stock if NOT prepared (if prepared, it's considered waste, and we don't restore stock)
                if (!hasBeenPrepared) {
                    val saleItems = saleDao.getSaleItemsForSale(saleId)
                    val allRecipes = menuRecipeDao.getAllRecipes().first()
                        .distinctBy { "${it.itemId}_${it.ingredientId}" }

                    saleItems.forEach { item ->
                        val menuItem = menuItemDao.getMenuItemByFirebaseId(item.itemId)
                        val itemName = menuItem?.name ?: item.itemId
                        
                        val itemRecipes = allRecipes.filter { it.itemId == item.itemId }
                        itemRecipes.forEach { recipe ->
                            val totalRestore = recipe.quantityRequired * item.quantity
                            ingredientDao.updateStock(recipe.ingredientId, totalRestore, now)

                            val movementId = FirebaseUUIDGenerator.generateFirestoreId()
                            val movement = InventoryMovementEntity(
                                movementId = movementId,
                                ingredientId = recipe.ingredientId,
                                movementType = "restock",
                                quantity = totalRestore,
                                referenceId = saleId,
                                reason = "Order Cancelled (Not Prepared): $itemName",
                                createdAt = now,
                                lastUpdated = now
                            )
                            inventoryMovementDao.insertOrUpdate(movement)
                        }

                        // Revert customizations/extras
                        val customizations = saleDao.getCustomizationsForSaleItem(item.saleItemId)
                        customizations.forEach { cust ->
                            if (cust.action == "extra") {
                                val extraRecipes = allRecipes.filter { it.itemId == cust.ingredientId }
                                if (extraRecipes.isNotEmpty()) {
                                    extraRecipes.forEach { recipe ->
                                        val totalRestore = (recipe.quantityRequired * cust.quantity) * item.quantity
                                        ingredientDao.updateStock(recipe.ingredientId, totalRestore, now)
                                        
                                        inventoryMovementDao.insertOrUpdate(InventoryMovementEntity(
                                            movementId = FirebaseUUIDGenerator.generateFirestoreId(),
                                            ingredientId = recipe.ingredientId,
                                            movementType = "restock",
                                            quantity = totalRestore,
                                            referenceId = saleId,
                                            reason = "Extra Cancelled (Not Prepared): ${cust.description}",
                                            createdAt = now,
                                            lastUpdated = now
                                        ))
                                    }
                                } else {
                                    val totalRestore = cust.quantity * item.quantity
                                    ingredientDao.updateStock(cust.ingredientId, totalRestore, now)
                                    
                                    inventoryMovementDao.insertOrUpdate(InventoryMovementEntity(
                                        movementId = FirebaseUUIDGenerator.generateFirestoreId(),
                                        ingredientId = cust.ingredientId,
                                        movementType = "restock",
                                        quantity = totalRestore,
                                        referenceId = saleId,
                                        reason = "Extra Ingredient Cancelled (Not Prepared): ${cust.description}",
                                        createdAt = now,
                                        lastUpdated = now
                                    ))
                                }
                            }
                        }
                    }
                }
                
                auditLogDao.insertOrUpdate(AuditLogEntity(
                    logId = FirebaseUUIDGenerator.generateFirestoreId(),
                    userId = sale.userId,
                    action = "CANCEL_ORDER",
                    description = "Cancelled order #${sale.orderNumber}. Reason: $reason",
                    relatedTable = "sales",
                    relatedId = saleId,
                    lastUpdated = now
                ))
            }
        }
    }
}
