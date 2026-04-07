package com.rakkibento.pos.ui.manage_accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rakkibento.pos.R
import com.rakkibento.pos.data.local.entities.UserEntity
import com.rakkibento.pos.ui.settings.AdminPasswordDialog
import com.rakkibento.pos.ui.settings.PinInputDialog
import com.rakkibento.pos.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ManageAccountScreen(
    userName: String,
    userRole: String,
    userId: String,
    viewModel: ManageAccountViewModel,
    onBack: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToMenu: () -> Unit = {},
    onNavigateToInventory: () -> Unit = {},
    onNavigateToOrders: () -> Unit = {},
    onNavigateToDashboard: () -> Unit,
    onNavigateToSales: () -> Unit
) {
    val staffList by viewModel.staffList.collectAsState()
    val updateStatus by viewModel.updateStatus.collectAsState()
    val managerPin by viewModel.managerPin.collectAsState()

    var selectedUser by remember { mutableStateOf<UserEntity?>(null) }
    var showUserDialog by remember { mutableStateOf(false) }
    var showAddAccountDialog by remember { mutableStateOf(false) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val displayedStaff = remember(staffList, userRole) {
        staffList.filter { staff ->
            val roleOk = if (userRole.equals("manager", ignoreCase = true)) {
                !staff.role.equals("admin", ignoreCase = true)
            } else true
            
            val statusOk = if (!userRole.equals("admin", ignoreCase = true)) {
                staff.isActive == 1
            } else true
            
            roleOk && statusOk
        }.sortedWith(
            compareByDescending<UserEntity> { it.isActive }
                .thenBy { it.username.lowercase() }
        )
    }

    LaunchedEffect(updateStatus) {
        if (updateStatus != null) {
            delay(5000)
            viewModel.clearUpdateStatus()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val screenWidth = maxWidth
            val isCompact = screenWidth < 900.dp
            val isMobileDevice = screenWidth < 600.dp

            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = isMobileDevice,
                drawerContent = {
                    if (isMobileDevice) {
                        ModalDrawerSheet(
                            drawerContainerColor = Color.White,
                            modifier = Modifier.width(280.dp)
                        ) {
                            Text(
                                text = userName,
                                fontFamily = DMSansBold,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFF751F),
                                fontSize = 24.sp,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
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
                                onNavigateToMenu = { 
                                    onNavigateToMenu()
                                    scope.launch { drawerState.close() }
                                },
                                onNavigateToOrders = { 
                                    onNavigateToOrders()
                                    scope.launch { drawerState.close() }
                                },
                                onNavigateToSales = { 
                                    onNavigateToSales()
                                    scope.launch { drawerState.close() }
                                },
                            )
                        }
                    }
                }
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Header(
                        userName = userName,
                        onMenuClick = if (isMobileDevice) {
                            { scope.launch { drawerState.open() } }
                        } else null
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White)
                    ) {
                        if (!isMobileDevice) {
                            Sidebar(
                                modifier = Modifier.width(if (isCompact) 200.dp else 250.dp),
                                onNavigateToSettings = onNavigateToSettings,
                                onNavigateToDashboard = onNavigateToDashboard,
                                onNavigateToInventory = onNavigateToInventory,
                                onNavigateToOrders = onNavigateToOrders,
                                onNavigateToMenu = onNavigateToMenu,
                                onNavigateToSales = onNavigateToSales,
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFFf3f4f0))
                                .padding(horizontal = if (isMobileDevice) 16.dp else 24.dp)
                        ) {
                            Text(
                                text = "SETTINGS",
                                fontSize = if (isMobileDevice) 32.sp else 50.sp,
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
                                        .padding(if (isMobileDevice) 16.dp else 24.dp)
                                ) {
                                    if (isMobileDevice) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(onClick = onBack) {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = "Back",
                                                        tint = Color.Black,
                                                        modifier = Modifier.size(24.dp),
                                                    )
                                                }
                                                Text(
                                                    text = "ACCOUNTS",
                                                    fontSize = 24.sp,
                                                    fontFamily = InterBold,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.Black
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(16.dp))
                                            Button(
                                                onClick = { showAddAccountDialog = true },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFBD59)),
                                                shape = RoundedCornerShape(20.dp),
                                                modifier = Modifier.fillMaxWidth(),
                                                contentPadding = PaddingValues(vertical = 12.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text("Add Account", fontWeight = FontWeight.Bold, color = Color.White, fontFamily = InterBold, fontSize = 16.sp)
                                                }
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(onClick = onBack) {
                                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.Black, modifier = Modifier.size(32.dp))
                                                }
                                                Text("MANAGE ACCOUNTS", fontSize = 32.sp, fontFamily = InterBold, fontWeight = FontWeight.Bold, color = Color.Black)
                                            }
                                            Button(
                                                onClick = { showAddAccountDialog = true },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFBD59)),
                                                shape = RoundedCornerShape(20.dp),
                                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(24.dp), tint = Color.White)
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text("Add Account", fontWeight = FontWeight.Bold, color = Color.White, fontFamily = InterBold, fontSize = 18.sp)
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(24.dp))

                                    if (!isMobileDevice) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFFF5F5F5), RoundedCornerShape(24.dp))
                                                .padding(vertical = 12.dp, horizontal = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Name", modifier = Modifier.weight(1.5f), fontSize = 16.sp, fontFamily = InterBold, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = Color.Black)
                                            Text("Role", modifier = Modifier.weight(1f), fontSize = 16.sp, fontFamily = InterBold, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = Color.Black)
                                            Text("Username", modifier = Modifier.weight(1f), fontSize = 16.sp, fontFamily = InterBold, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = Color.Black)
                                            Text("Status", modifier = Modifier.weight(1f), fontSize = 16.sp, fontFamily = InterBold, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = Color.Black)
                                            Text("Last Login", modifier = Modifier.weight(1.5f), fontSize = 16.sp, fontFamily = InterBold, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = Color.Black)
                                        }
                                    }

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        val activeStaff = displayedStaff.filter { it.isActive == 1 }
                                        val inactiveStaff = displayedStaff.filter { it.isActive == 0 }

                                        activeStaff.forEach { staff ->
                                            StaffRow(staff, isMobileDevice) {
                                                selectedUser = staff
                                                showUserDialog = true
                                            }
                                            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                                        }

                                        if (inactiveStaff.isNotEmpty()) {
                                            inactiveStaff.forEach { staff ->
                                                StaffRow(staff, isMobileDevice) {
                                                    selectedUser = staff
                                                    showUserDialog = true
                                                }
                                                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showUserDialog && selectedUser != null) {
                UserInformationDialog(
                    user = selectedUser!!,
                    currentUserRole = userRole,
                    currentUserId = userId,
                    managerPin = managerPin,
                    onDismiss = { showUserDialog = false },
                    viewModel = viewModel,
                    updateStatus = updateStatus,
                    isMobile = isMobileDevice
                )
            }

            if (showAddAccountDialog) {
                AddAccountDialog(
                    currentUserRole = userRole,
                    onDismiss = { showAddAccountDialog = false },
                    viewModel = viewModel,
                    updateStatus = updateStatus,
                    isMobile = isMobileDevice
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAccountDialog(
    currentUserRole: String,
    onDismiss: () -> Unit,
    viewModel: ManageAccountViewModel,
    updateStatus: String?,
    isMobile: Boolean = false
) {
    val isCurrentUserAdmin = currentUserRole.equals("admin", ignoreCase = true)

    val roles = if (isCurrentUserAdmin) {
        listOf("Admin", "Manager", "Staff")
    } else {
        listOf("Manager", "Staff")
    }

    var role by remember { mutableStateOf(roles.first()) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val isAdminRole = role.equals("admin", ignoreCase = true)

    LaunchedEffect(updateStatus) {
        if (updateStatus?.contains("success", ignoreCase = true) == true) {
            delay(2000)
            onDismiss()
        }
    }

    LaunchedEffect(validationError) {
        if (validationError != null) {
            delay(5000)
            validationError = null
        }
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color(0xFFF5F5F5),
        unfocusedContainerColor = Color(0xFFF5F5F5),
        focusedBorderColor = Color.Transparent,
        unfocusedBorderColor = Color.Transparent,
        focusedTextColor = Color.Black,
        unfocusedTextColor = Color.Black
    )
    val textFieldStyle = TextStyle(
        fontSize = if (isMobile) 16.sp else 18.sp,
        fontFamily = DMSansRegular,
        fontWeight = FontWeight.Normal
    )

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.width(450.dp).padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp).verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Add Account",
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isMobile) 20.sp else 24.sp,
                    fontFamily = InterBold,
                    color = Color.Black
                )
                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f), thickness = 1.dp, modifier = Modifier.padding(vertical = 12.dp))

                Text("Role", fontWeight = FontWeight.Bold, fontSize = if (isMobile) 16.sp else 20.sp, fontFamily = DMSansBold, color = Color.Black, modifier = Modifier.padding(start = 8.dp))
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    OutlinedTextField(
                        value = role,
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFFF5F5F5),
                            unfocusedContainerColor = Color(0xFFF5F5F5),
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            focusedTrailingIconColor = Color.Black,
                            unfocusedTrailingIconColor = Color.Black
                        ),
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        textStyle = textFieldStyle
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.background(Color.White)
                    ) {
                        roles.forEach { selectionOption ->
                            DropdownMenuItem(
                                text = { Text(selectionOption, color = Color.Black, fontFamily = DMSansRegular, fontSize = if (isMobile) 16.sp else 18.sp) },
                                onClick = {
                                    role = selectionOption
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                Text("Username", fontWeight = FontWeight.Bold, fontFamily = DMSansBold, fontSize = if (isMobile) 16.sp else 20.sp, color = Color.Black, modifier = Modifier.padding(start = 8.dp))
                if (!isAdminRole) {
                    Text(
                        "Login email will be: $username@rakkibento.com",
                        fontSize = if (isMobile) 12.sp else 14.sp,
                        color = Color.Gray,
                        fontFamily = DMSansRegular,
                        modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
                    )
                }
                OutlinedTextField(
                    value = username,
                    onValueChange = { if (it.length <= 30) username = it.lowercase() },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = textFieldColors,
                    singleLine = true,
                    textStyle = textFieldStyle
                )

                Text("Password", fontWeight = FontWeight.Bold, fontFamily = DMSansBold ,fontSize = if (isMobile) 16.sp else 20.sp, color = Color.Black, modifier = Modifier.padding(start = 8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { if (it.length <= 30) password = it },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    placeholder = { Text("*******") },
                    shape = RoundedCornerShape(12.dp),
                    colors = textFieldColors,
                    singleLine = true,
                    textStyle = textFieldStyle
                )

                Text("Confirm Password", fontWeight = FontWeight.Bold, fontFamily = DMSansBold, fontSize = if (isMobile) 16.sp else 20.sp, color = Color.Black, modifier = Modifier.padding(start = 8.dp))
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { if (it.length <= 30) confirmPassword = it },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    placeholder = { Text("*******") },
                    shape = RoundedCornerShape(12.dp),
                    colors = textFieldColors,
                    singleLine = true,
                    textStyle = textFieldStyle
                )

                Spacer(modifier = Modifier.height(12.dp))

                val displayError = validationError ?: updateStatus
                if (displayError != null) {
                    Text(
                        text = displayError,
                        color = if (displayError.contains("success", ignoreCase = true)) Color(0xFF4CAF50) else Color.Red,
                        fontSize = if (isMobile) 12.sp else 16.sp,
                        fontFamily = DMSansRegular,
                        modifier = Modifier.padding(bottom = 8.dp).fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9D9D9)),
                        shape = RoundedCornerShape(25.dp)
                    ) {
                        Text("Cancel", color = Color.Gray, fontWeight = FontWeight.Bold, fontFamily = InterBold, fontSize = if (isMobile) 14.sp else 18.sp)
                    }
                    Button(
                        onClick = {
                            when {
                                username.isBlank() || password.isBlank() || confirmPassword.isBlank() -> {
                                    validationError = "All fields are required"
                                }
                                password != confirmPassword -> {
                                    validationError = "Passwords do not match"
                                } 
                                password.length < 6 -> {
                                    validationError = "Password must be at least 6 characters"
                                } else -> {
                                    viewModel.addUser(
                                        username = username,
                                        role = role,
                                        password = password
                                    )
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF751F)),
                        shape = RoundedCornerShape(25.dp)
                    ) {
                        Text("Add", color = Color.White, fontWeight = FontWeight.Bold, fontFamily = InterBold, fontSize = if (isMobile) 14.sp else 18.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserInformationDialog(
    user: UserEntity,
    currentUserRole: String,
    currentUserId: String,
    managerPin: String?,
    onDismiss: () -> Unit,
    viewModel: ManageAccountViewModel,
    updateStatus: String?,
    isMobile: Boolean = false
) {
    var role by remember { mutableStateOf(user.role.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }) }
    var username by remember { mutableStateOf(user.username) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var isActive by remember { mutableStateOf(user.isActive == 1) }
    var expanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    
    val roles = if (currentUserRole.equals("manager", ignoreCase = true)) {
        listOf("Manager", "Staff")
    } else {
        listOf("Admin", "Manager", "Staff")
    }

    var showPinDialog by remember { mutableStateOf(false) }
    var showPasswordVerifyDialog by remember { mutableStateOf(false) }
    var pinDialogPurpose by remember { mutableStateOf("") } // "password" or "deactivate"
    var pinError by remember { mutableStateOf<String?>(null) }
    var adminPasswordError by remember { mutableStateOf<String?>(null) }

    var showDeactivateConfirm by remember { mutableStateOf(false) }
    var showNewPasswordDialog by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    LaunchedEffect(updateStatus) {
        if (updateStatus?.contains("success", ignoreCase = true) == true) {
            delay(2000)
            onDismiss()
        }
    }

    LaunchedEffect(validationError) {
        if (validationError != null) {
            delay(5000)
            validationError = null
        }
    }

    LaunchedEffect(pinError) {
        if (pinError != null) {
            delay(5000)
            pinError = null
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.width(450.dp).padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp).verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "User Information",
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isMobile) 20.sp else 24.sp,
                    fontFamily = InterBold,
                    color = Color.Black
                )
                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f), thickness = 1.dp, modifier = Modifier.padding(vertical = 12.dp))

                Text("Role", fontWeight = FontWeight.Bold, fontFamily = DMSansBold, fontSize = if (isMobile) 16.sp else 20.sp, color = Color.Black, modifier = Modifier.padding(start = 8.dp))
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    OutlinedTextField(
                        value = role,
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFFF5F5F5),
                            unfocusedContainerColor = Color(0xFFF5F5F5),
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            focusedTrailingIconColor = Color.Black,
                            unfocusedTrailingIconColor = Color.Black
                        ),
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        textStyle = TextStyle(
                            fontSize = if (isMobile) 14.sp else 18.sp,
                            fontFamily = DMSansRegular,
                            fontWeight = FontWeight.Normal
                        )
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.background(Color.White)
                    ) {
                        roles.forEach { selectionOption ->
                            DropdownMenuItem(
                                text = { Text(selectionOption, color = Color.Black, fontFamily = DMSansRegular, fontSize = if (isMobile) 14.sp else 18.sp) },
                                onClick = {
                                    role = selectionOption
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                Text("Username", fontWeight = FontWeight.Bold, fontFamily = DMSansBold, fontSize = if (isMobile) 16.sp else 20.sp, color = Color.Black, modifier = Modifier.padding(start = 8.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = { if (it.length <= 30) username = it.lowercase() },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFFF5F5F5),
                        unfocusedContainerColor = Color(0xFFF5F5F5),
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black
                    ),
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = if (isMobile) 14.sp else 18.sp,
                        fontFamily = DMSansRegular,
                        fontWeight = FontWeight.Normal
                    )
                )

                Text("Reset Password", fontWeight = FontWeight.Bold, fontFamily = DMSansBold, fontSize = if (isMobile) 16.sp else 20.sp, color = Color.Black, modifier = Modifier.padding(start = 8.dp))
                OutlinedTextField(
                    value = if (password.isNotEmpty()) "********" else "",
                    onValueChange = { },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).clickable {
                        pinDialogPurpose = "password"
                        if (managerPin != null) showPinDialog = true else showPasswordVerifyDialog = true
                    },
                    readOnly = true,
                    enabled = false,
                    placeholder = { Text("*******") },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledContainerColor = Color(0xFFF5F5F5),
                        disabledBorderColor = Color.Transparent,
                        disabledPlaceholderColor = Color.Gray,
                        disabledTextColor = Color.Black
                    ),
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = if (isMobile) 14.sp else 18.sp,
                        fontFamily = DMSansRegular,
                        fontWeight = FontWeight.Normal
                    )
                )

                if (password.isNotEmpty()) {
                    Text("Confirm Password", fontWeight = FontWeight.Bold, fontFamily = DMSansBold, fontSize = if (isMobile) 16.sp else 20.sp, color = Color.Black, modifier = Modifier.padding(start = 8.dp))
                    OutlinedTextField(
                        value = "********",
                        onValueChange = { },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        readOnly = true,
                        enabled = false,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledContainerColor = Color(0xFFF5F5F5),
                            disabledBorderColor = Color.Transparent,
                            disabledPlaceholderColor = Color.Gray,
                            disabledTextColor = Color.Black
                        ),
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = if (isMobile) 14.sp else 18.sp,
                            fontFamily = DMSansRegular,
                            fontWeight = FontWeight.Normal
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Deactivate", fontWeight = FontWeight.Bold, fontFamily = DMSansBold, fontSize = if (isMobile) 16.sp else 20.sp, color = Color.Black, modifier = Modifier.padding(start = 8.dp))
                    Switch(
                        checked = !isActive,
                        onCheckedChange = { 
                            if (it) {
                                showDeactivateConfirm = true
                            } else {
                                isActive = true
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFFFFBD59),
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color.Gray
                        )
                    )
                }

                val displayError = validationError ?: updateStatus
                if (displayError != null) {
                    Text(
                        text = displayError,
                        color = if (displayError.contains("success", ignoreCase = true)) Color(0xFF4CAF50) else Color.Red,
                        fontSize = if (isMobile) 12.sp else 16.sp,
                        fontFamily = DMSansRegular,
                        modifier = Modifier.padding(bottom = 8.dp).fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9D9D9)),
                        shape = RoundedCornerShape(25.dp)
                    ) {
                        Text("Cancel", color = Color.Gray, fontWeight = FontWeight.Bold, fontFamily = InterBold, fontSize = if (isMobile) 14.sp else 18.sp)
                    }
                    Button(
                        onClick = {
                            when {
                                username.isBlank() -> {
                                    validationError = "Username is required"
                                }
                                password.isNotEmpty() && password.length < 6 -> {
                                    validationError = "Password must be at least 6 characters"
                                }
                                password.isNotEmpty() && password != confirmPassword -> {
                                    validationError = "Passwords do not match"
                                }
                                else -> {
                                    viewModel.updateUser(user, username, role, password.ifEmpty { null }, if (isActive) 1 else 0)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE21A22)),
                        shape = RoundedCornerShape(25.dp)
                    ) {
                        Text("Confirm", color = Color.White, fontWeight = FontWeight.Bold, fontFamily = InterBold, fontSize = if (isMobile) 14.sp else 18.sp)
                    }
                }
            }
        }

        if (showDeactivateConfirm) {
            Dialog(onDismissRequest = { showDeactivateConfirm = false }) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.width(450.dp).padding(16.dp)
                ) {
                    Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Deactivate Account?", fontWeight = FontWeight.Bold, fontSize = if (isMobile) 20.sp else 24.sp, color = Color.Black, fontFamily = InterBold)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth(), color = Color.LightGray.copy(alpha = 0.5f), thickness = 2.dp)
                        Text(
                            "This action will immediately deactivate the user's account and cannot be undone. Any unsaved progress on the current order may be lost. Are you sure?",
                            textAlign = TextAlign.Center,
                            fontSize = if (isMobile) 14.sp else 16.sp,
                            fontFamily = DMSansRegular,
                            color = Color.Black
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = { showDeactivateConfirm = false },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9D9D9)),
                                shape = RoundedCornerShape(25.dp)
                            ) {
                                Text("Cancel", color = Color.Gray, fontWeight = FontWeight.Bold, fontFamily = InterBold, fontSize = if (isMobile) 14.sp else 18.sp)
                            }
                            Button(
                                onClick = {
                                    showDeactivateConfirm = false
                                    pinDialogPurpose = "deactivate"
                                    if (managerPin != null) showPinDialog = true else showPasswordVerifyDialog = true
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE21A22)),
                                shape = RoundedCornerShape(25.dp)
                            ) {
                                Text("Confirm", color = Color.White, fontWeight = FontWeight.Bold, fontFamily = InterBold, fontSize = if (isMobile) 14.sp else 18.sp)
                            }
                        }
                    }
                }
            }
        }

        if (showNewPasswordDialog) {
            var newPassword by remember { mutableStateOf("") }
            var confirmNewPassword by remember { mutableStateOf("") }
            var passwordError by remember { mutableStateOf<String?>(null) }

            Dialog(onDismissRequest = { showNewPasswordDialog = false }) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.width(450.dp).padding(16.dp)
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Text("Enter New Password", fontWeight = FontWeight.Bold, fontSize = if (isMobile) 16.sp else 20.sp, fontFamily = InterBold, color = Color.Black)
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = { if (it.length <= 30) newPassword = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("New Password", color = Color.Black, fontFamily = DMSansRegular, fontSize = if (isMobile) 14.sp else 18.sp) },
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Black,
                                unfocusedBorderColor = Color.Gray,
                                focusedTextColor = Color.Black,
                                unfocusedTextColor = Color.Black,
                                cursorColor = Color.Black,
                            ),
                            textStyle = TextStyle(
                                fontSize = if (isMobile) 14.sp else 18.sp,
                                fontFamily = DMSansRegular,
                                fontWeight = FontWeight.Normal
                            ),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = confirmNewPassword,
                            onValueChange = { if (it.length <= 30) confirmNewPassword = it; passwordError = null },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Confirm Password", color = Color.Black, fontFamily = DMSansRegular, fontSize = if (isMobile) 14.sp else 18.sp) },
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = if (passwordError != null) Color.Red else Color.Black,
                                unfocusedBorderColor = if (passwordError != null) Color.Red else Color.Gray,
                                focusedTextColor = Color.Black,
                                unfocusedTextColor = Color.Black,
                                cursorColor = Color.Black,
                            ),
                            textStyle = TextStyle(
                                fontSize = if (isMobile) 14.sp else 18.sp,
                                fontFamily = DMSansRegular,
                                fontWeight = FontWeight.Normal
                            ),
                            singleLine = true
                        )

                        if (passwordError != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = passwordError!!,
                                color = Color.Red,
                                fontSize = if (isMobile) 12.sp else 14.sp,
                                fontFamily = DMSansRegular,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = { showNewPasswordDialog = false },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9D9D9)),
                                shape = RoundedCornerShape(25.dp)
                            ) {
                                Text("Cancel", color = Color.Gray, fontWeight = FontWeight.Bold, fontFamily = InterBold, fontSize = if (isMobile) 14.sp else 18.sp)
                            }
                            Button(
                                onClick = {
                                    when {
                                        newPassword.isBlank() -> {
                                            passwordError = "Password cannot be empty"
                                        }
                                        newPassword.length < 6 -> {
                                            passwordError = "Password must be at least 6 characters"
                                        }
                                        newPassword != confirmNewPassword -> {
                                            passwordError = "Passwords do not match"
                                        }
                                        else -> {
                                            password = newPassword
                                            confirmPassword = confirmNewPassword
                                            showNewPasswordDialog = false
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF751F)),
                                shape = RoundedCornerShape(25.dp)
                            ) {
                                Text("Set", color = Color.White, fontWeight = FontWeight.Bold, fontFamily = InterBold, fontSize = if (isMobile) 14.sp else 18.sp)
                            }
                        }
                    }
                }
            }
        }

        if (showPinDialog) {
            PinInputDialog(
                title = if (pinDialogPurpose == "password") "Reset Password" else "Deactivate Account",
                onDismiss = { showPinDialog = false },
                errorMessage = pinError,
                onPinComplete = { pin ->
                    if (pin == managerPin) {
                        showPinDialog = false
                        pinError = null
                        if (pinDialogPurpose == "password") {
                            showNewPasswordDialog = true
                        } else {
                            isActive = false
                        }
                    } else {
                        pinError = "Incorrect PIN"
                    }
                },
                isMobile = isMobile
            )
        }
        
        if (showPasswordVerifyDialog) {
            AdminPasswordDialog(
                onDismiss = { showPasswordVerifyDialog = false },
                isMobile = isMobile,
                errorMessage = adminPasswordError,
                onConfirm = { pwd ->
                    scope.launch {
                        val isValid = viewModel.verifyAdminPassword(currentUserId, pwd)
                        if (isValid) {
                            showPasswordVerifyDialog = false
                            if (pinDialogPurpose == "password") showNewPasswordDialog = true else isActive = false
                        } else {
                            adminPasswordError = "Incorrect password"
                        }
                    }
                }
            )
        }
    }
}

@Composable
fun StaffRow(staff: UserEntity, isMobile: Boolean = false, onClick: () -> Unit) {
    val dateFormatter = SimpleDateFormat("MM/dd/yyyy hh:mm a", Locale.getDefault())
    val lastLoginStr = staff.lastLogin?.let { dateFormatter.format(Date(it)) } ?: "Never"
    val isActive = staff.isActive == 1

    if (isMobile) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = staff.username, fontFamily = DMSansBold, fontSize = 16.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = staff.role.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }, fontFamily = DMSansRegular, fontSize = 14.sp, color = Color.Gray)
            }

            Surface(
                color = if (isActive) Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (isActive) "Active" else "Inactive",
                    color = if (isActive) Color(0xFF4CAF50) else Color(0xFFE53935),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    fontSize = 12.sp,
                    fontFamily = DMSansBold,
                )
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(vertical = 16.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(staff.username, modifier = Modifier.weight(1.5f), fontFamily = DMSansRegular, fontSize = 16.sp, textAlign = TextAlign.Center, color = Color.Black)
            Text(staff.role.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }, modifier = Modifier.weight(1f), fontFamily = DMSansRegular, fontSize = 16.sp, textAlign = TextAlign.Center, color = Color.Black)
            Text(staff.username, modifier = Modifier.weight(1f), fontFamily = DMSansRegular, fontSize = 16.sp, textAlign = TextAlign.Center, color = Color.Black)
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Surface(color = if (isActive) Color(0xFFE8F5E9) else Color(0xFFFFEBEE), shape = RoundedCornerShape(16.dp)) {
                    Text(
                        text = if (isActive) "Active" else "Inactive",
                        color = if (isActive) Color(0xFF4CAF50) else Color(0xFFE53935),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), fontSize = 16.sp, fontFamily = DMSansRegular, fontWeight = FontWeight.Medium
                    )
                }
            }
            Text(lastLoginStr, modifier = Modifier.weight(1.5f), fontFamily = DMSansRegular, fontSize = 16.sp, textAlign = TextAlign.Center, color = Color.Black)
        }
    }
}

@Composable
fun Sidebar(
    modifier: Modifier = Modifier,
    onNavigateToSettings: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    onNavigateToInventory: () -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToMenu: () -> Unit,
    onNavigateToSales: () -> Unit,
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
        NavigationItem("Sales", R.drawable.sales_icon, false, onClick = onNavigateToSales)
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
fun Header(
    userName: String,
    onMenuClick: (() -> Unit)? = null
) {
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
