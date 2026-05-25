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
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.rakkibento.pos.ui.theme.*
import kotlinx.coroutines.launch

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
    val preparingCount by viewModel.preparingCount.collectAsState()
    val completedCount by viewModel.completedCount.collectAsState()
    val totalOrdersCount by viewModel.totalOrdersCount.collectAsState()
    val processingOrders by viewModel.processingOrders.collectAsState()
    val popularDishes by viewModel.popularDishes.collectAsState()
    val managerPin by viewModel.managerPin.collectAsState()
    val isPrinterConfigured by viewModel.isPrinterConfigured.collectAsState()
    
    var selectedOrder by remember { mutableStateOf<OrderDetails?>(null) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    
    var showPrinterWarning by remember { mutableStateOf(false) }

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
                            onNavigateToMenu = { 
                                onNavigateToMenu()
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
                            onNavigateToSales = { 
                                onNavigateToSales()
                                scope.launch { drawerState.close() }
                            },
                            onNavigateToDashboard = { 
                                onNavigateToDashboard()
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
                            modifier = Modifier.width(200.dp),
                            onNavigateToSettings = onNavigateToSettings,
                            onNavigateToMenu = onNavigateToMenu,
                            onNavigateToInventory = onNavigateToInventory,
                            onNavigateToOrders = onNavigateToOrders,
                            onNavigateToSales = onNavigateToSales,
                            onNavigateToDashboard = onNavigateToDashboard,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFf3f4f0))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 4.dp).padding(bottom = 12.dp)
                        ) {
                            SummaryCardsGrid(
                                preparing = preparingCount,
                                completed = completedCount,
                                totalOrders = totalOrdersCount,
                                isMobile = isMobile,
                                onNavigateToAddOrder = {
                                    if (isPrinterConfigured) {
                                        onNavigateToAddOrder()
                                    } else {
                                        showPrinterWarning = true
                                    }
                                }
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            if (isCompact) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    CurrentOrdersSection(
                                        orders = processingOrders,
                                        onOrderClick = { selectedOrder = it },
                                        isMobile = isMobile,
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
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                                ) {
                                    CurrentOrdersSection(
                                        orders = processingOrders,
                                        onOrderClick = { selectedOrder = it },
                                        isMobile = isMobile,
                                        modifier = Modifier
                                            .weight(2.6f)
                                            .height(400.dp)
                                    )

                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        PopularDishesSection(
                                            popularDishes = popularDishes,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(310.dp)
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
        if (showPrinterWarning) {
            AlertDialog(
                onDismissRequest = { showPrinterWarning = false },
                icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFE21A22)) },
                title = { Text("No Printer Connected", fontFamily = InterBold, fontWeight = FontWeight.Bold, color = Color.Black) },
                text = { Text("A printer has not been configured yet. Do you want to proceed to Add Order anyway?", fontFamily = DMSansRegular, color = Color.Black) },
                confirmButton = {
                    Button(
                        onClick = {
                            showPrinterWarning = false
                            onNavigateToAddOrder()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF751F))
                    ) {
                        Text("Proceed", color = Color.White, fontFamily = DMSansBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showPrinterWarning = false }) {
                        Text("Cancel", color = Color.Gray, fontFamily = DMSansBold)
                    }
                },
                containerColor = Color.White,
                shape = RoundedCornerShape(16.dp)
            )
        }

        if (selectedOrder != null) {
            OrderDetailsDialog(
                order = selectedOrder!!,
                managerPin = managerPin,
                onVerifyPassword = viewModel::verifyManagerPassword,
                onDismiss = { selectedOrder = null },
                onComplete = { saleId, paymentMethod ->
                    viewModel.completeOrder(saleId, paymentMethod)
                    selectedOrder = null
                },
                onCancel = { saleId, reason, prepared ->
                    viewModel.cancelOrder(saleId, reason, prepared)
                    selectedOrder = null
                },
                onVoid = { _, _, _ -> },
                isMobileScreen = isMobile
            )
        }
    }
}

@Composable
fun SummaryCardsGrid(
    preparing: Int,
    completed: Int,
    totalOrders: Int,
    isMobile: Boolean,
    onNavigateToAddOrder: () -> Unit
) {
    val brandOrange = Color(0xFFFF751F)
    if (isMobile) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SummaryCard("Add Order", "+", Color.White, brandOrange, Modifier.weight(1f), true, onClick = onNavigateToAddOrder, isMobile = true)
                SummaryCard("Preparing", preparing.toString(), Color(0xFFFFBD59), Color.White, Modifier.weight(1f), false, isMobile = true)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SummaryCard("Completed", completed.toString(), Color(0xFFFF751F), Color.White, Modifier.weight(1f), false, isMobile = true)
                SummaryCard("Total Orders", totalOrders.toString(), Color(0xFFE21A22), Color.White, Modifier.weight(1f), false, isMobile = true)
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            SummaryCard("Add Order", "+", Color.White, brandOrange, Modifier.weight(1f), true, onClick = onNavigateToAddOrder)
            SummaryCard("Preparing", preparing.toString(), Color(0xFFFFBD59), Color.White, Modifier.weight(1f), false, isPreparing = true)
            SummaryCard("Completed", completed.toString(), Color(0xFFFF751F), Color.White, Modifier.weight(1f), false, isCompleted = true)
            SummaryCard("Total Orders", totalOrders.toString(), Color(0xFFE21A22), Color.White, Modifier.weight(1f), false, isTotalOrders = true)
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
        NavigationItem("Dashboard", R.drawable.dashboard_icon, true, onClick = onNavigateToDashboard)
        NavigationItem("Menu", R.drawable.menu_icon, false, onClick = onNavigateToMenu)
        NavigationItem("Orders", R.drawable.order_icon, false, onClick = onNavigateToOrders)
        NavigationItem("Inventory", R.drawable.inventory_icon, false, onClick = onNavigateToInventory)
        NavigationItem("Sales", R.drawable.sales_icon, false, onNavigateToSales)
        NavigationItem("Settings", R.drawable.settings_icon, false, onClick = onNavigateToSettings)
        
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
fun CurrentOrdersSection(
    orders: List<OrderDetails>,
    onOrderClick: (OrderDetails) -> Unit,
    isMobile: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.padding(start = if (isMobile) 0.dp else 12.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(top = 16.dp, start = 20.dp, end = 20.dp)) {
            Text("Current Orders", color = Color(0xFFFF751F), fontFamily = InterBold, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            HorizontalDivider(modifier = Modifier.padding(top = 14.dp).alpha(0.3f), thickness = 4.dp, color = Color.LightGray)
            
            if (orders.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No current preparing orders today.",
                        color = Color.Gray,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                if (!isMobile) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Order no.",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            color = Color.Black,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "Order",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(2f),
                            color = Color.Black,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "Price",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            color = Color.Black,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "Type",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            color = Color.Black,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "Time",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            color = Color.Black,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "Status",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            color = Color.Black,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                    HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f), thickness = 2.dp)
                }

                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(orders) { order ->
                        OrderRow(order, isMobile) { onOrderClick(order) }
                        HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f), thickness = 2.dp)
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
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier
            .fillMaxHeight()
            .padding(12.dp)
            .padding(top = 4.dp),
            ) {
            Text("Popular Dishes", color = Color(0xFFFF751F), fontFamily = InterBold, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            HorizontalDivider(modifier = Modifier.padding(top = 14.dp, bottom = 6.dp).alpha(0.3f), thickness = 4.dp, color = Color.LightGray)
            
            if (popularDishes.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No sales recorded yet today.",
                        color = Color.Gray,
                        fontSize = 12.sp,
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
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(20.dp))
            Text(text = label, color = contentColor, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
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
                    fontSize = 32.sp,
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
                    fontSize = 20.sp
                )
            }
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
    onClick: (() -> Unit)? = null,
    isPreparing:Boolean = false,
    isCompleted: Boolean = false,
    isTotalOrders: Boolean = false,
    isMobile: Boolean = false
) {
    val cardModifier = Modifier
        .height(160.dp)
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
                .padding(12.dp).padding(start = if (isAdd) 0.dp else 8.dp),
            horizontalAlignment = if (isAdd) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = title, color = contentColor,fontFamily = InterBold, fontWeight = FontWeight.Black, fontSize = 20.sp, textAlign = TextAlign.Start)
            if (isAdd){
                Icon(
                    painter = painterResource(id = R.drawable.add_icon),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(if (isMobile) 60.dp else 80.dp)
                )
            } else {
                Text(text = value, color = contentColor, fontSize = 60.sp, fontFamily = FredokaBold, fontWeight = FontWeight.Black, textAlign = TextAlign.Start)
                Text(
                    text = if (isPreparing) {
                        "*Updates every new order"
                    } else if (isCompleted) {
                        "*Updates every completed order"
                    } else if (isTotalOrders) {
                        "*Updates every order"
                    } else {
                        ""
                    },
                    color = contentColor,
                    fontSize = 8.sp,
                    fontFamily = DMSansRegular,
                    fontWeight = FontWeight.Light,
                    textAlign = TextAlign.Start,
                    lineHeight = 10.sp
                )
            }
        }
    }
}

@Composable
fun OrderRow(order: OrderDetails, isMobile: Boolean, onClick: () -> Unit) {
    val itemsByName = order.items.groupBy { it.menuItem?.name ?: "Unknown" }
    val orderSummary = itemsByName.entries.joinToString("\n") { (name, items) ->
        val totalQty = items.sumOf { it.item.quantity }.toInt()
        "$totalQty $name"
    }
    val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
    val dateTimeFormat = SimpleDateFormat("MMM dd, yyyy h:mm a", Locale.getDefault())
    val isPaid = order.sale.status.lowercase() == "paid"
    val statusText = if (isPaid) "Paid" else "Unpaid"
    val statusColor = if (isPaid) Color(0xFF4CAF50) else Color(0xFFE53935)
    
    val serviceTypeText = when (order.sale.serviceType.lowercase()) {
        "dine_in", "dine in" -> "Dine In"
        "take_out", "take out" -> "Take Out"
        else -> order.sale.serviceType
    }

    if (isMobile) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(vertical = 12.dp, horizontal = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#${order.sale.orderNumber.toString().padStart(2, '0')}",
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterRegular,
                    fontSize = 16.sp,
                    color = Color.Black
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = serviceTypeText,
                        color = Color.Gray,
                        fontSize = 12.sp,
                        fontFamily = InterRegular,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                    )
                    Surface(
                        color = statusColor.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = statusText,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontSize = 12.sp,
                            fontFamily = InterRegular,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = orderSummary,
                color = Color.DarkGray,
                fontFamily = InterRegular,
                fontSize = 15.sp,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = dateTimeFormat.format(Date(order.sale.createdAt)),
                    fontSize = 12.sp,
                    color = Color.Gray,
                    fontFamily = InterRegular
                )
                Text(
                    text = "₱${String.format(Locale.getDefault(), "%.2f", order.sale.totalAmount)}",
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterRegular,
                    fontSize = 18.sp,
                    color = Color(0xFFFF751F)
                )
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(vertical = 8.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "#${order.sale.orderNumber.toString().padStart(2, '0')}",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                color = Color.Black,
                fontFamily = DMSansBold,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            Text(
                text = orderSummary,
                modifier = Modifier.weight(2f),
                color = Color.Black,
                fontSize = 14.sp,
                fontFamily = DMSansRegular,
                lineHeight = 14.sp,
                textAlign = TextAlign.Center
            )
            Text(
                text = "₱${order.sale.totalAmount.toInt()}",
                modifier = Modifier.weight(1f),
                color = Color.Black,
                fontFamily = DMSansRegular,
                textAlign = TextAlign.Center,
                fontSize = 14.sp
            )
            Text(
                text = serviceTypeText,
                modifier = Modifier.weight(1f),
                color = Color.Black,
                fontFamily = DMSansRegular,
                textAlign = TextAlign.Center,
                fontSize = 14.sp
            )
            Text(
                text = timeFormat.format(Date(order.sale.createdAt)),
                modifier = Modifier.weight(1f),
                color = Color.Black,
                fontFamily = DMSansRegular,
                textAlign = TextAlign.Center,
                fontSize = 14.sp
            )

            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Surface(
                    color = if (isPaid) Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.width(80.dp)
                ) {
                    Text(
                        text = if (isPaid) "Paid" else "Unpaid",
                        color = if (isPaid) Color(0xFF4CAF50) else Color(0xFFE53935),
                        textAlign = TextAlign.Center,
                        fontFamily = InterRegular,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DishItem(rank: String, name: String, orders: String) {
    Row(modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 2.dp, horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text = rank, fontWeight = FontWeight.Bold, fontFamily = DMSansBold, fontSize = 20.sp, modifier = Modifier.width(30.dp), color = Color.Black)
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(text = name, fontFamily = DMSansRegular, fontWeight = FontWeight.Bold, color = Color.Black, fontSize = 12.sp, lineHeight = 14.sp)
            Text(text = "Order: $orders", fontFamily = DMSansRegular, fontSize = 10.sp, color = Color.Black, lineHeight = 16.sp)
        }
    }
    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp).alpha(0.3f), thickness = 1.dp, color = Color.LightGray)
}

@Composable
fun DateCard() {
    val now = LocalDate.now()
    val dayFormatter = DateTimeFormatter.ofPattern("EEEE")
    val dateFormatter = DateTimeFormatter.ofPattern("MMMM d, yyyy")

    Card(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE21A22)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(vertical = 10.dp, horizontal = 8.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = now.format(dayFormatter), color = Color.White, fontFamily = InterBold, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(text = now.format(dateFormatter), color = Color.White, fontFamily = InterRegular, fontSize = 12.sp)
        }
    }
}
