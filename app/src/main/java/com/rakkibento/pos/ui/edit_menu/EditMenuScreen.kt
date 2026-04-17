package com.rakkibento.pos.ui.edit_menu

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.rakkibento.pos.R
import com.rakkibento.pos.ui.menu.IngredientSelectionRow
import com.rakkibento.pos.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditMenuScreen(
    userName: String,
    userRole: String,
    viewModel: EditMenuViewModel,
    menuItemId: String,
    onBack: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToDashboard: () -> Unit = {},
    onNavigateToInventory: () -> Unit = {},
    onNavigateToOrders: () -> Unit = {},
    onNavigateToMenu: () -> Unit = {},
    onNavigateToSales: () -> Unit = {},
) {
    val userIsAdminOrManager = remember(userRole) {
        userRole.equals("admin", ignoreCase = true) || userRole.equals("manager", ignoreCase = true)
    }
    val menuItem by viewModel.menuItem.collectAsState()
    val recipes by viewModel.recipes.collectAsState()
    val allIngredients by viewModel.allActiveIngredients.collectAsState()
    val pendingIsActive by viewModel.pendingIsActive.collectAsState()

    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Bento Bowls") }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var errorMsg by remember { mutableStateOf("") }
    var isUpdating by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }

    val categories = remember { listOf("Bento Bowls", "Donburi Bowls", "Sauces", "Extra", "Drinks") }
    val selectedIngredients = remember { mutableStateListOf<Pair<String, String>>() }

    val context = LocalContext.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(menuItemId) {
        viewModel.loadMenuItem(menuItemId)
    }

    LaunchedEffect(menuItem, recipes) {
        menuItem?.let {
            name = it.name
            price = if (it.price % 1.0 == 0.0) it.price.toInt().toString() else String.format(Locale.getDefault(), "%.2f", it.price)
            selectedCategory = it.category ?: "Bento Bowls"
            
            selectedIngredients.clear()
            recipes.forEach { recipe ->
                val qtyStr = if (recipe.quantityRequired % 1.0 == 0.0) {
                    recipe.quantityRequired.toInt().toString()
                } else {
                    String.format(Locale.getDefault(), "%.2f", recipe.quantityRequired)
                }
                selectedIngredients.add(recipe.ingredientId to qtyStr)
            }
        }
    }

    LaunchedEffect(errorMsg) {
        if (errorMsg.isNotEmpty()) {
            delay(5000)
            errorMsg = ""
        }
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        imageUri = uri
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val isMobile = screenWidth < 600.dp

        if (showConfirmDialog) {
            val isActive = pendingIsActive == 1
            Dialog(onDismissRequest = { showConfirmDialog = false }) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White,
                    modifier = Modifier.width(400.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isActive) "Hide Menu?" else "Show Menu?",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isMobile) 20.sp else 24.sp,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Start
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = Color(0xFFEEEEEE), thickness = 1.dp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (isActive) "You can show it again anytime from\nthe Edit menu."
                            else "This will make the menu item visible to customers again.",
                            fontSize = if (isMobile) 16.sp else 20.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = if (isMobile) 20.sp else 28.sp,
                            color = Color.Black
                        )
                        Spacer(modifier = Modifier.height(32.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Button(
                                onClick = { showConfirmDialog = false },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9D9D9)),
                                modifier = Modifier.weight(1f).height(50.dp).padding(horizontal = 8.dp),
                                shape = RoundedCornerShape(25.dp)
                            ) {
                                Text("Cancel", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = if (isMobile) 14.sp else 18.sp)
                            }
                            Button(
                                onClick = {
                                    viewModel.togglePendingActive()
                                    showConfirmDialog = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = if (isActive) Color(0xFFEE2222) else Color(0xFF4CAF50)),
                                modifier = Modifier.weight(1f).height(50.dp).padding(horizontal = 8.dp),
                                shape = RoundedCornerShape(25.dp)
                            ) {
                                Text(if (isActive) "Hide" else "Show", color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (isMobile) 14.sp else 18.sp)
                            }
                        }
                    }
                }
            }
        }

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
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                        )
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
                            onNavigateToOrders = { 
                                onNavigateToOrders()
                                scope.launch { drawerState.close() }
                            },
                            onNavigateToMenu = { 
                                onNavigateToMenu()
                                scope.launch { drawerState.close() }
                            },
                            onNavigateToSales = { 
                                onNavigateToSales()
                                scope.launch { drawerState.close() }
                            }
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
                            onNavigateToOrders = onNavigateToOrders,
                            onNavigateToMenu = onNavigateToMenu,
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "EDIT MENU",
                                fontSize = if (isMobile) 32.sp else 42.sp,
                                fontFamily = InterBold,
                                fontWeight = FontWeight.Black,
                                color = Color.Black
                            )

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Button(
                                    onClick = onBack,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEE2222)),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.padding(end = if (isMobile) 4.dp else 12.dp).height(40.dp),
                                    contentPadding = PaddingValues(horizontal = if (isMobile) 8.dp else 16.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Cancel, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (isMobile) 20.dp else 28.dp))
                                        if (!isMobile) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("CANCEL", color = Color.White, fontWeight = FontWeight.Bold, fontFamily = DMSansBold, fontSize = 18.sp)
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        val priceVal = price.toDoubleOrNull() ?: 0.0
                                        if (name.isBlank()) errorMsg = "Product name should be filled up"
                                        else if (priceVal <= 0) errorMsg = "Price should be filled up"
                                        else if (selectedIngredients.isEmpty() && selectedCategory !in listOf("Sauces", "Extra", "Drinks")) errorMsg = "Add at least one ingredient"
                                        else if (selectedIngredients.any { it.first.isBlank() || it.second.isBlank() }) errorMsg = "Ingredients and Qty should be filled up"
                                        else {
                                            isUpdating = true
                                            viewModel.updateMenuWithImage(
                                                context = context,
                                                firebaseId = menuItemId,
                                                name = name,
                                                price = priceVal,
                                                category = selectedCategory,
                                                imageUri = imageUri,
                                                ingredients = selectedIngredients.map { it.first to (it.second.toDoubleOrNull() ?: 0.0) },
                                                onSuccess = { onBack() },
                                                onError = { errorMsg = it; isUpdating = false }
                                            )
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF81C784)),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.height(40.dp),
                                    contentPadding = PaddingValues(horizontal = if (isMobile) 8.dp else 16.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (isMobile) 20.dp else 28.dp))
                                        if (!isMobile) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("SAVE", color = Color.White, fontWeight = FontWeight.Bold, fontFamily = DMSansBold, fontSize = 18.sp)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Card(
                            modifier = Modifier.fillMaxSize(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            LazyColumn(modifier = Modifier.padding(if (isMobile) 16.dp else 32.dp)) {
                                item {
                                    if (isMobile) {
                                        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                            EditImageSection(
                                                imageUri = imageUri,
                                                menuItem = menuItem,
                                                launcher = launcher,
                                                isMobile = true
                                            )
                                            Spacer(modifier = Modifier.height(24.dp))
                                            EditDetailsSection(
                                                name = name,
                                                onNameChange = { name = it },
                                                selectedCategory = selectedCategory,
                                                onCategoryChange = { selectedCategory = it },
                                                price = price,
                                                onPriceChange = { price = it },
                                                categories = categories,
                                                isMobile = true
                                            )
                                        }
                                    } else {
                                        Row(modifier = Modifier.fillMaxWidth()) {
                                            EditImageSection(
                                                imageUri = imageUri,
                                                menuItem = menuItem,
                                                launcher = launcher,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(48.dp))
                                            EditDetailsSection(
                                                name = name,
                                                onNameChange = { name = it },
                                                selectedCategory = selectedCategory,
                                                onCategoryChange = { selectedCategory = it },
                                                price = price,
                                                onPriceChange = { price = it },
                                                categories = categories,
                                                modifier = Modifier.weight(1.5f)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(32.dp))

                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Text("Ingredients", fontWeight = FontWeight.Bold, color = Color.Black, modifier = Modifier.weight(1f).padding(start = 8.dp, bottom = 8.dp), fontSize = if (isMobile) 18.sp else 20.sp, fontFamily = DMSansBold)
                                        Text("Qty", fontWeight = FontWeight.Bold, color = Color.Black, modifier = Modifier.weight(if (isMobile) 0.3f else 0.15f).padding(start = if (isMobile) 0.dp else 24.dp), fontSize = if (isMobile) 18.sp else 20.sp, fontFamily = DMSansBold)
                                        Spacer(modifier = Modifier.width(if (isMobile) 64.dp else 48.dp))
                                    }
                                }

                                itemsIndexed(selectedIngredients) { index, pair ->
                                    IngredientSelectionRow(
                                        allIngredients = allIngredients,
                                        selectedIngId = pair.first,
                                        qty = pair.second,
                                        onRemove = { selectedIngredients.removeAt(index) },
                                        onUpdate = { id, q -> selectedIngredients[index] = id to q }
                                    )
                                }

                                item {
                                    Row(
                                        modifier = Modifier.padding(vertical = 12.dp).clickable { selectedIngredients.add("" to "") },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.AddCircleOutline, null, tint = Color.Red, modifier = Modifier.size(24.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Add ingredients", color = Color.Red, fontWeight = FontWeight.Bold, fontSize = if (isMobile) 16.sp else 18.sp)
                                    }

                                    Spacer(modifier = Modifier.height(24.dp))

                                    if (isUpdating) {
                                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator()
                                        }
                                    } else {
                                        val isActive = pendingIsActive == 1
                                        Button(
                                            onClick = { showConfirmDialog = true },
                                            modifier = Modifier.fillMaxWidth().height(48.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = if (isActive) Color(0xFFEE2222) else Color(0xFF4CAF50)),
                                            shape = RoundedCornerShape(20.dp)
                                        ) {
                                            Text(if (isActive) "HIDE ITEM" else "SHOW ITEM", color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (isMobile) 16.sp else 18.sp, fontFamily = InterBold)
                                        }
                                    }

                                    if (errorMsg.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(errorMsg, color = Color.Red, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontFamily = DMSansRegular)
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
fun EditImageSection(
    imageUri: Uri?,
    menuItem: com.rakkibento.pos.data.local.entities.MenuItemEntity?,
    launcher: androidx.activity.result.ActivityResultLauncher<String>,
    modifier: Modifier = Modifier,
    isMobile: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val context = LocalContext.current
        val imageRequest = remember(imageUri, menuItem?.imagePath, menuItem?.imageUrl) {
            val data = when {
                imageUri != null -> imageUri
                !menuItem?.imagePath.isNullOrEmpty() -> File(menuItem!!.imagePath!!)
                !menuItem?.imageUrl.isNullOrEmpty() -> menuItem!!.imageUrl
                else -> null
            }
            if (data != null) {
                ImageRequest.Builder(context)
                    .data(data)
                    .crossfade(true)
                    .build()
            } else null
        }

        Box(
            modifier = Modifier
                .size(if (isMobile) 180.dp else 200.dp)
                .background(Color(0xFFf3f4f0), RoundedCornerShape(12.dp))
                .clickable { launcher.launch("image/*") },
            contentAlignment = Alignment.Center
        ) {
            if (imageRequest != null) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(if (isMobile) 80.dp else 100.dp), tint = Color.Gray.copy(alpha = 0.5f))
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = { launcher.launch("image/*") },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFBD59)),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.width(200.dp).height(36.dp)
        ) {
            Text("Change Image", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditDetailsSection(
    name: String,
    onNameChange: (String) -> Unit,
    selectedCategory: String,
    onCategoryChange: (String) -> Unit,
    price: String,
    onPriceChange: (String) -> Unit,
    categories: List<String>,
    modifier: Modifier = Modifier,
    isMobile: Boolean = false
) {
    Column(modifier = modifier) {
        Text("Name", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = if (isMobile) 18.sp else 20.sp, fontFamily = DMSansBold, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 30) onNameChange(it) },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = Color(0xFFf3f4f0),
                focusedContainerColor = Color(0xFFf3f4f0),
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = Color.Black,
                unfocusedTextColor = Color.Black
            ),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            textStyle = TextStyle(fontSize = 16.sp, fontFamily = DMSansRegular)
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text("Category", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = if (isMobile) 18.sp else 20.sp, fontFamily = DMSansBold, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
        var catExpanded by remember { mutableStateOf(false) }

        ExposedDropdownMenuBox(
            expanded = catExpanded,
            onExpandedChange = { catExpanded = !catExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = selectedCategory,
                onValueChange = {},
                readOnly = true,
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true).fillMaxWidth(),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = Color(0xFFf3f4f0),
                    focusedContainerColor = Color(0xFFf3f4f0),
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = Color.Black,
                    unfocusedTextColor = Color.Black
                ),
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                textStyle = TextStyle(fontSize = 16.sp, fontFamily = DMSansRegular)
            )
            ExposedDropdownMenu(
                expanded = catExpanded,
                onDismissRequest = { catExpanded = false },
                modifier = Modifier.background(Color.White),
                matchTextFieldWidth = true
            ) {
                categories.forEach { cat ->
                    DropdownMenuItem(
                        text = { Text(cat, color = Color.Black, fontSize = 16.sp, fontFamily = DMSansRegular) },
                        onClick = {
                            onCategoryChange(cat)
                            catExpanded = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text("Price", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = if (isMobile) 18.sp else 20.sp, fontFamily = DMSansBold, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
        OutlinedTextField(
            value = price,
            onValueChange = {
                if (it.isEmpty() || it.matches(Regex("^\\d*(\\.\\d{0,2})?$"))) {
                    val value = it.toDoubleOrNull() ?: 0.0
                    if (value <= 999) onPriceChange(it)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = Color(0xFFf3f4f0),
                focusedContainerColor = Color(0xFFf3f4f0),
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = Color.Black,
                unfocusedTextColor = Color.Black
            ),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            textStyle = TextStyle(fontSize = 16.sp, fontFamily = DMSansRegular)
        )
    }
}

@Composable
fun Header(
    userName: String,
    onMenuClick: (() -> Unit)? = null
) {
    Surface(modifier = Modifier.fillMaxWidth(), color = Color.White) {
        Row(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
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
                
                val brush = remember {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFD6709),
                            Color(0xFFFF751F),
                            Color(0xFFFFBD59)
                        )
                    )
                }

                Text(
                    text = "RAKKI BENTO",
                    fontFamily = FredokaBold,
                    fontWeight = FontWeight.Black,
                    fontSize = 32.sp,
                    style = TextStyle(brush = brush)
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
    HorizontalDivider(thickness = 2.dp, color = Color.LightGray)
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
    Column(modifier = modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NavigationItem(
            "Dashboard",
            R.drawable.dashboard_icon,
            false,
            onClick = onNavigateToDashboard
        )
        NavigationItem("Menu", R.drawable.menu_icon, true, onClick = onNavigateToMenu)
        NavigationItem("Orders", R.drawable.order_icon, false, onClick = onNavigateToOrders)
        NavigationItem("Inventory", R.drawable.inventory_icon, false, onClick = onNavigateToInventory)
        NavigationItem("Sales", R.drawable.sales_icon, false, onClick = onNavigateToSales)
        NavigationItem("Settings", R.drawable.settings_icon, false, onClick = onNavigateToSettings)

        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
fun NavigationItem(label: String, icon: Int, isActive: Boolean, onClick: () -> Unit = {}) {
    val brandOrange = Color(0xFFFF751F)
    val contentColor = if (isActive) brandOrange else Color.Gray
    val bgColor = if (isActive) Color(0xFFFFE5B4).copy(alpha = 0.5f) else Color.Transparent
    Surface(modifier = Modifier.fillMaxWidth().clickable { onClick() }, shape = RoundedCornerShape(12.dp), color = bgColor) {
        Row(modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painter = painterResource(id = icon), contentDescription = null, tint = contentColor, modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.width(20.dp))
            Text(text = label, color = contentColor, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
    }
}
