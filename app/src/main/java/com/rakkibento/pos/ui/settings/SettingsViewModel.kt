
package com.rakkibento.pos.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.SettingDao
import com.rakkibento.pos.data.local.entities.SettingEntity
import com.rakkibento.pos.data.sync.SyncManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class SettingsViewModel(
    private val syncManager: SyncManager,
    private val settingDao: SettingDao
) : ViewModel() {

    private val _lastSyncDate = MutableStateFlow<String?>("Never")
    val lastSyncDate: StateFlow<String?> = _lastSyncDate.asStateFlow()

    init {
        viewModelScope.launch {
            val setting = settingDao.getSetting("database_synced")
            setting?.lastSynced?.let { 
                _lastSyncDate.value = formatTimestamp(it)
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            syncManager.syncAll()
            val newTimestamp = System.currentTimeMillis()
            settingDao.markDatabaseAsSynced(newTimestamp)
            _lastSyncDate.value = formatTimestamp(newTimestamp)
        }
    }

    private fun formatTimestamp(timestamp: Long): String {
        val sdf = SimpleDateFormat("MMM dd, yyyy HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }
}
