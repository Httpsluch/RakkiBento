package com.rakkibento.pos.ui.sales

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.ui.platform.LocalContext
import androidx.work.WorkManager
import com.rakkibento.pos.R
import com.rakkibento.pos.ui.theme.*
import com.rakkibento.pos.utils.PrintSalesWorker
import com.rakkibento.pos.utils.SalesPDFExportWorker
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.text.DecimalFormat
import java.math.RoundingMode
import kotlinx.coroutines.launch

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
    val isDriveConnected by viewModel.isDriveConnected.collectAsState()
    val printerAddress by viewModel.printerAddress.collectAsState()
    val userIsAdmin = userRole.equals("admin", ignoreCase = true)
    val context = LocalContext.current
    
    // Automatically reset selection to Total Sales when entering screen
    LaunchedEffect(Unit) {
        viewModel.resetSelection()
    }

    var showDatePicker by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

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
                    Text("OK", color = Color(0xFFFF751F), fontSize = 16.sp, fontFamily = InterBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = Color.Gray, fontSize = 16.sp, fontFamily = InterBold)
                }
            },
            colors = DatePickerDefaults.colors(containerColor = Color.White)
        ) {
            MaterialTheme(
                typography = MaterialTheme.typography.copy(
                    titleSmall = MaterialTheme.typography.titleSmall.copy(fontSize = 18.sp),  // Month and year
                    bodySmall = MaterialTheme.typography.bodySmall.copy(fontSize = 16.sp),    // "S M T W T F S"
                    bodyLarge = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),    // Day numbers
                )
            ) {
                DatePicker(
                    state = datePickerState,
                    modifier = Modifier.weight(1f),
                    title = { Text("Select Date", color = Color.Black, fontSize = 20.sp, fontFamily = InterBold, modifier = Modifier.padding(16.dp)) },
                    headline = {
                        val formatter = DatePickerDefaults.dateFormatter()
                        val locale = Locale.getDefault()
                        val date = formatter.formatDate(datePickerState.selectedDateMillis, locale) ?: "Date Selected"

                        Text(date, color = Color.Black, fontSize = 16.sp, fontFamily = InterBold, modifier = Modifier.padding(16.dp))
                    },
                    colors = DatePickerDefaults.colors(
                        containerColor = Color.White,
                        titleContentColor = Color.Black,
                        headlineContentColor = Color.Black,
                        weekdayContentColor = Color.Black,
                        subheadContentColor = Color.Black,
                        navigationContentColor = Color.Black,
                        selectedDayContainerColor = Color(0xFFFF751F),
                        selectedDayContentColor = Color.White,
                        dayContentColor = Color.Black,
                        todayContentColor = Color(0xFFFF751F),
                        todayDateBorderColor = Color(0xFFFF751F),
                        dayInSelectionRangeContainerColor = Color(0xFFFF751F).copy(alpha = 0.1f),
                        dayInSelectionRangeContentColor = Color(0xFFFF751F),
                        dateTextFieldColors = TextFieldDefaults.colors(
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            cursorColor = Color.Black,
                            focusedLabelColor = Color.Black,
                            unfocusedLabelColor = Color.Black,
                            errorContainerColor = Color.White,
                            errorTextColor = Color.Black,
                            errorIndicatorColor = Color.Black,
                            errorLabelColor = Color.Black,
                            focusedIndicatorColor = Color.Black,
                            unfocusedIndicatorColor = Color.LightGray
                        )
                    ),
                    showModeToggle = true
                )
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val isMobile = screenWidth < 600.dp
        val isCompact = screenWidth < 900.dp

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
                    onMenuClick = if (isMobile) {
                        { scope.launch { drawerState.open() } }
                    } else null
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White)
                ) {
                    // 1. Sidebar
                    if (!isMobile) {
                        Sidebar(
                            modifier = Modifier.width(if (isCompact) 200.dp else 250.dp),
                            onNavigateToSettings = onNavigateToSettings,
                            onNavigateToDashboard = onNavigateToDashboard,
                            onNavigateToInventory = onNavigateToInventory,
                            onNavigateToMenu = onNavigateToMenu,
                            onNavigateToOrders = onNavigateToOrders,
                            onNavigateToSales = onNavigateToSales,
                        )
                    }

                    // 2. Main Content
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFf3f4f0))
                            .padding(horizontal = if (isMobile) 16.dp else 24.dp)
                            .padding(top = 16.dp)
                    ) {
                        // Header Row: Title and Buttons
                        if (isMobile) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "SALES",
                                    fontFamily = InterBold,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.Black
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ExportButton(isMobile, isDriveConnected, context, viewModel, uiState, Modifier.weight(1f))
                                    PrintButton(isMobile, printerAddress, context, uiState, Modifier.weight(1f))
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SALES",
                                    fontFamily = InterBold,
                                    fontSize = 50.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.Black
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ExportButton(isMobile, isDriveConnected, context, viewModel, uiState, Modifier)
                                    PrintButton(isMobile, printerAddress, context, uiState, Modifier)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        if (isMobile) {
                            // Mobile View: Stacks Summary Cards horizontally, main chart taking full width below
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Horizontally scrollable summary cards
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(modifier = Modifier.width(140.dp)) {
                                        SummaryCard(
                                            title = "Total Sales",
                                            value = formatValue(uiState.totalSalesAmount),
                                            subtext = "*Daily sales",
                                            containerColor = if (uiState.selectedSummaryType == SalesSummaryType.TOTAL_SALES) Color.White else Color(0xFFFFBD59),
                                            contentColor = if (uiState.selectedSummaryType == SalesSummaryType.TOTAL_SALES) Color.Black else Color.White,
                                            isSelected = uiState.selectedSummaryType == SalesSummaryType.TOTAL_SALES,
                                            onClick = { viewModel.selectSummaryType(SalesSummaryType.TOTAL_SALES) },
                                            isMobile = true
                                        )
                                    }
                                    Box(modifier = Modifier.width(140.dp)) {
                                        SummaryCard(
                                            title = "Total Orders",
                                            value = uiState.totalOrdersCount.toString(),
                                            subtext = "*Daily no. of orders",
                                            containerColor = if (uiState.selectedSummaryType == SalesSummaryType.TOTAL_ORDERS) Color.White else Color(0xFFFF751F),
                                            contentColor = if (uiState.selectedSummaryType == SalesSummaryType.TOTAL_ORDERS) Color.Black else Color.White,
                                            isSelected = uiState.selectedSummaryType == SalesSummaryType.TOTAL_ORDERS,
                                            onClick = { viewModel.selectSummaryType(SalesSummaryType.TOTAL_ORDERS) },
                                            isMobile = true
                                        )
                                    }
                                    Box(modifier = Modifier.width(140.dp)) {
                                        SummaryCard(
                                            title = "Items Sold",
                                            value = uiState.totalItemsSold.toInt().toString(),
                                            subtext = "*Daily no. of items sold",
                                            containerColor = if (uiState.selectedSummaryType == SalesSummaryType.ITEMS_SOLD) Color.White else Color(0xFFEC1C24),
                                            contentColor = if (uiState.selectedSummaryType == SalesSummaryType.ITEMS_SOLD) Color.Black else Color.White,
                                            isSelected = uiState.selectedSummaryType == SalesSummaryType.ITEMS_SOLD,
                                            onClick = { viewModel.selectSummaryType(SalesSummaryType.ITEMS_SOLD) },
                                            isMobile = true
                                        )
                                    }
                                }

                                // Main Chart Content
                                ChartsCard(uiState, isMobile, showDatePicker = { showDatePicker = true }, viewModel)
                            }
                        } else {
                            // Desktop/Tablet View: Side-by-side Layout
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                // Left Column: Summary Cards
                                Column(
                                    modifier = Modifier.width(if (isCompact) 180.dp else 250.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    SummaryCard(
                                        title = "Total Sales",
                                        value = formatValue(uiState.totalSalesAmount),
                                        subtext = "*Daily sales",
                                        containerColor = if (uiState.selectedSummaryType == SalesSummaryType.TOTAL_SALES) Color.White else Color(0xFFFFBD59),
                                        contentColor = if (uiState.selectedSummaryType == SalesSummaryType.TOTAL_SALES) Color.Black else Color.White,
                                        isSelected = uiState.selectedSummaryType == SalesSummaryType.TOTAL_SALES,
                                        onClick = { viewModel.selectSummaryType(SalesSummaryType.TOTAL_SALES) },
                                        isMobile = false
                                    )
                                    SummaryCard(
                                        title = "Total Orders",
                                        value = uiState.totalOrdersCount.toString(),
                                        subtext = "*Daily no. of orders",
                                        containerColor = if (uiState.selectedSummaryType == SalesSummaryType.TOTAL_ORDERS) Color.White else Color(0xFFFF751F),
                                        contentColor = if (uiState.selectedSummaryType == SalesSummaryType.TOTAL_ORDERS) Color.Black else Color.White,
                                        isSelected = uiState.selectedSummaryType == SalesSummaryType.TOTAL_ORDERS,
                                        onClick = { viewModel.selectSummaryType(SalesSummaryType.TOTAL_ORDERS) },
                                        isMobile = false
                                    )
                                    SummaryCard(
                                        title = "Items Sold",
                                        value = uiState.totalItemsSold.toInt().toString(),
                                        subtext = "*Daily no. of items sold",
                                        containerColor = if (uiState.selectedSummaryType == SalesSummaryType.ITEMS_SOLD) Color.White else Color(0xFFEC1C24),
                                        contentColor = if (uiState.selectedSummaryType == SalesSummaryType.ITEMS_SOLD) Color.Black else Color.White,
                                        isSelected = uiState.selectedSummaryType == SalesSummaryType.ITEMS_SOLD,
                                        onClick = { viewModel.selectSummaryType(SalesSummaryType.ITEMS_SOLD) },
                                        isMobile = false
                                    )
                                }

                                // Right Card: Sales Visualizations
                                Box(modifier = Modifier.weight(1f)) {
                                    ChartsCard(uiState, isMobile, showDatePicker = { showDatePicker = true }, viewModel)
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
fun ItemsSoldVisualization(
    popularItems: List<PopularItem>,
    popularSauces: List<PopularSauce>,
    itemsSoldDetails: List<ItemSoldDetail>,
    categoryFilter: String?,
    availableCategories: List<String>,
    onCategoryFilterChange: (String?) -> Unit,
    isMobile: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (isMobile) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                HorizontalBarChart(
                    title = "Popular Dishes",
                    labels = popularItems.map { it.name },
                    values = popularItems.map { it.count.toFloat() },
                    modifier = Modifier.height(200.dp),
                    isMobile = true
                )
                HorizontalBarChart(
                    title = "Most Requested Sauces",
                    labels = popularSauces.map { it.name },
                    values = popularSauces.map { it.count.toFloat() },
                    modifier = Modifier.height(200.dp),
                    isMobile = true
                )
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    HorizontalBarChart(
                        title = "Popular Dishes",
                        labels = popularItems.map { it.name },
                        values = popularItems.map { it.count.toFloat() },
                        modifier = Modifier.height(250.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    HorizontalBarChart(
                        title = "Most Requested Sauces",
                        labels = popularSauces.map { it.name },
                        values = popularSauces.map { it.count.toFloat() },
                        modifier = Modifier.height(250.dp)
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(32.dp))
        
        ItemsSoldTable(
            details = itemsSoldDetails,
            categoryFilter = categoryFilter,
            availableCategories = availableCategories,
            onCategoryFilterChange = onCategoryFilterChange,
            isMobile = isMobile
        )
    }
}

@Composable
fun HorizontalBarChart(
    title: String,
    labels: List<String>,
    values: List<Float>,
    modifier: Modifier = Modifier,
    isMobile: Boolean = false
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        // Chart Body
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Y-axis Labels
            Column(
                modifier = Modifier.fillMaxHeight().width(if (isMobile) 80.dp else 100.dp),
                verticalArrangement = Arrangement.SpaceAround,
                horizontalAlignment = Alignment.End
            ) {
                labels.forEach { label ->
                    Text(label, fontFamily = DMSansRegular, fontSize = if (isMobile) 12.sp else 14.sp, color = Color.Black, fontWeight = FontWeight.Bold, maxLines = 2, lineHeight = 12.sp)
                }
                if (labels.isEmpty()) {
                    repeat(5) { Spacer(modifier = Modifier.height(10.dp)) }
                }
            }
            
            Spacer(modifier = Modifier.width(8.dp))
            
            // Bars
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                val maxVal = 20f // Fixed max as requested: 0 5 10 15 20

                Canvas(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // Grid lines
                    for (i in 0..4) {
                        val x = size.width * (i * 5f / maxVal)
                        drawLine(Color.LightGray.copy(alpha = 0.5f), start = Offset(x, 0f), end = Offset(x, size.height))
                    }

                    // Bars
                    val slotCount = labels.size.coerceAtLeast(1)
                    val barHeight = size.height / (slotCount * 2)
                    labels.forEachIndexed { index, _ ->
                        val value = values.getOrNull(index) ?: 0f
                        val barWidth = (value / maxVal) * size.width
                        val slotHeight = size.height / slotCount
                        val y = slotHeight * index + (slotHeight - barHeight) / 2

                        drawRect(
                            color = Color(0xFFEC1C24),
                            topLeft = Offset(0f, y),
                            size = Size(barWidth.coerceAtMost(size.width), barHeight)
                        )
                    }
                }

                // X-axis Labels
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf(0, 5, 10, 15, 20).forEach { valLabel ->
                        Text(valLabel.toString(), fontSize = if (isMobile) 12.sp else 14.sp, color = Color.Gray)
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Surface(
            color = Color(0xFFf3f4f0),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(title, fontFamily = DMSansBold, fontSize = if (isMobile) 16.sp else 20.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), fontWeight = FontWeight.Bold, color = Color.Black)
        }
    }
}

@Composable
fun ItemsSoldTable(
    details: List<ItemSoldDetail>,
    categoryFilter: String?,
    availableCategories: List<String>,
    onCategoryFilterChange: (String?) -> Unit,
    isMobile: Boolean = false
) {
    var showFilterMenu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(color = Color(0xFFFFBD59), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(vertical = 14.dp, horizontal = if (isMobile) 12.dp else 20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (isMobile) "Item" else "Item Name", fontFamily = InterBold, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.Center, color = Color.White, fontSize = if (isMobile) 14.sp else 18.sp)
                if (!isMobile) {
                    Text("Category", fontFamily = InterBold, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = Color.White, fontSize = 18.sp)
                }
                Text(if (isMobile) "Qty" else "Quantity Sold", fontFamily = InterBold, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = Color.White, fontSize = if (isMobile) 14.sp else 18.sp)
                Text(if (isMobile) "Revenue" else "Total Revenue", fontFamily = InterBold, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = Color.White, fontSize = if (isMobile) 14.sp else 18.sp)
                
                Box(modifier = Modifier.weight(0.15f)) {
                    Icon(
                        imageVector = if (categoryFilter != null) Icons.Default.FilterAlt else Icons.Outlined.FilterAlt,
                        contentDescription = "Filter",
                        tint = Color.White,
                        modifier = Modifier
                            .size(24.dp)
                            .clickable { showFilterMenu = true }
                    )
                    
                    DropdownMenu(
                        expanded = showFilterMenu,
                        onDismissRequest = { showFilterMenu = false },
                        modifier = Modifier.background(Color.White)
                    ) {
                        DropdownMenuItem(
                            text = { Text("All Categories", color = Color.Black, fontFamily = DMSansRegular, fontSize = 16.sp) },
                            onClick = {
                                onCategoryFilterChange(null)
                                showFilterMenu = false
                            }
                        )
                        availableCategories.forEach { category ->
                            DropdownMenuItem(
                                text = { Text(category, color = Color.Black, fontFamily = DMSansRegular, fontSize = 16.sp) },
                                onClick = {
                                    onCategoryFilterChange(category)
                                    showFilterMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        
        if (details.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                Text("no current item sold", fontSize = 18.sp, fontStyle = FontStyle.Italic, color = Color.Gray)
            }
        } else {
            // Fixed height for 7 rows (approx 14dp padding * 2 + 24dp text height = 52dp per row)
            // 52dp * 7 = 364dp
            Box(modifier = Modifier.fillMaxWidth().height(364.dp)) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(details) { detail ->
                        Row(modifier = Modifier.padding(vertical = 14.dp, horizontal = if (isMobile) 12.dp else 20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(detail.itemName, modifier = Modifier.weight(1.5f), textAlign = TextAlign.Center, color = Color.Black, fontSize = if (isMobile) 13.sp else 16.sp)
                            if (!isMobile) {
                                Text(detail.category, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = Color.Black, fontSize = 16.sp)
                            }
                            Text(detail.quantitySold.toString(), modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = Color.Black, fontSize = if (isMobile) 13.sp else 16.sp)
                            // Safe navigation/handling
                            val revenue = detail.totalRevenue
                            val formattedRevenue = if (revenue.isFinite()) {
                                String.format(Locale.getDefault(), "%,.0f", revenue)
                            } else {
                                "0"
                            }
                            Text("₱$formattedRevenue", modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = Color.Black, fontSize = if (isMobile) 13.sp else 16.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(if (isMobile) 4.dp else 20.dp))
                        }
                        HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

fun formatValue(value: Double): String {
    return if (value >= 1000) {
        val kValue = value / 1000.0
        val df = DecimalFormat("0.##")
        df.roundingMode = RoundingMode.DOWN
        "${df.format(kValue)}k"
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
    onClick: () -> Unit,
    isMobile: Boolean = false
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 8.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().height(if (isMobile) 120.dp else 180.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(title, fontSize = if (isMobile) 20.sp else 32.sp, fontFamily = DMSansBold, fontWeight = FontWeight.Bold, color = contentColor)
            Text(value, fontSize = if (isMobile) 40.sp else 72.sp, fontFamily = FredokaBold, fontWeight = FontWeight.Black, color = contentColor)
            Text(subtext, fontSize = if (isMobile) 10.sp else 14.sp, fontFamily = DMSansBold, fontStyle = FontStyle.Italic, color = contentColor)
        }
    }
}

@Composable
fun BarChart(data: List<HourlySales>, modifier: Modifier = Modifier) {
    val maxAmount = (data.maxOfOrNull { it.amount } ?: 100.0).coerceAtLeast(100.0)
    val yAxisSteps = 5
    val brandOrange = Color(0xFFFFBD59)

    Row(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxHeight().width(50.dp).padding(bottom = 25.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            for (i in yAxisSteps downTo 0) {
                val label = (maxAmount * i / yAxisSteps).toInt()
                Text(text = label.toString(), fontFamily = DMSansRegular, fontSize = 14.sp, color = Color.Gray)
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(modifier = Modifier.weight(1f)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    for (i in 0..yAxisSteps) {
                        val y = size.height * i / yAxisSteps
                        drawLine(color = Color.LightGray.copy(alpha = 0.3f), start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                }
                Row(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.Bottom) {
                    data.forEach { hourly ->
                        val barHeightFactor = (hourly.amount / maxAmount).toFloat().coerceIn(0.01f, 1f)
                        Box(modifier = Modifier.weight(1f).fillMaxHeight(barHeightFactor).padding(horizontal = 6.dp).background(brandOrange, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)))
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(end = 8.dp), horizontalArrangement = Arrangement.SpaceAround) {
                data.forEach { hourly ->
                    val hourText = when {
                        hourly.hour == 12 -> "12:00"
                        hourly.hour > 12 -> "${hourly.hour - 12}:00"
                        else -> "${hourly.hour}:00"
                    }
                    Text(text = hourText, fontFamily = DMSansRegular, fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun LineChart(data: List<SpeedOfService>, modifier: Modifier = Modifier) {
    val maxMinutes = (data.maxOfOrNull { it.avgMinutes } ?: 10.0).coerceAtLeast(10.0).let { if (it % 2 == 0.0) it else it + 1 }
    val yAxisSteps = 5
    val brandOrange = Color(0xFFFF751F)

    Row(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxHeight().width(50.dp).padding(bottom = 25.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            for (i in yAxisSteps downTo 0) {
                val label = (maxMinutes * i / yAxisSteps).toInt()
                Text(text = label.toString(), fontFamily = DMSansRegular, fontSize = 14.sp, color = Color.Gray)
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(modifier = Modifier.weight(1f)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    for (i in 0..yAxisSteps) {
                        val y = size.height * i / yAxisSteps
                        drawLine(color = Color.LightGray.copy(alpha = 0.3f), start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                    
                    if (data.isNotEmpty()) {
                        val points = data.mapIndexed { index, sos ->
                            val x = size.width * (index.toFloat() / (data.size - 1).coerceAtLeast(1))
                            val y = size.height - (size.height * (sos.avgMinutes.toFloat() / maxMinutes.toFloat()))
                            Offset(x, y)
                        }
                        
                        val path = Path().apply {
                            points.forEachIndexed { i, offset ->
                                if (i == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
                            }
                        }
                        drawPath(path = path, color = brandOrange, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                        
                        points.forEach { offset ->
                            drawCircle(color = brandOrange, radius = 5.dp.toPx(), center = offset)
                            drawCircle(color = Color.White, radius = 2.dp.toPx(), center = offset)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                data.forEach { sos ->
                    val hourText = when {
                        sos.hour == 12 -> "12:00"
                        sos.hour > 12 -> "${sos.hour - 12}:00"
                        else -> "${sos.hour}:00"
                    }
                    Text(text = hourText, fontFamily = DMSansRegular, fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun PaymentMethodDonut(stats: List<PaymentMethodStats>, modifier: Modifier = Modifier, isMobile: Boolean = false) {
    val totalCount = stats.sumOf { it.count }
    val colors = listOf(Color(0xFFFFBD59), Color(0xFFE21A22))

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = if (isMobile) Modifier.fillMaxWidth().padding(top = 16.dp) else Modifier
    ) {
        Box(modifier = if (isMobile) modifier.align(Alignment.CenterHorizontally) else modifier, contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (totalCount <= 0) {
                    drawArc(color = Color.LightGray, startAngle = 0f, sweepAngle = 360f, useCenter = false, style = Stroke(width = 40.dp.toPx(), cap = StrokeCap.Butt))
                } else {
                    var startAngle = -90f
                    stats.forEachIndexed { index, stat ->
                        val sweepAngle = (stat.count.toFloat() / totalCount * 360f)
                        drawArc(color = colors[index % colors.size], startAngle = startAngle, sweepAngle = sweepAngle, useCenter = false, style = Stroke(width = 40.dp.toPx(), cap = StrokeCap.Butt))
                        startAngle += sweepAngle
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            stats.forEachIndexed { index, stat ->
                val percentage = if (totalCount > 0) (stat.count.toFloat() / totalCount * 100).toInt() else 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(12.dp).background(colors[index % colors.size], RoundedCornerShape(6.dp)))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${stat.method} $percentage%", fontFamily = DMSansRegular, fontSize = 16.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun OrderSourceDonut(stats: List<OrderSourceStats>, modifier: Modifier = Modifier, isMobile: Boolean = false) {
    val totalCount = stats.sumOf { it.count }
    val colors = listOf(Color(0xFFE21A22), Color(0xFFFFBD59))
    
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = if (isMobile) Modifier.fillMaxWidth().padding(top = 16.dp) else Modifier
    ) {
        Box(modifier = if (isMobile) modifier.align(Alignment.CenterHorizontally) else modifier, contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (totalCount <= 0) {
                    drawArc(color = Color.LightGray, startAngle = 0f, sweepAngle = 360f, useCenter = false, style = Stroke(width = 40.dp.toPx(), cap = StrokeCap.Butt))
                } else {
                    var startAngle = -90f
                    stats.forEachIndexed { index, stat ->
                        val sweepAngle = (stat.count.toFloat() / totalCount * 360f)
                        drawArc(color = colors[index % colors.size], startAngle = startAngle, sweepAngle = sweepAngle, useCenter = false, style = Stroke(width = 40.dp.toPx(), cap = StrokeCap.Butt))
                        startAngle += sweepAngle
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            stats.forEachIndexed { index, stat ->
                val percentage = if (totalCount > 0) (stat.count.toFloat() / totalCount * 100).toInt() else 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(12.dp).background(colors[index % colors.size], RoundedCornerShape(6.dp)))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${stat.source} $percentage%", fontFamily = DMSansRegular, fontSize = 16.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun PaymentMethodTable(stats: List<PaymentMethodStats>, isMobile: Boolean = false) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(color = Color(0xFFFF751F), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(vertical = 14.dp, horizontal = if (isMobile) 12.dp else 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Method", fontFamily = InterBold, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = Color.White, fontSize = if (isMobile) 14.sp else 18.sp)
                Text(if (isMobile) "Count" else "Transaction Count", fontFamily = InterBold, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.Center, color = Color.White, fontSize = if (isMobile) 14.sp else 18.sp)
                Text("Amount", fontFamily = InterBold, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End, color = Color.White, fontSize = if (isMobile) 14.sp else 18.sp)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        stats.forEach { stat ->
            Row(modifier = Modifier.padding(vertical = 14.dp, horizontal = if (isMobile) 12.dp else 20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stat.method, fontFamily = DMSansRegular, modifier = Modifier.weight(1f), color = Color.Black, fontSize = if (isMobile) 14.sp else 18.sp)
                Text(stat.count.toString(), fontFamily = DMSansRegular, modifier = Modifier.weight(1.5f), textAlign = TextAlign.Center, color = Color.Black, fontSize = if (isMobile) 14.sp else 18.sp)
                Text("₱${String.format(Locale.getDefault(), "%,.0f", stat.amount)}", fontFamily = DMSansRegular, modifier = Modifier.weight(1f), textAlign = TextAlign.End, color = Color.Black, fontSize = if (isMobile) 14.sp else 18.sp, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
        }
        Row(modifier = Modifier.padding(vertical = 20.dp, horizontal = if (isMobile) 12.dp else 20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Total", fontFamily = DMSansRegular, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f), color = Color.Black, fontSize = if (isMobile) 14.sp else 18.sp)
            Text(stats.sumOf { it.count }.toString(), fontFamily = DMSansRegular, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.Center, color = Color.Black, fontSize = if (isMobile) 14.sp else 18.sp)
            Text("₱${String.format(Locale.getDefault(), "%,.0f", stats.sumOf { it.amount })}", fontFamily = DMSansRegular, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f), textAlign = TextAlign.End, color = Color.Black, fontSize = if (isMobile) 14.sp else 18.sp)
        }
    }
}

@Composable
fun OrderSourceTable(stats: List<OrderSourceStats>, isMobile: Boolean = false) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(color = Color(0xFFFF751F), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(vertical = 14.dp, horizontal = if (isMobile) 12.dp else 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Source", fontFamily = InterBold, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = Color.White, fontSize = if (isMobile) 14.sp else 18.sp)
                Text("Count", fontFamily = InterBold, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.Center, color = Color.White, fontSize = if (isMobile) 14.sp else 18.sp)
                Text("Avg Val", fontFamily = InterBold, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End, color = Color.White, fontSize = if (isMobile) 14.sp else 18.sp)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        stats.forEach { stat ->
            Row(modifier = Modifier.padding(vertical = 14.dp, horizontal = if (isMobile) 12.dp else 20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stat.source, fontFamily = DMSansRegular, modifier = Modifier.weight(1f), color = Color.Black, fontSize = if (isMobile) 14.sp else 18.sp)
                Text(stat.count.toString(), fontFamily = DMSansRegular, modifier = Modifier.weight(1.5f), textAlign = TextAlign.Center, color = Color.Black, fontSize = if (isMobile) 14.sp else 18.sp)
                Text("₱${String.format(Locale.getDefault(), "%,.0f", stat.avgOrderValue)}", fontFamily = DMSansRegular, modifier = Modifier.weight(1.5f), textAlign = TextAlign.Center, color = Color.Black, fontSize = if (isMobile) 14.sp else 18.sp, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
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
        NavigationItem("Sales", R.drawable.sales_icon, true, onClick = onNavigateToSales)
        NavigationItem("Settings", R.drawable.settings_icon, false, onClick = onNavigateToSettings)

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

    @Composable
    fun ExportButton(isMobile: Boolean = false, isDriveConnected: Boolean = false, context: android.content.Context, viewModel: SalesViewModel, uiState: SalesUiState, modifier: Modifier = Modifier) {
        Button(
            onClick = {
                if (!isDriveConnected) {
                    Toast.makeText(context, "Connect a Google Drive account in Settings before exporting.", Toast.LENGTH_LONG).show()
                } else if (!viewModel.isNetworkAvailable()) {
                    Toast.makeText(context, "No Internet Connection", Toast.LENGTH_SHORT).show()
                } else {
                    val request = SalesPDFExportWorker.buildRequest(uiState.selectedDate)
                    WorkManager.getInstance(context).enqueue(request)
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFff751f)),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(horizontal = if (isMobile) 8.dp else 16.dp, vertical = 8.dp),
            modifier = modifier
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(if (isMobile) 18.dp else 24.dp), tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("EXPORT", fontFamily = InterBold, fontSize = if (isMobile) 14.sp else 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }

    @Composable
    fun PrintButton(isMobile: Boolean, printerAddress: String?, context: android.content.Context, uiState: SalesUiState, modifier: Modifier = Modifier) {
        var isPrinting by remember { mutableStateOf(false) }
        var printWorkId by remember { mutableStateOf<java.util.UUID?>(null) }

        LaunchedEffect(printWorkId) {
            printWorkId?.let { id ->
                WorkManager.getInstance(context).getWorkInfoByIdFlow(id).collect { workInfo ->
                    if (workInfo != null) {
                        when (workInfo.state) {
                            androidx.work.WorkInfo.State.SUCCEEDED -> {
                                Toast.makeText(context, "Sales report printed successfully!", Toast.LENGTH_SHORT).show()
                                isPrinting = false
                                printWorkId = null
                            }
                            androidx.work.WorkInfo.State.FAILED -> {
                                val errorMsg = workInfo.outputData.getString(PrintSalesWorker.KEY_ERROR) ?: "Unknown error"
                                Toast.makeText(context, "Print failed: $errorMsg", Toast.LENGTH_LONG).show()
                                isPrinting = false
                                printWorkId = null
                            }
                            else -> {}
                        }
                    }
                }
            }
        }

        Button(
            onClick = {
                if (printerAddress == null) {
                    Toast.makeText(context, "Printer not configured in Settings", Toast.LENGTH_LONG).show()
                } else {
                    val request = PrintSalesWorker.buildRequest(uiState.selectedDate)
                    WorkManager.getInstance(context).enqueue(request)
                    printWorkId = request.id
                    Toast.makeText(context, "Printing sales report...", Toast.LENGTH_SHORT).show()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFec1c24)),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(horizontal = if (isMobile) 8.dp else 16.dp, vertical = 8.dp),
            modifier = modifier,
            enabled = !isPrinting
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                if (isPrinting) {
                    CircularProgressIndicator(modifier = Modifier.size(if (isMobile) 18.dp else 24.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(if (isMobile) 18.dp else 24.dp), tint = Color.White)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isPrinting) "PRINTING..." else "PRINT", fontFamily = InterBold, fontSize = if (isMobile) 14.sp else 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }

    @Composable
    fun ChartsCard(uiState: SalesUiState, isMobile: Boolean, showDatePicker: () -> Unit, viewModel: SalesViewModel) {
        Card(
            modifier = Modifier.fillMaxHeight().padding(bottom = 24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp).let { if (!isMobile) it.verticalScroll(rememberScrollState()) else it }) {

                // Date Selector
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { showDatePicker() }
                ) {
                    Text(
                        uiState.selectedDate.format(DateTimeFormatter.ofPattern("MMMM dd, yyyy")),
                        fontSize = if (isMobile) 18.sp else 24.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterBold,
                        color = Color.Black
                    )
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.Black, modifier = Modifier.size(if (isMobile) 24.dp else 32.dp))
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (uiState.selectedSummaryType == SalesSummaryType.ITEMS_SOLD) {
                    ItemsSoldVisualization(
                        popularItems = uiState.popularItems,
                        popularSauces = uiState.popularSauces,
                        itemsSoldDetails = uiState.itemsSoldDetails,
                        categoryFilter = uiState.categoryFilter,
                        availableCategories = uiState.availableCategories,
                        onCategoryFilterChange = viewModel::setCategoryFilter,
                        isMobile = isMobile
                    )
                } else {
                    // Default Visualizations (Sales/Orders)
                    val upperLabel = if (uiState.selectedSummaryType == SalesSummaryType.TOTAL_ORDERS) "Speed of Service" else "Sales by Peak Hours"
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Surface(
                            color = Color(0xFFf3f4f0),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(upperLabel, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), fontSize = if (isMobile) 16.sp else 20.sp, fontFamily = DMSansBold, fontWeight = FontWeight.Bold, color = Color.Black)
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    if (uiState.selectedSummaryType == SalesSummaryType.TOTAL_ORDERS) {
                        LineChart(
                            data = uiState.speedOfService,
                            modifier = Modifier.fillMaxWidth().height(if (isMobile) 180.dp else 250.dp)
                        )
                    } else {
                        BarChart(
                            data = uiState.hourlySales,
                            modifier = Modifier.fillMaxWidth().height(if (isMobile) 180.dp else 250.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f), thickness = 2.dp)
                    Spacer(modifier = Modifier.height(20.dp))

                    // Lower Visualization: Donut & Table
                    val lowerLabel = if (uiState.selectedSummaryType == SalesSummaryType.TOTAL_ORDERS) "Order Source" else "Payment Method Split"
                    if (isMobile) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    color = Color(0xFFf3f4f0),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(lowerLabel, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), fontFamily = DMSansBold, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            if (uiState.selectedSummaryType == SalesSummaryType.TOTAL_ORDERS) {
                                OrderSourceDonut(stats = uiState.orderSourceStats, modifier = Modifier.size(180.dp).align(Alignment.CenterHorizontally), isMobile = true)
                                Spacer(modifier = Modifier.height(16.dp))
                                OrderSourceTable(stats = uiState.orderSourceStats, isMobile = true)
                            } else {
                                PaymentMethodDonut(stats = uiState.paymentMethodStats, modifier = Modifier.size(180.dp).align(Alignment.CenterHorizontally), isMobile = true)
                                Spacer(modifier = Modifier.height(16.dp))
                                PaymentMethodTable(stats = uiState.paymentMethodStats, isMobile = true)
                            }
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(contentAlignment = Alignment.Center) {
                                    Surface(
                                        color = Color(0xFFf3f4f0),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(lowerLabel, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), fontFamily = DMSansBold, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                    }
                                }
                                Spacer(modifier = Modifier.height(30.dp))

                                if (uiState.selectedSummaryType == SalesSummaryType.TOTAL_ORDERS) {
                                    OrderSourceDonut(stats = uiState.orderSourceStats, modifier = Modifier.size(240.dp))
                                } else {
                                    PaymentMethodDonut(stats = uiState.paymentMethodStats, modifier = Modifier.size(240.dp))
                                }
                            }

                            Spacer(modifier = Modifier.width(48.dp))

                            Column(modifier = Modifier.weight(1.5f)) {
                                if (uiState.selectedSummaryType == SalesSummaryType.TOTAL_ORDERS) {
                                    OrderSourceTable(stats = uiState.orderSourceStats)
                                } else {
                                    PaymentMethodTable(stats = uiState.paymentMethodStats)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
