
package com.rakkibento.pos.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.SettingDao
import com.rakkibento.pos.data.sync.SyncManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

sealed class SyncState {
    object Idle : SyncState()
    object Syncing : SyncState()
    object Success : SyncState()
    data class Error(val message: String) : SyncState()
}

class SettingsViewModel(
    private val syncManager: SyncManager,
    private val settingDao: SettingDao
) : ViewModel() {

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()
    private val _lastSyncDate = MutableStateFlow<String?>("Never")
    val lastSyncDate: StateFlow<String?> = _lastSyncDate.asStateFlow()

    init {
        loadLastSyncTime()
    }

    private fun loadLastSyncTime() {
        viewModelScope.launch {
            val setting = settingDao.getSetting("database_synced")
            setting?.lastSynced?.let { _lastSyncDate.value = formatTimestamp(it) }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _syncState.value = SyncState.Syncing

            try {
                // 1. Prepare local setting for sync (last_updated > last_synced)
                val currentTimestamp = System.currentTimeMillis()
                settingDao.prepareForSync(currentTimestamp)
                
                // 2. Perform synchronization
                syncManager.syncAll()
                
                // 3. Update local display (fetching the result from DAO)
                loadLastSyncTime()
                _syncState.value = SyncState.Success
            } catch (e: Exception) {
                _syncState.value = SyncState.Error(e.message ?: "Unknown error")
            } finally {
                kotlinx.coroutines.delay(3000)
                _syncState.value = SyncState.Idle
            }
        }
    }

    private fun formatTimestamp(timestamp: Long): String {
        val sdf = SimpleDateFormat("MMM dd, yyyy HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }
}
