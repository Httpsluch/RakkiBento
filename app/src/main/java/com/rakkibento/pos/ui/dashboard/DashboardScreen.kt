package com.rakkibento.pos.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun DashboardScreen(
    userName: String,
    userRole: String,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToMenu: () -> Unit = {},
    onNavigateToInventory: () -> Unit = {},
    onNavigateToAddOrder: () -> Unit = {},
    onNavigateToOrders: () -> Unit = {},
    onNavigateToDashboard: () -> Unit,
    onNavigateToSales: () -> Unit
) {
    val userIsAdmin = userRole == "admin"

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val isCompact = screenWidth < 900.dp
        val isLowHeight = screenHeight < 480.dp
        val isMobile = screenWidth < 600.dp

        Column(modifier = Modifier.fillMaxSize()) {
            Header(userName = userName)

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
            ) {
                // 1. Sidebar - Independent scrolling, hidden on mobile
                if (!isMobile) {
                    Sidebar(
                        modifier = Modifier.width(if (isCompact) 200.dp else 240.dp),
                        onNavigateToSettings = onNavigateToSettings,
                        onNavigateToMenu = onNavigateToMenu,
                        onNavigateToInventory = onNavigateToInventory,
                        onNavigateToOrders = onNavigateToOrders,
                        onNavigateToSales = onNavigateToSales,
                        onNavigateToDashboard = onNavigateToDashboard,
                        userIsAdmin = userIsAdmin
                    )
                }

                // 2. Main Content
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFf3f4f0))
                        .padding(horizontal = if (isMobile) 12.dp else 10.dp, vertical = 10.dp)
                ) {
                    // Shared scrollable area for summary, orders, dishes, and date
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                Modifier.verticalScroll(rememberScrollState())
                            )
                    ) {
                        // Summary Cards Grid - Responsive
                        SummaryCardsGrid(
                            newOrder = 0,
                            preparing = 0,
                            totalOrders = 0,
                            isMobile = isMobile,
                            isLowHeight = isLowHeight,
                            onNavigateToAddOrder = onNavigateToAddOrder
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        if (isCompact) {
                            // Stacked layout for smaller screens
                            CurrentOrdersSection(modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp))
                            Spacer(modifier = Modifier.height(24.dp))
                            PopularDishesSection(modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp))
                            Spacer(modifier = Modifier.height(24.dp))
                            DateCard()
                        } else {
                            // Side-by-side layout for large screens
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                // Middle Section
                                CurrentOrdersSection(modifier = Modifier
                                    .weight(3f)
                                    .height(460.dp))

                                // Right Section
                                Column(modifier = Modifier.weight(1.2f)) {
                                    PopularDishesSection(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(350.dp)
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    DateCard()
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
fun SummaryCardsGrid(
    newOrder: Int,
    preparing: Int,
    totalOrders: Int,
    isMobile: Boolean,
    isLowHeight: Boolean,
    onNavigateToAddOrder: () -> Unit
) {
    val brandOrange = Color(0xFFFF751F)
    if (isMobile) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SummaryCard("Add Order", "+", Color.White, brandOrange, Modifier.weight(1f), true, isLowHeight, onClick = onNavigateToAddOrder)
                SummaryCard("New Orders", newOrder.toString(), Color(0xFFFFBD59), Color.White, Modifier.weight(1f), false, isLowHeight)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SummaryCard("Preparing", preparing.toString(), Color(0xFFFF751F), Color.White, Modifier.weight(1f), false, isLowHeight)
                SummaryCard("Total Orders", totalOrders.toString(), Color(0xFFE21A22), Color.White, Modifier.weight(1f), false, isLowHeight)
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SummaryCard("Add Order", "+", Color.White, brandOrange, Modifier.weight(1f), true, isLowHeight, onClick = onNavigateToAddOrder)
            SummaryCard("New Orders", newOrder.toString(), Color(0xFFFFBD59), Color.White, Modifier.weight(1f), false, isLowHeight)
            SummaryCard("Preparing", preparing.toString(), Color(0xFFFF751F), Color.White, Modifier.weight(1f), false, isLowHeight)
            SummaryCard("Total Orders", totalOrders.toString(), Color(0xFFE21A22), Color.White, Modifier.weight(1f), false, isLowHeight)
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
    userIsAdmin: Boolean
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {


        NavigationItem("Dashboard", Icons.Default.Home, true, onClick = onNavigateToDashboard)
        NavigationItem("Menu", Icons.Default.Book, false, onClick = onNavigateToMenu)
        NavigationItem("Orders", Icons.Default.ListAlt, false, onClick = onNavigateToOrders)
        NavigationItem("Inventory", Icons.Default.Storage, false, onClick = onNavigateToInventory)
        NavigationItem("Sales", Icons.Default.TrendingUp, false, onNavigateToSales)
        NavigationItem("Settings", Icons.Default.Settings, false, onClick = onNavigateToSettings)

        if (userIsAdmin) {
            NavigationItem("Admin Panel", Icons.Default.AdminPanelSettings, false)
        }
        
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
fun CurrentOrdersSection(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text("Current Orders", color = Color(0xFFFF751F), fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider()
            
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                item{ OrderRow("Luis", "3 Katsudon\n1 Gyudon", "₱200") }
            }
        }
    }
}

@Composable
fun PopularDishesSection(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxHeight(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier
            .fillMaxHeight()
            .padding(24.dp)) {
            Text("Popular Dishes", color = Color(0xFFFF751F), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(modifier = Modifier.height(16.dp))
            
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                item { DishItem("01", "Katsudon", "10") }

            }
        }
    }
}

@Composable
fun NavigationItem(
    label: String, 
    icon: ImageVector, 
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
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(24.dp))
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

@Composable
fun SummaryCard(
    title: String,
    value: String,
    bgColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    isAdd: Boolean = false,
    isLowHeight: Boolean,
    onClick: (() -> Unit)? = null
) {
    val cardModifier = Modifier
        .height(140.dp)
        .let { baseModifier ->
            if (onClick != null) {
                baseModifier.clickable { onClick() }
            } else {
                baseModifier
            }
        }

    Card(
        modifier = cardModifier.then(modifier),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = title, color = contentColor, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = value, color = contentColor, fontSize = if (isAdd) 48.sp else 40.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
fun OrderRow(name: String, items: String, price: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = Color.Black)
        Text(text = items, modifier = Modifier.weight(2f), color = Color.Black)
        Text(text = price, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = Color.Black)
        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(28.dp))
    }
}

@Composable
fun DishItem(rank: String, name: String, orders: String) {
    Row(modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text = rank, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.width(40.dp), color = Color.Black)
        Column {
            Text(text = name, fontWeight = FontWeight.Bold, color = Color.Black)
            Text(text = "Order: $orders", fontSize = 12.sp, color = Color.Black)
        }
    }
}

@Composable
fun DateCard() {
    val now = LocalDate.now()
    val dayFormatter = DateTimeFormatter.ofPattern("EEEE")
    val dateFormatter = DateTimeFormatter.ofPattern("MMMM d, yyyy")

    Card(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE21A22))
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
                .padding(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = now.format(dayFormatter), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(text = now.format(dateFormatter), color = Color.White, fontSize = 14.sp)
        }
    }
}
