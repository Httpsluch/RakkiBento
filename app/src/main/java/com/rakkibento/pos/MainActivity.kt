package com.rakkibento.pos

import android.annotation.SuppressLint
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rakkibento.pos.data.local.AppDatabase
import com.rakkibento.pos.data.local.entities.AuditLogEntity
import com.rakkibento.pos.data.local.entities.UserSessionEntity
import com.rakkibento.pos.data.sync.SyncManager
import com.rakkibento.pos.data.sync.SyncAutoRunner
import com.rakkibento.pos.ui.PosViewModelFactory
import com.rakkibento.pos.ui.auth.LoginScreen
import com.rakkibento.pos.ui.auth.LoginViewModel
import com.rakkibento.pos.ui.dashboard.DashboardScreen
import com.rakkibento.pos.ui.dashboard.DashboardViewModel
import com.rakkibento.pos.ui.settings.SettingsScreen
import com.rakkibento.pos.ui.settings.SettingsViewModel
import com.rakkibento.pos.ui.menu.MenuScreen
import com.rakkibento.pos.ui.add_order.AddOrderScreen
import com.rakkibento.pos.ui.add_order.AddOrderViewModel
import com.rakkibento.pos.ui.edit_menu.EditMenuScreen
import com.rakkibento.pos.ui.edit_menu.EditMenuViewModel
import com.rakkibento.pos.ui.inventory.InventoryScreen
import com.rakkibento.pos.ui.inventory.InventoryViewModel
import com.rakkibento.pos.ui.inventory_log.InventoryHistoryScreen
import com.rakkibento.pos.ui.inventory_log.InventoryHistoryViewModel
import com.rakkibento.pos.ui.menu.MenuViewModel
import com.rakkibento.pos.ui.orders.OrderScreen
import com.rakkibento.pos.ui.orders.OrderViewModel
import com.rakkibento.pos.ui.sales.SalesScreen
import com.rakkibento.pos.ui.sales.SalesViewModel
import com.rakkibento.pos.ui.manage_accounts.ManageAccountScreen
import com.rakkibento.pos.ui.manage_accounts.ManageAccountViewModel
import com.rakkibento.pos.ui.audit_log.AuditLogScreen
import com.rakkibento.pos.ui.audit_log.AuditLogViewModel
import com.rakkibento.pos.ui.theme.RakkiBentoTheme
import com.rakkibento.pos.utils.FirebaseUUIDGenerator
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    @SuppressLint("HardwareIds")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val database = AppDatabase.getDatabase(this)
        val userDao = database.userDao()
        val sessionDao = database.userSessionDao()
        val auditLogDao = database.auditLogDao()
        val syncManager = SyncManager(database, applicationContext)
        val viewModelFactory = PosViewModelFactory(database, applicationContext)

        SyncAutoRunner.startAutoSync(this)

        val deviceId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)
        val sessionTimeoutMillis = 10 * 60 * 1000L // 10 minutes

        enableEdgeToEdge()
        setContent {
            RakkiBentoTheme {
                var isLoggedIn by remember { mutableStateOf(false) }
                var currentFirebaseUid by remember { mutableStateOf<String?>(null) }
                var currentUserName by remember { mutableStateOf("") }
                var userRole by remember { mutableStateOf("") }

                // UI State
                var showSettings by remember { mutableStateOf(false) }
                var showAddOrder by remember { mutableStateOf(false) }
                var showMenu by remember { mutableStateOf(false) }
                var showEditMenu by remember { mutableStateOf<String?>(null) }
                var showInventory by remember { mutableStateOf(false) }
                var showOrders by remember { mutableStateOf(false) }
                var showSales by remember { mutableStateOf(false) }
                var showManageAccounts by remember { mutableStateOf(false) }
                var showAuditLog by remember { mutableStateOf(false) }
                var showInventoryHistory by remember { mutableStateOf(false) }

                val loginViewModel: LoginViewModel = viewModel(factory = viewModelFactory)
                val dashboardViewModel: DashboardViewModel = viewModel(factory = viewModelFactory)
                val settingsViewModel: SettingsViewModel = viewModel(factory = viewModelFactory)
                val addOrderViewModel: AddOrderViewModel = viewModel(factory = viewModelFactory)
                val menuViewModel: MenuViewModel = viewModel(factory = viewModelFactory)
                val editMenuViewModel: EditMenuViewModel = viewModel(factory = viewModelFactory)
                val inventoryViewModel: InventoryViewModel = viewModel(factory = viewModelFactory)
                val inventoryHistoryViewModel: InventoryHistoryViewModel = viewModel(factory = viewModelFactory)
                val orderViewModel: OrderViewModel = viewModel(factory = viewModelFactory)
                val salesViewModel: SalesViewModel = viewModel(factory = viewModelFactory)
                val manageAccountViewModel: ManageAccountViewModel = viewModel(factory = viewModelFactory)
                val auditLogViewModel: AuditLogViewModel = viewModel(factory = viewModelFactory)

                fun forceLogout() {
                    lifecycleScope.launch {
                        currentFirebaseUid?.let { uid ->
                            val session = sessionDao.getLastSessionForUser(uid)
                            if (session != null && session.logoutTime == null) {
                                sessionDao.endSession(session.sessionId, System.currentTimeMillis())
                                
                                auditLogDao.insertOrUpdate(AuditLogEntity(
                                    logId = FirebaseUUIDGenerator.generateFirestoreId(),
                                    userId = uid,
                                    action = "SESSION_TIMEOUT",
                                    description = "User logged out due to inactivity.",
                                    relatedTable = "user_sessions",
                                    relatedId = session.sessionId,
                                    lastUpdated = System.currentTimeMillis()
                                ))
                            }
                        }
                        isLoggedIn = false
                        currentFirebaseUid = null
                        showSettings = false
                        showAddOrder = false
                        showMenu = false
                        showEditMenu = null
                        showInventory = false
                        showOrders = false
                        showSales = false
                        showManageAccounts = false
                        showAuditLog = false
                        showInventoryHistory = false
                        
                        try { syncManager.syncAll() } catch (_: Exception) {}
                    }
                }

                // Session Monitoring & Auto-Login Logic
                LaunchedEffect(Unit) {
                    val activeSession = sessionDao.getActiveSessions().firstOrNull()
                    if (activeSession != null) {
                        val now = System.currentTimeMillis()
                        val inactiveTime = now - activeSession.lastUpdated
                        
                        if (inactiveTime < sessionTimeoutMillis) {
                            val user = userDao.getUserByFirebaseId(activeSession.firebaseUid)
                            if (user != null && user.isActive == 1) {
                                currentFirebaseUid = activeSession.firebaseUid
                                currentUserName = user.username.replaceFirstChar { it.uppercase() }
                                userRole = user.role
                                isLoggedIn = true
                            } else {
                                forceLogout()
                            }
                        } else {
                            forceLogout()
                        }
                    }
                }

                // Heartbeat to keep session alive while using the app
                LaunchedEffect(isLoggedIn) {
                    while (isLoggedIn && isActive) {
                        sessionDao.updateActiveSessionsActivity(System.currentTimeMillis())
                        delay(60 * 1000L) // Update every minute
                    }
                }

                // Monitor app lifecycle for timeout on return
                DisposableEffect(ProcessLifecycleOwner.get()) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_START && isLoggedIn) {
                            lifecycleScope.launch {
                                currentFirebaseUid?.let { uid ->
                                    val session = sessionDao.getLastSessionForUser(uid)
                                    if (session != null && session.logoutTime == null) {
                                        val inactiveTime = System.currentTimeMillis() - session.lastUpdated
                                        if (inactiveTime >= sessionTimeoutMillis) {
                                            forceLogout()
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ProcessLifecycleOwner.get().lifecycle.addObserver(observer)
                    onDispose {
                        ProcessLifecycleOwner.get().lifecycle.removeObserver(observer)
                    }
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        if (!isLoggedIn) {
                            LoginScreen(
                                viewModel = loginViewModel,
                                onLoginSuccess = { firebaseUid ->
                                    lifecycleScope.launch {
                                        val user = userDao.getUserByFirebaseId(firebaseUid)

                                        currentFirebaseUid = firebaseUid
                                        currentUserName = user?.username?.replaceFirstChar { it.uppercase() } ?: "Unknown"
                                        userRole = user?.role ?: "Unknown"
                                        isLoggedIn = true
                                        showSettings = false

                                        var newId: String
                                        do {
                                            newId = FirebaseUUIDGenerator.generateFirestoreId()
                                            val alreadyExists = sessionDao.isUidTaken(newId)
                                        } while(alreadyExists)

                                        sessionDao.insertOrUpdate(
                                            UserSessionEntity(
                                                sessionId = newId,
                                                firebaseUid = firebaseUid,
                                                loginTime = System.currentTimeMillis(),
                                                deviceId = deviceId,
                                                lastUpdated = System.currentTimeMillis()
                                            )
                                        )

                                        auditLogDao.insertOrUpdate(
                                            AuditLogEntity(
                                                logId = FirebaseUUIDGenerator.generateFirestoreId(),
                                                userId = firebaseUid,
                                                action = "LOGIN_SUCCESS",
                                                description = "User \"${currentUserName.replaceFirstChar {it.lowercase()}}\" logged in successfully.",
                                                relatedTable = "user_sessions",
                                                relatedId = newId,
                                                lastUpdated = System.currentTimeMillis()
                                            )
                                        )

                                        try { syncManager.syncAll() } catch (_: Exception) {}
                                    }
                                }
                            )
                        } else if (showSettings) {
                            SettingsScreen(
                                viewModel = settingsViewModel,
                                onLogout = {
                                    lifecycleScope.launch {
                                        currentFirebaseUid?.let { uid ->
                                            val lastSession = sessionDao.getLastSessionForUser(uid)
                                            settingsViewModel.logout(uid, lastSession?.sessionId) {
                                                isLoggedIn = false
                                                lifecycleScope.launch {
                                                    lastSession?.let { session ->
                                                        sessionDao.endSession(session.sessionId, System.currentTimeMillis())
                                                        try { syncManager.syncAll() } catch (_: Exception) {}
                                                        showSettings = false
                                                        showMenu = false
                                                        showInventory = false
                                                        showOrders = false
                                                        showSales = false
                                                        showAddOrder = false
                                                        showInventoryHistory = false
                                                    }
                                                }
                                            }
                                        }
                                    }
                                },
                                userName = currentUserName,
                                userRole = userRole,
                                userId = currentFirebaseUid ?: "",
                                onNavigateToSettings = {},
                                onNavigateToDashboard = {showSettings = false},
                                onNavigateToInventory = {
                                    showSettings = false
                                    showInventory = true
                                },
                                onNavigateToOrders = {
                                    showSettings = false
                                    showOrders = true
                                },
                                onNavigateToSales = {
                                    showSettings = false
                                    showSales = true
                                },
                                onNavigateToMenu = {
                                    showSettings = false
                                    showMenu = true
                                },
                                onNavigateToManageAccounts = {
                                    showSettings = false
                                    showManageAccounts = true
                                },
                                onNavigateToAuditLog = {
                                    showSettings = false
                                    showAuditLog = true
                                },
                                onNavigateToInventoryHistory = {
                                    showSettings = false
                                    showInventoryHistory = true
                                }
                            )
                        } else if (showManageAccounts){
                            ManageAccountScreen(
                                userName = currentUserName,
                                userRole = userRole,
                                userId = currentFirebaseUid ?: "",
                                viewModel = manageAccountViewModel,
                                onBack = { showManageAccounts = false; showSettings = true },
                                onNavigateToSettings = { showManageAccounts = false; showSettings = true },
                                onNavigateToMenu = {
                                    showManageAccounts = false
                                    showSettings = false
                                    showMenu = true
                                },
                                onNavigateToInventory = {
                                    showManageAccounts = false
                                    showSettings = false
                                    showInventory = true
                                },
                                onNavigateToOrders = {
                                    showManageAccounts = false
                                    showSettings = false
                                    showOrders = true
                                },
                                onNavigateToDashboard = {
                                    showManageAccounts = false
                                    showSettings = false
                                },
                                onNavigateToSales = {
                                    showManageAccounts = false
                                    showSettings = false
                                    showSales = true
                                }
                            )
                        } else if (showAuditLog){
                            AuditLogScreen(
                                userName = currentUserName,
                                viewModel = auditLogViewModel,
                                onBack = { showAuditLog = false; showSettings = true },
                                onNavigateToSettings = { showAuditLog = false; showSettings = true },
                                onNavigateToMenu = {
                                    showAuditLog = false
                                    showSettings = false
                                    showMenu = true
                                },
                                onNavigateToInventory = {
                                    showAuditLog = false
                                    showSettings = false
                                    showInventory = true
                                },
                                onNavigateToOrders = {
                                    showAuditLog = false
                                    showSettings = false
                                    showOrders = true
                                },
                                onNavigateToDashboard = {
                                    showAuditLog = false
                                    showSettings = false
                                },
                                onNavigateToSales = {
                                    showAuditLog = false
                                    showSettings = false
                                    showSales = true
                                }
                            )
                        } else if (showInventoryHistory){
                            InventoryHistoryScreen(
                                userName = currentUserName,
                                viewModel = inventoryHistoryViewModel,
                                onBack = { showInventoryHistory = false; showSettings = true },
                                onNavigateToSettings = { showInventoryHistory = false; showSettings = true },
                                onNavigateToMenu = {
                                    showInventoryHistory = false
                                    showSettings = false
                                    showMenu = true
                                },
                                onNavigateToInventory = {
                                    showInventoryHistory = false
                                    showSettings = false
                                    showInventory = true
                                },
                                onNavigateToOrders = {
                                    showInventoryHistory = false
                                    showSettings = false
                                    showOrders = true
                                },
                                onNavigateToDashboard = {
                                    showInventoryHistory = false
                                    showSettings = false
                                },
                                onNavigateToSales = {
                                    showInventoryHistory = false
                                    showSettings = false
                                    showSales = true
                                }
                            )
                        } else if (showAddOrder) {
                            AddOrderScreen(
                                userName = currentUserName,
                                userId = currentFirebaseUid ?: "",
                                onBack = { showAddOrder = false },
                                viewModel = addOrderViewModel
                            )
                        } else if (showEditMenu != null) {
                            EditMenuScreen(
                                userName = currentUserName,
                                userRole = userRole,
                                viewModel = editMenuViewModel,
                                menuItemId = showEditMenu!!,
                                onBack = { showEditMenu = null },
                                onNavigateToDashboard = {
                                    showMenu = false
                                    showEditMenu = null
                                },
                                onNavigateToSettings = {
                                    showSettings = true
                                    showMenu = false
                                    showEditMenu = null
                               },
                                onNavigateToInventory = {
                                    showEditMenu = null
                                    showMenu = false
                                    showInventory = true
                                },
                                onNavigateToOrders = {
                                    showEditMenu = null
                                    showMenu = false
                                    showOrders = true
                                },
                                onNavigateToSales = {
                                    showEditMenu = null
                                    showMenu = false
                                    showSales = true
                                },
                                onNavigateToMenu = { showEditMenu = null }
                            )
                        } else if (showMenu){
                            MenuScreen(
                                viewModel = menuViewModel,
                                userName = currentUserName,
                                userRole = userRole,
                                onNavigateToDashboard = { showMenu = false },
                                onNavigateToSettings = {
                                    showSettings = true
                                    showMenu = false
                                },
                                onNavigateToInventory = { 
                                    showMenu = false
                                    showInventory = true 
                                },
                                onNavigateToOrders = {
                                    showMenu = false
                                    showOrders = true
                                },
                                onNavigateToSales = {
                                    showMenu = false
                                    showSales = true
                                },
                                onNavigateToMenu = { /* already here */ },
                                onNavigateToEditMenu = { showEditMenu = it }
                            )
                        } else if (showInventory) {
                            InventoryScreen(
                                viewModel = inventoryViewModel,
                                userName = currentUserName,
                                userRole = userRole,
                                onNavigateToDashboard = { showInventory = false },
                                onNavigateToSettings = {
                                    showSettings = true
                                    showInventory = false
                                },
                                onNavigateToMenu = {
                                    showInventory = false
                                    showMenu = true
                                },
                                onNavigateToOrders = {
                                    showInventory = false
                                    showOrders = true
                                },
                                onNavigateToSales = {
                                    showInventory = false
                                    showSales = true
                                },
                                onNavigateToInventory = { /* already here */ }
                            )
                        } else if (showOrders){
                            OrderScreen(
                                viewModel = orderViewModel,
                                userName = currentUserName,
                                userRole = userRole,
                                onNavigateToDashboard = { showOrders = false },
                                onNavigateToSettings = {
                                    showSettings = true
                                    showOrders = false
                                },
                                onNavigateToMenu = {
                                    showOrders = false
                                    showMenu = true
                                },
                                onNavigateToInventory = {
                                    showOrders = false
                                    showInventory = true
                                },
                                onNavigateToSales = {
                                    showOrders = false
                                    showSales = true
                                },
                                onNavigateToOrders = { /* already here */ }
                            )
                        } else if (showSales) {
                            SalesScreen(
                                viewModel = salesViewModel,
                                userName = currentUserName,
                                userRole = userRole,
                                onNavigateToDashboard = { showSales = false },
                                onNavigateToSettings = {
                                    showSettings = true
                                    showSales = false
                                },
                                onNavigateToMenu = {
                                    showSales = false
                                    showMenu = true
                                },
                                onNavigateToInventory = {
                                    showSales = false
                                    showInventory = true
                                },
                                onNavigateToOrders = {
                                    showSales = false
                                    showOrders = true },
                                onNavigateToSales = {/* already here */}

                            )
                        } else {
                            DashboardScreen(
                                viewModel = dashboardViewModel,
                                userName = currentUserName,
                                userRole = userRole,
                                onNavigateToSettings = { showSettings = true },
                                onNavigateToMenu = { showMenu = true },
                                onNavigateToAddOrder = { showAddOrder = true },
                                onNavigateToInventory = { showInventory = true },
                                onNavigateToOrders = {showOrders = true},
                                onNavigateToSales = {showSales = true},
                                onNavigateToDashboard = {/* already here */}
                            )
                        }
                    }
                }
            }
        }
    }
}
