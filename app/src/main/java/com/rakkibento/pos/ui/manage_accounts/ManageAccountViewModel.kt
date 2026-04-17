package com.rakkibento.pos.ui.manage_accounts

import android.content.SharedPreferences
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
import com.rakkibento.pos.data.local.dao.UserDao
import com.rakkibento.pos.data.local.dao.SettingDao
import com.rakkibento.pos.data.local.dao.AuditLogDao
import com.rakkibento.pos.data.local.dao.UserSessionDao
import com.rakkibento.pos.data.local.entities.UserEntity
import com.rakkibento.pos.data.local.entities.AuditLogEntity
import com.rakkibento.pos.utils.FirebaseUUIDGenerator
import com.rakkibento.pos.utils.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class ManageAccountViewModel(
    private val userDao: UserDao,
    private val settingDao: SettingDao,
    private val auditLogDao: AuditLogDao,
    private val userSessionDao: UserSessionDao,
    private val sharedPrefs: SharedPreferences
) : ViewModel() {

    private val auth: FirebaseAuth = Firebase.auth

    val staffList: StateFlow<List<UserEntity>> = userDao.getAllStaff()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _managerPin = MutableStateFlow(sharedPrefs.getString("manager_pin", null))
    val managerPin: StateFlow<String?> = _managerPin.asStateFlow()

    private val preferenceChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        if (key == "manager_pin") {
            _managerPin.value = prefs.getString(key, null)
        }
    }

    init {
        sharedPrefs.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    override fun onCleared() {
        super.onCleared()
        sharedPrefs.unregisterOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    private val _updateStatus = MutableStateFlow<String?>(null)
    val updateStatus: StateFlow<String?> = _updateStatus.asStateFlow()

    fun clearUpdateStatus() { _updateStatus.value = null }

    suspend fun verifyAdminPassword(adminUid: String, password: String): Boolean = withContext(Dispatchers.Default) {
        val user = userDao.getUserByFirebaseId(adminUid) ?: return@withContext false
        PasswordHasher.checkPassword(password, user.passwordHash)
    }

    fun updateUser(user: UserEntity, newUsername: String, newRole: String, newPassword: String?, isActive: Int) {
        viewModelScope.launch {
            try {
                // Check for duplicate username if changed
                if (newUsername != user.username) {
                    val count = withContext(Dispatchers.IO) { userDao.countUsersWithUsername(newUsername, user.firebaseUid) }
                    if (count > 0) {
                        _updateStatus.value = "Username already exists"
                        return@launch
                    }
                }

                val now = System.currentTimeMillis()
                val updatedUser = withContext(Dispatchers.Default) {
                    user.copy(
                        username = newUsername,
                        role = newRole.lowercase(),
                        email = if (!newRole.equals("admin", ignoreCase = true) && newUsername != user.username) "$newUsername@rakkibento.com" else user.email,
                        passwordHash = if (newPassword != null) PasswordHasher.hashPassword(newPassword) else user.passwordHash,
                        isActive = isActive,
                        lastUpdated = now,
                        lastSynced = null
                    )
                }
                
                withContext(Dispatchers.IO) {
                    userDao.updateUser(updatedUser)
                    userDao.markDatabaseAsUnsynced()
                }

                if (newPassword != null) tryUpdateFirebaseAuthPassword(user.firebaseUid, newPassword)

                val currentUserId = userSessionDao.getActiveSessions().firstOrNull()?.firebaseUid ?: "unknown"
                auditLogDao.insertOrUpdate(
                    AuditLogEntity(
                        logId = FirebaseUUIDGenerator.generateFirestoreId(),
                        userId = currentUserId,
                        action = "UPDATE_USER",
                        description = "Updated user: $newUsername (Role: $newRole, Active: $isActive)",
                        relatedTable = "users",
                        relatedId = user.firebaseUid,
                        lastUpdated = now
                    )
                )

                _updateStatus.value = "User updated successfully"
            } catch (e: Exception) {
                _updateStatus.value = "Update failed: ${e.message}"
            }
        }
    }

    private suspend fun tryUpdateFirebaseAuthPassword(targetUid: String, newPassword: String) {
        val currentUser = auth.currentUser ?: return
        if (currentUser.uid != targetUid) {
            Log.d("ManageAccountViewModel", "Firebase Auth password not updated for $targetUid — only the current user's own password can be updated from the client SDK. Local BCrypt hash is up to date.")
            return
        }
        try {
            currentUser.updatePassword(newPassword).await()
            Log.d("ManageAccountViewModel", "Firebase Auth password updated for $targetUid")
        } catch (e: Exception) {
            Log.w("ManageAccountViewModel", "Firebase Auth password update failed (session may need re-auth): ${e.message}")
        }
    }

    fun addUser(username: String, role: String, password: String) {
        viewModelScope.launch {
            try {
                val email = "$username@rakkibento.com"

                // 1. Check for duplicate local username
                val count = withContext(Dispatchers.IO) { userDao.countUsersWithUsername(username, "") }
                if (count > 0) {
                    _updateStatus.value = "Username already exists"
                    return@launch
                }

                // 2. Create in Firebase Auth
                val authResult = auth.createUserWithEmailAndPassword(email, password).await()
                val firebaseUid = authResult.user?.uid ?: FirebaseUUIDGenerator.generateFirestoreId()

                // 3. Save to Local DB
                val now = System.currentTimeMillis()
                val newUser = withContext(Dispatchers.Default) {
                    UserEntity(
                        firebaseUid = firebaseUid,
                        username = username,
                        email = email,
                        passwordHash = PasswordHasher.hashPassword(password),
                        salt = null,
                        role = role.lowercase(),
                        isActive = 1,
                        createdAt = now,
                        lastUpdated = now,
                        lastLogin = null,
                        lastSynced = null
                    )
                }

                withContext(Dispatchers.IO) {
                    userDao.insertOrUpdate(newUser)
                    userDao.markDatabaseAsUnsynced()
                }

                val currentUserId = userSessionDao.getActiveSessions().firstOrNull()?.firebaseUid ?: "unknown"
                auditLogDao.insertOrUpdate(
                    AuditLogEntity(
                        logId = FirebaseUUIDGenerator.generateFirestoreId(),
                        userId = currentUserId,
                        action = "ADD_USER",
                        description = "Added new user: $username (Role: $role, Email: $email)",
                        relatedTable = "users",
                        relatedId = firebaseUid,
                        lastUpdated = now
                    )
                )

                _updateStatus.value = "User added successfully"
            } catch (e: Exception) {
                _updateStatus.value = "Failed to create account: ${e.message}"
            }
        }
    }
}
