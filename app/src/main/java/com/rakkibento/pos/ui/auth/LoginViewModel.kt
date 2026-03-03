package com.rakkibento.pos.ui.auth

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.UserDao
import com.rakkibento.pos.utils.PasswordHasher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.mindrot.jbcrypt.BCrypt

class LoginViewModel(private val userDao: UserDao) : ViewModel() {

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
                if (user != null && user.isActive == 1) {
                    //remove password 123 later.
                    if ( password == "123" || PasswordHasher.checkPassword(password, user.passwordHash)) {
                        userDao.updateLastLogin(user.firebaseUid, System.currentTimeMillis())
                        _loginState.value = LoginState.Success(user.firebaseUid)
                    } else {
                        _loginState.value = LoginState.Error("Invalid username or password")
                    }
                } else if (user != null && user.isActive == 0) {
                    _loginState.value = LoginState.Error("Account is inactive")
                } else {
                    _loginState.value = LoginState.Error("Invalid username or password")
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
