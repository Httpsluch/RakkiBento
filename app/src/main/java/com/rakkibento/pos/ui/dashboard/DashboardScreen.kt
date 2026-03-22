package com.rakkibento.pos.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakkibento.pos.R
import com.rakkibento.pos.ui.orders.OrderDetails
import com.rakkibento.pos.ui.orders.OrderDetailsDialog
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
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
    val preparingCount by viewModel.preparingCount.collectAsState()
    val completedCount by viewModel.completedCount.collectAsState()
    val totalOrdersCount by viewModel.totalOrdersCount.collectAsState()
    val processingOrders by viewModel.processingOrders.collectAsState()
    val popularDishes by viewModel.popularDishes.collectAsState()
    
    var selectedOrder by remember { mutableStateOf<OrderDetails?>(null) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val isCompact = screenWidth < 900.dp
        val isLowHeight = maxHeight < 480.dp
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
                            .verticalScroll(rememberScrollState())
                    ) {
                        // Summary Cards Grid - Responsive
                        SummaryCardsGrid(
                            preparing = preparingCount,
                            completed = completedCount,
                            totalOrders = totalOrdersCount,
                            isMobile = isMobile,
                            isLowHeight = isLowHeight,
                            onNavigateToAddOrder = onNavigateToAddOrder
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        if (isCompact) {
                            // Stacked layout for smaller screens
                            CurrentOrdersSection(
                                orders = processingOrders,
                                onOrderClick = { selectedOrder = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(350.dp)
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            PopularDishesSection(
                                popularDishes = popularDishes,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(300.dp)
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            DateCard()
                        } else {
                            // Side-by-side layout for large screens
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                // Middle Section
                                CurrentOrdersSection(
                                    orders = processingOrders,
                                    onOrderClick = { selectedOrder = it },
                                    modifier = Modifier
                                        .weight(3f)
                                        .height(345.dp)
                                )

                                // Right Section
                                Column(modifier = Modifier.weight(1.1f)) {
                                    PopularDishesSection(
                                        popularDishes = popularDishes,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(265.dp)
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

    if (selectedOrder != null) {
        OrderDetailsDialog(
            order = selectedOrder!!,
            onDismiss = { selectedOrder = null },
            onComplete = {
                viewModel.completeOrder(it)
                selectedOrder = null
            },
            onCancel = {
                viewModel.cancelOrder(it)
                selectedOrder = null
            }
        )
    }
}

@Composable
fun SummaryCardsGrid(
    preparing: Int,
    completed: Int,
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
                SummaryCard("Preparing", preparing.toString(), Color(0xFFFFBD59), Color.White, Modifier.weight(1f), false, isLowHeight)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SummaryCard("Completed", completed.toString(), Color(0xFFFF751F), Color.White, Modifier.weight(1f), false, isLowHeight)
                SummaryCard("Total Orders", totalOrders.toString(), Color(0xFFE21A22), Color.White, Modifier.weight(1f), false, isLowHeight)
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SummaryCard("Add Order", "+", Color.White, brandOrange, Modifier.weight(1f), true, isLowHeight, onClick = onNavigateToAddOrder)
            SummaryCard("Preparing", preparing.toString(), Color(0xFFFFBD59), Color.White, Modifier.weight(1f), false, isLowHeight)
            SummaryCard("Completed", completed.toString(), Color(0xFFFF751F), Color.White, Modifier.weight(1f), false, isLowHeight)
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
        NavigationItem("Dashboard", R.drawable.dashboard_icon, true, onClick = onNavigateToDashboard)
        NavigationItem("Menu", R.drawable.menu_icon, false, onClick = onNavigateToMenu)
        NavigationItem("Orders", R.drawable.order_icon, false, onClick = onNavigateToOrders)
        NavigationItem("Inventory", R.drawable.inventory_icon, false, onClick = onNavigateToInventory)
        NavigationItem("Sales", R.drawable.sales_icon, false, onNavigateToSales)
        NavigationItem("Settings", R.drawable.settings_icon, false, onClick = onNavigateToSettings)

        if (userIsAdmin) {
            NavigationItem("Admin Panel", R.drawable.ic_launcher_foreground, false)
        }
        
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
fun CurrentOrdersSection(
    orders: List<OrderDetails>,
    onOrderClick: (OrderDetails) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.padding(start = 12.dp, end = 0.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(top = 12.dp, start = 24.dp, end = 24.dp)) {
            Text("Current Orders", color = Color(0xFFFF751F), fontWeight = FontWeight.Bold, fontSize = 20.sp)
            HorizontalDivider(modifier = Modifier.padding(top = 8.dp), thickness = 2.dp, color = Color.LightGray)
            
            if (orders.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No current preparing orders today.",
                        color = Color.Gray,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Order no.", fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f), color = Color.Gray, fontSize = 14.sp)
                    Text("Order", fontWeight = FontWeight.Bold, modifier = Modifier.weight(2.2f), color = Color.Gray, fontSize = 14.sp, textAlign = TextAlign.Center)
                    Text("Payment", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = Color.Gray, fontSize = 14.sp, textAlign = TextAlign.Center)
                    Text("Time", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = Color.Gray, fontSize = 14.sp, textAlign = TextAlign.Center)
                    Text("Price", fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f), color = Color.Gray, fontSize = 14.sp, textAlign = TextAlign.End)
                    Spacer(modifier = Modifier.width(24.dp)) 
                }
                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f), thickness = 1.dp)

                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(orders) { order ->
                        OrderRow(order) { onOrderClick(order) }
                        HorizontalDivider(color = Color(0xFFEEEEEE), thickness = 1.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun PopularDishesSection(
    popularDishes: List<PopularDish>,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxHeight(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
    ) {
        Column(modifier = Modifier
            .fillMaxHeight()
            .padding(12.dp),
            ) {
            Text("Popular Dishes", color = Color(0xFFFF751F), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 2.dp, color = Color.LightGray)
            
            if (popularDishes.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No sales recorded yet today.",
                        color = Color.Gray,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(popularDishes) { index, dish ->
                        DishItem(
                            rank = (index + 1).toString().padStart(2, '0'),
                            name = dish.name,
                            orders = dish.totalOrders.toString()
                        )
                    }
                }
            }
        }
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
fun OrderRow(order: OrderDetails, onClick: () -> Unit) {
    val itemsByName = order.items.groupBy { it.menuItem?.name ?: "Unknown" }
    val orderSummary = itemsByName.entries.joinToString(", ") { (name, items) ->
        val totalQty = items.sumOf { it.item.quantity }.toInt()
        "${totalQty}x $name"
    }
    val dateFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "#${order.sale.orderNumber}",
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(0.9f),
            color = Color.Black,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Text(
            text = orderSummary,
            modifier = Modifier.weight(2.2f),
            color = Color.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )

        val displayPaymentMethod = when (order.sale.paymentMethod.lowercase()) {
            "e_wallet" -> "E-Wallet"
            else -> order.sale.paymentMethod.replaceFirstChar { it.uppercase() }
        }

        Text(
            text = displayPaymentMethod,
            modifier = Modifier.weight(1f),
            color = Color.Black,
            textAlign = TextAlign.Center,
            fontSize = 14.sp
        )
        Text(
            text = dateFormat.format(Date(order.sale.createdAt)),
            modifier = Modifier.weight(1.2f),
            color = Color.Black,
            textAlign = TextAlign.Center,
            fontSize = 14.sp
        )
        Text(
            text = "₱${String.format(Locale.getDefault(), "%.2f", order.sale.totalAmount)}",
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.weight(0.9f),
            color = Color.Black,
            textAlign = TextAlign.End,
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            tint = Color.LightGray,
            modifier = Modifier.size(12.dp)
        )
    }
}

@Composable
fun DishItem(rank: String, name: String, orders: String) {
    Row(modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text = rank, fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.width(40.dp), color = Color.Black)
        Column {
            Text(text = name, fontWeight = FontWeight.Bold, color = Color.Black, fontSize = 14.sp, lineHeight = 16.sp)
            Text(text = "Order: $orders", fontSize = 12.sp, color = Color.Black, lineHeight = 16.sp)
        }
    }
    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 1.dp, color = Color.LightGray)
}

@Composable
fun DateCard() {
    val now = LocalDate.now()
    val dayFormatter = DateTimeFormatter.ofPattern("EEEE")
    val dateFormatter = DateTimeFormatter.ofPattern("MMMM d, yyyy")

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE21A22))
    ) {
        Column(
            modifier = Modifier
                .padding(4.dp)
                .fillMaxWidth()
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = now.format(dayFormatter), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(text = now.format(dateFormatter), color = Color.White, fontSize = 14.sp)
        }
    }
}
