package com.rakkibento.pos.ui.orders

import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.rakkibento.pos.data.local.AppDatabase
import com.rakkibento.pos.data.local.dao.*
import com.rakkibento.pos.data.local.entities.*
import com.rakkibento.pos.utils.FirebaseUUIDGenerator
import com.rakkibento.pos.utils.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    val managerPin: String? = null,
    val selectedDate: Long = System.currentTimeMillis()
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
    private val settingDao: SettingDao,
    private val sharedPrefs: SharedPreferences
) : ViewModel() {

    val statuses = listOf("All", "preparing", "completed", "canceled", "voided")

    private val _filterStatus = MutableStateFlow("All")
    val filterStatus: StateFlow<String> = _filterStatus.asStateFlow()

    private val _selectedDate = MutableStateFlow(System.currentTimeMillis())
    val selectedDate: StateFlow<Long> = _selectedDate.asStateFlow()

    private val _managerPin = MutableStateFlow(sharedPrefs.getString("manager_pin", null))
    val managerPin: StateFlow<String?> = _managerPin.asStateFlow()

    private val preferenceChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        if (key == "manager_pin") {
            _managerPin.value = prefs.getString(key, null)
        }
    }

    init {
        sharedPrefs.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    override fun onCleared() {
        super.onCleared()
        sharedPrefs.unregisterOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    val uiState: StateFlow<OrderUiState> = combine(
        saleDao.getAllSales(),
        _filterStatus,
        _managerPin,
        _selectedDate
    ) { allSales, filter, pin, dateMillis ->
        val startOfSelectedDay = withContext(Dispatchers.Default) {
            Calendar.getInstance().apply {
                timeInMillis = dateMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        val endOfSelectedDay = withContext(Dispatchers.Default) {
            Calendar.getInstance().apply {
                timeInMillis = dateMillis
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
        }

        val dbFilter = if (filter == "preparing") "processing" else filter
        
        val filteredSales = allSales.filter { 
            it.createdAt in startOfSelectedDay..endOfSelectedDay && (filter == "All" || it.fulfillmentStatus == dbFilter)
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
        OrderUiState(orders = details, filterStatus = filter, managerPin = pin, selectedDate = dateMillis)
    }
    .flowOn(Dispatchers.Default)
    .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OrderUiState(isLoading = true)
    )

    fun setFilterStatus(status: String) {
        _filterStatus.value = status
    }

    fun setSelectedDate(dateMillis: Long) {
        _selectedDate.value = dateMillis
    }

    suspend fun verifyManagerPassword(password: String): Boolean = withContext(Dispatchers.Default) {
        val allStaff = userDao.getAllStaff().first()
        val managersAndAdmins = allStaff.filter { 
            it.role.lowercase() == "manager" || it.role.lowercase() == "admin" 
        }
        
        managersAndAdmins.any { user ->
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

                // Find existing sale movements to update them
                val saleMovements = inventoryMovementDao.getMovementsByReferenceAndType(saleId, "sale")

                if (!hasBeenPrepared) {
                    // Update movements from 'sale' to 'VOID_RESTOCK' and restore stock
                    saleMovements.forEach { movement ->
                        // Add stock back (quantity in 'sale' is negative, so we subtract it to add back positive)
                        ingredientDao.updateStock(movement.ingredientId, -movement.quantity, now)

                        inventoryMovementDao.insertOrUpdate(movement.copy(
                            movementId = FirebaseUUIDGenerator.generateFirestoreId(), // Create new movement record for traceability
                            movementType = "VOID_RESTOCK",
                            quantity = -movement.quantity, // Positive amount to add back
                            reason = "RESTORED: Order #${sale.orderNumber} cancelled (Not Prepared). Reason: $reason",
                            lastUpdated = now,
                            lastSynced = null
                        ))
                    }
                } else {
                    // Update movements from 'sale' to 'WASTE'
                    saleMovements.forEach { movement ->
                        inventoryMovementDao.insertOrUpdate(movement.copy(
                            movementId = FirebaseUUIDGenerator.generateFirestoreId(),
                            movementType = "WASTE",
                            quantity = movement.quantity, // Keep it negative as it remains a deduction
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

    fun voidOrder(saleId: String, reason: String, hasBeenPrepared: Boolean) {
        viewModelScope.launch {
            val sale = saleDao.getSaleById(saleId) ?: return@launch
            val now = System.currentTimeMillis()

            appDatabase.withTransaction {
                saleDao.updateSale(sale.copy(
                    fulfillmentStatus = "voided",
                    status = "voided",
                    cancelReason = reason,
                    finishedAt = now,
                    lastUpdated = now,
                    lastSynced = null
                ))

                val saleMovements = inventoryMovementDao.getMovementsByReferenceAndType(saleId, "sale")

                if (!hasBeenPrepared) {
                    saleMovements.forEach { movement ->
                        ingredientDao.updateStock(movement.ingredientId, -movement.quantity, now)
                        inventoryMovementDao.insertOrUpdate(movement.copy(
                            movementId = FirebaseUUIDGenerator.generateFirestoreId(),
                            movementType = "VOID_RESTOCK",
                            quantity = -movement.quantity,
                            reason = "RESTORED: Order #${sale.orderNumber} voided (Not Prepared/Served). Reason: $reason",
                            lastUpdated = now,
                            lastSynced = null
                        ))
                    }
                } else {
                    saleMovements.forEach { movement ->
                        inventoryMovementDao.insertOrUpdate(movement.copy(
                            movementId = FirebaseUUIDGenerator.generateFirestoreId(),
                            movementType = "WASTE",
                            quantity = movement.quantity,
                            reason = "WASTE: Order #${sale.orderNumber} voided (Already Prepared/Served). Reason: $reason",
                            lastUpdated = now,
                            lastSynced = null
                        ))
                    }
                }
                
                auditLogDao.insertOrUpdate(AuditLogEntity(
                    logId = FirebaseUUIDGenerator.generateFirestoreId(),
                    userId = sale.userId,
                    action = "VOID_ORDER",
                    description = "Voided completed order #${sale.orderNumber}. Reason: $reason. Prepared/Served: $hasBeenPrepared",
                    relatedTable = "sales",
                    relatedId = saleId,
                    lastUpdated = now
                ))
            }
        }
    }
}
