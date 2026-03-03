package com.rakkibento.pos.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.rakkibento.pos.R
import com.rakkibento.pos.data.local.entities.MenuItemEntity
import com.rakkibento.pos.ui.add_order.CategoryChip
import java.io.File

@Composable
fun MenuScreen(
    userName: String,
    userRole: String,
    viewModel: MenuViewModel,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToDashboard: () -> Unit = {},
    onNavigateToInventory: () -> Unit = {},
    onNavigateToOrders: () -> Unit = {},
    onNavigateToMenu: () -> Unit = {},
    onNavigateToSales: () -> Unit = {},
    onNavigateToAddMenu: () -> Unit = {}
) {
    val userIsAdmin = remember(userRole) { userRole.equals("admin", ignoreCase = true) }

    var selectedCategory by remember { mutableStateOf("Bento Bowls") }
    val categories = remember { listOf("Bento Bowls", "Donburi Bowls", "Sauces", "Extra", "Drinks") }

    val menuItems by viewModel.menuItems.collectAsState()
    
    var isEditMode by remember { mutableStateOf(false) }
    val selectedItemIds = remember { mutableStateListOf<String>() }

    var localMenuItems by remember { mutableStateOf<List<MenuItemEntity>>(emptyList()) }

    LaunchedEffect(menuItems, isEditMode) {
        if (!isEditMode) {
            localMenuItems = menuItems
        }
    }

    var showSaveConfirmation by remember { mutableStateOf(false) }
    var showCancelConfirmation by remember { mutableStateOf(false) }

    val filteredActiveItems = remember(selectedCategory, localMenuItems) {
        localMenuItems.filter { it.category?.equals(selectedCategory, ignoreCase = true) == true && it.isActive == 1 }
    }
    val filteredInactiveItems = remember(selectedCategory, localMenuItems) {
        localMenuItems.filter { it.category?.equals(selectedCategory, ignoreCase = true) == true && it.isActive == 0 }
    }

    // Optimization: Use derivedStateOf for complex selection checks
    val hasActiveSelected by remember {
        derivedStateOf { 
            localMenuItems.filter { selectedItemIds.contains(it.firebaseId) }.any { it.isActive == 1 }
        }
    }
    val hasInactiveSelected by remember {
        derivedStateOf { 
            localMenuItems.filter { selectedItemIds.contains(it.firebaseId) }.any { it.isActive == 0 }
        }
    }

    if (showSaveConfirmation) {
        AlertDialog(
            onDismissRequest = { showSaveConfirmation = false },
            title = { Text("Confirm Changes") },
            text = { Text("Are you sure you want to push thru with the changes?") },
            confirmButton = {
                TextButton(onClick = {
                    val toDeactivate = localMenuItems.filter { localItem ->
                        val original = menuItems.find { it.firebaseId == localItem.firebaseId }
                        localItem.isActive == 0 && original?.isActive == 1
                    }.map { it.firebaseId }

                    val toActivate = localMenuItems.filter { localItem ->
                        val original = menuItems.find { it.firebaseId == localItem.firebaseId }
                        localItem.isActive == 1 && original?.isActive == 0
                    }.map { it.firebaseId }

                    if (toDeactivate.isNotEmpty()) viewModel.deleteMenuItems(toDeactivate)
                    if (toActivate.isNotEmpty()) viewModel.activateMenuItems(toActivate)

                    isEditMode = false
                    selectedItemIds.clear()
                    showSaveConfirmation = false
                }) {
                    Text("YES")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveConfirmation = false }) {
                    Text("NO")
                }
            }
        )
    }

    if (showCancelConfirmation) {
        AlertDialog(
            onDismissRequest = { showCancelConfirmation = false },
            title = { Text("Revert Changes") },
            text = { Text("Are you sure you want to revert all changes made during this edit?") },
            confirmButton = {
                TextButton(onClick = {
                    localMenuItems = menuItems
                    selectedItemIds.clear()
                    isEditMode = false
                    showCancelConfirmation = false
                }) {
                    Text("YES")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirmation = false }) {
                    Text("NO")
                }
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val isMobile = screenWidth < 600.dp
        val isCompact = screenWidth < 900.dp

        Column(modifier = Modifier.fillMaxSize()) {
            Header(userName = userName)

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
            ) {
                if (!isMobile) {
                    Sidebar(
                        modifier = Modifier.width(if (isCompact) 200.dp else 240.dp),
                        onNavigateToSettings = onNavigateToSettings,
                        onNavigateToDashboard = onNavigateToDashboard,
                        onNavigateToInventory = onNavigateToInventory,
                        onNavigateToOrders = onNavigateToOrders,
                        onNavigateToMenu = onNavigateToMenu,
                        onNavigateToSales = onNavigateToSales,
                        userIsAdmin = userIsAdmin
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFf3f4f0))
                        .padding(horizontal = if (isMobile) 16.dp else 24.dp)
                ) {
                    Text(
                        text = "MENU",
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.Black,
                        modifier = Modifier.padding(bottom = 8.dp, top = 12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            categories.forEach { category ->
                                CategoryChip(
                                    label = category.uppercase(),
                                    isSelected = selectedCategory.equals(category, ignoreCase = true),
                                    onClick = { selectedCategory = category }
                                )
                            }
                        }

                        if (userIsAdmin) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (isEditMode) {
                                    val actionText = when {
                                        hasActiveSelected -> "DELETE"
                                        hasInactiveSelected -> "ENABLE"
                                        else -> "CANCEL"
                                    }
                                    val actionColor = when {
                                        hasActiveSelected -> Color(0xFFFF2E2E)
                                        hasInactiveSelected -> Color(0xFF4CAF50)
                                        else -> Color.Gray
                                    }

                                    Button(
                                        onClick = {
                                            if (selectedItemIds.isEmpty()) {
                                                showCancelConfirmation = true
                                            } else {
                                                if (hasActiveSelected) {
                                                    localMenuItems = localMenuItems.map { 
                                                        if (selectedItemIds.contains(it.firebaseId)) it.copy(isActive = 0) else it 
                                                    }
                                                } else if (hasInactiveSelected) {
                                                    localMenuItems = localMenuItems.map { 
                                                        if (selectedItemIds.contains(it.firebaseId)) it.copy(isActive = 1) else it 
                                                    }
                                                }
                                                selectedItemIds.clear()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = actionColor),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Text(actionText, fontWeight = FontWeight.Bold, color = Color.White)
                                    }

                                    Button(
                                        onClick = { showSaveConfirmation = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7ED957)),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp), tint = Color.White)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("SAVE", fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = { isEditMode = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFBD59)),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Edit, null, modifier = Modifier.size(18.dp), tint = Color.White)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("EDIT", fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (isMobile) 2 else if (isCompact) 3 else 4),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White, shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                            .padding(16.dp)
                    ) {
                        if (isEditMode) {
                            item(key = "add_menu_card") { AddMenuItemCard(onClick = onNavigateToAddMenu) }
                        }
                        
                        // Optimization: Use keys for list items
                        items(filteredActiveItems, key = { it.firebaseId }) { item ->
                            val isSelected = selectedItemIds.contains(item.firebaseId)
                            val isCheckboxEnabled = !hasInactiveSelected || isSelected
                            MenuGridItem(
                                item = item,
                                isEditMode = isEditMode,
                                isSelected = isSelected,
                                enabled = isCheckboxEnabled,
                                onSelectChange = { checked ->
                                    if (checked) selectedItemIds.add(item.firebaseId)
                                    else selectedItemIds.remove(item.firebaseId)
                                }
                            )
                        }

                        if (filteredInactiveItems.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "inactive_header") {
                                Column {
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), thickness = 2.dp, color = Color.LightGray)
                                    Text("INACTIVE ITEMS", fontWeight = FontWeight.Bold, color = Color.Gray, fontSize = 14.sp)
                                    Spacer(modifier = Modifier.height(16.dp))
                                }
                            }
                            items(filteredInactiveItems, key = { it.firebaseId }) { item ->
                                val isSelected = selectedItemIds.contains(item.firebaseId)
                                val isCheckboxEnabled = !hasActiveSelected || isSelected
                                MenuGridItem(
                                    item = item,
                                    isEditMode = isEditMode,
                                    isSelected = isSelected,
                                    enabled = isCheckboxEnabled,
                                    onSelectChange = { checked ->
                                        if (checked) selectedItemIds.add(item.firebaseId)
                                        else selectedItemIds.remove(item.firebaseId)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddMenuItemCard(onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFBD59)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(215.dp)
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("ADD MENU", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black, textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 32.sp)
            Spacer(modifier = Modifier.height(12.dp))
            Box(modifier = Modifier.size(60.dp).background(Color.White, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(40.dp), tint = Color(0xFFFFBD59))
            }
        }
    }
}

@Composable
fun MenuGridItem(
    item: MenuItemEntity,
    isEditMode: Boolean = false,
    isSelected: Boolean = false,
    enabled: Boolean = true,
    onSelectChange: (Boolean) -> Unit = {}
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = if (item.isActive == 1) Color.White else Color(0xFFF5F5F5)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).border(1.dp, Color.LightGray, shape = RoundedCornerShape(12.dp))
    ) {
        Box {
            Column(modifier = Modifier.padding(12.dp)) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(150.dp).background(Color(0xFFF0F0F0), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val imageSource = remember(item.imagePath, item.imageUrl) {
                        if (!item.imagePath.isNullOrEmpty()) File(item.imagePath) else item.imageUrl
                    }
                    AsyncImage(
                        model = imageSource,
                        contentDescription = item.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        error = painterResource(R.drawable.ic_launcher_foreground),
                        placeholder = painterResource(R.drawable.ic_launcher_foreground),
                        alpha = if (item.isActive == 1) 1f else 0.5f
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(text = item.name.uppercase(), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (item.isActive == 1) Color.Black else Color.Gray, modifier = Modifier.weight(1f))
                    Text(text = "₱${item.price.toInt()}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (item.isActive == 1) Color.Black else Color.Gray)
                }
            }
            if (isEditMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = onSelectChange,
                    enabled = enabled,
                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
                    colors = CheckboxDefaults.colors(checkedColor = Color(0xFFFF751F), uncheckedColor = Color.LightGray)
                )
            }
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
    userIsAdmin: Boolean
) {
    Column(modifier = modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NavigationItem("Dashboard", R.drawable.dashboard_icon, false, onClick = onNavigateToDashboard)
        NavigationItem("Menu", R.drawable.menu_icon, true, onClick = onNavigateToMenu)
        NavigationItem("Orders", R.drawable.order_icon, false, onClick = onNavigateToOrders)
        NavigationItem("Inventory", R.drawable.inventory_icon, false, onClick = onNavigateToInventory)
        NavigationItem("Sales", R.drawable.sales_icon, false, onClick = onNavigateToSales)
        NavigationItem("Settings", R.drawable.settings_icon, false, onClick = onNavigateToSettings)
        if (userIsAdmin) NavigationItem("Admin Panel", R.drawable.ic_launcher_foreground, false)
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
fun NavigationItem(label: String, icon: Int, isActive: Boolean, onClick: () -> Unit = {}) {
    val brandOrange = Color(0xFFFF751F)
    val contentColor = if (isActive) brandOrange else Color.Gray
    val bgColor = if (isActive) Color(0xFFFFE5B4).copy(alpha = 0.5f) else Color.Transparent
    Surface(modifier = Modifier.fillMaxWidth().clickable { onClick() }, shape = RoundedCornerShape(12.dp), color = bgColor) {
        Row(modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painter = painterResource(id = icon), contentDescription = null, tint = contentColor, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(16.dp))
            Text(text = label, color = contentColor, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
    }
}

@Composable
fun Header(userName: String) {
    Surface(modifier = Modifier.fillMaxWidth(), color = Color.White) {
        Row(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(text = "RAKKI BENTO", fontWeight = FontWeight.Black, color = Color(0xFFFF751F), fontSize = 24.sp)
            Text(text = userName, fontWeight = FontWeight.Bold, color = Color(0xFFFF751F), fontSize = 18.sp)
        }
    }
    HorizontalDivider(thickness = 2.dp, color = Color.LightGray)
}
