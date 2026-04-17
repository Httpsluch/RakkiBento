package com.rakkibento.pos.ui.dashboard

import android.content.SharedPreferences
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val settingDao: SettingDao,
    private val sharedPrefs: SharedPreferences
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

    private val _managerPin = MutableStateFlow(sharedPrefs.getString("manager_pin", null))
    val managerPin: StateFlow<String?> = _managerPin.asStateFlow()

    private val _isPrinterConfigured = MutableStateFlow(sharedPrefs.getString("printer_address", null) != null)
    val isPrinterConfigured: StateFlow<Boolean> = _isPrinterConfigured.asStateFlow()

    private val preferenceChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        when (key) {
            "manager_pin" -> _managerPin.value = prefs.getString(key, null)
            "printer_address" -> _isPrinterConfigured.value = prefs.getString(key, null) != null
        }
    }

    init {
        sharedPrefs.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    override fun onCleared() {
        super.onCleared()
        sharedPrefs.unregisterOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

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
        list.count { it.createdAt >= startOfToday }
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

                // Find existing sale movements to update them
                val saleMovements = inventoryMovementDao.getMovementsByReferenceAndType(saleId, "sale")

                if (!hasBeenPrepared) {
                    // Update movements from 'sale' to 'VOID_RESTOCK' and restore stock
                    saleMovements.forEach { movement ->
                        // Add stock back (quantity in 'sale' is negative, so we subtract it to add back positive)
                        ingredientDao.updateStock(movement.ingredientId, -movement.quantity, now)

                        inventoryMovementDao.insertOrUpdate(movement.copy(
                            movementType = "VOID_RESTOCK",
                            quantity = 0.0,
                            reason = "RESTORED: Order #${sale.orderNumber} cancelled (Not Prepared). Reason: $reason",
                            lastUpdated = now,
                            lastSynced = null
                        ))
                    }
                } else {
                    // Update movements from 'sale' to 'WASTE'
                    saleMovements.forEach { movement ->
                        inventoryMovementDao.insertOrUpdate(movement.copy(
                            movementType = "WASTE",
                            reason = "WASTE: Order #${sale.orderNumber} cancelled (Already Prepared). Reason: $reason",
                            lastUpdated = now,
                            lastSynced = null
                        ))
                    }
                }
                
                auditLogDao.insertOrUpdate(AuditLogEntity(
                    logId = FirebaseUUIDGenerator.generateFirestoreId(),
                    userId = sale.userId,
                    action = "CANCEL_ORDER",
                    description = "Cancelled order #${sale.orderNumber}. Reason: $reason. Prepared: $hasBeenPrepared",
                    relatedTable = "sales",
                    relatedId = saleId,
                    lastUpdated = now
                ))
            }
        }
    }
}
