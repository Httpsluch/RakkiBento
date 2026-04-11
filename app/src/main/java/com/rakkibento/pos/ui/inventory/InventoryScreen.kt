package com.rakkibento.pos.ui.inventory

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rakkibento.pos.R
import com.rakkibento.pos.data.local.entities.IngredientEntity
import com.rakkibento.pos.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun InventoryScreen(
    userName: String,
    userRole: String,
    viewModel: InventoryViewModel,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToDashboard: () -> Unit = {},
    onNavigateToMenu: () -> Unit = {},
    onNavigateToInventory: () -> Unit = {},
    onNavigateToOrders: () -> Unit = {},
    onNavigateToSales: () -> Unit = {}
) {
    val userIsAdminOrManager = userRole.equals("admin", ignoreCase = true) || userRole.equals("manager", ignoreCase = true)
    val ingredients by viewModel.ingredients.collectAsState()
    var showRestockDialog by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var selectedIngredientToUpdate by remember { mutableStateOf<IngredientEntity?>(null) }
    
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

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
                            onNavigateToMenu = onNavigateToMenu,
                            onNavigateToInventory = onNavigateToInventory,
                            onNavigateToOrders = onNavigateToOrders,
                            onNavigateToSales = onNavigateToSales,
                        )
                    }

                    // 2. Main Content
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFf3f4f0))
                            .padding(horizontal = if (isMobile) 16.dp else 24.dp).padding(top = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "INVENTORY",
                                fontFamily = InterBold,
                                fontSize = if (isMobile) 32.sp else 50.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.Black
                            )

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (userIsAdminOrManager) {
                                    Button(
                                        onClick = { showAddDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFBD59)),
                                        shape = RoundedCornerShape(20.dp),
                                        contentPadding = PaddingValues(horizontal = if (isMobile) 8.dp else 16.dp, vertical = 8.dp)
                                    ){
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(if (isMobile) 18.dp else 24.dp),
                                                tint = Color.White
                                            )
                                            if (!isMobile) {
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Add", fontFamily = InterBold, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(if (isMobile) 4.dp else 8.dp))

                                Button(
                                    onClick = { showRestockDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFBD59)),
                                    shape = RoundedCornerShape(20.dp),
                                    contentPadding = PaddingValues(horizontal = if (isMobile) 8.dp else 16.dp, vertical = 8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.Repeat,
                                            contentDescription = null,
                                            modifier = Modifier.size(if (isMobile) 18.dp else 24.dp),
                                            tint = Color.White,
                                        )
                                        if (!isMobile) {
                                            Spacer(modifier = Modifier.width(if (isMobile) 4.dp else 8.dp))
                                            Text("RESTOCK", fontFamily = InterBold, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // Inventory Table
                        Card(
                            modifier = Modifier.fillMaxSize(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                // Table Header
                                Surface(
                                    color = Color(0xFFf3f4f0),
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(
                                            vertical = 12.dp,
                                            horizontal = if (isMobile) 12.dp else 24.dp
                                        ),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "Name",
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1.5f),
                                            style = TextStyle(textAlign = androidx.compose.ui.text.style.TextAlign.Start),
                                            color = Color.Black,
                                            fontFamily = InterBold,
                                            fontSize = if (isMobile) 16.sp else 20.sp
                                        )
                                        Text(
                                            "Qty",
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                            style = TextStyle(textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                                            color = Color.Black,
                                            fontFamily = InterBold,
                                            fontSize = if (isMobile) 16.sp else 20.sp
                                        )
                                        if (!isMobile) {
                                            Text(
                                                "Modified",
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1.5f),
                                                style = TextStyle(textAlign = androidx.compose.ui.text.style.TextAlign.End),
                                                color = Color.Black,
                                                fontFamily = InterBold,
                                                fontSize = 20.sp
                                            )
                                        }
                                    }
                                }

                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                    items(ingredients) { ingredient ->
                                        InventoryRow(
                                            ingredient = ingredient,
                                            isMobile = isMobile,
                                            onClick = if (userIsAdminOrManager) {
                                                {
                                                    selectedIngredientToUpdate = ingredient
                                                    showUpdateDialog = true
                                                }
                                            } else null
                                        )
                                        HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }


        if (showRestockDialog) {
            RestockDialog(
                ingredients = ingredients.filter { it.isActive == 1 },
                isMobile = isMobile,
                onDismiss = { showRestockDialog = false },
                onRestock = { id, qty ->
                    viewModel.restockIngredient(id, qty)
                    showRestockDialog = false
                }
            )
        }

        if (showAddDialog) {
            AddIngredientDialog(
                isMobile = isMobile,
                onDismiss = { showAddDialog = false },
                onAdd = { name, qty, reorder, extraPrice ->
                    viewModel.addIngredient(name, qty, reorder, extraPrice)
                    showAddDialog = false
                }
            )
        }

        if (showUpdateDialog && selectedIngredientToUpdate != null) {
            UpdateIngredientDialog(
                ingredient = selectedIngredientToUpdate!!,
                isMobile = isMobile,
                onDismiss = {
                    showUpdateDialog = false
                    selectedIngredientToUpdate = null
                },
                onUpdate = { id, name, unit, qty, reorder, extraPrice ->
                    viewModel.updateIngredient(id, name, unit, qty, reorder, extraPrice)
                    showUpdateDialog = false
                    selectedIngredientToUpdate = null
                },
                onToggleStatus = { id ->
                    viewModel.toggleIngredientStatus(id)
                    showUpdateDialog = false
                    selectedIngredientToUpdate = null
                }
            )
        }

    }
}

@Composable
fun InventoryRow(
    ingredient: IngredientEntity,
    isMobile: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val sdf = SimpleDateFormat("MM/dd/yyyy h:mm a", Locale.getDefault())
    val modifiedDate = sdf.format(Date(ingredient.lastUpdated))

    val isLowStock = ingredient.stockQty <= ingredient.reorderLevel && ingredient.stockQty > 0
    val isNoStock = ingredient.stockQty <= 0
    val isInactive = ingredient.isActive == 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .background(if (isInactive) Color.LightGray.copy(alpha = 0.1f) else Color.Transparent)
            .padding(vertical = 16.dp, horizontal = if (isMobile) 12.dp else 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(modifier = Modifier.weight(1.5f), verticalAlignment = Alignment.CenterVertically) {
            if (ingredient.isActive == 1 && (isLowStock || isNoStock)) {
                Spacer(modifier = Modifier.width(if (isMobile) 4.dp else 8.dp))
                Icon(
                    painter = painterResource(id = R.drawable.warning_icon),
                    contentDescription = null,
                    tint = if (isNoStock) Color.Red else Color(0xFFffbd59),
                    modifier = Modifier.size(if (isMobile) 16.dp else 20.dp)
                )
            }
            Spacer(Modifier.width(if (isMobile) 4.dp else 8.dp))
            Text(
                ingredient.name,
                color = if (isInactive) Color.Gray else Color.Black,
                style = if (isInactive) TextStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough) else TextStyle.Default,
                fontFamily = DMSansRegular,
                fontSize = if (isMobile) 16.sp else 20.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            if (isInactive && !isMobile) {
                Spacer(modifier = Modifier.width(8.dp))
                Text("(Hidden)", color = Color.Gray, fontSize = 16.sp, fontFamily = DMSansRegular)
            }
        }
        Text(
            if (ingredient.stockQty % 1.0 == 0.0) "${ingredient.stockQty.toInt()}" else String.format(Locale.getDefault(), "%.2f", ingredient.stockQty), 
            modifier = Modifier.weight(1f), 
            style = TextStyle(textAlign = androidx.compose.ui.text.style.TextAlign.Center),
            color = if (isInactive) Color.Gray else if (isNoStock) Color.Red else if (isLowStock) Color(0xFFffbd59) else Color.Black,
            fontFamily = DMSansRegular,
            fontSize = if (isMobile) 16.sp else 20.sp
        )
        if (!isMobile) {
            Text(
                modifiedDate, 
                modifier = Modifier.weight(1.5f), 
                style = TextStyle(textAlign = androidx.compose.ui.text.style.TextAlign.End),
                color = Color.Black,
                fontFamily = DMSansRegular,
                fontSize = 20.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestockDialog(
    ingredients: List<IngredientEntity>,
    isMobile: Boolean = false,
    onDismiss: () -> Unit,
    onRestock: (String, Double) -> Unit
) {
    var selectedIngredient by remember { mutableStateOf<IngredientEntity?>(null) }
    var quantityText by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    "Restock Item",
                    fontWeight = FontWeight.Black,
                    fontSize = if (isMobile) 20.sp else 24.sp,
                    color = Color.Black,
                    fontFamily = InterBold
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "Item",
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    fontSize = if (isMobile) 16.sp else 20.sp,
                    fontFamily = DMSansBold,
                    modifier = Modifier.padding(start = 8.dp))
                Spacer(modifier = Modifier.height(8.dp))
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                    modifier = Modifier.background(Color(0xFFf3f4f0),
                        shape = RoundedCornerShape(12.dp))
                ) {
                    OutlinedTextField(
                        value = selectedIngredient?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true).fillMaxWidth(),
                        placeholder = { Text("Select Ingredient") },
                        textStyle = TextStyle(fontSize = if (isMobile) 16.sp else 18.sp, fontFamily = DMSansRegular),
                        singleLine = true,
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTrailingIconColor = Color.Black,
                            unfocusedTrailingIconColor = Color.Black
                        )
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.background(Color.White).heightIn(max = 250.dp)
                    ) {
                        ingredients.forEach { ingredient ->
                            DropdownMenuItem(
                                text = { Text(ingredient.name, color = Color.Black, fontSize = if (isMobile) 16.sp else 18.sp, fontFamily = DMSansRegular) },
                                onClick = {
                                    selectedIngredient = ingredient
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    "Quantity",
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    fontSize = if (isMobile) 16.sp else 20.sp,
                    fontFamily = DMSansBold,
                    modifier = Modifier.padding(start = 8.dp))
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { 
                        if (it.isEmpty() || it.matches(Regex("^\\d*(\\.\\d{0,2})?$"))) {
                            val value = it.toDoubleOrNull() ?: 0.0
                            if (value <= 999) quantityText = it
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().background(Color(0xFFf3f4f0), shape = RoundedCornerShape(12.dp)),
                    placeholder = { Text("Enter quantity")},
                    textStyle = TextStyle(fontSize = if (isMobile) 16.sp else 18.sp, fontFamily = DMSansRegular),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTrailingIconColor = Color.Black,
                        unfocusedTrailingIconColor = Color.Black
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.LightGray),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = if (isMobile) 14.sp else 18.sp, fontFamily = InterBold)
                    }
                    Button(
                        onClick = {
                            val qty = quantityText.toDoubleOrNull() ?: 0.0
                            if (selectedIngredient != null && qty > 0) {
                                onRestock(selectedIngredient!!.firebaseId, qty)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF751F)),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text("Restock", fontWeight = FontWeight.Bold, color = Color.White, fontSize = if (isMobile) 14.sp else 18.sp, fontFamily = InterBold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddIngredientDialog(
    isMobile: Boolean = false,
    onDismiss: () -> Unit,
    onAdd: (String, Double, Double, Double) -> Unit
) {
    var nameText by remember { mutableStateOf("") }
    var quantityText by remember { mutableStateOf("") }
    var reorderText by remember { mutableStateOf("") }
    var extraPriceText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }

    LaunchedEffect(errorMsg) {
        if (errorMsg.isNotBlank()) {
            delay(5000)
            errorMsg = ""
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            @Suppress("UNUSED_EXPRESSION")
            Column(modifier = Modifier.padding(if (isMobile) 16.dp else 24.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "Add New Ingredient",
                    fontWeight = FontWeight.Black,
                    fontSize = if (isMobile) 20.sp else 24.sp,
                    color = Color.Black,
                    fontFamily = InterBold
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "Ingredient Name",
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    fontSize = if (isMobile) 16.sp else 20.sp,
                    fontFamily = DMSansBold,
                    modifier = Modifier.padding(start = 8.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { if (it.length <= 30) nameText = it },
                    modifier = Modifier.fillMaxWidth().background(Color(0xFFf3f4f0), shape = RoundedCornerShape(12.dp)),
                    placeholder = { Text("Enter ingredient name")},
                    textStyle = TextStyle(fontSize = if (isMobile) 16.sp else 18.sp, fontFamily = DMSansRegular),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Quantity", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = if (isMobile) 16.sp else 20.sp, fontFamily = DMSansBold, modifier = Modifier.padding(start = 8.dp))
                        OutlinedTextField(
                            value = quantityText,
                            onValueChange = { 
                                if (it.isEmpty() || it.matches(Regex("^\\d*(\\.\\d{0,2})?$"))) {
                                    val value = it.toDoubleOrNull() ?: 0.0
                                    if (value <= 999) quantityText = it
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().background(Color(0xFFf3f4f0), shape = RoundedCornerShape(12.dp)),
                            placeholder = { Text("0")},
                            textStyle = TextStyle(fontSize = 18.sp, fontFamily = DMSansRegular),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.Black,
                                unfocusedTextColor = Color.Black,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent
                            )
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isMobile) "Level" else "Reorder Level", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = if (isMobile) 16.sp else 20.sp, fontFamily = DMSansBold, modifier = Modifier.padding(start = 8.dp))
                        OutlinedTextField(
                            value = reorderText,
                            onValueChange = { 
                                if (it.isEmpty() || it.matches(Regex("^\\d*(\\.\\d{0,2})?$"))) {
                                    val value = it.toDoubleOrNull() ?: 0.0
                                    if (value <= 999) reorderText = it
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().background(Color(0xFFf3f4f0), shape = RoundedCornerShape(12.dp)),
                            placeholder = { Text("0")},
                            textStyle = TextStyle(fontSize = if (isMobile) 16.sp else 18.sp, fontFamily = DMSansRegular),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.Black,
                                unfocusedTextColor = Color.Black,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text("Extra Price", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = if (isMobile) 16.sp else 20.sp, fontFamily = DMSansBold, modifier = Modifier.padding(start = 8.dp))
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = extraPriceText,
                    onValueChange = { 
                        if (it.isEmpty() || it.matches(Regex("^\\d*(\\.\\d{0,2})?$"))) {
                            val value = it.toDoubleOrNull() ?: 0.0
                            if (value <= 99) extraPriceText = it
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().background(Color(0xFFf3f4f0), shape = RoundedCornerShape(12.dp)),
                    placeholder = { Text("0.00")},
                    textStyle = TextStyle(fontSize = if (isMobile) 16.sp else 18.sp, fontFamily = DMSansRegular),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.LightGray),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = if (isMobile) 14.sp else 18.sp, fontFamily = InterBold)
                    }
                    Button(
                        onClick = {
                            val qty = quantityText.toDoubleOrNull() ?: 0.0
                            val reorder = reorderText.toDoubleOrNull() ?: 0.0
                            val extraPrice = extraPriceText.toDoubleOrNull() ?: 0.0
                            if (nameText.isNotBlank()) {
                                onAdd(nameText, qty, reorder, extraPrice)
                            } else {
                                errorMsg = "Please fill in the ingredient name."
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF751F)),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text(if (isMobile) "Add" else "Add Ingredient", fontWeight = FontWeight.Bold, color = Color.White, fontSize = if (isMobile) 14.sp else 18.sp, fontFamily = InterBold)
                    }
                }

                if (errorMsg.isNotBlank()) {
                    Text(errorMsg, fontWeight = FontWeight.Bold, color = Color.Red, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateIngredientDialog(
    ingredient: IngredientEntity,
    isMobile: Boolean = false,
    onDismiss: () -> Unit,
    onUpdate: (String, String, String, Double, Double, Double) -> Unit,
    onToggleStatus: (String) -> Unit
) {
    var nameText by remember { mutableStateOf(ingredient.name) }
    var selectedUnit by remember { mutableStateOf(ingredient.unit) }
    var quantityText by remember { mutableStateOf(if (ingredient.stockQty % 1.0 == 0.0) ingredient.stockQty.toInt().toString() else String.format(Locale.getDefault(), "%.2f", ingredient.stockQty)) }
    var reorderText by remember { mutableStateOf(if (ingredient.reorderLevel % 1.0 == 0.0) ingredient.reorderLevel.toInt().toString() else String.format(Locale.getDefault(), "%.2f", ingredient.reorderLevel)) }
    var extraPriceText by remember { mutableStateOf(ingredient.extraPrice.toString()) }
    var expanded by remember { mutableStateOf(false) }
    val units = listOf("pcs", "kg", "liters", "grams", "cup")
    var errorMsg by remember { mutableStateOf("") }

    LaunchedEffect(errorMsg) {
        if (errorMsg.isNotBlank()) {
            delay(5000)
            errorMsg = ""
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(24.dp).verticalScroll(rememberScrollState())) {
                Text("Update Ingredient", fontWeight = FontWeight.Black, fontSize = if (isMobile) 20.sp else 24.sp, color = Color.Black, fontFamily = InterBold)
                Spacer(modifier = Modifier.height(12.dp))
                Text("Ingredient Name", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = if (isMobile) 16.sp else 20.sp, fontFamily = DMSansBold, modifier = Modifier.padding(start = 8.dp))
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { if (it.length <= 30) nameText = it },
                    modifier = Modifier.fillMaxWidth().background(Color(0xFFf3f4f0), shape = RoundedCornerShape(12.dp)),
                    textStyle = TextStyle(fontSize = if (isMobile) 16.sp else 18.sp, fontFamily = DMSansRegular),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Unit", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = if (isMobile) 16.sp else 20.sp, fontFamily = DMSansBold, modifier = Modifier.padding(start = 8.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        ExposedDropdownMenuBox(
                            expanded = expanded,
                            onExpandedChange = { expanded = !expanded },
                            modifier = Modifier.background(Color(0xFFf3f4f0), shape = RoundedCornerShape(12.dp))
                        ) {
                            OutlinedTextField(
                                value = selectedUnit,
                                onValueChange = {},
                                readOnly = true,
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true).fillMaxWidth(),
                                textStyle = TextStyle(fontSize = if (isMobile) 16.sp else 18.sp, fontFamily = DMSansRegular),
                                singleLine = true,
                                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                                    focusedTextColor = Color.Black,
                                    unfocusedTextColor = Color.Black,
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedTrailingIconColor = Color.Black,
                                    unfocusedTrailingIconColor = Color.Black
                                )
                            )
                            ExposedDropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false },
                                modifier = Modifier.background(Color.White)
                            ) {
                                units.forEach { unit ->
                                    DropdownMenuItem(
                                        text = { Text(unit, color = Color.Black, fontSize = if (isMobile) 16.sp else 18.sp, fontFamily = DMSansRegular) },
                                        onClick = {
                                            selectedUnit = unit
                                            expanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isMobile) "Reorder" else "Reorder Level", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = if (isMobile) 16.sp else 20.sp, fontFamily = DMSansBold, modifier = Modifier.padding(start = 8.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = reorderText,
                            onValueChange = { 
                                if (it.isEmpty() || it.matches(Regex("^\\d*(\\.\\d{0,2})?$"))) {
                                    val value = it.toDoubleOrNull() ?: 0.0
                                    if (value <= 999) reorderText = it
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().background(Color(0xFFf3f4f0), shape = RoundedCornerShape(12.dp)),
                            textStyle = TextStyle(fontSize = if (isMobile) 16.sp else 18.sp, fontFamily = DMSansRegular),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.Black,
                                unfocusedTextColor = Color.Black,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text("Quantity", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = if (isMobile) 16.sp else 20.sp, fontFamily = DMSansBold, modifier = Modifier.padding(start = 8.dp))
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { 
                        if (it.isEmpty() || it.matches(Regex("^\\d*(\\.\\d{0,2})?$"))) {
                            val value = it.toDoubleOrNull() ?: 0.0
                            if (value <= 999) quantityText = it
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().background(Color(0xFFf3f4f0), shape = RoundedCornerShape(12.dp)),
                    textStyle = TextStyle(fontSize = if (isMobile) 16.sp else 18.sp, fontFamily = DMSansRegular),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text("Extra Price", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = if (isMobile) 16.sp else 20.sp, fontFamily = DMSansBold, modifier = Modifier.padding(start = 8.dp))
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = extraPriceText,
                    onValueChange = { 
                        if (it.isEmpty() || it.matches(Regex("^\\d*(\\.\\d{0,2})?$"))) {
                            val value = it.toDoubleOrNull() ?: 0.0
                            if (value <= 99) extraPriceText = it
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().background(Color(0xFFf3f4f0), shape = RoundedCornerShape(12.dp)),
                    textStyle = TextStyle(fontSize = if (isMobile) 16.sp else 18.sp, fontFamily = DMSansRegular),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { onToggleStatus(ingredient.firebaseId) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = if (ingredient.isActive == 1) Color(0xFFE21A22) else Color(0xFF4CAF50)),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(if (ingredient.isActive == 1) "Hide" else "Show", fontWeight = FontWeight.Bold, color = Color.White, fontSize = if (isMobile) 14.sp else 18.sp, fontFamily = InterBold)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.LightGray),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = if (isMobile) 14.sp else 18.sp, fontFamily = InterBold)
                    }
                    Button(
                        onClick = {
                            val qty = quantityText.toDoubleOrNull() ?: 0.0
                            val reorder = reorderText.toDoubleOrNull() ?: 0.0
                            val extraPrice = extraPriceText.toDoubleOrNull() ?: 0.0
                            if (nameText.isNotBlank()) {
                                onUpdate(ingredient.firebaseId, nameText, selectedUnit, qty, reorder, extraPrice)
                            } else {
                                errorMsg = "Please fill in the ingredient name."
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF751F)),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text("Update", fontWeight = FontWeight.Bold, color = Color.White, fontSize = if (isMobile) 14.sp else 18.sp, fontFamily = InterBold)
                    }
                }

                if (errorMsg.isNotBlank()) {
                    Text(errorMsg, fontWeight = FontWeight.Bold, color = Color.Red, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
}

@Composable
fun Sidebar(
    modifier: Modifier = Modifier,
    onNavigateToSettings: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    onNavigateToMenu: () -> Unit,
    onNavigateToInventory: () -> Unit,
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
        NavigationItem("Orders", R.drawable.order_icon, false, onClick = onNavigateToOrders)
        NavigationItem("Inventory", R.drawable.inventory_icon, true, onClick = onNavigateToInventory)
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
        modifier = Modifier
            .fillMaxWidth(),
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
