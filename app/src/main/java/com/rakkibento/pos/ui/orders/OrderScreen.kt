package com.rakkibento.pos.ui.orders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rakkibento.pos.R
import java.text.SimpleDateFormat
import java.util.*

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
    val userIsAdmin = userRole.equals("admin", ignoreCase = true)
    val uiState by viewModel.uiState.collectAsState()
    var selectedOrder by remember { mutableStateOf<OrderDetails?>(null) }

    // Always reset to "All" status when this screen is opened
    LaunchedEffect(Unit) {
        viewModel.setFilterStatus("All")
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
                        onNavigateToMenu = onNavigateToMenu,
                        onNavigateToOrders = onNavigateToOrders,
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
                        text = "ORDERS",
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.Black,
                        modifier = Modifier.padding(bottom = 8.dp, top = 12.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        viewModel.statuses.forEach { status ->
                            OrderChip(
                                label = status.uppercase(),
                                isSelected = uiState.filterStatus == status,
                                onClick = { viewModel.setFilterStatus(status) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Card(
                        modifier = Modifier.fillMaxSize(),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            // Header Row
                            Surface(
                                color = Color(0xFFf3f4f0),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 24.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Order no.", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Start, color = Color.Black)
                                    Text("Order", fontWeight = FontWeight.Bold, modifier = Modifier.weight(2f), textAlign = TextAlign.Start, color = Color.Black)
                                    Text("Status", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = Color.Black)
                                    Text("Order Total", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = Color.Black)
                                    Text("Date & Time", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End, color = Color.Black)
                                }
                            }

                            if (uiState.orders.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val emptyMessage = when (uiState.filterStatus) {
                                        "preparing" -> "No current preparing orders today"
                                        "completed" -> "No completed orders today"
                                        "canceled" -> "No canceled orders today"
                                        else -> "No current orders today"
                                    }
                                    Text(
                                        text = emptyMessage,
                                        color = Color.Gray,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            } else {
                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                    items(uiState.orders) { order ->
                                        OrderRow(
                                            order = order,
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
fun OrderDetailsDialog(
    order: OrderDetails,
    onDismiss: () -> Unit,
    onComplete: (String) -> Unit,
    onCancel: (String) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Order #${order.sale.orderNumber}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.Black
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Black)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Items",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )

                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    order.items.forEach { itemDetail ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(
                                text = "${itemDetail.item.quantity.toInt()}x ${itemDetail.menuItem?.name ?: "Unknown"}",
                                fontWeight = FontWeight.SemiBold,
                                color = Color.Black,
                                fontSize = 16.sp
                            )
                            
                            // Customizations
                            itemDetail.customizations.forEach { customization ->
                                val text = when (customization.entity.action) {
                                    "sauce" -> "  - ${customization.menuItem?.name ?: customization.entity.description ?: "Sauce"}"
                                    "rice" -> if (customization.entity.description?.contains("Plain", true) == true) null 
                                              else "  - ${customization.entity.description}"
                                    "extra" -> "  - Extra ${customization.entity.description ?: "Item"} (x${customization.entity.quantity.toInt()})"
                                    "tag" -> "  - [${customization.entity.description?.uppercase()}]"
                                    "remove" -> "  - No ${customization.ingredient?.name ?: customization.entity.description ?: customization.entity.ingredientId}"
                                    else -> "  - ${customization.entity.description ?: customization.entity.ingredientId}"
                                }
                                
                                if (text != null) {
                                    Text(
                                        text = text,
                                        fontSize = 14.sp,
                                        color = Color.Gray
                                    )
                                }
                            }

                            // Item Notes
                            if (!itemDetail.item.notes.isNullOrBlank()) {
                                Text(
                                    text = "  Note: ${itemDetail.item.notes}",
                                    fontSize = 14.sp,
                                    color = Color(0xFFFF751F),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (order.sale.fulfillmentStatus.lowercase() == "processing") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { onCancel(order.sale.saleId) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("CANCEL ORDER", fontWeight = FontWeight.Bold, color = Color.White)
                        }

                        Button(
                            onClick = { onComplete(order.sale.saleId) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("COMPLETE ORDER", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OrderRow(order: OrderDetails, onClick: () -> Unit) {
    val dateFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
    val isProcessing = order.sale.fulfillmentStatus.lowercase() == "processing"
    
    // logic: Show finishedAt if completed or canceled, otherwise show createdAt
    val displayTimestamp = if (order.sale.fulfillmentStatus.lowercase() in listOf("completed", "canceled")) {
        order.sale.finishedAt ?: order.sale.createdAt
    } else {
        order.sale.createdAt
    }

    // Aggregate items by name, combining quantities even if they have different notes/customizations
    val itemsByName = order.items.groupBy { it.menuItem?.name ?: "Unknown" }
    
    val orderSummary = itemsByName.entries.joinToString("\n") { (name, items) ->
        val totalQty = items.sumOf { it.item.quantity }.toInt()
        "${totalQty}x $name"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (isProcessing) it.clickable { onClick() } else it }
            .padding(vertical = 16.dp, horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Order No.
        Text(
            text = "#${order.sale.orderNumber}",
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Start,
            fontWeight = FontWeight.Bold,
            color = Color.Black
        )

        // Order Summary (Aggregated by Name)
        Column(modifier = Modifier.weight(2f)) {
            Text(
                text = orderSummary,
                textAlign = TextAlign.Start,
                color = Color.Black,
                style = TextStyle(lineHeight = 18.sp)
            )
        }

        // Status
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val (statusText, statusColor) = when (order.sale.fulfillmentStatus.lowercase()) {
                "completed" -> "COMPLETED" to Color(0xFF4CAF50)
                "processing" -> "PREPARING" to Color(0xFFFFC107)
                "canceled" -> "CANCELED" to Color(0xFFF44336)
                else -> order.sale.fulfillmentStatus.uppercase() to Color.Gray
            }
            Surface(
                color = statusColor.copy(alpha = 0.1f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = statusText,
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Order Total
        Text(
            text = "₱${String.format(Locale.getDefault(), "%.2f", order.sale.totalAmount)}",
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
            color = Color.Black
        )

        // Date & Time
        Text(
            text = dateFormat.format(Date(displayTimestamp)),
            modifier = Modifier.weight(1.5f),
            textAlign = TextAlign.End,
            fontSize = 14.sp,
            color = Color.Black
        )
    }
}

@Composable
fun OrderChip(label: String, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (isSelected) Color(0xFFFF751F) else Color.White,
        shape = RoundedCornerShape(20.dp),
        border = if (!isSelected) BorderStroke(1.dp, Color.LightGray) else null,
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            color = if (isSelected) Color.White else Color.Black,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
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
        NavigationItem("Orders", R.drawable.order_icon, true, onNavigateToOrders)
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
