package com.rakkibento.pos.ui.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.SaleDao
import com.rakkibento.pos.data.local.dao.SaleItemCustomizationDao
import com.rakkibento.pos.data.local.dao.SaleItemDao
import com.rakkibento.pos.data.local.dao.MenuItemDao
import com.rakkibento.pos.data.local.dao.IngredientDao
import com.rakkibento.pos.data.local.entities.SaleEntity
import com.rakkibento.pos.data.local.entities.SaleItemCustomizationEntity
import com.rakkibento.pos.data.local.entities.SaleItemEntity
import com.rakkibento.pos.data.local.entities.MenuItemEntity
import com.rakkibento.pos.data.local.entities.IngredientEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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
    val filterStatus: String = "All" // "All", "preparing", "completed", "canceled"
)

class OrderViewModel(
    private val saleDao: SaleDao,
    private val saleItemDao: SaleItemDao,
    private val saleItemCustomizationDao: SaleItemCustomizationDao,
    private val menuItemDao: MenuItemDao,
    private val ingredientDao: IngredientDao
) : ViewModel() {

    val statuses = listOf("All", "preparing", "completed", "canceled")

    private val _filterStatus = MutableStateFlow("All")
    val filterStatus: StateFlow<String> = _filterStatus.asStateFlow()

    val uiState: StateFlow<OrderUiState> = combine(
        saleDao.getAllSales(),
        _filterStatus
    ) { allSales, filter ->
        // Calculate the start of today
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val startOfToday = calendar.timeInMillis

        // Filter by date (only show today's orders)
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
        OrderUiState(orders = details, filterStatus = filter)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OrderUiState(isLoading = true)
    )

    fun setFilterStatus(status: String) {
        _filterStatus.value = status
    }

    fun completeOrder(saleId: String) {
        viewModelScope.launch {
            val sale = saleDao.getSaleById(saleId) ?: return@launch
            saleDao.updateSale(sale.copy(
                fulfillmentStatus = "completed",
                finishedAt = System.currentTimeMillis(),
                lastUpdated = System.currentTimeMillis(),
                lastSynced = null
            ))
        }
    }

    fun cancelOrder(saleId: String) {
        viewModelScope.launch {
            val sale = saleDao.getSaleById(saleId) ?: return@launch
            // Here you would also revert inventory if required
            saleDao.updateSale(sale.copy(
                fulfillmentStatus = "canceled",
                status = "voided",
                finishedAt = System.currentTimeMillis(),
                lastUpdated = System.currentTimeMillis(),
                lastSynced = null
            ))
        }
    }
}
