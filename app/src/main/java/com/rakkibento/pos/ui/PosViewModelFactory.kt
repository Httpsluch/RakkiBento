
package com.rakkibento.pos.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.rakkibento.pos.data.local.AppDatabase
import com.rakkibento.pos.data.sync.SyncManager
import com.rakkibento.pos.ui.add_order.AddOrderViewModel
import com.rakkibento.pos.ui.auth.LoginViewModel
import com.rakkibento.pos.ui.inventory.InventoryViewModel
import com.rakkibento.pos.ui.menu.MenuViewModel
import com.rakkibento.pos.ui.settings.SettingsViewModel

class PosViewModelFactory(private val appDatabase: AppDatabase, private val context: Context) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LoginViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return LoginViewModel(appDatabase.userDao()) as T
        }
        if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SettingsViewModel(SyncManager(appDatabase, context), appDatabase.settingDao()) as T
        }
        if (modelClass.isAssignableFrom(AddOrderViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AddOrderViewModel(
                appDatabase.menuItemDao(),
                appDatabase.menuRecipeDao(),
                appDatabase.ingredientDao()
            ) as T
        }
        if (modelClass.isAssignableFrom(MenuViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MenuViewModel(
                appDatabase.menuItemDao(),
                appDatabase.menuRecipeDao(),
                appDatabase.ingredientDao()
            ) as T
        }
        if (modelClass.isAssignableFrom(InventoryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return InventoryViewModel(appDatabase.ingredientDao()) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
