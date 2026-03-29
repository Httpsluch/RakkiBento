package com.rakkibento.pos.ui.sales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.IngredientDao
import com.rakkibento.pos.data.local.dao.MenuItemDao
import com.rakkibento.pos.data.local.dao.SaleDao
import com.rakkibento.pos.data.local.dao.SaleItemCustomizationDao
import com.rakkibento.pos.data.local.dao.SaleItemDao
import com.rakkibento.pos.data.local.entities.IngredientEntity
import com.rakkibento.pos.data.local.entities.MenuItemEntity
import com.rakkibento.pos.data.local.entities.SaleEntity
import com.rakkibento.pos.data.local.entities.SaleItemCustomizationEntity
import com.rakkibento.pos.data.local.entities.SaleItemEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class SalesSummaryType {
    TOTAL_SALES, TOTAL_ORDERS, ITEMS_SOLD
}

data class HourlySales(
    val hour: Int,
    val amount: Double
)

data class SpeedOfService(
    val hour: Int,
    val avgMinutes: Double
)

data class PaymentMethodStats(
    val method: String,
    val count: Int,
    val amount: Double
)

data class OrderSourceStats(
    val source: String,
    val count: Int,
    val avgOrderValue: Double
)

data class PopularItem(
    val name: String,
    val count: Int
)

data class PopularSauce(
    val name: String,
    val count: Int
)

data class ItemSoldDetail(
    val itemName: String,
    val category: String,
    val quantitySold: Int,
    val totalRevenue: Double
)

data class SalesUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val selectedSummaryType: SalesSummaryType = SalesSummaryType.TOTAL_SALES,
    val sales: List<SaleEntity> = emptyList(),
    val totalSalesAmount: Double = 0.0,
    val totalItemsSold: Double = 0.0,
    val totalOrdersCount: Int = 0,
    val hourlySales: List<HourlySales> = emptyList(),
    val speedOfService: List<SpeedOfService> = emptyList(),
    val paymentMethodStats: List<PaymentMethodStats> = emptyList(),
    val orderSourceStats: List<OrderSourceStats> = emptyList(),
    val popularItems: List<PopularItem> = emptyList(),
    val popularSauces: List<PopularSauce> = emptyList(),
    val itemsSoldDetails: List<ItemSoldDetail> = emptyList()
)

class SalesViewModel(
    private val saleDao: SaleDao,
    private val saleItemDao: SaleItemDao,
    private val saleItemCustomizationDao: SaleItemCustomizationDao,
    private val menuItemDao: MenuItemDao,
    private val ingredientDao: IngredientDao
): ViewModel() {

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _selectedSummaryType = MutableStateFlow(SalesSummaryType.TOTAL_SALES)
    val selectedSummaryType: StateFlow<SalesSummaryType> = _selectedSummaryType.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<SalesUiState> = combine(
        _selectedDate,
        _selectedSummaryType
    ) { date, summaryType ->
        date to summaryType
    }.flatMapLatest { (date, summaryType) ->
        val startOfDay = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endOfDay = date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1

        val salesFlow = saleDao.getSalesForDay(startOfDay, endOfDay)
        val amountFlow = saleDao.getTotalSalesAmountForDay(startOfDay, endOfDay)
        val itemsSoldFlow = saleDao.getTotalItemsSoldForDay(startOfDay, endOfDay)
        val menuFlow = menuItemDao.getAllMenuItems()
        val saleItemsFlow = saleItemDao.getCompletedSaleItemsForDayFlow(startOfDay, endOfDay)
        val customizationsFlow = saleItemCustomizationDao.getCompletedCustomizationsForDayFlow(startOfDay, endOfDay)
        val ingredientsFlow = ingredientDao.getAllIngredientsFlow()

        combine(
            salesFlow,
            amountFlow,
            itemsSoldFlow,
            menuFlow,
            saleItemsFlow,
            customizationsFlow,
            ingredientsFlow
        ) { args: Array<Any?> ->
            val sales = args[0] as List<SaleEntity>
            val totalAmount = args[1] as Double?
            val totalItemsSold = args[2] as Double?
            val allMenuItems = args[3] as List<MenuItemEntity>
            val allSaleItems = args[4] as List<SaleItemEntity>
            val allCustomizations = args[5] as List<SaleItemCustomizationEntity>
            val allIngredients = args[6] as List<IngredientEntity>
            
            val completedSales = sales.filter { it.fulfillmentStatus.lowercase() == "completed" }

            // 1. Hourly Sales (8 AM to 5 PM)
            val hourlyMap = mutableMapOf<Int, Double>()
            for (hour in 8..17) hourlyMap[hour] = 0.0
            completedSales.forEach { sale ->
                val hour = LocalDateTime.ofInstant(Instant.ofEpochMilli(sale.createdAt), ZoneId.systemDefault()).hour
                if (hour in 8..17) {
                    hourlyMap[hour] = (hourlyMap[hour] ?: 0.0) + sale.totalAmount
                }
            }
            val hourlySalesList = hourlyMap.map { HourlySales(it.key, it.value) }.sortedBy { it.hour }

            // 2. Speed of Service
            val sosMap = mutableMapOf<Int, MutableList<Long>>()
            for (hour in 8..17) sosMap[hour] = mutableListOf()
            completedSales.forEach { sale ->
                if (sale.finishedAt != null) {
                    val createTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(sale.createdAt), ZoneId.systemDefault())
                    val hour = createTime.hour
                    if (hour in 8..17) {
                        val duration = ChronoUnit.MINUTES.between(
                            Instant.ofEpochMilli(sale.createdAt),
                            Instant.ofEpochMilli(sale.finishedAt)
                        )
                        sosMap[hour]?.add(duration)
                    }
                }
            }
            val speedOfServiceList = sosMap.map { (hour, durations) ->
                SpeedOfService(hour, if (durations.isEmpty()) 0.0 else durations.average())
            }.sortedBy { it.hour }

            // 3. Payment Method Stats
            val cashSales = completedSales.filter { it.paymentMethod.lowercase() == "cash" }
            val eWalletSales = completedSales.filter { it.paymentMethod.lowercase() in listOf("e_wallet", "e-wallet") }
            val paymentStats = listOf(
                PaymentMethodStats("Cash", cashSales.size, cashSales.sumOf { it.totalAmount }),
                PaymentMethodStats("E-Wallet", eWalletSales.size, eWalletSales.sumOf { it.totalAmount })
            )

            // 4. Order Source Stats
            val dineInSales = completedSales.filter { it.serviceType.lowercase() == "dine_in" || it.serviceType.lowercase() == "dine in" }
            val takeOutSales = completedSales.filter { it.serviceType.lowercase() == "take_out" || it.serviceType.lowercase() == "take out" }
            
            val orderSourceStats = listOf(
                OrderSourceStats("Dine in", dineInSales.size, if (dineInSales.isEmpty()) 0.0 else dineInSales.averageOf { it.totalAmount }),
                OrderSourceStats("Take out", takeOutSales.size, if (takeOutSales.isEmpty()) 0.0 else takeOutSales.averageOf { it.totalAmount })
            )

            // Items Sold specific logic
            var popularItems = emptyList<PopularItem>()
            var popularSauces = emptyList<PopularSauce>()
            var itemsSoldDetails = emptyList<ItemSoldDetail>()

            if (summaryType == SalesSummaryType.ITEMS_SOLD) {
                val menuMap = allMenuItems.associateBy { it.firebaseId }
                val ingredientMap = allIngredients.associateBy { it.firebaseId }
                
                // Popular Dishes (Bento Bowl and Donburi Bowl only)
                popularItems = allSaleItems
                    .asSequence()
                    .mapNotNull { item ->
                        val menu = menuMap[item.itemId]
                        val category = menu?.category?.trim()?.lowercase() ?: ""
                        if (menu != null && (category.startsWith("bento") || category.startsWith("donburi"))) {
                            menu.name to item.quantity.toInt()
                        } else null
                    }
                    .groupBy { it.first }
                    .map { (name, pairs) -> PopularItem(name, pairs.sumOf { it.second }) }
                    .sortedByDescending { it.count }
                    .take(5)
                    .toList()

                // Popular Sauces
                val saleItemQtyMap = allSaleItems.associate { it.saleItemId to it.quantity.toInt() }
                popularSauces = allCustomizations
                    .asSequence()
                    .filter { it.action.lowercase() == "sauce" }
                    .mapNotNull { cust ->
                        val qty = saleItemQtyMap[cust.saleItemId] ?: 0
                        // Lookup sauce name: check menuMap first (since sauces are menu items), then ingredientMap, then description
                        val sauceName = menuMap[cust.ingredientId]?.name
                            ?: ingredientMap[cust.ingredientId]?.name
                            ?: cust.description
                        if (qty > 0 && sauceName != null) sauceName to qty else null
                    }
                    .groupBy { it.first }
                    .map { (name, pairs) -> PopularSauce(name, pairs.sumOf { it.second }) }
                    .sortedByDescending { it.count }
                    .take(5)
                    .toList()

                // Items Sold Details
                itemsSoldDetails = allSaleItems
                    .mapNotNull { item ->
                        val menu = menuMap[item.itemId]
                        if (menu != null) {
                            ItemSoldDetail(
                                itemName = menu.name,
                                category = menu.category ?: "Unknown",
                                quantitySold = item.quantity.toInt(),
                                totalRevenue = item.subtotal
                            )
                        } else null
                    }
                    .groupBy { it.itemName }
                    .map { (name, details) ->
                        ItemSoldDetail(
                            itemName = name,
                            category = details.first().category,
                            quantitySold = details.sumOf { it.quantitySold },
                            totalRevenue = details.sumOf { it.totalRevenue }
                        )
                    }
                    .sortedByDescending { it.quantitySold }
            }

            SalesUiState(
                selectedDate = date,
                selectedSummaryType = summaryType,
                sales = sales,
                totalSalesAmount = totalAmount ?: 0.0,
                totalItemsSold = totalItemsSold ?: 0.0,
                totalOrdersCount = completedSales.size,
                hourlySales = hourlySalesList,
                speedOfService = speedOfServiceList,
                paymentMethodStats = paymentStats,
                orderSourceStats = orderSourceStats,
                popularItems = popularItems,
                popularSauces = popularSauces,
                itemsSoldDetails = itemsSoldDetails
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SalesUiState()
    )

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
    }

    fun selectSummaryType(type: SalesSummaryType) {
        _selectedSummaryType.value = type
    }

    fun resetSelection() {
        _selectedSummaryType.value = SalesSummaryType.TOTAL_SALES
    }
}

private fun <T> Iterable<T>.averageOf(selector: (T) -> Double): Double {
    var sum = 0.0
    var count = 0
    for (element in this) {
        sum += selector(element)
        count++
    }
    return if (count == 0) 0.0 else sum / count
}
