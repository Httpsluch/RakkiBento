package com.rakkibento.pos.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.SaleDao
import com.rakkibento.pos.data.local.dao.SaleItemDao
import com.rakkibento.pos.data.local.dao.MenuItemDao
import com.rakkibento.pos.data.local.dao.IngredientDao
import com.rakkibento.pos.ui.orders.OrderDetails
import com.rakkibento.pos.ui.orders.OrderItemDetails
import com.rakkibento.pos.ui.orders.CustomizationDetails
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class PopularDish(
    val name: String,
    val totalOrders: Int
)

class DashboardViewModel(
    private val saleDao: SaleDao,
    private val saleItemDao: SaleItemDao,
    private val menuItemDao: MenuItemDao,
    private val ingredientDao: IngredientDao
) : ViewModel() {
    private val allSales = saleDao.getAllSales()

    val preparingCount = allSales.map { list ->
        list.count { it.fulfillmentStatus == "processing" }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val completedCount = allSales.map { list ->
        list.count { it.fulfillmentStatus == "completed" }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalOrdersCount = allSales.map { list ->
        list.count { it.fulfillmentStatus != "canceled" }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val processingOrders: StateFlow<List<OrderDetails>> = allSales.map { list ->
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val startOfToday = calendar.timeInMillis

        list.filter { it.fulfillmentStatus == "processing" && it.createdAt >= startOfToday }
            .map { sale ->
                val saleItems = saleDao.getSaleItemsForSale(sale.saleId)
                val itemDetailsList = saleItems.map { item ->
                    val menuItem = menuItemDao.getMenuItemByFirebaseId(item.itemId)
                    val customizations = saleDao.getCustomizationsForSaleItem(item.saleItemId)
                    
                    val customizationDetailsList = customizations.map { cust ->
                        val ingredient = ingredientDao.getIngredientByFirebaseId(cust.ingredientId)
                        CustomizationDetails(cust, ingredient)
                    }
                    
                    OrderItemDetails(item, menuItem, customizationDetailsList)
                }
                OrderDetails(sale, itemDetailsList)
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val popularDishes: StateFlow<List<PopularDish>> = allSales.map { list ->
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val startOfToday = calendar.timeInMillis

        val todaySales = list.filter { it.fulfillmentStatus != "canceled" && it.createdAt >= startOfToday }
        
        val itemCounts = mutableMapOf<String, Int>()
        
        todaySales.forEach { sale ->
            val saleItems = saleDao.getSaleItemsForSale(sale.saleId)
            saleItems.forEach { item ->
                val count = itemCounts.getOrDefault(item.itemId, 0)
                itemCounts[item.itemId] = count + item.quantity.toInt()
            }
        }

        itemCounts.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { entry ->
                val menuItem = menuItemDao.getMenuItemByFirebaseId(entry.key)
                PopularDish(menuItem?.name ?: "Unknown", entry.value)
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun completeOrder(saleId: String) {
        viewModelScope.launch {
            val sale = saleDao.getSaleById(saleId) ?: return@launch
            saleDao.updateSale(sale.copy(fulfillmentStatus = "completed", lastSynced = null))
        }
    }

    fun cancelOrder(saleId: String) {
        viewModelScope.launch {
            val sale = saleDao.getSaleById(saleId) ?: return@launch
            saleDao.updateSale(sale.copy(fulfillmentStatus = "canceled", status = "voided", lastSynced = null))
        }
    }
}
