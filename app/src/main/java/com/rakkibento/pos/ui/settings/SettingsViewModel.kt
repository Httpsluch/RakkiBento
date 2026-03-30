package com.rakkibento.pos.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.SettingDao
import com.rakkibento.pos.data.local.dao.UserDao
import com.rakkibento.pos.data.local.entities.SettingEntity
import com.rakkibento.pos.data.sync.SyncManager
import com.rakkibento.pos.utils.PasswordHasher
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
    private val settingDao: SettingDao,
    private val userDao: UserDao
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

    val managerPin: StateFlow<String?> = settingDao.observeSetting("manager_pin")
        .map { it?.value }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun syncNow() {
        viewModelScope.launch {
            _syncState.value = SyncState.Syncing

            try {
                syncManager.syncAll()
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

    suspend fun verifyAdminPassword(adminUid: String, password: String): Boolean {
        val user = userDao.getUserByFirebaseId(adminUid) ?: return false
        return PasswordHasher.checkPassword(password, user.passwordHash)
    }

    fun updateManagerPin(pin: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            settingDao.saveSetting(
                SettingEntity(
                    key = "manager_pin",
                    value = pin,
                    lastUpdated = now,
                    lastSynced = null
                )
            )
        }
    }

    fun exportDatabase() {
        // TODO: Implement database export
    }

    private fun formatTimestamp(timestamp: Long): String {
        val sdf = SimpleDateFormat("MMM dd, yyyy h:mm:ss a", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }
}
