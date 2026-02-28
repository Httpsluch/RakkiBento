package com.rakkibento.pos.ui.sales

import androidx.lifecycle.ViewModel
import com.rakkibento.pos.data.local.dao.SaleDao
import com.rakkibento.pos.data.local.dao.SaleItemCustomizationDao
import com.rakkibento.pos.data.local.dao.SaleItemDao

class SalesViewModel(
    private val saleDao: SaleDao,
    private val saleItemDao: SaleItemDao,
    private val saleItemCustomizationDao: SaleItemCustomizationDao
): ViewModel() {

}