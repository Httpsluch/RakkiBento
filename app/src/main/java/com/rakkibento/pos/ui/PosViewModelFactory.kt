package com.rakkibento.pos.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.rakkibento.pos.data.local.AppDatabase
import com.rakkibento.pos.data.sync.SyncManager
import com.rakkibento.pos.ui.add_order.AddOrderViewModel
import com.rakkibento.pos.ui.auth.LoginViewModel
import com.rakkibento.pos.ui.dashboard.DashboardViewModel
import com.rakkibento.pos.ui.edit_menu.EditMenuViewModel
import com.rakkibento.pos.ui.inventory.InventoryViewModel
import com.rakkibento.pos.ui.inventory_log.InventoryHistoryViewModel
import com.rakkibento.pos.ui.menu.MenuViewModel
import com.rakkibento.pos.ui.orders.OrderViewModel
import com.rakkibento.pos.ui.settings.SettingsViewModel
import com.rakkibento.pos.ui.sales.SalesViewModel
import com.rakkibento.pos.ui.manage_accounts.ManageAccountViewModel
import com.rakkibento.pos.ui.audit_log.AuditLogViewModel


class PosViewModelFactory(private val appDatabase: AppDatabase, private val context: Context) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val sharedPrefs = context.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        
        return when {
            modelClass.isAssignableFrom(LoginViewModel::class.java) -> {
                LoginViewModel(
                    appDatabase.userDao(),
                    appDatabase.auditLogDao()
                ) as T
            }
            modelClass.isAssignableFrom(DashboardViewModel::class.java) -> {
                DashboardViewModel(
                    appDatabase,
                    appDatabase.saleDao(),
                    appDatabase.saleItemDao(),
                    appDatabase.menuItemDao(),
                    appDatabase.ingredientDao(),
                    appDatabase.menuRecipeDao(),
                    appDatabase.inventoryMovementDao(),
                    appDatabase.auditLogDao(),
                    appDatabase.userDao(),
                    appDatabase.settingDao(),
                    sharedPrefs
                ) as T
            }
            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> {
                SettingsViewModel(
                    context.applicationContext as Application,
                    SyncManager(appDatabase, context),
                    appDatabase.settingDao(),
                    appDatabase.userDao(),
                    appDatabase.auditLogDao()
                ) as T
            }
            modelClass.isAssignableFrom(AddOrderViewModel::class.java) -> {
                AddOrderViewModel(
                    appDatabase,
                    appDatabase.menuItemDao(),
                    appDatabase.menuRecipeDao(),
                    appDatabase.ingredientDao(),
                    appDatabase.saleDao(),
                    appDatabase.saleItemDao(),
                    appDatabase.saleItemCustomizationDao(),
                    appDatabase.inventoryMovementDao(),
                    appDatabase.userSessionDao(),
                    appDatabase.auditLogDao(),
                    sharedPrefs
                ) as T
            }
            modelClass.isAssignableFrom(MenuViewModel::class.java) -> {
                MenuViewModel(
                    appDatabase.menuItemDao(),
                    appDatabase.menuRecipeDao(),
                    appDatabase.ingredientDao(),
                    appDatabase.auditLogDao(),
                    appDatabase.userSessionDao()
                ) as T
            }
            modelClass.isAssignableFrom(EditMenuViewModel::class.java) -> {
                EditMenuViewModel(
                    appDatabase.menuItemDao(),
                    appDatabase.menuRecipeDao(),
                    appDatabase.ingredientDao(),
                    appDatabase.auditLogDao(),
                    appDatabase.userSessionDao()
                ) as T
            }
            modelClass.isAssignableFrom(InventoryViewModel::class.java) -> {
                InventoryViewModel(
                    appDatabase.ingredientDao(),
                    appDatabase.inventoryMovementDao(),
                    appDatabase.auditLogDao(),
                    appDatabase.userSessionDao()
                ) as T
            }
            modelClass.isAssignableFrom(InventoryHistoryViewModel::class.java) -> {
                InventoryHistoryViewModel(
                    appDatabase.inventoryMovementDao(),
                    appDatabase.ingredientDao()
                ) as T
            }
            modelClass.isAssignableFrom(OrderViewModel::class.java) -> {
                OrderViewModel(
                    appDatabase,
                    appDatabase.saleDao(),
                    appDatabase.saleItemDao(),
                    appDatabase.saleItemCustomizationDao(),
                    appDatabase.menuItemDao(),
                    appDatabase.ingredientDao(),
                    appDatabase.menuRecipeDao(),
                    appDatabase.inventoryMovementDao(),
                    appDatabase.auditLogDao(),
                    appDatabase.userDao(),
                    appDatabase.settingDao(),
                    sharedPrefs
                ) as T
            }
            modelClass.isAssignableFrom(SalesViewModel::class.java) -> {
                SalesViewModel(
                    context.applicationContext as Application,
                    appDatabase.saleDao(),
                    appDatabase.saleItemDao(),
                    appDatabase.saleItemCustomizationDao(),
                    appDatabase.menuItemDao(),
                    appDatabase.ingredientDao(),
                    sharedPrefs
                ) as T
            }
            modelClass.isAssignableFrom(ManageAccountViewModel::class.java) -> {
                ManageAccountViewModel(
                    appDatabase.userDao(),
                    appDatabase.settingDao(),
                    appDatabase.auditLogDao(),
                    appDatabase.userSessionDao(),
                    sharedPrefs
                ) as T
            }
            modelClass.isAssignableFrom(AuditLogViewModel::class.java) -> {
                AuditLogViewModel(
                    appDatabase.auditLogDao(),
                    appDatabase.userDao()
                ) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
