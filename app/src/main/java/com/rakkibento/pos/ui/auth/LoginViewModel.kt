package com.rakkibento.pos.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.AuditLogDao
import com.rakkibento.pos.data.local.dao.UserDao
import com.rakkibento.pos.data.local.entities.AuditLogEntity
import com.rakkibento.pos.utils.PasswordHasher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import  com.rakkibento.pos.utils.FirebaseUUIDGenerator

class LoginViewModel(
    private val userDao: UserDao,
    private val auditLogDao: AuditLogDao
) : ViewModel() {

    private val _loginState = MutableStateFlow<LoginState>(LoginState.Idle)
    val loginState = _loginState.asStateFlow()

    fun login(username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            _loginState.value = LoginState.Error("Please fill in all fields")
            return
        }

        _loginState.value = LoginState.Loading

        viewModelScope.launch {
            try {
                val user = userDao.getUserByUsername(username)

                when {
                    user == null -> {
                        auditLogDao.insertOrUpdate(
                            AuditLogEntity(
                                logId = FirebaseUUIDGenerator.generateFirestoreId(),
                                userId = "unknown",
                                action = "LOGIN_FAILED",
                                description = "Login attempt with unknown username: \"$username\".",
                            )
                        )
                        _loginState.value = LoginState.Error("Invalid username or password")
                    }

                    user.isActive == 0 -> {
                        auditLogDao.insertOrUpdate(
                            AuditLogEntity(
                                logId = FirebaseUUIDGenerator.generateFirestoreId(),
                                userId = user.firebaseUid,
                                action = "LOGIN_FAILED",
                                description = "Login attempt blocked — account is inactive. Username: \"${user.username}\".",
                                relatedTable = "users",
                                relatedId = user.firebaseUid
                            )
                        )
                        _loginState.value = LoginState.Error("Account is inactive")
                    }

                    !PasswordHasher.checkPassword(password, user.passwordHash) -> {
                        auditLogDao.insertOrUpdate(
                            AuditLogEntity(
                                logId = FirebaseUUIDGenerator.generateFirestoreId(),
                                userId = user.firebaseUid,
                                action = "LOGIN_FAILED",
                                description = "Failed login attempt — incorrect password. Username: \"${user.username}\".",
                                relatedTable = "users",
                                relatedId = user.firebaseUid
                            )
                        )
                        _loginState.value = LoginState.Error("Invalid username or password")
                    }

                    else -> {
                        val now = System.currentTimeMillis()
                        userDao.updateLastLogin(user.firebaseUid, now)
                        auditLogDao.insertOrUpdate(
                            AuditLogEntity(
                                logId = FirebaseUUIDGenerator.generateFirestoreId(),
                                userId = user.firebaseUid,
                                action = "LOGIN_SUCCESS",
                                description = "User \"${user.username}\" logged in successfully.",
                                relatedTable = "users",
                                relatedId = user.firebaseUid
                            )
                        )
                        _loginState.value = LoginState.Success(user.firebaseUid)
                    }
                }
            } catch (e: Exception) {
                _loginState.value = LoginState.Error("An error occurred: ${e.message}")
            }
        }
    }

    fun resetState() {
        _loginState.value = LoginState.Idle
    }
}

sealed class LoginState {
    object Idle : LoginState()
    object Loading : LoginState()
    data class Success(val userId: String) : LoginState()
    data class Error(val message: String) : LoginState()
}
