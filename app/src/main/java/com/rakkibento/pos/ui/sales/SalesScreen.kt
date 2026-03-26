package com.rakkibento.pos.ui.sales

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakkibento.pos.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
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
    val uiState by viewModel.uiState.collectAsState()
    val userIsAdmin = userRole.equals("admin", ignoreCase = true)
    
    // Automatically reset selection to Total Sales when entering screen
    LaunchedEffect(Unit) {
        viewModel.resetSelection()
    }

    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.selectedDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        val date = Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
                        viewModel.selectDate(date)
                    }
                    showDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val isMobile = screenWidth < 600.dp
        val isCompact = screenWidth < 1000.dp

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
                        .padding(horizontal = if (isMobile) 16.dp else 32.dp)
                        .padding(top = 16.dp)
                ) {
                    // Header Row: Title and Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SALES",
                            fontSize = 44.sp,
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
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        // Left Column: Summary Cards
                        Column(
                            modifier = Modifier.width(if (isCompact) 180.dp else 220.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            val totalSalesSelected = uiState.selectedSummaryType == SalesSummaryType.TOTAL_SALES
                            SummaryCard(
                                title = "Total Sales",
                                value = formatValue(uiState.totalSalesAmount),
                                subtext = "*Daily sales",
                                containerColor = if (totalSalesSelected) Color.White else Color(0xFFFFBD59),
                                contentColor = if (totalSalesSelected) Color.Black else Color.White,
                                isSelected = totalSalesSelected,
                                onClick = { viewModel.selectSummaryType(SalesSummaryType.TOTAL_SALES) }
                            )
                            
                            val totalOrdersSelected = uiState.selectedSummaryType == SalesSummaryType.TOTAL_ORDERS
                            SummaryCard(
                                title = "Total Orders",
                                value = uiState.totalOrdersCount.toString(),
                                subtext = "*Daily no. of orders",
                                containerColor = if (totalOrdersSelected) Color.White else Color(0xFFFF751F),
                                contentColor = if (totalOrdersSelected) Color.Black else Color.White,
                                isSelected = totalOrdersSelected,
                                onClick = { viewModel.selectSummaryType(SalesSummaryType.TOTAL_ORDERS) }
                            )
                            
                            val itemsSoldSelected = uiState.selectedSummaryType == SalesSummaryType.ITEMS_SOLD
                            SummaryCard(
                                title = "Items Sold",
                                value = uiState.totalItemsSold.toInt().toString(),
                                subtext = "*Daily no. of items sold",
                                containerColor = if (itemsSoldSelected) Color.White else Color(0xFFEC1C24),
                                contentColor = if (itemsSoldSelected) Color.Black else Color.White,
                                isSelected = itemsSoldSelected,
                                onClick = { viewModel.selectSummaryType(SalesSummaryType.ITEMS_SOLD) }
                            )
                        }

                        // Right Card: Sales Visualizations
                        Card(
                            modifier = Modifier.weight(1f).fillMaxHeight().padding(bottom = 24.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                                // Date Selector
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { showDatePicker = true }
                                ) {
                                    Text(
                                        uiState.selectedDate.format(DateTimeFormatter.ofPattern("MMMM dd, yyyy")),
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black
                                    )
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.Black, modifier = Modifier.size(32.dp))
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                // Sales by Peak Hours (Bar Graph)
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Surface(
                                        color = Color(0xFFf3f4f0),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Sales by Peak Hours", modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), fontWeight = FontWeight.Bold, color = Color.Black)
                                    }
                                }
                                
                                Spacer(modifier = Modifier.height(20.dp))
                                
                                BarChart(
                                    data = uiState.hourlySales,
                                    modifier = Modifier.fillMaxWidth().height(250.dp)
                                )

                                Spacer(modifier = Modifier.height(20.dp))
                                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f), thickness = 1.dp)
                                Spacer(modifier = Modifier.height(20.dp))

                                // Payment Method Split
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    // Donut Chart
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Surface(
                                                color = Color(0xFFf3f4f0),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text("Payment Method Split", modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), fontWeight = FontWeight.Bold, color = Color.Black)
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(40.dp))
                                        DonutChart(
                                            stats = uiState.paymentMethodStats,
                                            modifier = Modifier.size(200.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(48.dp))

                                    // Payment Method Table
                                    Column(modifier = Modifier.weight(1.5f)) {
                                        PaymentMethodTable(stats = uiState.paymentMethodStats)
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

fun formatValue(value: Double): String {
    return if (value >= 1000) {
        val formatted = value / 1000
        if (formatted % 1 == 0.0) "${formatted.toInt()}k" else "${"%.1f".format(formatted)}k"
    } else {
        value.toInt().toString()
    }
}

@Composable
fun SummaryCard(
    title: String,
    value: String,
    subtext: String,
    containerColor: Color,
    contentColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 8.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 20.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = contentColor)
            Text(value, fontSize = 64.sp, fontWeight = FontWeight.Black, color = contentColor)
            Text(subtext, fontSize = 14.sp, fontStyle = FontStyle.Italic, color = contentColor)
        }
    }
}

@Composable
fun BarChart(data: List<HourlySales>, modifier: Modifier = Modifier) {
    val maxAmount = (data.maxOfOrNull { it.amount } ?: 100.0).coerceAtLeast(100.0)
    val yAxisSteps = 5
    val brandOrange = Color(0xFFFFBD59)

    Row(modifier = modifier) {
        // Y-Axis Labels
        Column(
            modifier = Modifier.fillMaxHeight().width(50.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            for (i in yAxisSteps downTo 0) {
                val label = (maxAmount * i / yAxisSteps).toInt()
                Text(text = label.toString(), fontSize = 14.sp, color = Color.Gray)
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Chart Area
        Column(modifier = Modifier.weight(1f)) {
            Box(modifier = Modifier.weight(1f)) {
                // Grid Lines
                Canvas(modifier = Modifier.fillMaxSize()) {
                    for (i in 0..yAxisSteps) {
                        val y = size.height * i / yAxisSteps
                        drawLine(
                            color = Color.LightGray.copy(alpha = 0.3f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }

                // Bars
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.Bottom
                ) {
                    data.forEach { hourly ->
                        val barHeightFactor = (hourly.amount / maxAmount).toFloat().coerceIn(0.01f, 1f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(barHeightFactor)
                                .padding(horizontal = 6.dp)
                                .background(brandOrange, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // X-Axis Labels
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                data.forEach { hourly ->
                    val hourText = when {
                        hourly.hour == 12 -> "12:00"
                        hourly.hour > 12 -> "${hourly.hour - 12}:00"
                        else -> "${hourly.hour}:00"
                    }
                    Text(text = hourText, fontSize = 12.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun DonutChart(stats: List<PaymentMethodStats>, modifier: Modifier = Modifier) {
    val totalAmount = stats.sumOf { it.amount }
    val colors = listOf(Color(0xFFFFBD59), Color(0xFFE21A22), Color(0xFF4CAF50), Color(0xFF2196F3))
    
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (totalAmount <= 0) {
                    drawArc(
                        color = Color.LightGray,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 40.dp.toPx(), cap = StrokeCap.Butt)
                    )
                } else {
                    var startAngle = -90f
                    stats.forEachIndexed { index, stat ->
                        val sweepAngle = (stat.amount / totalAmount * 360f).toFloat()
                        drawArc(
                            color = colors[index % colors.size],
                            startAngle = startAngle,
                            sweepAngle = sweepAngle,
                            useCenter = false,
                            style = Stroke(width = 40.dp.toPx(), cap = StrokeCap.Butt)
                        )
                        startAngle += sweepAngle
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(30.dp))
        
        // Legend Row
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            stats.forEachIndexed { index, stat ->
                val percentage = if (totalAmount > 0) (stat.amount / totalAmount * 100).toInt() else 0
                val displayName = formatPaymentMethod(stat.method)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(12.dp).background(colors[index % colors.size], RoundedCornerShape(6.dp)))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("$displayName $percentage%", fontSize = 14.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

fun formatPaymentMethod(method: String): String {
    return when (method.lowercase()) {
        "cash" -> "Cash"
        "e_wallet", "e-wallet" -> "E-Wallet"
        else -> method.replaceFirstChar { it.uppercase() }
    }
}

@Composable
fun PaymentMethodTable(stats: List<PaymentMethodStats>) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            color = Color(0xFFFF751F),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(vertical = 14.dp, horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Method", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = Color.White, fontSize = 16.sp)
                Text("Transaction Count", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.Center, color = Color.White, fontSize = 16.sp)
                Text("Amount", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End, color = Color.White, fontSize = 16.sp)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        stats.forEach { stat ->
            Row(
                modifier = Modifier.padding(vertical = 14.dp, horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(formatPaymentMethod(stat.method), modifier = Modifier.weight(1f), color = Color.Black, fontSize = 16.sp)
                Text(stat.count.toString(), modifier = Modifier.weight(1.5f), textAlign = TextAlign.Center, color = Color.Black, fontSize = 16.sp)
                Text("₱${"%,.0f".format(stat.amount)}", modifier = Modifier.weight(1f), textAlign = TextAlign.End, color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
        }

        // Total Row
        Row(
            modifier = Modifier.padding(vertical = 20.dp, horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Total", fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f), color = Color.Black, fontSize = 18.sp)
            val totalCount = stats.sumOf { it.count }
            val totalAmount = stats.sumOf { it.amount }
            Text(totalCount.toString(), fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.Center, color = Color.Black, fontSize = 18.sp)
            Text("₱${"%,.0f".format(totalAmount)}", fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f), textAlign = TextAlign.End, color = Color.Black, fontSize = 18.sp)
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
                fontSize = 28.sp
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = userName,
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
