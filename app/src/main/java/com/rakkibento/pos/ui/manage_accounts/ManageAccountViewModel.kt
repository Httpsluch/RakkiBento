package com.rakkibento.pos.ui.manage_accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.UserDao
import com.rakkibento.pos.data.local.dao.SettingDao
import com.rakkibento.pos.data.local.entities.UserEntity
import com.rakkibento.pos.utils.FirebaseUUIDGenerator
import com.rakkibento.pos.utils.PasswordHasher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ManageAccountViewModel(
    private val userDao: UserDao,
    private val settingDao: SettingDao
) : ViewModel() {

    val staffList: StateFlow<List<UserEntity>> = userDao.getAllStaff()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val managerPin: StateFlow<String?> = settingDao.observeSetting("manager_pin")
        .map { it?.value }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val _updateStatus = MutableStateFlow<String?>(null)
    val updateStatus: StateFlow<String?> = _updateStatus.asStateFlow()

    fun clearUpdateStatus() {
        _updateStatus.value = null
    }

    suspend fun verifyAdminPassword(adminUid: String, password: String): Boolean {
        val user = userDao.getUserByFirebaseId(adminUid) ?: return false
        return PasswordHasher.checkPassword(password, user.passwordHash)
    }

    fun updateUser(user: UserEntity, newUsername: String, newRole: String, newPassword: String?, isActive: Int) {
        viewModelScope.launch {
            // Check for duplicate username if changed
            if (newUsername != user.username) {
                val count = userDao.countUsersWithUsername(newUsername, user.firebaseUid)
                if (count > 0) {
                    _updateStatus.value = "Username already exists"
                    return@launch
                }
            }

            val updatedUser = user.copy(
                username = newUsername,
                role = newRole.lowercase(),
                email = "$newUsername@rakkibento.com",
                passwordHash = if (newPassword != null) PasswordHasher.hashPassword(newPassword) else user.passwordHash,
                isActive = isActive,
                lastUpdated = System.currentTimeMillis(),
                lastSynced = null // Force sync
            )
            
            userDao.updateUser(updatedUser)
            userDao.markDatabaseAsUnsynced()
            _updateStatus.value = "User updated successfully"
        }
    }

    fun addUser(username: String, role: String, password: String) {
        viewModelScope.launch {
            // Check for duplicate username
            val count = userDao.countUsersWithUsername(username, "")
            if (count > 0) {
                _updateStatus.value = "Username already exists"
                return@launch
            }

            val now = System.currentTimeMillis()
            val newUser = UserEntity(
                firebaseUid = FirebaseUUIDGenerator.generateFirestoreId(),
                username = username,
                email = "$username@rakkibento.com",
                passwordHash = PasswordHasher.hashPassword(password),
                role = role.lowercase(),
                isActive = 1,
                createdAt = now,
                lastUpdated = now,
                lastLogin = null,
                lastSynced = null
            )

            userDao.insertOrUpdate(newUser)
            userDao.markDatabaseAsUnsynced()
            _updateStatus.value = "User added successfully"
        }
    }
}
