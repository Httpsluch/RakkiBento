package com.rakkibento.pos.ui.orders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rakkibento.pos.R
import com.rakkibento.pos.ui.add_order.PaymentMethod
import com.rakkibento.pos.ui.theme.*
import kotlinx.coroutines.launch
import org.bouncycastle.math.raw.Mod
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderScreen(
    userName: String,
    userRole: String,
    viewModel: OrderViewModel,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToDashboard: () -> Unit = {},
    onNavigateToInventory: () -> Unit = {},
    onNavigateToMenu: () -> Unit = {},
    onNavigateToOrders: () -> Unit = {},
    onNavigateToSales: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedOrder by remember { mutableStateOf<OrderDetails?>(null) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.setFilterStatus("All")
        viewModel.setSelectedDate(System.currentTimeMillis())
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
                    if (!isMobile) {
                        Sidebar(
                            modifier = Modifier.width(200.dp),
                            onNavigateToSettings = onNavigateToSettings,
                            onNavigateToDashboard = onNavigateToDashboard,
                            onNavigateToInventory = onNavigateToInventory,
                            onNavigateToMenu = onNavigateToMenu,
                            onNavigateToOrders = onNavigateToOrders,
                            onNavigateToSales = onNavigateToSales,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFf3f4f0))
                            .padding(horizontal = if (isMobile) 16.dp else 24.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ){
                            Text(
                                text = "ORDERS",
                                fontSize = if (isMobile) 32.sp else 42.sp,
                                fontFamily = InterBold,
                                fontWeight = FontWeight.Black,
                                color = Color.Black,
                                modifier = Modifier.padding(bottom = 8.dp, top = 12.dp)
                            )

                            var showDatePicker by remember { mutableStateOf(false) }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp))
                                    .border(1.dp, Color(0xFFFF751F), RoundedCornerShape(8.dp))
                                    .clickable { showDatePicker = true }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = "Select Date",
                                    tint = Color(0xFFFF751F),
                                    modifier = Modifier.size(if (isMobile) 20.dp else 24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(uiState.selectedDate)),
                                    fontSize = if (isMobile) 14.sp else 18.sp,
                                    fontFamily = InterBold,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black
                                )
                            }

                            if (showDatePicker) {
                                val datePickerState = rememberDatePickerState(
                                    initialSelectedDateMillis = uiState.selectedDate
                                )
                                DatePickerDialog(
                                    onDismissRequest = { showDatePicker = false },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            datePickerState.selectedDateMillis?.let {
                                                viewModel.setSelectedDate(it)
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
                                    DatePicker(
                                        state = datePickerState,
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

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (isMobile) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            viewModel.statuses.forEach { status ->
                                OrderChip(
                                    label = status.uppercase(),
                                    isSelected = uiState.filterStatus == status,
                                    onClick = { viewModel.setFilterStatus(status) },
                                    isMobile = isMobile
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(if (isMobile) 8.dp else 12.dp))

                        Card(
                            modifier = Modifier.fillMaxSize(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(if (isMobile) 12.dp else 16.dp)) {
                                if (!isMobile) {
                                    Surface(
                                        color = Color(0xFFf3f4f0),
                                        shape = RoundedCornerShape(24.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(
                                                vertical = 12.dp,
                                                horizontal = 24.dp
                                            ),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                "Order no.",
                                                fontFamily = InterBold,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                modifier = Modifier.weight(1f),
                                                textAlign = TextAlign.Center,
                                                color = Color.Black
                                            )
                                            Text(
                                                "Order",
                                                fontFamily = InterBold,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                modifier = Modifier.weight(2f),
                                                textAlign = TextAlign.Center,
                                                color = Color.Black
                                            )

                                            if (uiState.filterStatus == "canceled") {
                                                Text(
                                                    "Reason",
                                                    fontFamily = InterBold,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 16.sp,
                                                    modifier = Modifier.weight(1.5f),
                                                    textAlign = TextAlign.Center,
                                                    color = Color.Black
                                                )
                                            }

                                            Text(
                                                "Status",
                                                fontFamily = InterBold,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                modifier = Modifier.weight(1.2f),
                                                textAlign = TextAlign.Center,
                                                color = Color.Black
                                            )
                                            Text(
                                                "Order Total",
                                                fontFamily = InterBold,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                modifier = Modifier.weight(1.2f),
                                                textAlign = TextAlign.Center,
                                                color = Color.Black
                                            )
                                            Text(
                                                "Date & Time",
                                                fontFamily = InterBold,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                modifier = Modifier.weight(1.8f),
                                                textAlign = TextAlign.Center,
                                                color = Color.Black
                                            )
                                        }
                                    }
                                }

                                if (uiState.orders.isEmpty()) {
                                    val isToday = remember(uiState.selectedDate) {
                                        val today = Calendar.getInstance().apply {
                                            set(Calendar.HOUR_OF_DAY, 0)
                                            set(Calendar.MINUTE, 0)
                                            set(Calendar.SECOND, 0)
                                            set(Calendar.MILLISECOND, 0)
                                        }.timeInMillis
                                        val selected = Calendar.getInstance().apply {
                                            timeInMillis = uiState.selectedDate
                                            set(Calendar.HOUR_OF_DAY, 0)
                                            set(Calendar.MINUTE, 0)
                                            set(Calendar.SECOND, 0)
                                            set(Calendar.MILLISECOND, 0)
                                        }.timeInMillis
                                        today == selected
                                    }
                                    val emptyMessage = if (isToday) "No current orders today" else "No orders for this date"

                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = emptyMessage,
                                            color = Color.Gray,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(bottom = 16.dp)
                                    ) {
                                        items(uiState.orders) { order ->
                                            OrderRow(
                                                order = order,
                                                filterStatus = uiState.filterStatus,
                                                isMobile = isMobile,
                                                onClick = { selectedOrder = order }
                                            )
                                            HorizontalDivider(color = Color(0xFFEEEEEE), thickness = 1.dp)
                                        }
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
                managerPin = uiState.managerPin,
                onVerifyPassword = viewModel::verifyManagerPassword,
                onDismiss = { selectedOrder = null },
                onComplete = { saleId, method ->
                    viewModel.completeOrder(saleId, method)
                    selectedOrder = null
                },
                onCancel = { saleId, reason, prepared ->
                    viewModel.cancelOrder(saleId, reason, prepared)
                    selectedOrder = null
                },
                onVoid = { saleId, reason, prepared ->
                    viewModel.voidOrder(saleId, reason, prepared)
                    selectedOrder = null
                },
                isMobileScreen = isMobile
            )
        }
    }
}

enum class DialogState { SUMMARY, COMPLETE, CANCEL, VOID }

@Composable
fun OrderDetailsDialog(
    order: OrderDetails,
    managerPin: String?,
    onVerifyPassword: suspend (String) -> Boolean,
    onDismiss: () -> Unit,
    onComplete: (String, String?) -> Unit,
    onCancel: (String, String, Boolean) -> Unit,
    onVoid: (String, String, Boolean) -> Unit,
    isMobileScreen: Boolean
) {
    var dialogState by remember { mutableStateOf(DialogState.SUMMARY) }

    when (dialogState) {
        DialogState.SUMMARY -> {
            Dialog(onDismissRequest = onDismiss) {
                BoxWithConstraints {
                    // Decide between Icon and Text based on the DIALOG width itself
                    val isCompactDialog = maxWidth < 400.dp
                    val dialogWidth = if (maxWidth < 600.dp) Modifier.fillMaxWidth(0.95f) else Modifier.width(450.dp)

                    Card(
                        modifier = dialogWidth,
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Text(
                                text = "Order #${order.sale.orderNumber} Summary",
                                fontSize = if (isMobileScreen) 18.sp else 24.sp,
                                fontFamily = InterBold,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 12.dp),
                                color = Color.LightGray.copy(alpha = 0.5f),
                                thickness = 2.dp
                            )

                            Column(
                                modifier = Modifier.heightIn(max = 400.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                order.items.forEach { itemDetail ->
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${itemDetail.item.quantity.toInt()}x ${itemDetail.menuItem?.name ?: "Unknown"}",
                                                color = Color.Black,
                                                fontSize = if (isMobileScreen) 14.sp else 18.sp,
                                                fontFamily = DMSansBold,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "₱${
                                                    String.format(
                                                        Locale.getDefault(),
                                                        "%.2f",
                                                        itemDetail.item.subtotal
                                                    )
                                                }",
                                                color = Color.Black,
                                                fontSize = if (isMobileScreen) 14.sp else 18.sp,
                                                fontFamily = DMSansBold,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        // Customizations Indented
                                        Column(modifier = Modifier.padding(start = 24.dp)) {
                                            itemDetail.customizations.forEach { cust ->
                                                val text = when (cust.entity.action) {
                                                    "sauce" -> cust.menuItem?.name
                                                        ?: cust.entity.description ?: "Unknown Sauce"

                                                    "rice" -> if (cust.entity.description?.contains(
                                                            "Plain",
                                                            true
                                                        ) == true
                                                    ) null else cust.entity.description

                                                    "extra" -> "${cust.entity.quantity.toInt()} ${cust.entity.description ?: "Extra"}"
                                                    else -> cust.entity.description
                                                }
                                                if (text != null) {
                                                    Text(
                                                        text = text,
                                                        fontSize = if (isMobileScreen) 12.sp else 16.sp,
                                                        color = Color.DarkGray,
                                                        fontFamily = DMSansRegular
                                                    )
                                                }
                                            }

                                            if (!itemDetail.item.notes.isNullOrBlank()) {
                                                Text(
                                                    text = "Note: ${itemDetail.item.notes}",
                                                    fontSize = if (isMobileScreen) 12.sp else 16.sp,
                                                    color = Color(0xFFFF751F),
                                                    fontFamily = DMSansRegular,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Total",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isMobileScreen) 16.sp else 20.sp,
                                    color = Color.Black,
                                    fontFamily = DMSansBold
                                )
                                Text(
                                    "₱${
                                        String.format(
                                            Locale.getDefault(),
                                            "%.2f",
                                            order.sale.totalAmount
                                        )
                                    }",
                                    fontFamily = DMSansBold,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isMobileScreen) 16.sp else 20.sp,
                                    color = Color.Black
                                )
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = onDismiss,
                                    modifier = if (isMobileScreen) Modifier.weight(1f).height(45.dp) else Modifier.weight(0.9f).height(45.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(
                                            0xFFD9D9D9
                                        )
                                    ),
                                    shape = RoundedCornerShape(25.dp)
                                ) {
                                    Text(
                                        "Back",
                                        color = Color(0xFF555555),
                                        fontFamily = InterBold,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = if (isMobileScreen) 12.sp else 18.sp,
                                    )
                                }

                                if (order.sale.fulfillmentStatus.lowercase() == "processing") {
                                    Button(
                                        onClick = { dialogState = DialogState.CANCEL },
                                        modifier = if (isMobileScreen) Modifier.weight(0.8f).height(45.dp) else Modifier.weight(1.2f).height(45.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFFE21A22),
                                            disabledContainerColor = Color(0xFFD9D9D9),
                                            disabledContentColor = Color(0xFF555555),
                                        ),
                                        shape = RoundedCornerShape(25.dp),
                                        enabled = true
                                    ) {
                                        if (isMobileScreen) {
                                            Icon(
                                                Icons.Default.Cancel,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Text(
                                                "Cancel",
                                                fontFamily = InterBold,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp,
                                                color = Color.White
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            if (order.sale.status.lowercase() == "paid") {
                                                onComplete(order.sale.saleId, null)
                                            } else {
                                                dialogState = DialogState.COMPLETE
                                            }
                                        },
                                        modifier = if (isMobileScreen) Modifier.weight(0.8f).height(45.dp) else Modifier.weight(1.2f).height(45.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(
                                                0xFF7ED957
                                            )
                                        ),
                                        shape = RoundedCornerShape(25.dp)
                                    ) {
                                        if (isMobileScreen) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Text(
                                                "Complete",
                                                color = Color.White,
                                                fontFamily = InterBold,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp
                                            )
                                        }
                                    }
                                } else if (order.sale.fulfillmentStatus.lowercase() == "completed"){
                                    Button(
                                        onClick = { dialogState = DialogState.VOID },
                                        modifier = if (isMobileScreen) Modifier.weight(0.8f).height(45.dp) else Modifier.weight(1.2f).height(45.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFFE21A22),
                                            disabledContainerColor = Color(0xFFD9D9D9),
                                            disabledContentColor = Color(0xFF555555),
                                        ),
                                        shape = RoundedCornerShape(25.dp),
                                        enabled = true
                                    ) {
                                        if (isMobileScreen) {
                                            Icon(
                                                Icons.Default.Block,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Text(
                                                "Void",
                                                fontFamily = InterBold,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp,
                                                color = Color.White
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
        DialogState.COMPLETE -> {
            CompleteOrderDialog(
                total = order.sale.totalAmount,
                onDismiss = { dialogState = DialogState.SUMMARY },
                onConfirm = { method -> onComplete(order.sale.saleId, method) },
                isMobileScreen = isMobileScreen
            )
        }
        DialogState.CANCEL -> {
            VoidCancelOrderDialog(
                title = "Cancel Order",
                managerPin = managerPin,
                onVerifyPassword = onVerifyPassword,
                onDismiss = { dialogState = DialogState.SUMMARY },
                onConfirm = { reason, prepared -> onCancel(order.sale.saleId, reason, prepared) },
                isMobileScreen = isMobileScreen
            )
        }
        DialogState.VOID -> {
            VoidCancelOrderDialog(
                title = "Void Order",
                managerPin = managerPin,
                onVerifyPassword = onVerifyPassword,
                onDismiss = { dialogState = DialogState.SUMMARY },
                onConfirm = { reason, prepared -> onVoid(order.sale.saleId, reason, prepared) },
                isMobileScreen = isMobileScreen
            )
        }
    }
}

@Composable
fun CompleteOrderDialog(
    total: Double,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    isMobileScreen: Boolean
) {
    var selectedMethod by remember { mutableStateOf("Cash") }
    var methodExpanded by remember { mutableStateOf(false) }
    var cashTendered by remember { mutableStateOf("") }
    
    val change = remember(cashTendered, total) {
        val tendered = cashTendered.toDoubleOrNull() ?: 0.0
        if (tendered >= total) tendered - total else null
    }

    Dialog(onDismissRequest = onDismiss) {
        BoxWithConstraints {
            val isCompact = maxWidth < 400.dp
            val dialogWidth = if (maxWidth < 600.dp) Modifier.fillMaxWidth(0.95f) else Modifier.width(400.dp)

            Card(
                modifier = dialogWidth,
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        "Complete Order",
                        fontFamily = InterBold,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isMobileScreen) 18.sp else 24.sp,
                        color = Color.Black
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = Color.LightGray.copy(alpha = 0.5f)
                    )

                    Text(
                        "Payment Method",
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        fontFamily = DMSansBold,
                        fontSize = if (isMobileScreen) 16.sp else 20.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth().clickable { methodExpanded = true },
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5)),
                            border = BorderStroke(0.dp, Color.Transparent)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = selectedMethod,
                                    color = Color.Black,
                                    fontFamily = DMSansRegular,
                                    fontSize = if (isMobileScreen) 14.sp else 18.sp
                                )
                                Icon(
                                    Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = Color.Black
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = methodExpanded,
                            onDismissRequest = { methodExpanded = false },
                            modifier = Modifier.background(Color.White)
                        ) {
                            listOf("Cash", "E-Wallet").forEach { method ->
                                DropdownMenuItem(text = {
                                    Text(
                                        method,
                                        color = Color.Black,
                                        fontFamily = DMSansRegular,
                                        fontSize = if (isMobileScreen) 14.sp else 18.sp
                                    )
                                }, onClick = { selectedMethod = method; methodExpanded = false })
                            }
                        }
                    }

                    if (selectedMethod == "Cash") {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Cash Tendered",
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            fontFamily = DMSansBold,
                            fontSize = if (isMobileScreen) 16.sp else 20.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        BasicTextField(
                            value = cashTendered,
                            onValueChange = {
                                if (it.isEmpty() || it.matches(Regex("^\\d*(\\.\\d{0,2})?$"))) {
                                    val value = it.toDoubleOrNull() ?: 0.0
                                    if (value <= 99999) cashTendered = it
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                                .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp)),
                            textStyle = TextStyle(
                                fontFamily = DMSansRegular,
                                fontSize = if (isMobileScreen) 14.sp else 18.sp,
                                color = Color.Black
                            ),
                            cursorBrush = SolidColor(Color.Black),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (cashTendered.isEmpty()) Text("0.00", color = Color.Gray)
                                    innerTextField()
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Total",
                            color = Color.Black,
                            fontFamily = DMSansRegular,
                            fontSize = if (isMobileScreen) 16.sp else 20.sp
                        )
                        Text(
                            "₱${String.format(Locale.getDefault(), "%.2f", total)}",
                            fontFamily = DMSansRegular,
                            fontSize = if (isMobileScreen) 16.sp else 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                    }
                    if (selectedMethod == "Cash") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Change",
                                color = Color.Black,
                                fontFamily = DMSansRegular,
                                fontSize = if (isMobileScreen) 16.sp else 20.sp
                            )
                            Text(
                                text = if (change != null) "₱${
                                    String.format(
                                        Locale.getDefault(),
                                        "%.2f",
                                        change
                                    )
                                }" else "---",
                                fontFamily = DMSansRegular,
                                fontSize = if (isMobileScreen) 16.sp else 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f).height(45.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9D9D9)),
                            shape = RoundedCornerShape(25.dp)
                        ) {
                            Text(
                                "Cancel",
                                color = Color(0xFF555555),
                                fontWeight = FontWeight.Bold,
                                fontFamily = InterBold,
                                fontSize = if (isMobileScreen) 12.sp else 18.sp
                            )
                        }
                        Button(
                            onClick = { onConfirm(if (selectedMethod == "Cash") PaymentMethod.CASH.name.lowercase() else PaymentMethod.E_WALLET.name.lowercase()) },
                            modifier = Modifier.weight(1f).height(45.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF751F),
                                disabledContainerColor = Color(0xFFD9D9D9),
                                disabledContentColor = Color(0xFF555555),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(25.dp),
                            enabled = selectedMethod != "Cash" || change != null
                        ) {
                            Text(
                                "Confirm",
                                fontWeight = FontWeight.Bold,
                                fontFamily = InterBold,
                                fontSize = if (isMobileScreen) 12.sp else 18.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VoidCancelOrderDialog(
    title: String,
    managerPin: String?,
    onVerifyPassword: suspend (String) -> Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Boolean) -> Unit,
    isMobileScreen: Boolean
) {
    var authInput by remember { mutableStateOf("") }
    var selectedReason by remember { mutableStateOf("Input Error") }
    var reasonExpanded by remember { mutableStateOf(false) }
    var otherReason by remember { mutableStateOf("") }
    var hasBeenPrepared by remember { mutableStateOf<Boolean?>(null) }
    var isVerifying by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    
    val reasons = listOf("Input Error", "Duplicate Order", "Testing/Training", "Changed Mind", "Insufficient Funds", "Wait Time", "Others")

    Dialog(onDismissRequest = onDismiss) {
        BoxWithConstraints {
            val isCompact = maxWidth < 400.dp
            val dialogWidth = if (maxWidth < 600.dp) Modifier.fillMaxWidth(0.95f) else Modifier.width(400.dp)

            Card(
                modifier = dialogWidth,
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        title,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterBold,
                        fontSize = if (isMobileScreen) 18.sp else 24.sp,
                        color = Color.Black
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = Color.LightGray.copy(alpha = 0.5f)
                    )

                    val label =
                        if (managerPin != null) "Manager PIN Required" else "Manager/Admin Password Required"
                    Text(
                        label,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        fontFamily = DMSansBold,
                        fontSize = if (isMobileScreen) 16.sp else 20.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    BasicTextField(
                        value = authInput,
                        onValueChange = {
                            if (managerPin != null) {
                                if (it.length <= 4 && it.all { c -> c.isDigit() }) authInput = it
                            } else {
                                authInput = it
                            }
                            authError = null
                        },
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                            .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp)),
                        textStyle = TextStyle(
                            fontSize = if (isMobileScreen) 14.sp else 18.sp,
                            fontFamily = InterRegular,
                            color = Color.Black
                        ),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = if (managerPin != null) KeyboardType.Number else KeyboardType.Password),
                        singleLine = true,
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (authInput.isEmpty()) {
                                    Text(
                                        (if (managerPin != null) "****" else "Enter password"),
                                        color = Color.Gray
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )

                    if (authError != null) {
                        Text(
                            text = authError!!,
                            color = Color.Red,
                            fontSize = if (isMobileScreen) 12.sp else 14.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "Reason",
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        fontFamily = DMSansBold,
                        fontSize = if (isMobileScreen) 16.sp else 20.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth().clickable { reasonExpanded = true },
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5)),
                            border = BorderStroke(0.dp, Color.Transparent)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = selectedReason,
                                    color = Color.Black,
                                    fontFamily = DMSansRegular,
                                    fontSize = if (isMobileScreen) 14.sp else 18.sp
                                )
                                Icon(
                                    Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = Color.Black
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = reasonExpanded,
                            onDismissRequest = { reasonExpanded = false },
                            modifier = Modifier.background(Color.White).heightIn(max = 180.dp)
                        ) {
                            reasons.forEach { r ->
                                DropdownMenuItem(text = {
                                    Text(
                                        r,
                                        color = Color.Black,
                                        fontFamily = DMSansRegular,
                                        fontSize = if (isMobileScreen) 14.sp else 18.sp
                                    )
                                }, onClick = { selectedReason = r; reasonExpanded = false })
                            }
                        }
                    }

                    if (selectedReason == "Others") {
                        Spacer(modifier = Modifier.height(8.dp))
                        BasicTextField(
                            value = otherReason,
                            onValueChange = { otherReason = it },
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                                .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp)),
                            textStyle = TextStyle(fontSize = 18.sp, color = Color.Black),
                            singleLine = true,
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (otherReason.isEmpty()) Text(
                                        "Specify reason...",
                                        color = Color.Gray,
                                        fontSize = if (isMobileScreen) 14.sp else 18.sp
                                    )
                                    innerTextField()
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "Has order been prepared?",
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        fontFamily = DMSansBold,
                        fontSize = if (isMobileScreen) 16.sp else 20.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = hasBeenPrepared == true,
                            onClick = { hasBeenPrepared = true },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = Color(0xFFFF751F),
                                unselectedColor = Color.Gray,
                            ),
                        )
                        Text(
                            "Yes",
                            color = Color.Black,
                            fontSize = if (isMobileScreen) 14.sp else 18.sp,
                            fontFamily = DMSansRegular
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        RadioButton(
                            selected = hasBeenPrepared == false,
                            onClick = { hasBeenPrepared = false },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = Color(0xFFFF751F),
                                unselectedColor = Color.Gray,
                            ),
                        )
                        Text(
                            "No",
                            color = Color.Black,
                            fontSize = if (isMobileScreen) 14.sp else 18.sp,
                            fontFamily = DMSansRegular
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f).height(45.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9D9D9)),
                            shape = RoundedCornerShape(25.dp)
                        ) {
                            Text("Close", color = Color(0xFF555555), fontWeight = FontWeight.Bold , fontSize = if (isMobileScreen) 12.sp else 18.sp)
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    isVerifying = true
                                    val isValid = if (managerPin != null) {
                                        authInput == managerPin
                                    } else {
                                        onVerifyPassword(authInput)
                                    }

                                    if (isValid) {
                                        val finalReason =
                                            if (selectedReason == "Others") otherReason else selectedReason
                                        onConfirm(finalReason, hasBeenPrepared ?: false)
                                    } else {
                                        authError =
                                            if (managerPin != null) "Invalid PIN" else "Invalid Password"
                                    }
                                    isVerifying = false
                                }
                            },
                            modifier = Modifier.weight(1f).height(45.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFE21A22),
                                disabledContainerColor = Color(0xFFFA636C),
                                disabledContentColor = Color.White,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(25.dp),
                            enabled = !isVerifying && authInput.isNotBlank() && hasBeenPrepared != null && (selectedReason != "Others" || otherReason.isNotBlank())
                        ) {
                            if (isVerifying) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(if (title.contains("Void")) "Void" else "Cancel", fontWeight = FontWeight.Bold, fontSize = if (isMobileScreen) 12.sp else 18.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OrderRow(order: OrderDetails, filterStatus: String, isMobile: Boolean, onClick: () -> Unit) {
    val dateFormat = SimpleDateFormat("MMM dd, yyyy h:mm a", Locale.getDefault())
    val itemsByName = order.items.groupBy { it.menuItem?.name ?: "Unknown" }
    val orderSummary = itemsByName.entries.joinToString("\n") { (name, items) ->
        val totalQty = items.sumOf { it.item.quantity }.toInt()
        "$totalQty $name"
    }

    val (statusText, statusColor) = when (order.sale.fulfillmentStatus.lowercase()) {
        "completed" -> "COMPLETED" to Color(0xFF4CAF50)
        "processing" -> "PREPARING" to Color(0xFFFFC107)
        "canceled" -> "CANCELED" to Color(0xFFF44336)
        "voided" -> "VOIDED" to Color(0xFFF44336)
        else -> order.sale.fulfillmentStatus.uppercase() to Color.Gray
    }

    if (isMobile) {
        // Mobile Layout: Vertical Card Style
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

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = orderSummary,
                color = Color.DarkGray,
                fontFamily = InterRegular,
                fontSize = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if ((filterStatus == "canceled" || filterStatus == "voided") && !order.sale.cancelReason.isNullOrBlank()) {
                Text(
                    text = "Reason: ${order.sale.cancelReason}",
                    color = Color.Red,
                    fontSize = 13.sp,
                    fontFamily = InterRegular,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = dateFormat.format(Date(order.sale.createdAt)),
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
        // Tablet Layout: Original Table Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(vertical = 16.dp, horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "#${order.sale.orderNumber.toString().padStart(2, '0')}",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
                fontFamily = InterRegular,
                fontSize = 14.sp,
                color = Color.Black
            )

            Column(modifier = Modifier.weight(2f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = orderSummary.replace(", ", "\n"),
                    textAlign = TextAlign.Center,
                    color = Color.Black,
                    fontFamily = InterRegular,
                    fontSize = 14.sp,
                    style = TextStyle(lineHeight = 18.sp)
                )
            }

            if (filterStatus == "canceled" || filterStatus == "voided") {
                Text(
                    text = order.sale.cancelReason ?: "---",
                    modifier = Modifier.weight(1.5f),
                    textAlign = TextAlign.Center,
                    color = Color.Black,
                    fontFamily = InterRegular,
                    fontSize = 14.sp
                )
            }

            Box(modifier = Modifier.weight(1.2f), contentAlignment = Alignment.Center) {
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

            Text(
                text = "₱${String.format(Locale.getDefault(), "%.2f", order.sale.totalAmount)}",
                modifier = Modifier.weight(1.2f),
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
                fontFamily = InterRegular,
                fontSize = 14.sp,
                color = Color.Black
            )

            Text(
                text = dateFormat.format(Date(order.sale.createdAt)),
                modifier = Modifier.weight(1.8f),
                textAlign = TextAlign.Center,
                fontFamily = InterRegular,
                fontSize = 14.sp,
                color = Color.Black
            )
        }
    }
}

@Composable
fun OrderChip(label: String, isSelected: Boolean, onClick: () -> Unit, isMobile: Boolean = false) {
    Surface(
        color = if (isSelected) Color(0xFFFF751F) else Color.White,
        shape = RoundedCornerShape(24.dp),
        border = if (!isSelected) BorderStroke(1.dp, Color.LightGray) else null,
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(if (isMobile) 12.dp else 12.dp, vertical = 8.dp),
            color = if (isSelected) Color.White else Color.Black,
            fontWeight = FontWeight.Bold,
            fontFamily = DMSansBold,
            fontSize = if (isMobile) 14.sp else 12.sp
        )
    }
}

@Composable
fun Sidebar(
    modifier: Modifier = Modifier,
    onNavigateToSettings: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    onNavigateToInventory: () -> Unit,
    onNavigateToMenu: () -> Unit,
    onNavigateToOrders: () -> Unit,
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
        NavigationItem("Orders", R.drawable.order_icon, true, onNavigateToOrders)
        NavigationItem("Inventory", R.drawable.inventory_icon, false, onClick = onNavigateToInventory)
        NavigationItem("Sales", R.drawable.sales_icon, false, onClick = onNavigateToSales)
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
