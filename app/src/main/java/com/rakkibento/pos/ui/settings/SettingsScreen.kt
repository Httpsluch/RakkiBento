package com.rakkibento.pos.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rakkibento.pos.R
import com.rakkibento.pos.ui.menu.Sidebar
import com.rakkibento.pos.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onLogout: () -> Unit,
    userName: String,
    userRole: String,
    userId: String,
    viewModel: SettingsViewModel,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToMenu: () -> Unit = {},
    onNavigateToInventory: () -> Unit = {},
    onNavigateToOrders: () -> Unit = {},
    onNavigateToDashboard: () -> Unit,
    onNavigateToSales: () -> Unit,
    onNavigateToManageAccounts: () -> Unit = {},
    onNavigateToAuditLog: () -> Unit = {},
    onNavigateToInventoryHistory: () -> Unit = {}
) {
    val lastSyncDate by viewModel.lastSyncDate.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val managerPin by viewModel.managerPin.collectAsState()
    val isDriveConnected by viewModel.isGoogleDriveConnected.collectAsState()
    val driveConnectionState by viewModel.driveConnectionState.collectAsState()
    val connectedDriveEmail by viewModel.connectedDriveEmail.collectAsState()
    
    val userIsAdminOrManager = userRole.equals("admin", ignoreCase = true) || userRole.equals("manager", ignoreCase = true)
    val userIsAdmin = userRole.equals("admin", ignoreCase = true)

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Using rememberSaveable to ensure the pending email is preserved if the activity is recreated
    var pendingEmail by rememberSaveable { mutableStateOf<String?>(null) }

    // Launcher for the "Allow Drive Access" popup
    val authorizationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            pendingEmail?.let { email ->
                viewModel.handleAuthorizationResult(context, result.data, email, userId)
            } ?: Toast.makeText(context, "Error: Lost track of the account email.", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(context, "Authorization cancelled.", Toast.LENGTH_SHORT).show()
            viewModel.resetDriveConnectionState()
        }
    }

    val changeAccountLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            viewModel.handleChangeAccountResult(context, result.data, userId)
        } else {
            Toast.makeText(context, "Account selection cancelled.", Toast.LENGTH_SHORT).show()
            viewModel.resetDriveConnectionState()
        }
    }

    LaunchedEffect(driveConnectionState) {
        when (val state = driveConnectionState) {
            is DriveConnectionState.RequiresConsent -> {
                pendingEmail = state.email
                authorizationLauncher.launch(state.intentSenderRequest)
            }
            is DriveConnectionState.Success -> {
                Toast.makeText(context, "Google Drive connected successfully!", Toast.LENGTH_SHORT).show()
                viewModel.resetDriveConnectionState()
            }
            is DriveConnectionState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                viewModel.resetDriveConnectionState()
            }
            else -> {}
        }
    }

    var showPasswordDialog by remember { mutableStateOf(false) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showPinConfirmDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var pendingPin by remember { mutableStateOf("") }

    var adminPasswordError by remember { mutableStateOf<String?>(null) }
    var pinSetupError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.exportResult.collect { result ->
            when (result) {
                is ExportResult.Success -> {
                    Toast.makeText(context, "Database exported successfully to Documents/RakkiBento_Backups", Toast.LENGTH_LONG).show()
                }
                is ExportResult.Error -> {
                    Toast.makeText(context, "Export failed: ${result.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    LaunchedEffect(adminPasswordError) {
        if (adminPasswordError != null) {
            delay(5000)
            adminPasswordError = null
        }
    }

    LaunchedEffect(pinSetupError) {
        if (pinSetupError != null) {
            delay(5000)
            pinSetupError = null
        }
    }

    LaunchedEffect(syncState) {
        if (syncState is SyncState.Error) {
            snackbarHostState.showSnackbar((syncState as SyncState.Error).message)
        }
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val screenWidth = maxWidth
            val isCompact = screenWidth < 900.dp
            val isMobile = screenWidth < 600.dp

            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = isMobile,
                drawerContent = {
                    if (isMobile) {
                        ModalDrawerSheet(
                            drawerContainerColor = Color.White,
                            modifier = Modifier.width(280.dp)
                        ) {
                            Sidebar(
                                modifier = Modifier.fillMaxWidth(),
                                onNavigateToSettings = {
                                    onNavigateToSettings()
                                    scope.launch { drawerState.close() }
                                },
                                onNavigateToDashboard = {
                                    onNavigateToDashboard()
                                    scope.launch { drawerState.close() }
                                },
                                onNavigateToInventory = {
                                    onNavigateToInventory()
                                    scope.launch { drawerState.close() }
                                },
                                onNavigateToOrders = {
                                    onNavigateToOrders()
                                    scope.launch { drawerState.close() }
                                },
                                onNavigateToMenu = {
                                    onNavigateToMenu()
                                    scope.launch { drawerState.close() }
                                },
                                onNavigateToSales = {
                                    onNavigateToSales()
                                    scope.launch { drawerState.close() }
                                }
                            )
                        }
                    }
                }
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Header(
                        userName = userName,
                        onMenuClick = if (isMobile) {
                            { scope.launch { drawerState.open() } }
                        } else null
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White)
                    ) {
                        if (!isMobile) {
                            Sidebar(
                                modifier = Modifier.width(if (isCompact) 200.dp else 250.dp),
                                onNavigateToSettings = onNavigateToSettings,
                                onNavigateToMenu = onNavigateToMenu,
                                onNavigateToInventory = onNavigateToInventory,
                                onNavigateToOrders = onNavigateToOrders,
                                onNavigateToSales = onNavigateToSales,
                                onNavigateToDashboard = onNavigateToDashboard
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFFf3f4f0))
                                .padding(horizontal = if (isMobile) 16.dp else 24.dp)
                        ) {
                            Text(
                                text = "SETTINGS",
                                fontSize = if (isMobile) 32.sp else 50.sp,
                                fontFamily = InterBold,
                                fontWeight = FontWeight.Black,
                                color = Color.Black,
                                modifier = Modifier.padding(bottom = 24.dp, top = 12.dp)
                            )

                            Card(
                                modifier = Modifier.fillMaxSize(),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(if (isMobile) 16.dp else 24.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    // Sync Section
                                    Text(
                                        text = "Cloud Synchronization",
                                        fontSize = if (isMobile) 20.sp else 24.sp,
                                        fontFamily = InterBold,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Sync your local data with Firebase Firestore to keep multiple devices updated.",
                                        color = Color.Gray,
                                        fontFamily = InterRegular,
                                        fontSize = if (isMobile) 14.sp else 18.sp
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))

                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(
                                            containerColor = Color(
                                                0xFFF5F5F5
                                            )
                                        ),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .padding(16.dp)
                                                .fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "Manual Sync",
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.Black,
                                                    fontFamily = InterBold,
                                                    fontSize = if (isMobile) 14.sp else 16.sp
                                                )
                                                val statusText = when (syncState) {
                                                    is SyncState.Syncing -> "Syncing data..."
                                                    is SyncState.Success -> "Sync complete!"
                                                    is SyncState.NoInternet -> "No internet connection"
                                                    else -> "Last synced: $lastSyncDate"
                                                }
                                                val statusColor = when (syncState) {
                                                    is SyncState.Success -> Color(0xFF4CAF50)
                                                    is SyncState.NoInternet -> Color.Red
                                                    else -> Color.Gray
                                                }
                                                Text(
                                                    statusText,
                                                    fontSize = if (isMobile) 12.sp else 14.sp,
                                                    color = statusColor,
                                                    fontFamily = InterRegular
                                                )
                                            }

                                            Button(
                                                onClick = { viewModel.syncNow(userId) },
                                                enabled = syncState !is SyncState.Syncing,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = Color(0xFFFF751F)
                                                ),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = if (isMobile) PaddingValues(horizontal = 8.dp, vertical = 4.dp) else ButtonDefaults.ContentPadding
                                            ) {
                                                if (syncState is SyncState.Syncing) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(if (isMobile) 16.dp else 20.dp),
                                                        color = Color.White,
                                                        strokeWidth = 2.dp
                                                    )
                                                } else {
                                                    Icon(Icons.Default.Sync, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (isMobile) 18.dp else 24.dp))
                                                    if (!isMobile) {
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text("Sync Now", color = Color.White, fontFamily = InterBold, fontSize = 16.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (userIsAdminOrManager) {
                                        Spacer(modifier = Modifier.height(32.dp))

                                        // Online Backup Section
                                        Text(
                                            text = "Online Backup",
                                            fontSize = if (isMobile) 20.sp else 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Black,
                                            fontFamily = InterBold
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Secure your sales reports by automatically backing them up to Google Drive.",
                                            color = Color.Gray,
                                            fontFamily = InterRegular,
                                            fontSize = if (isMobile) 14.sp else 18.sp
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))

                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(
                                                containerColor = Color(
                                                    0xFFF5F5F5
                                                )
                                            ),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            if (isMobile) {
                                                Column(
                                                    modifier = Modifier
                                                        .padding(16.dp)
                                                        .fillMaxWidth()
                                                ) {
                                                    // ── Drive info ────────────────────────────
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(
                                                            imageVector = if (isDriveConnected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                                            contentDescription = null,
                                                            tint = if (isDriveConnected) Color(
                                                                0xFF4CAF50
                                                            ) else Color.Gray,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(
                                                            "Google Drive Backup",
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color.Black,
                                                            fontFamily = InterBold,
                                                            fontSize = 14.sp
                                                        )
                                                    }
                                                    Text(
                                                        if (isDriveConnected) "Connected to Drive: ${if (connectedDriveEmail != null) ": $connectedDriveEmail" else ""}" else "Not connected",
                                                        fontSize = 12.sp,
                                                        color = Color.Gray,
                                                        fontFamily = InterRegular
                                                    )

                                                    if (isDriveConnected) {
                                                        Spacer(modifier = Modifier.height(12.dp))
                                                        // ── Buttons stacked below on mobile ───
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.spacedBy(
                                                                8.dp
                                                            )
                                                        ) {
                                                            // Change Account
                                                            Button(
                                                                onClick = {
                                                                    if (driveConnectionState !is DriveConnectionState.Loading) {
                                                                        val intent = viewModel.buildChangeAccountIntent(context)
                                                                        changeAccountLauncher.launch(intent)
                                                                    }
                                                                },
                                                                modifier = Modifier.weight(1f),
                                                                colors = ButtonDefaults.buttonColors(
                                                                    containerColor = Color(
                                                                        0xFF1565C0
                                                                    )
                                                                ),
                                                                shape = RoundedCornerShape(8.dp),
                                                                contentPadding = PaddingValues(
                                                                    horizontal = 8.dp,
                                                                    vertical = 4.dp
                                                                )
                                                            ) {
                                                                if (driveConnectionState is DriveConnectionState.Loading) {
                                                                    CircularProgressIndicator(
                                                                        modifier = Modifier.size(16.dp),
                                                                        color = Color.White,
                                                                        strokeWidth = 2.dp
                                                                    )
                                                                } else {
                                                                    Text(
                                                                        "Change Account",
                                                                        color = Color.White,
                                                                        fontFamily = InterBold,
                                                                        fontSize = 12.sp
                                                                    )
                                                                }
                                                            }
                                                            // Disconnect
                                                            Button(
                                                                onClick = {
                                                                    if (driveConnectionState !is DriveConnectionState.Loading) {
                                                                        viewModel.disconnectGoogleDrive(
                                                                            context,
                                                                            userId
                                                                        )
                                                                    }
                                                                },
                                                                modifier = Modifier.weight(1f),
                                                                colors = ButtonDefaults.buttonColors(
                                                                    containerColor = Color.LightGray
                                                                ),
                                                                shape = RoundedCornerShape(8.dp),
                                                                contentPadding = PaddingValues(
                                                                    horizontal = 8.dp,
                                                                    vertical = 4.dp
                                                                )
                                                            ) {
                                                                Text(
                                                                    "Disconnect",
                                                                    color = Color.Black,
                                                                    fontFamily = InterBold,
                                                                    fontSize = 12.sp
                                                                )
                                                            }
                                                        }
                                                    } else {
                                                        Spacer(modifier = Modifier.height(12.dp))
                                                        Button(
                                                            onClick = {
                                                                if (driveConnectionState !is DriveConnectionState.Loading) {
                                                                    viewModel.startGoogleDriveConnection(
                                                                        context,
                                                                        userId
                                                                    )
                                                                }
                                                            },
                                                            modifier = Modifier.fillMaxWidth(),
                                                            colors = ButtonDefaults.buttonColors(
                                                                containerColor = Color(0xFFFF751F)
                                                            ),
                                                            shape = RoundedCornerShape(8.dp),
                                                            contentPadding = PaddingValues(
                                                                horizontal = 8.dp,
                                                                vertical = 4.dp
                                                            )
                                                        ) {
                                                            if (driveConnectionState is DriveConnectionState.Loading) {
                                                                CircularProgressIndicator(
                                                                    modifier = Modifier.size(
                                                                        16.dp
                                                                    ),
                                                                    color = Color.White,
                                                                    strokeWidth = 2.dp
                                                                )
                                                            } else {
                                                                Text(
                                                                    "Connect Account",
                                                                    color = Color.White,
                                                                    fontFamily = InterBold,
                                                                    fontSize = 12.sp
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(32.dp))

                                        // PIN Section
                                        Text(
                                            text = "Security",
                                            fontSize = if (isMobile) 20.sp else 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Black,
                                            fontFamily = InterBold
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Manage your security PIN for sensitive operations like order cancellation.",
                                            color = Color.Gray,
                                            fontFamily = InterRegular,
                                            fontSize = if (isMobile) 14.sp else 18.sp
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))

                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(
                                                containerColor = Color(0xFFF5F5F5)
                                            ),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .padding(16.dp)
                                                    .fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "Manager PIN",
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.Black,
                                                        fontFamily = InterBold,
                                                        fontSize = if (isMobile) 14.sp else 16.sp
                                                    )
                                                    Text(
                                                        if (managerPin == null) "No PIN set up yet." else "A PIN is active for manager functions.",
                                                        fontSize = if (isMobile) 12.sp else 14.sp,
                                                        color = Color.Gray,
                                                        fontFamily = InterRegular
                                                    )
                                                }

                                                Button(
                                                    onClick = {
                                                        adminPasswordError = null
                                                        showPasswordDialog = true
                                                    },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = Color(0xFFFF751F)
                                                    ),
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = if (isMobile) PaddingValues(horizontal = 8.dp, vertical = 4.dp) else ButtonDefaults.ContentPadding
                                                ) {
                                                    Text(
                                                        if (managerPin == null) "Set up PIN" else "Change PIN",
                                                        color = Color.White,
                                                        fontSize = if (isMobile) 12.sp else 16.sp,
                                                        fontFamily = InterBold
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(32.dp))

                                        Text(
                                            text = "Account Management",
                                            fontSize = if (isMobile) 20.sp else 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Black,
                                            fontFamily = InterBold
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Create and manage employee accounts, roles, and access permissions.",
                                            color = Color.Gray,
                                            fontFamily = InterRegular,
                                            fontSize = if (isMobile) 14.sp else 18.sp
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))

                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(
                                                containerColor = Color(0xFFF5F5F5)
                                            ),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .padding(16.dp)
                                                    .fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "Manage Accounts",
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.Black,
                                                        fontFamily = InterBold,
                                                        fontSize = if (isMobile) 14.sp else 16.sp
                                                    )
                                                    Text(
                                                        "View and edit staff information.",
                                                        fontSize = if (isMobile) 12.sp else 14.sp,
                                                        color = Color.Gray,
                                                        fontFamily = InterRegular
                                                    )
                                                }

                                                Button(
                                                    onClick = {
                                                        if (viewModel.isNetworkAvailable()) {
                                                            onNavigateToManageAccounts()
                                                        } else {
                                                            Toast.makeText(context, "No Internet Access", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = Color(0xFFFF751F)
                                                    ),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        "Manage Accounts",
                                                        color = Color.White,
                                                        fontSize = if (isMobile) 12.sp else 16.sp,
                                                        fontFamily = InterBold
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(32.dp))

                                        Text(
                                            text = "Audit Logs",
                                            fontSize = if (isMobile) 20.sp else 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Black,
                                            fontFamily = InterBold
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Track all system activities, changes, and user actions for security auditing.",
                                            color = Color.Gray,
                                            fontFamily = InterRegular,
                                            fontSize = if (isMobile) 14.sp else 18.sp
                                        )

                                        if (userIsAdmin) {
                                            Spacer(modifier = Modifier.height(16.dp))

                                            Card(
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = CardDefaults.cardColors(
                                                    containerColor = Color(0xFFF5F5F5)
                                                ),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .padding(16.dp)
                                                        .fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            "System Activity",
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color.Black,
                                                            fontFamily = InterBold,
                                                            fontSize = if (isMobile) 14.sp else 16.sp
                                                        )
                                                        Text(
                                                            "Review detailed logs of all operations.",
                                                            fontSize = if (isMobile) 12.sp else 14.sp,
                                                            color = Color.Gray,
                                                            fontFamily = InterRegular
                                                        )
                                                    }

                                                    Button(
                                                        onClick = onNavigateToAuditLog,
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = Color(0xFFFF751F)
                                                        ),
                                                        shape = RoundedCornerShape(8.dp)
                                                    ) {
                                                        Text(
                                                            "View Log",
                                                            color = Color.White,
                                                            fontSize = if (isMobile) 12.sp else 16.sp,
                                                            fontFamily = InterBold
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(16.dp))

                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(
                                                containerColor = Color(0xFFF5F5F5)
                                            ),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .padding(16.dp)
                                                    .fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "Inventory History",
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.Black,
                                                        fontFamily = InterBold,
                                                        fontSize = if (isMobile) 14.sp else 16.sp
                                                    )
                                                    Text(
                                                        "Track stock changes and movement.",
                                                        fontSize = if (isMobile) 12.sp else 14.sp,
                                                        color = Color.Gray,
                                                        fontFamily = InterRegular
                                                    )
                                                }

                                                Button(
                                                    onClick = onNavigateToInventoryHistory,
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = Color(0xFFFF751F)
                                                    ),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        "View History",
                                                        color = Color.White,
                                                        fontSize = if (isMobile) 12.sp else 16.sp,
                                                        fontFamily = InterBold
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (userIsAdmin) {
                                        Spacer(modifier = Modifier.height(32.dp))

                                        Text(
                                            text = "Database Management",
                                            fontSize = if (isMobile) 20.sp else 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Black,
                                            fontFamily = InterBold
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Perform database operations like exporting data local storage.",
                                            color = Color.Gray,
                                            fontFamily = InterRegular,
                                            fontSize = if (isMobile) 14.sp else 18.sp
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))

                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(
                                                containerColor = Color(0xFFF5F5F5)
                                            ),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .padding(16.dp)
                                                    .fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "Maintenance",
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.Black,
                                                        fontFamily = InterBold,
                                                        fontSize = if (isMobile) 14.sp else 16.sp
                                                    )
                                                    Text(
                                                        "Export local database.",
                                                        fontSize = if (isMobile) 12.sp else 14.sp,
                                                        color = Color.Gray,
                                                        fontFamily = InterRegular
                                                    )
                                                }

                                                Button(
                                                    onClick = { viewModel.exportDatabase(userId) },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = Color(0xFFFF751F)
                                                    ),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        "Export",
                                                        color = Color.White,
                                                        fontSize = if (isMobile) 12.sp else 16.sp,
                                                        fontFamily = InterBold
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(32.dp))

                                    Button(
                                        onClick = { showLogoutDialog = true },
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFFE21A22)
                                        ),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Logout,
                                            contentDescription = null,
                                            tint = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            "Log out",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = if (isMobile) 16.sp else 18.sp,
                                            color = Color.White,
                                            fontFamily = InterBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showPasswordDialog) {
            AdminPasswordDialog(
                errorMessage = adminPasswordError,
                onDismiss = { showPasswordDialog = false },
                onConfirm = { password ->
                    scope.launch {
                        val isValid = viewModel.verifyAdminPassword(userId, password)
                        if (isValid) {
                            showPasswordDialog = false
                            pinSetupError = null
                            showPinSetupDialog = true
                        } else {
                            adminPasswordError = "Incorrect password"
                        }
                    }
                }
            )
        }

        if (showPinSetupDialog) {
            PinInputDialog(
                title = "Enter new Manager PIN",
                errorMessage = pinSetupError,
                onDismiss = { showPinSetupDialog = false },
                onPinComplete = { pin ->
                    pendingPin = pin
                    pinSetupError = null
                    showPinSetupDialog = false
                    showPinConfirmDialog = true
                }
            )
        }

        if (showPinConfirmDialog) {
            PinInputDialog(
                title = "Confirm Manager PIN",
                errorMessage = pinSetupError,
                onDismiss = { showPinConfirmDialog = false },
                onPinComplete = { pin ->
                    if (pin == pendingPin) {
                        viewModel.updateManagerPin(userId, pin)
                        showPinConfirmDialog = false
                        scope.launch {
                            snackbarHostState.showSnackbar("PIN updated successfully")
                        }
                    } else {
                        pinSetupError = "PINs do not match. Try again."
                        showPinConfirmDialog = false
                        showPinSetupDialog = true
                    }
                }
            )
        }

        if (showLogoutDialog) {
            LogoutConfirmationDialog(
                onDismiss = { showLogoutDialog = false },
                onConfirm = {
                    showLogoutDialog = false
                    onLogout()
                }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
        )
    }
}

@Composable
fun LogoutConfirmationDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Logout",
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Are you sure you want to log out?",
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(32.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9D9D9)),
                        shape = RoundedCornerShape(25.dp)
                    ) {
                        Text("Cancel", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f).height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE21A22)),
                        shape = RoundedCornerShape(25.dp)
                    ) {
                        Text("Log out", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPasswordDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    errorMessage: String? = null
) {
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Verify Identity",
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = Color.Black,
                    fontFamily = InterBold
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Please enter your password to continue.",
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    fontFamily = DMSansRegular,
                    fontSize = 20.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { if (it.length <= 30) password = it },
                    label = { Text("Password", fontSize = 18.sp, fontFamily = DMSansRegular) },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        val image = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(imageVector = image, contentDescription = null)
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedBorderColor = Color.Black,
                        unfocusedBorderColor = Color.LightGray,
                        focusedLabelColor = Color.Black,
                        unfocusedLabelColor = Color.Gray,
                        focusedTrailingIconColor = Color.Black,
                        unfocusedTrailingIconColor = Color.Gray
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    textStyle = TextStyle(
                        fontSize = 18.sp,
                        fontFamily = DMSansRegular
                    )
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        color = Color.Red,
                        fontSize = 16.sp,
                        fontFamily = DMSansRegular,
                        modifier = Modifier.padding(top = 4.dp).fillMaxWidth(),
                        textAlign = TextAlign.Start
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFD9D9D9),
                            contentColor = Color.Black
                        )
                    ) {
                        Text("Cancel", fontSize = 18.sp, fontFamily = InterBold)
                    }
                    Button(
                        onClick = { onConfirm(password) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        enabled = password.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFF751F),
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFFEFB899),
                            disabledContentColor = Color.White,
                        ),
                    ) {
                        Text("Verify", fontSize = 18.sp, fontFamily = InterBold)
                    }
                }
            }
        }
    }
}

@Composable
fun PinInputDialog(
    title: String,
    onDismiss: () -> Unit,
    onPinComplete: (String) -> Unit,
    errorMessage: String? = null
) {
    var pin by remember { mutableStateOf("") }

    LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            delay(2000)
            pin = ""
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            modifier = Modifier.width(320.dp)
        ) {
            Column(
                modifier = Modifier.padding(top = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Black)
                    }
                }

                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = Color.Black,
                    fontFamily = InterBold,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(32.dp))

                // PIN indicator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    repeat(4) { index ->
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(
                                    if (index < pin.length) Color.Black else Color.LightGray.copy(alpha = 0.5f),
                                    CircleShape
                                )
                        )
                    }
                }

                Box(modifier = Modifier.height(40.dp), contentAlignment = Alignment.Center) {
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            color = Color.Red,
                            fontSize = 16.sp,
                            fontFamily = DMSansRegular,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                val numpad = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("", "0", "backspace")
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 0.5.dp, color = Color.LightGray.copy(alpha = 0.3f))
                ) {
                    numpad.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().height(60.dp)
                        ) {
                            row.forEach { item ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .border(width = 0.5.dp, color = Color.LightGray.copy(alpha = 0.3f))
                                        .clickable(enabled = item.isNotBlank()) {
                                            if (item == "backspace") {
                                                if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                            } else {
                                                if (pin.length < 4) {
                                                    pin += item
                                                    if (pin.length == 4) {
                                                        onPinComplete(pin)
                                                    }
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (item == "backspace") {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Backspace,
                                            contentDescription = "Backspace",
                                            tint = Color.Black
                                        )
                                    } else {
                                        Text(
                                            text = item,
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Normal,
                                            color = Color.Black
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Sidebar(
    modifier: Modifier = Modifier,
    onNavigateToSettings: () -> Unit,
    onNavigateToMenu: () -> Unit,
    onNavigateToInventory: () -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToSales: () -> Unit,
    onNavigateToDashboard: () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NavigationItem("Dashboard", R.drawable.dashboard_icon, false, onClick = onNavigateToDashboard)
        NavigationItem("Menu", R.drawable.menu_icon, false, onClick = onNavigateToMenu)
        NavigationItem("Orders", R.drawable.order_icon, false, onClick = onNavigateToOrders)
        NavigationItem("Inventory", R.drawable.inventory_icon, false, onClick = onNavigateToInventory)
        NavigationItem("Sales", R.drawable.sales_icon, false, onNavigateToSales)
        NavigationItem("Settings", R.drawable.settings_icon, true, onClick = onNavigateToSettings)

        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
fun NavigationItem(
    label: String,
    icon: Int,
    isActive: Boolean,
    onClick: () -> Unit = {}
) {
    val brandOrange = Color(0xFFFF751F)
    val contentColor = if (isActive) brandOrange else Color.Gray
    val bgColor = if (isActive) Color(0xFFFFE5B4).copy(alpha = 0.5f) else Color.Transparent

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        color = bgColor
    ) {
        Row(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = icon),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(30.dp)
            )
            Spacer(modifier = Modifier.width(20.dp))
            Text(text = label, color = contentColor, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
        }
    }
}

@Composable
fun Header(userName: String, onMenuClick: (() -> Unit)? = null) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (onMenuClick != null) {
                    IconButton(onClick = onMenuClick) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Menu",
                            tint = Color(0xFFFF751F),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Text(
                    text = "RAKKI BENTO",
                    fontFamily = FredokaBold,
                    fontWeight = FontWeight.Black,
                    fontSize = 36.sp,
                    style = TextStyle(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFFD6709),
                                Color(0xFFFF751F),
                                Color(0xFFFFBD59)
                            )
                        )
                    )
                )
            }

            if (onMenuClick == null) {
                Text(
                    text = userName,
                    fontFamily = DMSansBold,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF751F),
                    fontSize = 24.sp
                )
            }
        }
    }
    HorizontalDivider(
        thickness = 2.dp,
        color = Color.LightGray
    )
}
