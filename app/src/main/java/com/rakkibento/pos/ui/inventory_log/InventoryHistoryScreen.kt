package com.rakkibento.pos.ui.inventory_log

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.rakkibento.pos.R
import com.rakkibento.pos.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryHistoryScreen(
    userName: String,
    viewModel: InventoryHistoryViewModel,
    onBack: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToMenu: () -> Unit = {},
    onNavigateToInventory: () -> Unit = {},
    onNavigateToOrders: () -> Unit = {},
    onNavigateToDashboard: () -> Unit,
    onNavigateToSales: () -> Unit
) {
    val history = viewModel.inventoryHistory.collectAsLazyPagingItems()
    val sortColumn by viewModel.sortColumn.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    val startDate by viewModel.startDate.collectAsState()
    val endDate by viewModel.endDate.collectAsState()

    DisposableEffect(Unit) {
        onDispose { viewModel.resetFilters() }
    }

    var showDatePicker by remember { mutableStateOf(false) }
    val localStartDate = remember { mutableStateOf<Long?>(null) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val capturedStart = localStartDate.value
    val selectableDates = remember(capturedStart) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val start = capturedStart ?: return true
                return utcTimeMillis < start || utcTimeMillis <= start + TimeUnit.DAYS.toMillis(30)
            }
            override fun isSelectableYear(year: Int): Boolean = true
        }
    }

    val dateRangePickerState = rememberDateRangePickerState(
        selectableDates = selectableDates
    )

    LaunchedEffect(dateRangePickerState.selectedStartDateMillis) {
        localStartDate.value = dateRangePickerState.selectedStartDateMillis
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = {
                showDatePicker = false
                dateRangePickerState.setSelection(null, null)
                localStartDate.value = null
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val start = dateRangePickerState.selectedStartDateMillis
                        var end = dateRangePickerState.selectedEndDateMillis

                        if (start != null && end != null) {
                            val maxEnd = start + TimeUnit.DAYS.toMillis(30)
                            if (end > maxEnd) end = maxEnd
                        }

                        viewModel.onDateRangeSelected(start, end)
                        showDatePicker = false
                        dateRangePickerState.setSelection(null, null)
                        localStartDate.value = null
                    },
                    enabled = dateRangePickerState.selectedStartDateMillis != null
                ) {
                    Text("OK", color = Color(0xFFFF751F), fontSize = 16.sp, fontFamily = InterBold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDatePicker = false
                    dateRangePickerState.setSelection(null, null)
                    localStartDate.value = null
                }) {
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
                DateRangePicker(
                    state = dateRangePickerState,
                    modifier = Modifier.weight(1f),
                    title = {
                        Text(
                            "Select Date Range (Max 30 Days)",
                            modifier = Modifier.padding(16.dp),
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            fontSize = 18.sp,
                            fontFamily = InterBold
                        )
                    },
                    headline = {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val formatter = DatePickerDefaults.dateFormatter()
                            val locale = Locale.getDefault()
                            val startText = formatter.formatDate(dateRangePickerState.selectedStartDateMillis, locale) ?: "Start Date"
                            val endText = formatter.formatDate(dateRangePickerState.selectedEndDateMillis, locale) ?: "End Date"

                            Text(startText, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = InterBold)
                            Text("-", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = InterBold)
                            Text(endText, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = InterBold)
                        }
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
                    )
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isMobileDevice = maxWidth < 600.dp
            val isCompact = maxWidth < 900.dp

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
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(onClick = onBack) {
                                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.Black)
                                                }
                                                Text("HISTORY", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                            }
                                            DatePickerTriggerCompact(
                                                startDate = startDate,
                                                endDate = endDate,
                                                onClick = { showDatePicker = true },
                                                onClear = { viewModel.onDateRangeSelected(null, null) }
                                            )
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
                                                Text("INVENTORY HISTORY", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                            }
                                            DatePickerTriggerFull(
                                                startDate = startDate,
                                                endDate = endDate,
                                                onClick = { showDatePicker = true },
                                                onClear = { viewModel.onDateRangeSelected(null, null) }
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(24.dp))

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFFF5F5F5), RoundedCornerShape(24.dp))
                                            .padding(vertical = 12.dp, horizontal = if (isMobileDevice) 4.dp else 16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SortableHistoryHeader(
                                            label = if (isMobileDevice) "ITEM" else "ITEM NAME",
                                            column = InventoryHistoryViewModel.InventoryColumn.ITEM,
                                            currentSort = sortColumn,
                                            sortOrder = sortOrder,
                                            onSortChange = viewModel::onSortChange,
                                            modifier = Modifier.weight(1.5f),
                                            isMobile = isMobileDevice
                                        )
                                        SortableHistoryHeader(
                                            label = if (isMobileDevice) "TYP" else "TYPE",
                                            column = InventoryHistoryViewModel.InventoryColumn.TYPE,
                                            currentSort = sortColumn,
                                            sortOrder = sortOrder,
                                            onSortChange = viewModel::onSortChange,
                                            modifier = Modifier.weight(0.8f),
                                            isMobile = isMobileDevice
                                        )
                                        SortableHistoryHeader(
                                            label = "QTY",
                                            column = InventoryHistoryViewModel.InventoryColumn.QTY,
                                            currentSort = sortColumn,
                                            sortOrder = sortOrder,
                                            onSortChange = viewModel::onSortChange,
                                            modifier = Modifier.weight(0.7f),
                                            isMobile = isMobileDevice
                                        )
                                        if (!isMobileDevice) {
                                            SortableHistoryHeader(
                                                label = "REASON",
                                                column = InventoryHistoryViewModel.InventoryColumn.REASON,
                                                currentSort = sortColumn,
                                                sortOrder = sortOrder,
                                                onSortChange = viewModel::onSortChange,
                                                modifier = Modifier.weight(1.5f)
                                            )
                                        }
                                        SortableHistoryHeader(
                                            label = "DATE",
                                            column = InventoryHistoryViewModel.InventoryColumn.DATE,
                                            currentSort = sortColumn,
                                            sortOrder = sortOrder,
                                            onSortChange = viewModel::onSortChange,
                                            modifier = Modifier.weight(1.1f),
                                            isMobile = isMobileDevice
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    LazyColumn(
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        items(
                                            count = history.itemCount,
                                            key = history.itemKey { it.movement.movementId }
                                        ) { index ->
                                            history[index]?.let { item ->
                                                InventoryHistoryItem(item = item, isMobile = isMobileDevice)
                                                HorizontalDivider(color = Color.LightGray, thickness = 0.5.dp)
                                            }
                                        }

                                        when (val loadState = history.loadState.refresh) {
                                            is LoadState.Loading -> {
                                                item {
                                                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                                        CircularProgressIndicator(color = Color(0xFFFF751F))
                                                    }
                                                }
                                            }
                                            is LoadState.Error -> {
                                                item {
                                                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                                        Text("Error loading history", color = Color.Red)
                                                    }
                                                }
                                            }
                                            is LoadState.NotLoading -> {
                                                if (history.itemCount == 0) {
                                                    item {
                                                        Box(
                                                            modifier = Modifier.fillMaxWidth().padding(48.dp),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text("No movement history found.", color = Color.Gray, fontSize = 18.sp, fontFamily = DMSansRegular)
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        if (history.loadState.append is LoadState.Loading) {
                                            item {
                                                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                                    CircularProgressIndicator(color = Color(0xFFFF751F))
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
    }
}

@Composable
fun DatePickerTriggerCompact(startDate: Long?, endDate: Long?, onClick: () -> Unit, onClear: () -> Unit) {
    Surface(
        modifier = Modifier.clickable { onClick() }.border(1.5.dp, Color(0xFFFF751F), RoundedCornerShape(8.dp)),
        color = Color(0xFFF5F5F5),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.DateRange, contentDescription = null, tint = Color(0xFFFF751F), modifier = Modifier.size(20.dp))
            if (startDate != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color.Gray, modifier = Modifier.size(16.dp).clickable { onClear() })
            }
        }
    }
}

@Composable
fun DatePickerTriggerFull(startDate: Long?, endDate: Long?, onClick: () -> Unit, onClear: () -> Unit) {
    Surface(
        modifier = Modifier.clickable { onClick() }.border(2.dp, Color(0xFFFF751F), RoundedCornerShape(8.dp)),
        color = Color(0xFFF5F5F5),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.DateRange, contentDescription = null, tint = Color(0xFFFF751F), modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(8.dp))
            val df = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
            val dateText = if (startDate != null && endDate != null) "${df.format(Date(startDate))} - ${df.format(Date(endDate))}" else "Select Date Range"
            Text(text = dateText, color = Color.Black, fontSize = 16.sp, fontFamily = InterBold)
            if (startDate != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color.Gray, modifier = Modifier.size(20.dp).clickable { onClear() })
            }
        }
    }
}

@Composable
fun SortableHistoryHeader(
    label: String,
    column: InventoryHistoryViewModel.InventoryColumn,
    currentSort: InventoryHistoryViewModel.InventoryColumn,
    sortOrder: InventoryHistoryViewModel.SortOrder,
    onSortChange: (InventoryHistoryViewModel.InventoryColumn) -> Unit,
    modifier: Modifier = Modifier,
    isMobile: Boolean = false
) {
    Row(
        modifier = modifier
            .clickable { if (label != "REASON" && label != "TYPE") onSortChange(column) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontWeight = FontWeight.Bold,
            color = Color.Black,
            fontSize = if (isMobile) 14.sp else 16.sp,
            fontFamily = InterBold,
            textAlign = TextAlign.Center
        )
        if (!isMobile && label != "REASON" && label != "TYPE") {
            Spacer(modifier = Modifier.width(4.dp))
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.ArrowDropUp,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp).offset(y = (-4).dp),
                    tint = if (currentSort == column && sortOrder == InventoryHistoryViewModel.SortOrder.ASC)
                        Color(0xFFFF751F)
                    else
                        Color.Gray.copy(alpha = 0.5f)
                )
                Icon(
                    Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp).offset(y = 4.dp),
                    tint = if (currentSort == column && sortOrder == InventoryHistoryViewModel.SortOrder.DESC)
                        Color(0xFFFF751F)
                    else
                        Color.Gray.copy(alpha = 0.5f)
                )
            }
        }
    }
}

@Composable
fun InventoryHistoryItem(item: MovementWithIngredientName, isMobile: Boolean = false) {
    val movement = item.movement
    val dateFormat = remember { SimpleDateFormat(if (isMobile) "MM/dd HH:mm" else "MMM dd, yyyy HH:mm", Locale.getDefault()) }
    val formattedDate = dateFormat.format(Date(movement.createdAt))

    val typeColor = when (movement.movementType.lowercase()) {
        "restock", "initial" -> Color(0xFF4CAF50)
        "sale" -> Color(0xFFE21A22)
        "adjustment" -> Color(0xFFFF9800)
        else -> Color.Black
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp, horizontal = if (isMobile) 8.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = item.ingredientName,
            modifier = Modifier.weight(1.5f),
            textAlign = TextAlign.Center,
            color = Color.Black,
            fontSize = if (isMobile) 13.sp else 16.sp,
            fontFamily = DMSansRegular,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = movement.movementType.uppercase(),
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            color = typeColor,
            fontWeight = FontWeight.Bold,
            fontSize = if (isMobile) 13.sp else 16.sp,
            fontFamily = DMSansRegular,
        )
        Text(
            text = "${if (movement.quantity > 0 && movement.movementType != "sale") "+" else ""}${movement.quantity}",
            modifier = Modifier.weight(0.8f),
            textAlign = TextAlign.Center,
            color = if (movement.quantity < 0 || movement.movementType == "sale") Color.Red else Color.Black,
            fontSize = if (isMobile) 13.sp else 16.sp,
            fontFamily = DMSansRegular,
        )
        if (!isMobile) {
            Text(
                text = movement.reason ?: "-",
                modifier = Modifier.weight(1.5f),
                textAlign = TextAlign.Center,
                color = Color.Black,
                fontSize = 16.sp,
                fontFamily = DMSansRegular,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = formattedDate,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            color = Color.Black,
            fontSize = if (isMobile) 13.sp else 16.sp,
            fontFamily = DMSansRegular,
        )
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
