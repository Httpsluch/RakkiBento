package com.rakkibento.pos.ui.orders

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.rakkibento.pos.data.local.dao.SaleDao
import com.rakkibento.pos.data.local.dao.SaleItemCustomizationDao
import com.rakkibento.pos.data.local.dao.SaleItemDao

class OrderViewModel (
    private val saleDao: SaleDao,
    private val saleItemDao: SaleItemDao,
    private val saleItemCustomizationDao: SaleItemCustomizationDao
): ViewModel() {
    var selectedStatus by mutableStateOf("All")
    val statuses = listOf("All", "Pending", "Completed", "Cancelled")
}