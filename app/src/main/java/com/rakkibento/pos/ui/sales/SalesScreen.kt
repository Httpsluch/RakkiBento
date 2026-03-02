package com.rakkibento.pos.ui.sales

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakkibento.pos.R

@Composable
fun SalesScreen(
    userName: String,
    userRole: String,
    viewModel: SalesViewModel,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToDashboard: () -> Unit = {},
    onNavigateToInventory: () -> Unit = {},
    onNavigateToMenu: () -> Unit = {},
    onNavigateToOrders: () -> Unit = {},
    onNavigateToSales: () -> Unit = {}
) {
    val userIsAdmin = userRole.equals("admin", ignoreCase = true)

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
                        onNavigateToMenu = onNavigateToMenu,
                        onNavigateToOrders = onNavigateToOrders,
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
                        .padding(top = 12.dp)
                ) {
                    // Header Row: Title and Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SALES",
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.Black
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = { },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFff751f)),
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Upload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("EXPORT .PDF", fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }

                            Button(
                                onClick = { },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFec1c24)),
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Print,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("PRINT REPORT", fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        // Left Column: Summary Cards
                        Column(
                            modifier = Modifier.width(if (isCompact) 180.dp else 180.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SummaryCard(
                                title = "Total Sales",
                                value = "10k",
                                subtext = "*Daily sales",
                                containerColor = Color.White,
                                contentColor = Color.Black
                            )
                            SummaryCard(
                                title = "Total Orders",
                                value = "50",
                                subtext = "*Daily no. of orders",
                                containerColor = Color(0xFFFFBD59),
                                contentColor = Color.White
                            )
                            SummaryCard(
                                title = "Items Sold",
                                value = "100",
                                subtext = "*Daily no. of items sold",
                                containerColor = Color(0xFFE21A22),
                                contentColor = Color.White
                            )
                        }

                        // Right Card: Sales Table
                        Card(
                            modifier = Modifier.weight(1f).fillMaxHeight().padding(bottom = 24.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                // Date Selector
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { }
                                ) {
                                    Text(
                                        "February 21, 2026",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black
                                    )
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.Black)
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                // Table Header
                                Surface(
                                    color = Color(0xFFf3f4f0),
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 24.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Order no.", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = Color.Black)
                                        Text("Order", fontWeight = FontWeight.Bold, modifier = Modifier.weight(2f), textAlign = TextAlign.Center, color = Color.Black)
                                        Text("Total", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = Color.Black)
                                        Text("Time", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End, color = Color.Black)
                                    }
                                }

                                // Table Content
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    items(5) { index ->
                                        SalesRow(
                                            orderNo = "#01",
                                            items = listOf("1 Tonkatsu", "1 Gyudon", "1 Rice"),
                                            total = "₱836.00",
                                            time = "12:00 PM"
                                        )
                                        if (index < 4) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 24.dp),
                                                color = Color.LightGray.copy(alpha = 0.5f)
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
}

@Composable
fun SummaryCard(
    title: String,
    value: String,
    subtext: String,
    containerColor: Color,
    contentColor: Color
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = contentColor)
            Text(value, fontSize = 56.sp, fontWeight = FontWeight.Black, color = contentColor)
            Text(subtext, fontSize = 12.sp, fontStyle = FontStyle.Italic, color = contentColor)
        }
    }
}

@Composable
fun SalesRow(
    orderNo: String,
    items: List<String>,
    total: String,
    time: String
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(orderNo, modifier = Modifier.weight(1f), color = Color.Black, fontWeight = FontWeight.Bold)
        Column(modifier = Modifier.weight(2f), horizontalAlignment = Alignment.CenterHorizontally) {
            items.forEach { item ->
                Text(item, color = Color.Black, fontSize = 14.sp)
            }
        }
        Text(total, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = Color.Black, fontWeight = FontWeight.Bold)
        Text(time, modifier = Modifier.weight(1f), textAlign = TextAlign.End, color = Color.Black, fontSize = 14.sp)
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
        NavigationItem("Menu", R.drawable.menu_icon, false, onClick = onNavigateToMenu)
        NavigationItem("Orders", R.drawable.order_icon, false, onClick = onNavigateToOrders)
        NavigationItem("Inventory", R.drawable.inventory_icon, false, onClick = onNavigateToInventory)
        NavigationItem("Sales", R.drawable.sales_icon, true, onClick = onNavigateToSales)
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

@OptIn(ExperimentalMaterial3Api::class)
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

            Row(verticalAlignment = Alignment.CenterVertically) {
                BadgedBox(
                    badge = {
                        Badge(containerColor = Color(0xFFFF751F)) {
                            Text("5", color = Color.White)
                        }
                    }
                ) {
                    Icon(
                        Icons.Default.Notifications,
                        contentDescription = "Notifications",
                        tint = Color(0xFFFF751F),
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = userName,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF751F),
                    fontSize = 18.sp
                )
            }
        }
    }
    HorizontalDivider(
        thickness = 2.dp,
        color = Color.LightGray
    )
}
