package com.rakkibento.pos.ui.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.rakkibento.pos.data.local.AppDatabase
import com.rakkibento.pos.data.local.dao.*
import com.rakkibento.pos.data.local.entities.*
import com.rakkibento.pos.utils.FirebaseUUIDGenerator
import com.rakkibento.pos.utils.PasswordHasher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class CustomizationDetails(
    val entity: SaleItemCustomizationEntity,
    val ingredient: IngredientEntity?,
    val menuItem: MenuItemEntity? = null
)

data class OrderItemDetails(
    val item: SaleItemEntity,
    val menuItem: MenuItemEntity?,
    val customizations: List<CustomizationDetails>
)

data class OrderDetails(
    val sale: SaleEntity,
    val items: List<OrderItemDetails>
)

data class OrderUiState(
    val orders: List<OrderDetails> = emptyList(),
    val isLoading: Boolean = false,
    val filterStatus: String = "All", // "All", "preparing", "completed", "canceled"
    val managerPin: String? = null
)

class OrderViewModel(
    private val appDatabase: AppDatabase,
    private val saleDao: SaleDao,
    private val saleItemDao: SaleItemDao,
    private val saleItemCustomizationDao: SaleItemCustomizationDao,
    private val menuItemDao: MenuItemDao,
    private val ingredientDao: IngredientDao,
    private val menuRecipeDao: MenuRecipeDao,
    private val inventoryMovementDao: InventoryMovementDao,
    private val auditLogDao: AuditLogDao,
    private val userDao: UserDao,
    private val settingDao: SettingDao
) : ViewModel() {

    val statuses = listOf("All", "preparing", "completed", "canceled")

    private val _filterStatus = MutableStateFlow("All")
    val filterStatus: StateFlow<String> = _filterStatus.asStateFlow()

    val managerPin: StateFlow<String?> = settingDao.observeSetting("manager_pin")
        .map { it?.value }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    val uiState: StateFlow<OrderUiState> = combine(
        saleDao.getAllSales(),
        _filterStatus,
        managerPin
    ) { allSales, filter, pin ->
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val startOfToday = calendar.timeInMillis

        val todaySales = allSales.filter { it.createdAt >= startOfToday }

        val dbFilter = if (filter == "preparing") "processing" else filter
        val filteredSales = if (filter == "All") {
            todaySales
        } else {
            todaySales.filter { it.fulfillmentStatus == dbFilter }
        }

        val details = filteredSales.map { sale ->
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
        OrderUiState(orders = details, filterStatus = filter, managerPin = pin)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OrderUiState(isLoading = true)
    )

    fun setFilterStatus(status: String) {
        _filterStatus.value = status
    }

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
                    userId = sale.userId,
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

                            inventoryMovementDao.insertOrUpdate(InventoryMovementEntity(
                                movementId = FirebaseUUIDGenerator.generateFirestoreId(),
                                ingredientId = recipe.ingredientId,
                                movementType = "restock",
                                quantity = totalRestore,
                                referenceId = saleId,
                                reason = "Order Cancelled (Not Prepared): $itemName",
                                createdAt = now,
                                lastUpdated = now
                            ))
                        }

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
