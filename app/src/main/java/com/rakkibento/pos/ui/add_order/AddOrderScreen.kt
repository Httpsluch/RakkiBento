package com.rakkibento.pos.ui.add_order

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.work.WorkManager
import coil.compose.AsyncImage
import com.rakkibento.pos.R
import com.rakkibento.pos.data.local.entities.MenuItemEntity
import com.rakkibento.pos.data.local.entities.SaleEntity
import com.rakkibento.pos.data.local.entities.StockStatus
import com.rakkibento.pos.ui.theme.*
import com.rakkibento.pos.utils.PrintOrderTicketWorker
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AddOrderScreen(
    userName: String,
    userId: String,
    onBack: () -> Unit,
    viewModel: AddOrderViewModel
) {
    var selectedCategory by remember { mutableStateOf("Bento Bowls") }
    val categories = remember { listOf("Bento Bowls", "Donburi Bowls", "Sauces", "Extra", "Drinks") }

    val menuItems by viewModel.menuItems.collectAsState()
    val orderState by viewModel.orderUiState.collectAsState()
    val sauces by viewModel.sauces.collectAsState()
    val extraMenuItems by viewModel.extraMenuItems.collectAsState()
    val allIngredientOptions by viewModel.ingredientUiModels.collectAsState()
    val itemCanAddMore by viewModel.itemCanAddMore.collectAsState()
    val isPrinterConfigured by viewModel.isPrinterConfigured.collectAsState()

    val context = LocalContext.current

    var printWorkId by remember { mutableStateOf<java.util.UUID?>(null) }

    LaunchedEffect(printWorkId) {
        printWorkId?.let { id ->
            WorkManager.getInstance(context).getWorkInfoByIdFlow(id).collect { workInfo ->
                if (workInfo != null) {
                    when (workInfo.state) {
                        androidx.work.WorkInfo.State.SUCCEEDED -> {
                            Toast.makeText(context, "Order ticket printed successfully!", Toast.LENGTH_SHORT).show()
                            printWorkId = null
                        }
                        androidx.work.WorkInfo.State.FAILED -> {
                            val errorMsg = workInfo.outputData.getString(PrintOrderTicketWorker.KEY_ERROR) ?: "Unknown error"
                            Toast.makeText(context, "Print failed: $errorMsg", Toast.LENGTH_LONG).show()
                            printWorkId = null
                        }
                        else -> {}
                    }
                }
            }
        }
    }

    LaunchedEffect(userId) {
        viewModel.setUserId(userId)
    }

    val filteredItems = remember(selectedCategory, menuItems) {
        menuItems.filter { it.entity.category?.equals(selectedCategory, ignoreCase = true) == true }
    }

    var showPaymentDialog by remember { mutableStateOf(false) }
    var itemToCustomize by remember { mutableStateOf<MenuItemUiModel?>(null) }

    if (showPaymentDialog && orderState.paymentMethod != null) {
        if (orderState.paymentMethod == PaymentMethod.PAY_LATER) {
            LaunchedEffect(Unit) {
                viewModel.confirmOrder()
                showPaymentDialog = false
            }
        } else {
            PaymentDialog(
                method = orderState.paymentMethod!!,
                total = viewModel.getTotal(),
                onDismiss = { showPaymentDialog = false },
                onConfirm = { received, change ->
                    viewModel.setPaymentDetails(received, change)
                    viewModel.confirmOrder()
                    showPaymentDialog = false
                }
            )
        }
    }

    if (orderState.isOrderConfirmed && orderState.lastOrderResult != null) {
        val onDone = {
            viewModel.clearOrder()
            onBack()
        }

        val onPrint = {
            if (isPrinterConfigured) {
                val request = PrintOrderTicketWorker.buildRequest(orderState.lastOrderResult!!.saleId)
                WorkManager.getInstance(context).enqueue(request)
                printWorkId = request.id // Assign the ID to trigger the success/fail toast
                Toast.makeText(context, "Printing order ticket...", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(
                    context,
                    "No connected printer. Cannot print, but proceeding with the transaction.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        if (orderState.lastOrderResult!!.paymentMethod == PaymentMethod.PAY_LATER.name.lowercase(Locale.getDefault())) {
            PaymentPendingDialog(
                sale = orderState.lastOrderResult!!,
                onPrint = onPrint,
                onDone = onDone
            )
        } else {
            PaymentSuccessDialog(
                sale = orderState.lastOrderResult!!,
                onPrint = onPrint,
                onDone = onDone
            )
        }
    }

    if (itemToCustomize != null) {
        CustomizationDialog(
            itemModel = itemToCustomize!!,
            sauceOptions = sauces,
            extraMenuItems = extraMenuItems,
            allIngredientOptions = allIngredientOptions,
            onDismiss = {
                viewModel.cancelCustomizing()
                itemToCustomize = null
            },
            onUpdateExtras = { extras ->
                viewModel.updatePendingExtras(extras)
            },
            onConfirm = { rice, sauceId, extras, notes ->
                viewModel.addItem(
                    item = itemToCustomize!!.entity,
                    sauceId = sauceId,
                    riceOption = rice,
                    extras = extras,
                    notes = notes
                )
                itemToCustomize = null
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val isMobile = screenWidth < 600.dp

        if (isMobile) {
            var activeTab by remember { mutableStateOf(0) } // 0=Menu, 1=Order

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFf8fbf4))
            ) {
                Header(userName = userName, isMobile = true)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "NEW ORDER",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.Black,
                        fontFamily = InterBold,
                    )
                    Button(
                        onClick = { viewModel.clearOrder(); onBack() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE21A22)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("CANCEL", fontWeight = FontWeight.Bold, color = Color.White, fontFamily = InterBold, fontSize = 14.sp)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { activeTab = 0 },
                        modifier = Modifier.weight(1f).height(40.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (activeTab == 0) Color(0xFFFF751F) else Color.White
                        ),
                        border = if (activeTab != 0) BorderStroke(1.dp, Color.LightGray) else null,
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Menu", fontFamily = DMSansBold, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (activeTab == 0) Color.White else Color.Black)
                    }
                    Button(
                        onClick = { activeTab = 1 },
                        modifier = Modifier.weight(1f).height(40.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (activeTab == 1) Color(0xFFFF751F) else Color.White
                        ),
                        border = if (activeTab != 1) BorderStroke(1.dp, Color.LightGray) else null,
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        val itemCount = orderState.items.sumOf { it.quantity }
                        Text(
                            text = if (itemCount > 0) "Order ($itemCount)" else "Order",
                            fontFamily = DMSansBold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = if (activeTab == 1) Color.White else Color.Black
                        )
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = Color.LightGray)

                if (activeTab == 0) {
                    // ── MENU TAB ───────────────────────────────────────────────
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Horizontally scrollable category chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                categories.forEach { category ->
                                    CategoryChip(
                                        label = category.uppercase(),
                                        isSelected = selectedCategory.equals(category, ignoreCase = true),
                                        onClick = { selectedCategory = category },
                                        isMobile = true
                                    )
                                }
                            }

                            // 2-column grid on mobile
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp)
                                    .padding(bottom = 80.dp) // space for FAB
                            ) {
                                items(filteredItems) { itemModel ->
                                    val isCustomizable = itemModel.entity.category?.lowercase(Locale.getDefault()) !in listOf("sauces", "extra", "drinks")
                                    MenuItemCard(
                                        item = itemModel.entity,
                                        stockStatus = itemModel.stockStatus,
                                        availableQuantity = itemModel.availableQuantity,
                                        isCustomizable = isCustomizable,
                                        onCustomize = {
                                            if (isCustomizable) {
                                                viewModel.startCustomizing(itemModel.entity)
                                                itemToCustomize = itemModel
                                            } else {
                                                viewModel.addItem(itemModel.entity)
                                            }
                                        },
                                        isMobile = isMobile
                                    )
                                }
                            }
                        }

                        // ── Sticky "View Order" FAB ────────────────────────────
                        if (orderState.items.isNotEmpty()) {
                            Button(
                                onClick = { activeTab = 1 },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 16.dp)
                                    .height(52.dp)
                                    .widthIn(min = 220.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7ED957)),
                                shape = RoundedCornerShape(28.dp),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp)
                            ) {
                                Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                val itemCount = orderState.items.sumOf { it.quantity }
                                Text(
                                    text = "View Order ($itemCount) · ₱${String.format(Locale.getDefault(), "%.2f", viewModel.getTotal())}",
                                    fontFamily = InterBold,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                } else {
                    // ── ORDER TAB ──────────────────────────────────────────────
                    OrderSummarySection(
                        modifier = Modifier.fillMaxSize(),
                        orderState = orderState,
                        menuItems = menuItems,
                        sauces = sauces,
                        total = viewModel.getTotal(),
                        itemCanAddMore = itemCanAddMore,
                        onServiceTypeChange = { viewModel.setServiceType(it) },
                        onPaymentMethodSelect = { viewModel.setPaymentMethod(it) },
                        onProceedToPayment = { showPaymentDialog = true },
                        onRemoveItem = { item, sauceId, rice, extras, notes ->
                            viewModel.removeItem(item, sauceId, rice, extras, notes)
                        },
                        onAddItem = { item, sauceId, rice, extras, notes ->
                            viewModel.addItem(item, sauceId, rice, extras, notes)
                        }
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
            ) {
                // Top Header
                Header(userName = userName)

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .padding(top = 16.dp)
                        .background(Color(0xFFf8fbf4), shape = RoundedCornerShape(12.dp)),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    // Left Content
                    Column(
                        modifier = Modifier.weight(2.5f).padding(horizontal = 24.dp)
                            .padding(top = 24.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "NEW ORDER",
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.Black,
                                fontFamily = InterBold,
                            )
                            Button(
                                onClick = {
                                    viewModel.clearOrder()
                                    onBack()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(
                                        0xFFE21A22
                                    )
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    "CANCEL",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    fontFamily = InterBold,
                                    fontSize = 18.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            categories.forEach { category ->
                                CategoryChip(
                                    label = category.uppercase(Locale.getDefault()),
                                    isSelected = selectedCategory.equals(
                                        category,
                                        ignoreCase = true
                                    ),
                                    onClick = { selectedCategory = category }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredItems) { itemModel ->
                                val isCustomizable =
                                    itemModel.entity.category?.lowercase(Locale.getDefault()) !in listOf(
                                        "sauces",
                                        "extra",
                                        "drinks"
                                    )

                                MenuItemCard(
                                    item = itemModel.entity,
                                    stockStatus = itemModel.stockStatus,
                                    availableQuantity = itemModel.availableQuantity,
                                    isCustomizable = isCustomizable,
                                    onCustomize = {
                                        if (isCustomizable) {
                                            viewModel.startCustomizing(itemModel.entity)
                                            itemToCustomize = itemModel
                                        } else {
                                            viewModel.addItem(itemModel.entity)
                                        }
                                    }
                                )
                            }
                        }
                    }

                    // Right Content - Order Summary
                    OrderSummarySection(
                        modifier = Modifier.weight(1.2f),
                        orderState = orderState,
                        menuItems = menuItems,
                        sauces = sauces,
                        total = viewModel.getTotal(),
                        itemCanAddMore = itemCanAddMore,
                        onServiceTypeChange = { viewModel.setServiceType(it) },
                        onPaymentMethodSelect = { viewModel.setPaymentMethod(it) },
                        onProceedToPayment = { showPaymentDialog = true },
                        onRemoveItem = { item, sauceId, rice, extras, notes ->
                            viewModel.removeItem(item, sauceId, rice, extras, notes)
                        },
                        onAddItem = { item, sauceId, rice, extras, notes ->
                            viewModel.addItem(item, sauceId, rice, extras, notes)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun PaymentSuccessDialog(
    sale: SaleEntity,
    onPrint: () -> Unit,
    onDone: () -> Unit
) {
    Dialog(onDismissRequest = { /* Prevent dismissal by clicking outside */ }) {
        BoxWithConstraints {
            val dialogWidth = if (maxWidth < 600.dp) Modifier.fillMaxWidth(0.95f) else Modifier.width(400.dp)
            val isMobile = maxWidth < 600.dp

            Card(
                modifier = dialogWidth,
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .background(Color(0xFF7ed957), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(80.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Payment Success!",
                        fontSize = if (isMobile) 20.sp else 24.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = InterBold,
                        color = Color.Black
                    )

                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(24.dp))

                    DetailRow(
                        label = "Order ID",
                        value = "#${sale.orderNumber}",
                        isMobile = isMobile
                    )
                    DetailRow(
                        label = "Payment Method",
                        value = if (sale.paymentMethod == "cash") "Cash" else "QR Code",
                        isMobile = isMobile
                    )
                    DetailRow(
                        label = "Payment Time",
                        value = SimpleDateFormat("MM/dd/yyyy hh:mm a", Locale.getDefault()).format(
                            Date(sale.createdAt)
                        ),
                        isMobile = isMobile
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Button(
                            onClick = onDone,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9D9D9)),
                            shape = RoundedCornerShape(25.dp)
                        ) {
                            Text(
                                text = "Done",
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = Color.White
                            )
                        }

                        Button(
                            onClick = onPrint,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF751F)),
                            shape = RoundedCornerShape(25.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.Print,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Print",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isMobile) 16.sp else 18.sp,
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

@Composable
fun PaymentPendingDialog(
    sale: SaleEntity,
    onPrint: () -> Unit,
    onDone: () -> Unit
) {
    Dialog(onDismissRequest = { /* Prevent dismissal by clicking outside */ }) {
        BoxWithConstraints {
            val dialogWidth = if (maxWidth < 600.dp) Modifier.fillMaxWidth(0.95f) else Modifier.width(400.dp)
            val isMobile = maxWidth < 600.dp

            Card(
                modifier = dialogWidth,
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Circular arrow icon as seen in Image 1
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .background(Color(0xFFffbd59), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(80.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Payment Pending",
                        fontSize = if (isMobile) 20.sp else 24.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = InterBold,
                        color = Color.Black
                    )

                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(24.dp))

                    DetailRow(
                        label = "Order ID",
                        value = "#${sale.orderNumber}",
                        isMobile = isMobile
                    )
                    DetailRow(
                        label = "Order Time",
                        value = SimpleDateFormat("MM/dd/yyyy hh:mm a", Locale.getDefault()).format(
                            Date(sale.createdAt)
                        ),
                        isMobile = isMobile
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Button(
                            onClick = onDone,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9D9D9)),
                            shape = RoundedCornerShape(25.dp)
                        ) {
                            Text(
                                "Done",
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                fontSize = if (isMobile) 16.sp else 18.sp
                            )
                        }

                        Button(
                            onClick = onPrint,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF751F)),
                            shape = RoundedCornerShape(25.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.Print,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Print",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isMobile) 16.sp else 18.sp,
                                    fontFamily = InterBold,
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

@Composable
fun DetailRow(
    label: String,
    value: String,
    isMobile: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        
        Text(text = label, color = Color.Gray, fontFamily = DMSansRegular, fontSize = if (isMobile) 14.sp else 16.sp)
        
        Text(text = value, color = Color.Black, fontWeight = FontWeight.Bold, fontFamily = DMSansRegular, fontSize = if (isMobile) 14.sp else 16.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizationDialog(
    itemModel: MenuItemUiModel,
    sauceOptions: List<MenuItemUiModel>,
    extraMenuItems: List<MenuItemUiModel>,
    allIngredientOptions: List<MenuItemUiModel>,
    onDismiss: () -> Unit,
    onUpdateExtras: (List<ExtraItem>) -> Unit,
    onConfirm: (RiceOption, String?, List<ExtraItem>, String?) -> Unit
) {
    var selectedSauceId by remember { mutableStateOf<String?>(null) }
    var sauceExpanded by remember { mutableStateOf(false) }

    var selectedRice by remember { mutableStateOf(RiceOption.PLAIN_RICE) }
    var riceExpanded by remember { mutableStateOf(false) }

    val selectedExtras = remember { mutableStateListOf<ExtraItem>() }
    var extraToSelectIndex by remember { mutableStateOf<Int?>(null) }
    var extraExpanded by remember { mutableStateOf(false) }

    var notes by remember { mutableStateOf("") }

    val filteredExtraOptions = remember(extraMenuItems, allIngredientOptions, itemModel.entity, itemModel.ingredients) {
        val itemIngredientIds = itemModel.ingredients.map { it.firebaseId }.toSet()
        val relevantIngredients = allIngredientOptions.filter { it.entity.firebaseId in itemIngredientIds }

        (extraMenuItems + relevantIngredients)
            .filter { it.entity.firebaseId != itemModel.entity.firebaseId && !it.entity.name.lowercase(Locale.getDefault()).contains("rice") }
            .distinctBy { it.entity.name.lowercase(Locale.getDefault()).trim() }
    }

    Dialog(onDismissRequest = onDismiss) {
        BoxWithConstraints {
            val isMobile = maxWidth < 600.dp
            val dialogWidth = if (isMobile) Modifier.fillMaxWidth(0.95f) else Modifier.width(450.dp)
            Card(
                modifier = dialogWidth,
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color.LightGray)
            ) {
                Column(modifier = Modifier.padding(if (isMobile) 16.dp else 24.dp)) {
                    
                    Text(
                        text = "${itemModel.entity.name} - ${itemModel.entity.category}",
                        fontWeight = FontWeight.Black,
                        fontSize = if (isMobile) 20.sp else 24.sp,
                        fontFamily = InterBold,
                        color = Color.Black
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = Color.LightGray.copy(alpha = 0.5f),
                        thickness = 2.dp
                    )

                    Column(
                        modifier = Modifier.heightIn(max = if (isMobile) 350.dp else 450.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        // Sauce
                        
                        Text(
                            "Sauce",
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            fontFamily = DMSansBold,
                            fontSize = 16.sp,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        ExposedDropdownMenuBox(
                            expanded = sauceExpanded,
                            onExpandedChange = { sauceExpanded = it },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedCard(
                                modifier = Modifier.menuAnchor(
                                    ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                                    true
                                ).fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5)),
                                border = BorderStroke(0.dp, Color.Transparent)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    
                                    Text(
                                        text = sauceOptions.find { it.entity.firebaseId == selectedSauceId }?.entity?.name
                                            ?: "None",
                                        color = Color.Black,
                                        fontSize = 16.sp,
                                        fontFamily = DMSansRegular
                                    )
                                    Icon(
                                        Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        tint = Color.Black
                                    )
                                }
                            }
                            ExposedDropdownMenu(
                                expanded = sauceExpanded,
                                onDismissRequest = { sauceExpanded = false },
                                modifier = Modifier.background(Color.White),
                                matchTextFieldWidth = true
                            ) {
                                DropdownMenuItem(text = {
                                    
                                    Text(
                                        "None",
                                        color = Color.Black,
                                        fontFamily = DMSansRegular,
                                        fontSize = 16.sp
                                    )
                                }, onClick = { selectedSauceId = null; sauceExpanded = false })
                                sauceOptions.forEach { sauceModel ->
                                    val isOutOfStock =
                                        sauceModel.stockStatus == StockStatus.NO_STOCK
                                    DropdownMenuItem(
                                        text = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                
                                                Text(
                                                    sauceModel.entity.name,
                                                    color = if (isOutOfStock) Color.Gray else Color.Black,
                                                    fontFamily = DMSansRegular,
                                                    fontSize = 16.sp
                                                )
                                                if (isOutOfStock) {
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        "(No Stock)",
                                                        color = Color.Red,
                                                        fontSize = 14.sp
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            if (!isOutOfStock) {
                                                selectedSauceId = sauceModel.entity.firebaseId
                                                sauceExpanded = false
                                            }
                                        },
                                        enabled = !isOutOfStock
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Rice
                        
                        Text(
                            "Rice",
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            fontFamily = DMSansBold,
                            fontSize = 16.sp,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        ExposedDropdownMenuBox(
                            expanded = riceExpanded,
                            onExpandedChange = { riceExpanded = it },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedCard(
                                modifier = Modifier.menuAnchor(
                                    ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                                    true
                                ).fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5)),
                                border = BorderStroke(0.dp, Color.Transparent)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    
                                    Text(
                                        text = selectedRice.label,
                                        color = Color.Black,
                                        fontSize = 16.sp,
                                        fontFamily = DMSansRegular
                                    )
                                    Icon(
                                        Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        tint = Color.Black
                                    )
                                }
                            }
                            ExposedDropdownMenu(
                                expanded = riceExpanded,
                                onDismissRequest = { riceExpanded = false },
                                modifier = Modifier.background(Color.White),
                                matchTextFieldWidth = true
                            ) {
                                RiceOption.entries.forEach { option ->
                                    DropdownMenuItem(text = {
                                        
                                        Text(
                                            option.label,
                                            color = Color.Black,
                                            fontFamily = DMSansRegular,
                                            fontSize = 16.sp
                                        )
                                    }, onClick = { selectedRice = option; riceExpanded = false })
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Extras
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            
                            Text(
                                "Extra (Optional)",
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                modifier = Modifier.padding(start = 8.dp),
                                fontFamily = DMSansBold,
                                fontSize = 16.sp
                            )
                            
                            Text(
                                "Qty",
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                modifier = Modifier.padding(end = if (isMobile) 40.dp else 60.dp),
                                textAlign = TextAlign.Center,
                                fontFamily = DMSansBold,
                                fontSize = 16.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))

                        selectedExtras.forEachIndexed { index, extra ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExposedDropdownMenuBox(
                                    expanded = extraExpanded && extraToSelectIndex == index,
                                    onExpandedChange = {
                                        if (it) {
                                            extraToSelectIndex = index
                                            extraExpanded = true
                                        } else {
                                            extraExpanded = false
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    OutlinedCard(
                                        modifier = Modifier.menuAnchor(
                                            ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                                            true
                                        ).fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = Color(
                                                0xFFF5F5F5
                                            )
                                        ),
                                        border = BorderStroke(0.dp, Color.Transparent)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (isMobile && extra.menuItemName.length > 12) extra.menuItemName.take(12) + "..." else extra.menuItemName,
                                                color = Color.Black,
                                                fontSize = 14.sp
                                            )
                                            Icon(
                                                Icons.Default.ArrowDropDown,
                                                contentDescription = null,
                                                tint = Color.Black
                                            )
                                        }
                                    }
                                    ExposedDropdownMenu(
                                        expanded = extraExpanded && extraToSelectIndex == index,
                                        onDismissRequest = { extraExpanded = false },
                                        modifier = Modifier.background(Color.White)
                                            .heightIn(max = 200.dp),
                                        matchTextFieldWidth = true
                                    ) {
                                        filteredExtraOptions.forEach { optModel ->
                                            val isOutOfStock =
                                                optModel.stockStatus == StockStatus.NO_STOCK
                                            DropdownMenuItem(
                                                text = {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            optModel.entity.name,
                                                            color = if (isOutOfStock) Color.Gray else Color.Black
                                                        )
                                                        if (isOutOfStock) {
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            Text(
                                                                "(No Stock)",
                                                                color = Color.Red,
                                                                fontSize = 12.sp
                                                            )
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    if (!isOutOfStock) {
                                                        selectedExtras[index] =
                                                            selectedExtras[index].copy(
                                                                menuItemId = optModel.entity.firebaseId,
                                                                menuItemName = optModel.entity.name,
                                                                price = optModel.entity.price,
                                                                quantity = 1.coerceAtMost(optModel.availableQuantity)
                                                            )
                                                        onUpdateExtras(selectedExtras.toList())
                                                        extraExpanded = false
                                                    }
                                                },
                                                enabled = !isOutOfStock
                                            )
                                        }
                                    }
                                }
                                BasicTextField(
                                    value = if (extra.quantity == 0) "" else extra.quantity.toString(),
                                    onValueChange = { input ->
                                        if (input.isEmpty() || input.all { it.isDigit() }) {
                                            val liveModel =
                                                filteredExtraOptions.find { it.entity.firebaseId == extra.menuItemId }
                                            val available = liveModel?.availableQuantity ?: 0

                                            val rawQty = input.toIntOrNull() ?: 0
                                            // Fix: Allow current quantity + whatever is left in global remaining stock
                                            val clampedQty =
                                                rawQty.coerceIn(0, extra.quantity + available)

                                            selectedExtras[index] =
                                                extra.copy(quantity = clampedQty)
                                            onUpdateExtras(selectedExtras.toList())
                                        }
                                    },
                                    modifier = Modifier.width(if (isMobile) 45.dp else 60.dp).height(46.dp)
                                        .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp)),
                                    textStyle = TextStyle(
                                        fontSize = 14.sp,
                                        color = Color.Black,
                                        textAlign = TextAlign.Center
                                    ),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    decorationBox = { innerTextField ->
                                        Box(contentAlignment = Alignment.Center) { innerTextField() }
                                    }
                                )
                                IconButton(onClick = {
                                    selectedExtras.removeAt(index)
                                    onUpdateExtras(selectedExtras.toList())
                                }, modifier = Modifier.size(24.dp)) {
                                    Icon(
                                        Icons.Default.RemoveCircle,
                                        contentDescription = "Remove Extra",
                                        tint = Color.Red
                                    )
                                }
                            }
                        }

                        TextButton(
                            onClick = {
                                val firstAvailable =
                                    filteredExtraOptions.find { it.stockStatus != StockStatus.NO_STOCK }
                                if (firstAvailable != null) {
                                    val newExtra = ExtraItem(
                                        firstAvailable.entity.firebaseId,
                                        firstAvailable.entity.name,
                                        1.coerceAtMost(firstAvailable.availableQuantity),
                                        firstAvailable.entity.price
                                    )
                                    selectedExtras.add(newExtra)
                                    onUpdateExtras(selectedExtras.toList())
                                }
                            },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = Color.Red,
                                    modifier = Modifier.size(16.dp)
                                        .border(1.dp, Color.Red, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Extra", color = Color.Red, fontWeight = FontWeight.Medium)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Note
                        
                        Text(
                            "Note",
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            fontFamily = DMSansBold,
                            fontSize = 16.sp,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        BasicTextField(
                            value = notes,
                            onValueChange = { if (it.length <= 30) notes = it },
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                                .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp)),
                            textStyle = TextStyle(
                                fontSize = 16.sp,
                                color = Color.Black,
                                fontFamily = DMSansRegular
                            ),
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (notes.isEmpty()) Text(
                                        "Spicy",
                                        color = Color.Gray,
                                        fontSize = 14.sp
                                    )
                                    innerTextField()
                                }
                            },
                            singleLine = true
                        )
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
                                fontSize = if (isMobile) 16.sp else 18.sp
                            )
                        }
                        Button(
                            onClick = {
                                onConfirm(
                                    selectedRice,
                                    selectedSauceId,
                                    selectedExtras.toList(),
                                    notes.ifBlank { null })
                            },
                            modifier = Modifier.weight(1f).height(45.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF751F)),
                            shape = RoundedCornerShape(25.dp)
                        ) {
                            
                            Text(
                                "Confirm",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isMobile) 16.sp else 18.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentDialog(
    method: PaymentMethod,
    total: Double,
    onDismiss: () -> Unit,
    onConfirm: (Double, Double) -> Unit
) {
    var cashTendered by remember { mutableStateOf("") }
    val change = remember(cashTendered, total) {
        val tendered = cashTendered.toDoubleOrNull() ?: 0.0
        if (tendered >= total) tendered - total else null
    }

    Dialog(onDismissRequest = onDismiss) {
        BoxWithConstraints {
            val isMobile = maxWidth < 600.dp
            val dialogWidth = if (isMobile) Modifier.fillMaxWidth(0.95f) else Modifier.width(400.dp)
            Card(
                modifier = dialogWidth,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(2.dp, Color.LightGray),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp)
                        .padding(top = 2.dp, bottom = 24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (method == PaymentMethod.CASH) "Cash Payment" else "E-Wallet Payment",
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isMobile) 20.sp else 24.sp,
                            color = Color.Black,
                            modifier = Modifier.padding(vertical = 12.dp),
                            fontFamily = InterBold,
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(top = 0.dp, bottom = 8.dp),
                        thickness = 2.dp,
                        color = Color(0xFFe6e7e2)
                    )

                    Column(
                        modifier = Modifier.padding(horizontal = if (isMobile) 8.dp else 32.dp)
                    ) {
                        if (method == PaymentMethod.CASH) {
                            Text(
                                "Cash Tendered",
                                fontFamily = DMSansBold,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                fontSize = if (isMobile) 18.sp else 20.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            BasicTextField(
                                value = cashTendered,
                                onValueChange = {
                                    if (it.isEmpty() || it.matches(Regex("^\\d*(\\.\\d{0,2})?$"))) {
                                        val value = it.toDoubleOrNull() ?: 0.0
                                        if (value <= 99999) cashTendered = it
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp)),
                                textStyle = TextStyle(
                                    fontSize = 18.sp,
                                    color = Color.Black,
                                    textAlign = TextAlign.Start,
                                    fontFamily = DMSansRegular
                                ),
                                cursorBrush = SolidColor(Color.Black),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                decorationBox = { innerTextField ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (cashTendered.isEmpty()) {
                                            Text(
                                                text = "Enter amount",
                                                color = Color.Gray,
                                                fontSize = 16.sp,
                                                fontFamily = DMSansRegular
                                            )
                                        }
                                        innerTextField()
                                    }
                                }
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                        } else {
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Total",
                                color = Color.Black,
                                fontFamily = DMSansRegular,
                                fontSize = if (isMobile) 18.sp else 20.sp
                            )
                            Text(
                                "₱${String.format(Locale.getDefault(), "%.2f", total)}",
                                fontFamily = DMSansRegular,
                                fontSize = if (isMobile) 18.sp else 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                        }

                        if (method == PaymentMethod.CASH) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Change",
                                    color = Color.Black,
                                    fontSize = if (isMobile) 18.sp else 20.sp,
                                    fontFamily = DMSansRegular
                                )
                                Text(
                                    text = if (change != null) "₱${
                                        String.format(
                                            Locale.getDefault(),
                                            "%.2f",
                                            change
                                        )
                                    }" else "---",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black,
                                    fontFamily = DMSansRegular,
                                    fontSize = if (isMobile) 18.sp else 20.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Button(
                                onClick = onDismiss,
                                modifier = Modifier.height(40.dp).weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(
                                        0xFFD9D9D9
                                    )
                                ),
                                shape = RoundedCornerShape(25.dp)
                            ) {
                                Text(
                                    "Cancel",
                                    color = Color(0xFF555555),
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = InterBold,
                                    fontSize = if (isMobile) 16.sp else 18.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Button(
                                onClick = {
                                    if (method == PaymentMethod.CASH) {
                                        val received = cashTendered.toDoubleOrNull() ?: 0.0
                                        if (received >= total) {
                                            onConfirm(received, received - total)
                                        }
                                    } else {
                                        onConfirm(total, 0.0)
                                    }
                                },
                                modifier = Modifier.height(40.dp).weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFFF751F),
                                    contentColor = Color.White,
                                    disabledContainerColor = Color(0xFFfca168),
                                ),
                                shape = RoundedCornerShape(25.dp),
                                enabled = method != PaymentMethod.CASH || change != null
                            ) {
                                Text(
                                    "Confirm",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = InterBold,
                                    fontSize = if (isMobile) 16.sp else 18.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OrderSummarySection(
    modifier: Modifier,
    orderState: OrderUiState,
    menuItems: List<MenuItemUiModel>,
    sauces: List<MenuItemUiModel>,
    total: Double,
    itemCanAddMore: Map<String, Boolean>,
    onServiceTypeChange: (ServiceType) -> Unit,
    onPaymentMethodSelect: (PaymentMethod) -> Unit,
    onProceedToPayment: () -> Unit,
    onRemoveItem: (MenuItemEntity, String?, RiceOption, List<ExtraItem>, String?) -> Unit,
    onAddItem: (MenuItemEntity, String?, RiceOption, List<ExtraItem>, String?) -> Unit,
) {
    val hasItems = orderState.items.isNotEmpty()

    BoxWithConstraints(modifier = modifier) {
        val isMobile = maxWidth < 600.dp
        val cardModifier = if (isMobile)
            Modifier.fillMaxSize().padding(bottom = 8.dp)
        else
            Modifier.fillMaxHeight().padding(vertical = 16.dp).padding(end = 16.dp)

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = cardModifier
        ) {
            
            Column(
                modifier = Modifier.padding(horizontal = if (isMobile) 12.dp else 20.dp, vertical = 16.dp).fillMaxSize()
            ) {
                Text(
                    "Order #${orderState.nextOrderNumber}",
                    fontFamily = InterBold,
                    fontWeight = FontWeight.Black,
                    fontSize = if (isMobile) 24.sp else 28.sp,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(6.dp))

                // Service Type Toggles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ServiceButton(
                        label = "DINE IN",
                        isSelected = orderState.serviceType == ServiceType.DINE_IN,
                        modifier = Modifier.weight(1f).height(35.dp),
                        onClick = { onServiceTypeChange(ServiceType.DINE_IN) }
                    )
                    ServiceButton(
                        label = "TAKE OUT",
                        isSelected = orderState.serviceType == ServiceType.TAKE_OUT,
                        modifier = Modifier.weight(1f).height(35.dp),
                        onClick = { onServiceTypeChange(ServiceType.TAKE_OUT) }
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                    color = Color(0xFFe6e7e2)
                )

                Text(
                    "Order Summary",
                    fontWeight = FontWeight.Bold,
                    fontFamily = DMSansBold,
                    fontSize = if (isMobile) 20.sp else 24.sp,
                    color = Color.Black
                )

                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(orderState.items) { orderItem ->
                        
                        val itemModel =
                            menuItems.find { it.entity.firebaseId == orderItem.menuItem.firebaseId }
                        SummaryItemRow(
                            qty = orderItem.quantity,
                            name = orderItem.menuItem.name,
                            rice = orderItem.riceOption,
                            extras = orderItem.extras,
                            sauceId = orderItem.sauceId,
                            notes = orderItem.notes,
                            sauces = sauces,
                            onRemove = {
                                onRemoveItem(
                                    orderItem.menuItem,
                                    orderItem.sauceId,
                                    orderItem.riceOption,
                                    orderItem.extras,
                                    orderItem.notes
                                )
                            },
                            onAdd = {
                                onAddItem(
                                    orderItem.menuItem,
                                    orderItem.sauceId,
                                    orderItem.riceOption,
                                    orderItem.extras,
                                    orderItem.notes
                                )
                            },
                            canAddMore = itemCanAddMore[orderItem.id] ?: false,
                            itemUnitPrice = orderItem.menuItem.price,
                            isMobile = isMobile
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = Color(0xFFe6e7e2),
                    thickness = 1.dp
                )

                SummaryRow(
                    "Total",
                    "₱${String.format(Locale.getDefault(), "%.2f", total)}",
                    isBold = true,
                    isMobile = isMobile
                )

                HorizontalDivider(
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                    color = Color(0xFFe6e7e2),
                    thickness = 1.dp
                )

                Text(
                    "Payment Method",
                    fontFamily = DMSansBold,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isMobile) 18.sp else 20.sp,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (isMobile) 4.dp else 8.dp)
                ) {
                    PaymentMethodCard(
                        label = "Cash",
                        icon = Icons.Default.Payments,
                        isSelected = orderState.paymentMethod == PaymentMethod.CASH,
                        modifier = Modifier.weight(1f).height(65.dp),
                        enabled = hasItems,
                        onClick = { onPaymentMethodSelect(PaymentMethod.CASH) }
                    )
                    PaymentMethodCard(
                        label = "E-Wallet",
                        icon = Icons.Default.AccountBalanceWallet,
                        isSelected = orderState.paymentMethod == PaymentMethod.E_WALLET,
                        modifier = Modifier.weight(1f).height(65.dp),
                        enabled = hasItems,
                        onClick = { onPaymentMethodSelect(PaymentMethod.E_WALLET) }
                    )
                    PaymentMethodCard(
                        label = "Pay Later",
                        icon = Icons.Default.Schedule,
                        isSelected = orderState.paymentMethod == PaymentMethod.PAY_LATER,
                        modifier = Modifier.weight(1f).height(65.dp),
                        enabled = hasItems,
                        onClick = { onPaymentMethodSelect(PaymentMethod.PAY_LATER) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { onProceedToPayment() },
                    modifier = Modifier.fillMaxWidth().height(if (isMobile) 45.dp else 40.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF7ED957),
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFF9cd981),
                    ),
                    shape = RoundedCornerShape(28.dp),
                    enabled = hasItems && orderState.paymentMethod != null
                ) {
                    Text(
                        "Add Order",
                        fontFamily = InterBold,
                        fontWeight = FontWeight.Black,
                        fontSize = if (isMobile) 16.sp else 18.sp,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun ServiceButton(label: String, isSelected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    
    Button(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isSelected) Color(0xFFFF751F) else Color.White
        ),
        shape = RoundedCornerShape(22.dp),
        border = if (!isSelected) BorderStroke(1.dp, Color.LightGray) else null,
        contentPadding = PaddingValues(0.dp)
    ) {
        Text(label, color = if (isSelected) Color.White else Color.Black, fontFamily = DMSansBold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
fun PaymentMethodCard(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    modifier: Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .let { if (enabled) it.clickable { onClick() } else it },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) Color.White else Color(0xFFF5F5F5)
        ),
        border = BorderStroke(
            if (isSelected) 2.dp else 1.dp,
            if (isSelected) Color(0xFFFF751F) else if (enabled) Color.LightGray else Color.Transparent
        )
    ) {
        
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (enabled) Color.Black else Color.Gray,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) Color.Black else Color.Gray,
                fontFamily = DMSansBold
            )
        }
    }
}

@Composable
fun SummaryItemRow(
    qty: Int,
    name: String,
    rice: RiceOption,
    extras: List<ExtraItem>,
    sauceId: String?,
    notes: String?,
    sauces: List<MenuItemUiModel>,
    onRemove: () -> Unit,
    onAdd: () -> Unit,
    canAddMore: Boolean = true,
    itemUnitPrice: Double,
    isMobile: Boolean = false
) {
    
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        // Main Item Line
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRemove, modifier = Modifier.size(20.dp)) {
                    Icon(Icons.Default.Remove, contentDescription = null, tint = Color.Red, modifier = Modifier.size(16.dp))
                }
                Text("$qty", color = Color.Black, fontSize = 16.sp, fontFamily = DMSansRegular, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
                IconButton(onClick = onAdd, modifier = Modifier.size(20.dp), enabled = canAddMore) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = null,
                        tint = if (canAddMore) Color(0xFF4CAF50) else Color.Gray,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isMobile && name.length > 15) name.take(15) + "..." else name,
                    color = Color.Black,
                    fontSize = if (isMobile) 16.sp else 18.sp,
                    fontFamily = DMSansRegular,
                    fontWeight = FontWeight.Medium
                )
            }
            Text("₱${String.format(Locale.getDefault(), "%.2f", itemUnitPrice * qty)}", color = Color.Black, fontFamily = DMSansRegular, fontSize = if (isMobile) 16.sp else 18.sp, fontWeight = FontWeight.Medium)
        }

        // Indented section for customizations
        Column(modifier = Modifier.padding(start = if (isMobile) 48.dp else 64.dp)) {
            // Sauce (Indented, no price)
            sauceId?.let { id ->
                val sauceName = sauces.find { it.entity.firebaseId == id }?.entity?.name ?: "Unknown Sauce"
                Text(text = sauceName, fontFamily = DMSansRegular, fontSize = if (isMobile) 14.sp else 16.sp, color = Color.Black)
            }

            // Extras (Indented, price on right)
            extras.forEach { extra ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "${extra.quantity} ${extra.menuItemName}", fontFamily = DMSansRegular, fontSize = if (isMobile) 14.sp else 16.sp, color = Color.Black)
                    Text(text = "₱${String.format(Locale.getDefault(), "%.2f", extra.price * extra.quantity * qty)}", fontFamily = DMSansRegular, fontSize = if (isMobile) 14.sp else 16.sp, color = Color.Black)
                }
            }

            // Rice (Indented, price on right)
            if (rice != RiceOption.PLAIN_RICE) {
                val riceLabel = when(rice) {
                    RiceOption.CHOWFAN_FRIED_RICE -> "Chowfan Rice"
                    RiceOption.NO_RICE -> "Ala Carte"
                    else -> rice.label
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = riceLabel, fontFamily = DMSansRegular, fontSize = if (isMobile) 14.sp else 16.sp, color = Color.Black)
                    val priceStr = if (rice.priceAdjustment < 0) {
                        "-₱${String.format(Locale.getDefault(), "%.2f", -rice.priceAdjustment * qty)}"
                    } else {
                        "₱${String.format(Locale.getDefault(), "%.2f", rice.priceAdjustment * qty)}"
                    }
                    Text(text = priceStr, fontFamily = DMSansRegular, fontSize = if (isMobile) 14.sp else 16.sp, color = Color.Black)
                }
            }

            // Note (Indented, orange)
            if (!notes.isNullOrBlank()) {
                Text(
                    text = "Note: $notes",
                    fontSize = if (isMobile) 14.sp else 16.sp,
                    color = Color(0xFFFF751F),
                    fontWeight = FontWeight.Medium,
                    fontFamily = DMSansRegular,
                )
            }
        }
    }
}

@Composable
fun MenuItemCard(
    item: MenuItemEntity,
    stockStatus: StockStatus,
    availableQuantity: Int,
    isCustomizable: Boolean = true,
    onCustomize: () -> Unit,
    isMobile: Boolean = false
) {
    val isNoStock = stockStatus == StockStatus.NO_STOCK
    val canAdd = !isNoStock && availableQuantity > 0

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (!canAdd) Color(0xFFf1f4f9) else Color.White
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (isMobile) 8.dp else 16.dp)
            .clickable(enabled = canAdd) { onCustomize() }
    ) {
        
        Box {
            Column(modifier = Modifier.padding(if (isMobile) 8.dp else 12.dp)) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(if (isMobile) 140.dp else 200.dp).background(Color.White, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val imageSource = remember(item.imagePath, item.imageUrl) {
                        if (!item.imagePath.isNullOrEmpty()) File(item.imagePath) else item.imageUrl
                    }
                    AsyncImage(
                        model = imageSource,
                        contentDescription = item.name,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Fit,
                        error = painterResource(R.drawable.ic_launcher_foreground),
                        placeholder = painterResource(R.drawable.ic_launcher_foreground)
                    )

                    if (!canAdd) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFf1f4f9).copy(alpha = 0.75f))
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                if (isMobile)
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.SpaceBetween){
                        Text(text = if (item.name.length > 14 ) item.name.take(14 ) + "..." else item.name, fontWeight = FontWeight.Bold, fontFamily = DMSansBold, fontSize = 13.sp, color = Color.Black)
                        Text(text = "₱${item.price.toInt()}", fontWeight = FontWeight.Bold, fontFamily = DMSansRegular, fontSize = 12.sp, color = Color.Black)
                    }
                else
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(text = if (item.name.length > 18) item.name.take(18) + "..." else item.name, fontWeight = FontWeight.Bold, fontFamily = DMSansBold, fontSize = 16.sp, color = Color.Black)
                        
                        Text(text = "₱${item.price.toInt()}", fontWeight = FontWeight.Bold, fontFamily = DMSansRegular, fontSize = 14.sp, color = Color.Black)
                    }
                }

            val (icon, color, contentDescription) = when (stockStatus) {
                StockStatus.LOW_STOCK -> Triple(R.drawable.warning_icon, Color(0xFFffbd59), "Low Stock")
                StockStatus.NO_STOCK -> Triple(R.drawable.warning_icon, Color.Red, "No Stock")
                else -> Triple(null, null, null)
            }

            if (icon != null && color != null && contentDescription != null) {
                Surface(
                    color = Color.White,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(if (isMobile) 24.dp else 32.dp)
                        .padding(top = 4.dp, end = 4.dp)
                ) {
                    Icon(
                        painter = painterResource(id = icon),
                        contentDescription = contentDescription,
                        tint = color
                    )
                }
            }
        }
    }
}

@Composable
fun SummaryRow(label: String, value: String, isBold: Boolean = false, isMobile: Boolean = false) {
    
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, fontFamily = DMSansBold, fontWeight = if (isBold) FontWeight.Black else FontWeight.Normal, color = Color.Black, fontSize = if (isMobile) 16.sp else 18.sp)
        Text(text = value, fontFamily = DMSansBold, fontWeight = if (isBold) FontWeight.Black else FontWeight.Normal, color = Color.Black, fontSize = if (isMobile) 16.sp else  18.sp)
    }
}

@Composable
fun CategoryChip(label: String, isSelected: Boolean, onClick: () -> Unit, isMobile: Boolean = false) {
    
    Surface(
        color = if (isSelected) Color(0xFFFF751F) else Color.White,
        shape = RoundedCornerShape(24.dp),
        border = if (!isSelected) BorderStroke(1.dp, Color.LightGray) else null,
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = if (isMobile) 12.dp else 16.dp, vertical = 8.dp),
            fontFamily = DMSansBold,
            color = if (isSelected) Color.White else Color.Black,
            fontWeight = FontWeight.Bold,
            fontSize = if (isMobile) 13.sp else 16.sp
        )
    }
}

@Composable
fun Header (userName: String, isMobile: Boolean = false){
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (isMobile) 16.dp else 24.dp, vertical = if (isMobile) 12.dp else 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            
            Text(
                text = "RAKKI BENTO",
                fontFamily = FredokaBold,
                fontWeight = FontWeight.Black,
                fontSize = if (isMobile) 28.sp else 36.sp,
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
            
            Text(
                text = userName,
                fontFamily = DMSansBold,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFF751F),
                fontSize = if (isMobile) 18.sp else 24.sp
            )
        }
    }
    HorizontalDivider(thickness = 2.dp, color = Color.LightGray)
}
