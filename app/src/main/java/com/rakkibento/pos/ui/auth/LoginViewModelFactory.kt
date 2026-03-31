package com.rakkibento.pos.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.rakkibento.pos.data.local.dao.AuditLogDao
import com.rakkibento.pos.data.local.dao.UserDao

class LoginViewModelFactory(
    private val userDao: UserDao,
    private val auditLogDao: AuditLogDao
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LoginViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return LoginViewModel(userDao, auditLogDao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
