package com.rakkibento.pos.ui.sales

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.*
import com.rakkibento.pos.data.local.entities.*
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

data class HourlySales(val hour: Int, val amount: Double)
data class SpeedOfService(val hour: Int, val avgMinutes: Double)
data class PaymentMethodStats(val method: String, val count: Int, val amount: Double)
data class OrderSourceStats(val source: String, val count: Int, val totalAmount: Double)
data class PopularItem(val name: String, val count: Int)
data class PopularSauce(val name: String, val count: Int)
data class ItemSoldDetail(val itemName: String, val category: String, val quantitySold: Int, val totalRevenue: Double)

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
    val itemsSoldDetails: List<ItemSoldDetail> = emptyList(),
    val categoryFilter: String? = null,
    val availableCategories: List<String> = emptyList()
)

class SalesViewModel(
    application: Application,
    private val saleDao: SaleDao,
    private val saleItemDao: SaleItemDao,
    private val saleItemCustomizationDao: SaleItemCustomizationDao,
    private val menuItemDao: MenuItemDao,
    private val ingredientDao: IngredientDao,
    private val sharedPrefs: SharedPreferences
): AndroidViewModel(application) {

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _selectedSummaryType = MutableStateFlow(SalesSummaryType.TOTAL_SALES)
    val selectedSummaryType: StateFlow<SalesSummaryType> = _selectedSummaryType.asStateFlow()

    private val _categoryFilter = MutableStateFlow<String?>(null)

    fun isNetworkAvailable(): Boolean {
        val connectivityManager = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private val _isDriveConnected = MutableStateFlow(sharedPrefs.getBoolean("google_drive_connected", false))
    val isDriveConnected: StateFlow<Boolean> = _isDriveConnected.asStateFlow()

    private val _printerAddress = MutableStateFlow(sharedPrefs.getString("printer_address", null))
    val printerAddress: StateFlow<String?> = _printerAddress.asStateFlow()

    private val preferenceChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        when (key) {
            "google_drive_connected" -> _isDriveConnected.value = prefs.getBoolean(key, false)
            "printer_address" -> _printerAddress.value = prefs.getString(key, null)
        }
    }

    init {
        sharedPrefs.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    override fun onCleared() {
        super.onCleared()
        sharedPrefs.unregisterOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<SalesUiState> = combine(
        _selectedDate,
        _selectedSummaryType,
        _categoryFilter
    ) { date, summaryType, categoryFilter ->
        Triple(date, summaryType, categoryFilter)
    }.flatMapLatest { (date, summaryType, categoryFilter) ->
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
            val menuMap = allMenuItems.associateBy { it.firebaseId }
            val ingredientMap = allIngredients.associateBy { it.firebaseId }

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
                OrderSourceStats("Dine in", dineInSales.size, dineInSales.sumOf { it.totalAmount }),
                OrderSourceStats("Take out", takeOutSales.size, takeOutSales.sumOf { it.totalAmount })
            )


            val saleItemQtyMap = allSaleItems.associate { it.saleItemId to it.quantity.toInt() }
            val popularItems = allSaleItems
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
                .take(5).toList()

            val popularSauces = allCustomizations
                .asSequence()
                .filter { it.action.lowercase() == "sauce" }
                .mapNotNull { cust ->
                    val qty = saleItemQtyMap[cust.saleItemId] ?: 0
                    val sauceName = menuMap[cust.ingredientId]?.name
                        ?: ingredientMap[cust.ingredientId]?.name
                        ?: cust.description
                    if (qty > 0 && sauceName != null) sauceName to qty else null
                }
                .groupBy { it.first }
                .map { (name, pairs) -> PopularSauce(name, pairs.sumOf { it.second }) }
                .sortedByDescending { it.count }
                .take(5).toList()


            var itemsSoldDetails = emptyList<ItemSoldDetail>()
            var availableCategories = emptyList<String>()

            // Items Sold Details
            if (summaryType == SalesSummaryType.ITEMS_SOLD) {
                val detailMap = mutableMapOf<Pair<String, String>, Pair<Int, Double>>()

                fun addToDetail(name: String, category: String, qty: Int, revenue: Double) {
                    val normalizedCategory = when (category.trim().lowercase()) {
                        "sauce", "sauces" -> "Sauce"
                        "extra", "extras" -> "Extra"
                        "drinks", "drink" -> "Drinks"
                        "bento bowls", "bento bowl" -> "Bento Bowls"
                        "donburi bowls", "donburi bowl" -> "Donburi Bowls"
                        "ala carte" -> "Ala Carte"
                        else -> category.trim()
                    }
                    val key = Pair(name, normalizedCategory)
                    val current = detailMap.getOrDefault(key, Pair(0, 0.0))
                    detailMap[key] = Pair(current.first + qty, current.second + revenue)
                }

                allSaleItems.forEach { saleItem ->
                    val menuItem = menuMap[saleItem.itemId] ?: return@forEach
                    val itemCustomizations = allCustomizations.filter { it.saleItemId == saleItem.saleItemId }
                    
                    val riceCust = itemCustomizations.find { it.action == "rice" }
                    val isAlaCarte = riceCust?.description?.contains("Ala Carte", ignoreCase = true) == true
                    
                    val mainQty = saleItem.quantity.toInt()
                    
                    // FIX: Use historical subtotal from saleItem instead of current menuItem.price
                    // Item revenue breakdown:
                    // saleItem.subtotal contains (Base Price + Customizations) * Qty
                    // We extract customization revenue to show them separately and get the historical base revenue.
                    
                    val customizationsRevenue = itemCustomizations.sumOf { it.priceChange * it.quantity } * mainQty
                    val baseRevenue = saleItem.subtotal - customizationsRevenue
                    
                    val finalCategory = if (isAlaCarte) "Ala Carte" else (menuItem.category ?: "Unknown")
                    
                    addToDetail(menuItem.name, finalCategory, mainQty, baseRevenue)

                    if (riceCust != null && !isAlaCarte && riceCust.priceChange != 0.0) {
                        addToDetail(riceCust.description ?: "Rice Adjustment", "Extra", mainQty, riceCust.priceChange * mainQty)
                    }

                    itemCustomizations.forEach { cust ->
                        when (cust.action.lowercase()) {
                            "extra" -> {
                                val extraName = cust.description ?: "Extra"
                                addToDetail(extraName, "Extra", cust.quantity.toInt() * mainQty, cust.priceChange * cust.quantity * mainQty)
                            }
                            "sauce" -> {
                                val sauceName = cust.description ?: menuMap[cust.ingredientId]?.name ?: "Sauce"
                                addToDetail(sauceName, "Sauce", mainQty, cust.priceChange * mainQty)
                            }
                        }
                    }
                }

                val allDetails = detailMap.map { (key, value) ->
                    ItemSoldDetail(
                        itemName = key.first,
                        category = key.second,
                        quantitySold = value.first,
                        totalRevenue = value.second
                    )
                }
                
                availableCategories = allDetails.map { it.category }.distinct().sorted()

                itemsSoldDetails = allDetails
                    .filter { categoryFilter == null || it.category == categoryFilter }
                    .sortedWith(
                        compareBy<ItemSoldDetail> { detail ->
                            when(detail.category) {
                                "Ala Carte" -> 1
                                "Bento Bowls" -> 2
                                "Donburi Bowls" -> 3
                                "Extra" -> 4
                                "Drinks" -> 5
                                "Sauce" -> 6
                                else -> 7
                            }
                        }.thenByDescending { it.quantitySold }
                    )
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
                itemsSoldDetails = itemsSoldDetails,
                categoryFilter = categoryFilter,
                availableCategories = availableCategories
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SalesUiState()
    )

    fun selectDate(date: LocalDate) { _selectedDate.value = date }
    fun selectSummaryType(type: SalesSummaryType) { _selectedSummaryType.value = type; _categoryFilter.value = null}// Reset filter when switching tabs
    fun setCategoryFilter(category: String?) { _categoryFilter.value = category }
    fun resetSelection() { _selectedSummaryType.value = SalesSummaryType.TOTAL_SALES; _categoryFilter.value = null}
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
