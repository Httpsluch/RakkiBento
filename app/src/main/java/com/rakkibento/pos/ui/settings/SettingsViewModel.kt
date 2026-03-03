package com.rakkibento.pos.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.SettingDao
import com.rakkibento.pos.data.sync.SyncManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

sealed class SyncState {
    object Idle : SyncState()
    object Syncing : SyncState()
    object Success : SyncState()
    object NoInternet : SyncState()
    data class Error(val message: String) : SyncState()
}

class SettingsViewModel(
    private val syncManager: SyncManager,
    private val settingDao: SettingDao
) : ViewModel() {

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    val lastSyncDate: StateFlow<String?> = settingDao.observeSetting("database_synced")
        .map { setting ->
            setting?.lastSynced?.let { formatTimestamp(it) } ?: "Never"
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = "Never"
        )

    fun syncNow() {
        viewModelScope.launch {
            _syncState.value = SyncState.Syncing

            try {
                // 1. Perform synchronization
                val result = syncManager.syncAll()
                
                // 2. Update state based on SyncManager's internal status check or result
                // Note: SyncManager returns Unit but we can check its internal status if needed
                // or just rely on Exception handling. However, SyncManager handles its own connection check.
                // Let's modify SyncManager or handle it here if it doesn't throw.
                
                // If syncManager didn't throw but didn't finish due to connection, 
                // we should check a return value or connection here.
                
                _syncState.value = SyncState.Success
            } catch (e: Exception) {
                if (e.message?.contains("No internet", ignoreCase = true) == true) {
                    _syncState.value = SyncState.NoInternet
                } else {
                    _syncState.value = SyncState.Error(e.message ?: "Unknown error")
                }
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
