package com.rakkibento.pos.ui.settings

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.*
import com.rakkibento.pos.data.local.dao.AuditLogDao
import com.rakkibento.pos.data.local.dao.SettingDao
import com.rakkibento.pos.data.local.dao.UserDao
import com.rakkibento.pos.data.local.entities.AuditLogEntity
import com.rakkibento.pos.data.local.entities.SettingEntity
import com.rakkibento.pos.data.sync.SyncManager
import com.rakkibento.pos.utils.DatabaseExportWorker
import com.rakkibento.pos.utils.FirebaseUUIDGenerator
import com.rakkibento.pos.utils.PasswordHasher
import com.rakkibento.pos.utils.SalesPDFBackupWorker
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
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
    application: Application,
    private val syncManager: SyncManager,
    private val settingDao: SettingDao,
    private val userDao: UserDao,
    private val auditLogDao: AuditLogDao
) : AndroidViewModel(application) {

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _exportResult = MutableSharedFlow<ExportResult>()
    val exportResult = _exportResult.asSharedFlow()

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

    val isGoogleDriveConnected: StateFlow<Boolean> = settingDao.observeSetting("google_drive_connected")
        .map { it?.value == "true" }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    fun isNetworkAvailable(): Boolean {
        val connectivityManager = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun onGoogleDriveSignInSuccess(account: String, accessToken: String?, userId: String) {
        viewModelScope.launch {
            if (account != null) {
                settingDao.saveSetting(SettingEntity("google_drive_connected", "true", System.currentTimeMillis()))
                settingDao.saveSetting(SettingEntity("google_drive_email", account, System.currentTimeMillis()))

                if (accessToken != null) {
                    settingDao.saveSetting(SettingEntity("google_drive_access_token", accessToken, System.currentTimeMillis()))
                }

                auditLogDao.insertOrUpdate(AuditLogEntity(
                    logId = FirebaseUUIDGenerator.generateFirestoreId(),
                    userId = userId,
                    action = "GOOGLE_DRIVE_CONNECTED",
                    description = "Google Drive connected with account: $account",
                    relatedTable = "settings",
                    relatedId = "google_drive_connected",
                    lastUpdated = System.currentTimeMillis()
                ))

                // Trigger immediate backup worker for any unsynced reports
                val backupRequest = OneTimeWorkRequestBuilder<SalesPDFBackupWorker>()
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
                WorkManager.getInstance(getApplication()).enqueue(backupRequest)
            }
        }
    }

    fun disconnectGoogleDrive(userId: String) {
        viewModelScope.launch {
            settingDao.saveSetting(SettingEntity("google_drive_connected", "false", System.currentTimeMillis()))
            settingDao.saveSetting(SettingEntity("google_drive_email", null, System.currentTimeMillis()))
            settingDao.saveSetting(SettingEntity("google_drive_access_token", null, System.currentTimeMillis()))

            auditLogDao.insertOrUpdate(AuditLogEntity(
                logId = FirebaseUUIDGenerator.generateFirestoreId(),
                userId = userId,
                action = "GOOGLE_DRIVE_DISCONNECTED",
                description = "Google Drive disconnected.",
                relatedTable = "settings",
                relatedId = "google_drive_connected",
                lastUpdated = System.currentTimeMillis()
            ))
        }
    }

    fun syncNow(userId: String) {
        viewModelScope.launch {
            _syncState.value = SyncState.Syncing
            
            auditLogDao.insertOrUpdate(
                AuditLogEntity(
                    logId = FirebaseUUIDGenerator.generateFirestoreId(),
                    userId = userId,
                    action = "SYNC_STARTED",
                    description = "Manual synchronization started.",
                    relatedTable = "settings",
                    relatedId = "database_synced",
                    lastUpdated = System.currentTimeMillis()
                )
            )

            try {
                syncManager.syncAll()
                _syncState.value = SyncState.Success
                auditLogDao.insertOrUpdate(
                    AuditLogEntity(
                        logId = FirebaseUUIDGenerator.generateFirestoreId(),
                        userId = userId,
                        action = "SYNC_COMPLETED",
                        description = "Manual synchronization completed successfully.",
                        relatedTable = "settings",
                        relatedId = "database_synced",
                        lastUpdated = System.currentTimeMillis()
                    )
                )
            } catch (e: Exception) {
                val errorMsg = e.message ?: "Unknown error"
                if (errorMsg.contains("No internet", ignoreCase = true)) {
                    _syncState.value = SyncState.NoInternet
                } else {
                    _syncState.value = SyncState.Error(errorMsg)
                }
                auditLogDao.insertOrUpdate(
                    AuditLogEntity(
                        logId = FirebaseUUIDGenerator.generateFirestoreId(),
                        userId = userId,
                        action = "SYNC_FAILED",
                        description = "Manual synchronization failed: $errorMsg",
                        relatedTable = "settings",
                        relatedId = "database_synced",
                        lastUpdated = System.currentTimeMillis()
                    )
                )
            } finally {
                delay(3000)
                _syncState.value = SyncState.Idle
            }
        }
    }

    suspend fun verifyAdminPassword(adminUid: String, password: String): Boolean {
        val user = userDao.getUserByFirebaseId(adminUid) ?: return false
        return PasswordHasher.checkPassword(password, user.passwordHash)
    }

    fun updateManagerPin(userId: String, pin: String) {
        viewModelScope.launch {
            val isSetup = managerPin.value == null
            val now = System.currentTimeMillis()
            settingDao.saveSetting(
                SettingEntity(
                    key = "manager_pin",
                    value = pin,
                    lastUpdated = now,
                    lastSynced = null
                )
            )
            
            auditLogDao.insertOrUpdate(
                AuditLogEntity(
                    logId = FirebaseUUIDGenerator.generateFirestoreId(),
                    userId = userId,
                    action = if (isSetup) "SETUP_MANAGER_PIN" else "CHANGE_MANAGER_PIN",
                    description = if (isSetup) "Manager PIN has been set up." else "Manager PIN has been changed.",
                    relatedTable = "settings",
                    relatedId = "manager_pin",
                    lastUpdated = System.currentTimeMillis()
                )
            )
        }
    }

    fun exportDatabase(userId: String) {
        val workManager = WorkManager.getInstance(getApplication())
        val exportRequest = OneTimeWorkRequestBuilder<DatabaseExportWorker>()
            .setInputData(workDataOf(DatabaseExportWorker.KEY_USER_ID to userId))
            .build()

        workManager.enqueue(exportRequest)

        viewModelScope.launch {
            workManager.getWorkInfoByIdFlow(exportRequest.id).collect { workInfo ->
                if (workInfo != null) {
                    when (workInfo.state) {
                        WorkInfo.State.SUCCEEDED -> {
                            _exportResult.emit(ExportResult.Success)
                        }
                        WorkInfo.State.FAILED -> {
                            val error = workInfo.outputData.getString(DatabaseExportWorker.KEY_ERROR) ?: "Unknown error"
                            _exportResult.emit(ExportResult.Error(error))
                        }
                        else -> {}
                    }
                }
            }
        }
    }

    fun logout(userId: String, sessionId: String?, onComplete: () -> Unit) {
        viewModelScope.launch {
            auditLogDao.insertOrUpdate(
                AuditLogEntity(
                    logId = FirebaseUUIDGenerator.generateFirestoreId(),
                    userId = userId,
                    action = "LOGOUT",
                    description = "User logged out.",
                    relatedTable = "user_sessions",
                    relatedId = sessionId,
                    lastUpdated = System.currentTimeMillis()
                )
            )
            onComplete()
        }
    }

    private fun formatTimestamp(timestamp: Long): String {
        val sdf = SimpleDateFormat("MMM dd, yyyy h:mm:ss a", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }
}

sealed class ExportResult {
    object Success : ExportResult()
    data class Error(val message: String) : ExportResult()
}
