package com.rakkibento.pos.ui.sales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.SaleDao
import com.rakkibento.pos.data.local.dao.SaleItemCustomizationDao
import com.rakkibento.pos.data.local.dao.SaleItemDao
import com.rakkibento.pos.data.local.entities.SaleEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

enum class SalesSummaryType {
    TOTAL_SALES, TOTAL_ORDERS, ITEMS_SOLD
}

data class HourlySales(
    val hour: Int,
    val amount: Double
)

data class PaymentMethodStats(
    val method: String,
    val count: Int,
    val amount: Double
)

data class SalesUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val selectedSummaryType: SalesSummaryType = SalesSummaryType.TOTAL_SALES,
    val sales: List<SaleEntity> = emptyList(),
    val totalSalesAmount: Double = 0.0,
    val totalItemsSold: Double = 0.0,
    val totalOrdersCount: Int = 0,
    val hourlySales: List<HourlySales> = emptyList(),
    val paymentMethodStats: List<PaymentMethodStats> = emptyList()
)

class SalesViewModel(
    private val saleDao: SaleDao,
    private val saleItemDao: SaleItemDao,
    private val saleItemCustomizationDao: SaleItemCustomizationDao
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

        combine(
            saleDao.getSalesForDay(startOfDay, endOfDay),
            saleDao.getTotalSalesAmountForDay(startOfDay, endOfDay),
            saleDao.getTotalItemsSoldForDay(startOfDay, endOfDay)
        ) { sales, totalAmount, itemsSold ->
            
            // Correctly filter for completed orders using fulfillmentStatus
            val completedSales = sales.filter { it.fulfillmentStatus.lowercase() == "completed" }

            // Calculate Hourly Sales (8 AM to 5 PM) - only for completed sales
            val hourlyMap = mutableMapOf<Int, Double>()
            for (hour in 8..17) {
                hourlyMap[hour] = 0.0
            }
            
            completedSales.forEach { sale ->
                val hour = LocalDateTime.ofInstant(Instant.ofEpochMilli(sale.createdAt), ZoneId.systemDefault()).hour
                if (hour in 8..17) {
                    hourlyMap[hour] = (hourlyMap[hour] ?: 0.0) + sale.totalAmount
                }
            }
            val hourlySalesList = hourlyMap.map { HourlySales(it.key, it.value) }.sortedBy { it.hour }

            // Calculate Payment Method Stats (always show Cash and E-Wallet)
            val cashSales = completedSales.filter { it.paymentMethod.lowercase() == "cash" }
            val eWalletSales = completedSales.filter { it.paymentMethod.lowercase() in listOf("e_wallet", "e-wallet") }
            
            val paymentStats = listOf(
                PaymentMethodStats("Cash", cashSales.size, cashSales.sumOf { it.totalAmount }),
                PaymentMethodStats("E-Wallet", eWalletSales.size, eWalletSales.sumOf { it.totalAmount })
            )

            SalesUiState(
                selectedDate = date,
                selectedSummaryType = summaryType,
                sales = sales,
                totalSalesAmount = totalAmount ?: 0.0,
                totalItemsSold = itemsSold ?: 0.0,
                totalOrdersCount = completedSales.size, // Updated: Show only completed orders in the count
                hourlySales = hourlySalesList,
                paymentMethodStats = paymentStats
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
        _selectedDate.value = LocalDate.now()
    }
}
