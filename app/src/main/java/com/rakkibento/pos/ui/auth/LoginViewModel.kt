package com.rakkibento.pos.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.rakkibento.pos.data.local.dao.AuditLogDao
import com.rakkibento.pos.data.local.dao.UserDao
import com.rakkibento.pos.data.local.entities.AuditLogEntity
import com.rakkibento.pos.utils.FirebaseUUIDGenerator
import com.rakkibento.pos.utils.PasswordHasher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class LoginViewModel(
    private val userDao: UserDao,
    private val auditLogDao: AuditLogDao
) : ViewModel() {

    private val auth: FirebaseAuth = Firebase.auth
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
                val email = "$username@rakkibento.com"
                var firebaseSuccess = false

                // 1. Try Firebase Auth First
                try {
                    auth.signInWithEmailAndPassword(email, password).await()
                    firebaseSuccess = true
                } catch (_: Exception) {
                    // Firebase login failed (wrong password or no internet)
                }

                // 2. Local DB Fallback / Verification
                val user = userDao.getUserByUsername(username)

                when {
                    user == null -> {
                        logAudit("unknown", "LOGIN_FAILED", "Unknown username: \"$username\".")
                        _loginState.value = LoginState.Error("Invalid username or password")
                    }

                    user.isActive == 0 -> {
                        auth.signOut()
                        logAudit(user.firebaseUid, "LOGIN_FAILED", "Inactive account: \"${user.username}\".")
                        _loginState.value = LoginState.Error("Account is inactive")
                    }

                    // If firebase succeeded, we skip local password check. 
                    // Otherwise, we check the local hashed password.
                    !firebaseSuccess && !verifyPasswordOffline(password, user.passwordHash, user.salt) -> {
                        logAudit(user.firebaseUid, "LOGIN_FAILED", "Wrong password for \"${user.username}\".")
                        _loginState.value = LoginState.Error("Invalid username or password")
                    }

                    else -> {
                        val now = System.currentTimeMillis()
                        userDao.updateLastLogin(user.firebaseUid, now)
                        _loginState.value = LoginState.Success(user.firebaseUid)
                    }
                }
            } catch (e: Exception) {
                _loginState.value = LoginState.Error("An error occurred: ${e.message}")
            }
        }
    }

    private fun verifyPasswordOffline(
        password: String,
        passwordHash: String,
        salt: String?
    ): Boolean {
        if (PasswordHasher.checkPassword(password, passwordHash)) return true
        if (salt != null) {
            return PasswordHasher.checkFirebasePassword(password, passwordHash, salt)
        }
        return false
    }

    private suspend fun logAudit(userId: String, action: String, description: String) {
        auditLogDao.insertOrUpdate(
            AuditLogEntity(
                logId = FirebaseUUIDGenerator.generateFirestoreId(),
                userId = userId,
                action = action,
                description = description,
                relatedTable = "users",
                relatedId = userId
            )
        )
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
