
package com.rakkibento.pos.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.rakkibento.pos.data.local.AppDatabase
import com.rakkibento.pos.data.sync.SyncManager
import com.rakkibento.pos.ui.auth.LoginViewModel
import com.rakkibento.pos.ui.settings.SettingsViewModel

class PosViewModelFactory(private val appDatabase: AppDatabase) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LoginViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return LoginViewModel(appDatabase.userDao()) as T
        }
        if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SettingsViewModel(SyncManager(appDatabase), appDatabase.settingDao()) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
