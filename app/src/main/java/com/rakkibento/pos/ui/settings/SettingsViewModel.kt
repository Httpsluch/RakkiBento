package com.rakkibento.pos.ui.settings

import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.activity.result.IntentSenderRequest
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.*
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.api.services.drive.DriveScopes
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
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*

private const val DRIVE_SERVER_CLIENT_ID = "917460644027-ssvltrjt9afppr2a30n6sciju31qujr2.apps.googleusercontent.com"

sealed class SyncState {
    object Idle : SyncState()
    object Syncing : SyncState()
    object Success : SyncState()
    object NoInternet : SyncState()
    data class Error(val message: String) : SyncState()
}

sealed class ExportResult {
    object Success : ExportResult()
    data class Error(val message: String) : ExportResult()
}

sealed class DriveConnectionState {
    object Idle : DriveConnectionState()
    object Loading : DriveConnectionState()
    data class RequiresConsent(val intentSenderRequest: IntentSenderRequest, val email: String) : DriveConnectionState()
    object Success : DriveConnectionState()
    data class Error(val message: String) : DriveConnectionState()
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

    private val _driveConnectionState = MutableStateFlow<DriveConnectionState>(DriveConnectionState.Idle)
    val driveConnectionState: StateFlow<DriveConnectionState> = _driveConnectionState.asStateFlow()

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

    // --- Printer Settings ---
    val printerType: StateFlow<String> = settingDao.observeSetting("printer_type")
        .map { it?.value ?: "58mm" }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = "58mm"
        )

    val selectedPrinterName: StateFlow<String?> = settingDao.observeSetting("printer_name")
        .map { it?.value }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val selectedPrinterAddress: StateFlow<String?> = settingDao.observeSetting("printer_address")
        .map { it?.value }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun updatePrinterType(type: String) {
        viewModelScope.launch {
            settingDao.saveSetting(SettingEntity("printer_type", type, System.currentTimeMillis()))
        }
    }

    fun updateSelectedPrinter(name: String, address: String) {
        viewModelScope.launch {
            settingDao.saveSetting(SettingEntity("printer_name", name, System.currentTimeMillis()))
            settingDao.saveSetting(SettingEntity("printer_address", address, System.currentTimeMillis()))
        }
    }

    fun getPairedBluetoothDevices(): List<Pair<String, String>> {
        val bluetoothManager = getApplication<Application>().getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = bluetoothManager.adapter ?: return emptyList()
        return try {
            adapter.bondedDevices.map { it.name to it.address }
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    fun resetDriveConnectionState() {
        _driveConnectionState.value = DriveConnectionState.Idle
    }

    fun startGoogleDriveConnection(context: Context, userId: String) {
        viewModelScope.launch {
            if (!isNetworkAvailable()) {
                _driveConnectionState.value = DriveConnectionState.Error("No Internet Connection")
                return@launch
            }

            _driveConnectionState.value = DriveConnectionState.Loading
            val credentialManager = CredentialManager.create(context)

            var googleCredentialId: String? = null

            val authorizedOnlyOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(DRIVE_SERVER_CLIENT_ID)
                .build()

            try {
                // Strategy 1: Attempt standard credential retrieval
                val request = GetCredentialRequest.Builder().addCredentialOption(authorizedOnlyOption).build()
                val result = credentialManager.getCredential(context, request)
                val googleCredential = parseGoogleCredential(result.credential)
                if (googleCredential != null) googleCredentialId = googleCredential.id
            } catch (_: NoCredentialException) {
                // Strategy 2: Fallback to direct sign-in sheet if no known accounts
                try {
                    val signInOption = GetSignInWithGoogleOption.Builder(DRIVE_SERVER_CLIENT_ID).build()
                    val fallbackRequest = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
                    val result = credentialManager.getCredential(context, fallbackRequest)
                    val googleCredential = parseGoogleCredential(result.credential)
                    if (googleCredential != null) googleCredentialId = googleCredential.id
                } catch (ex: Exception) {
                    _driveConnectionState.value = DriveConnectionState.Error(ex.message ?: "Sign-in sheet failed")
                    return@launch
                }
            } catch (e: GetCredentialException) {
                _driveConnectionState.value = DriveConnectionState.Error(e.message ?: "Credential Manager failed")
                return@launch
            } catch (e: Exception) {
                _driveConnectionState.value = DriveConnectionState.Error(e.message ?: "Unexpected error")
                return@launch
            }

            if (googleCredentialId == null) {
                _driveConnectionState.value = DriveConnectionState.Error("Could not retrieve Google credentials.")
                return@launch
            }

            delay(1000)

            val authorizationRequest = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DriveScopes.DRIVE_FILE)))
                .build()

            try {
                val authResult = Identity.getAuthorizationClient(context).authorize(authorizationRequest).await()

                if (authResult.hasResolution()) {
                    val intentSenderRequest = IntentSenderRequest.Builder(authResult.pendingIntent!!.intentSender).build()
                    _driveConnectionState.value = DriveConnectionState.RequiresConsent(intentSenderRequest, googleCredentialId)
                } else {
                    val accessToken = authResult.accessToken
                    onGoogleDriveSignInSuccess(googleCredentialId, accessToken, userId)
                    _driveConnectionState.value = DriveConnectionState.Success
                }
            } catch (e: Exception) {
                _driveConnectionState.value = DriveConnectionState.Error("Drive authorization failed: ${e.message}")
            }
        }
    }

    fun handleAuthorizationResult(context: Context, intentData: Intent?, email: String, userId: String) {
        viewModelScope.launch {
            if (intentData == null) {
                _driveConnectionState.value = DriveConnectionState.Error("Authorization failed: empty response.")
                return@launch
            }
            try {
                val authorizationResult = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(intentData)
                val accessToken = authorizationResult.accessToken
                onGoogleDriveSignInSuccess(email, accessToken, userId)
                _driveConnectionState.value = DriveConnectionState.Success
            } catch (e: Exception) {
                _driveConnectionState.value = DriveConnectionState.Error("Authorization failed: ${e.message}")
            }
        }
    }

    private fun parseGoogleCredential(credential: androidx.credentials.Credential): GoogleIdTokenCredential? {
        return when (credential) {
            is GoogleIdTokenCredential -> credential
            is CustomCredential -> {
                if (credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    try {
                        GoogleIdTokenCredential.createFrom(credential.data)
                    } catch (_: GoogleIdTokenParsingException) { null }
                } else null
            }
            else -> null
        }
    }

    fun disconnectGoogleDrive(context: Context, userId: String) {
        viewModelScope.launch {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (_: Exception) {
                // Ignore clear state errors
            }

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

    val connectedDriveEmail: StateFlow<String?> = settingDao.observeSetting("google_drive_email")
        .map { it?.value }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun buildChangeAccountIntent(context: Context): Intent {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(DriveScopes.DRIVE_FILE))
            .build()
        val client = GoogleSignIn.getClient(context, gso)
        // Sign out first so the picker always shows, even if an account is cached
        client.signOut()
        return client.signInIntent
    }

    fun handleChangeAccountResult(context: Context, data: Intent?, userId: String) {
        viewModelScope.launch {
            if (data == null) {
                _driveConnectionState.value = DriveConnectionState.Error("Account picker returned no data.")
                return@launch
            }

            _driveConnectionState.value = DriveConnectionState.Loading

            val account = try {
                GoogleSignIn.getSignedInAccountFromIntent(data).await()
            } catch (e: Exception) {
                _driveConnectionState.value = DriveConnectionState.Error("Account selection failed: ${e.message}")
                return@launch
            }

            val email = account.email
            if (email == null) {
                _driveConnectionState.value = DriveConnectionState.Error("Could not retrieve account email.")
                return@launch
            }

            // Drive authorization — same path as startGoogleDriveConnection
            val authorizationRequest = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DriveScopes.DRIVE_FILE)))
                .build()

            try {
                val authResult = Identity.getAuthorizationClient(context).authorize(authorizationRequest).await()

                if (authResult.hasResolution()) {
                    val intentSenderRequest = IntentSenderRequest.Builder(authResult.pendingIntent!!.intentSender).build()
                    _driveConnectionState.value = DriveConnectionState.RequiresConsent(intentSenderRequest, email)
                } else {
                    val accessToken = authResult.accessToken
                    onGoogleDriveSignInSuccess(email, accessToken, userId)
                    _driveConnectionState.value = DriveConnectionState.Success
                }
            } catch (e: Exception) {
                _driveConnectionState.value = DriveConnectionState.Error("Drive authorization failed: ${e.message}")
            }
        }
    }

    fun isNetworkAvailable(): Boolean {
        val connectivityManager = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun onGoogleDriveSignInSuccess(account: String, accessToken: String?, userId: String) {
        viewModelScope.launch {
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
