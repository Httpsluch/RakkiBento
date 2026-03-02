package com.rakkibento.pos.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakkibento.pos.R
import com.rakkibento.pos.data.local.entities.MenuItemEntity
import com.rakkibento.pos.ui.add_order.CategoryChip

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
    onNavigateToSales: () -> Unit = {}
) {
    val userIsAdmin = userRole.equals("admin", ignoreCase = true)

    var selectedCategory by remember { mutableStateOf("Bento Bowls") }
    val categories = listOf("Bento Bowls", "Donburi Bowls", "Sauces", "Extra", "Drinks")

    val menuItems by viewModel.menuItems.collectAsState()
    
    val filteredItems = remember(selectedCategory, menuItems) {
        menuItems.filter { it.category?.equals(selectedCategory, ignoreCase = true) == true }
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
                // 1. Sidebar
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

                // 2. Main Content
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFf3f4f0))
                        .padding(horizontal = if (isMobile) 16.dp else 24.dp)
                        .padding(bottom = 0.dp)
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
                        // Category Chips
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            categories.forEach { category ->
                                CategoryChip(
                                    label = category.uppercase(),
                                    isSelected = selectedCategory.equals(
                                        category,
                                        ignoreCase = true
                                    ),
                                    onClick = { selectedCategory = category }
                                )
                            }
                        }

                        // Admin Action: EDIT button
                        if (userIsAdmin) {
                            Button(
                                onClick = onNavigateToMenu,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(
                                        0xFFFFBD59
                                    )
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("EDIT", fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Menu Grid
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (isMobile) 2 else if (isCompact) 3 else 4),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White, shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                            .padding(horizontal = 16.dp).padding(top = 16.dp)
                    ) {
                        items(filteredItems) { item ->
                            MenuGridItem(item)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MenuGridItem(item: MenuItemEntity) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).border(1.dp, Color.LightGray, shape = RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Image Placeholder
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height( 150.dp)
                    .background(Color(0xFFF0F0F0), RoundedCornerShape(8.dp))
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.name.uppercase(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color.Black,
                    lineHeight = 15.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "₱${item.price.toInt()}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color.Black,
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
    Column(
        modifier = modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NavigationItem("Dashboard", R.drawable.dashboard_icon, false, onClick = onNavigateToDashboard)
        NavigationItem("Menu", R.drawable.menu_icon, true, onClick = onNavigateToMenu)
        NavigationItem("Orders", R.drawable.order_icon, false, onClick = onNavigateToOrders)
        NavigationItem("Inventory", R.drawable.inventory_icon, false, onClick = onNavigateToInventory)
        NavigationItem("Sales", R.drawable.sales_icon, false, onClick = onNavigateToSales)
        NavigationItem("Settings", R.drawable.settings_icon, false, onClick = onNavigateToSettings)

        if (userIsAdmin) {
            NavigationItem("Admin Panel", R.drawable.ic_launcher_foreground, false)
        }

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
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(text = label, color = contentColor, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
    }
}

@Composable
fun Header(userName: String) {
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
            Text(
                text = "RAKKI BENTO",
                fontWeight = FontWeight.Black,
                color = Color(0xFFFF751F),
                fontSize = 24.sp
            )

            Text(
                text = userName,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFF751F),
                fontSize = 18.sp
            )
        }
    }
    HorizontalDivider(
        thickness = 2.dp,
        color = Color.LightGray
    )
}
