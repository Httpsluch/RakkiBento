package com.rakkibento.pos.ui.menu

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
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
import com.rakkibento.pos.data.local.entities.MenuItemEntity
import com.rakkibento.pos.data.local.entities.IngredientEntity
import com.rakkibento.pos.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun MenuScreen(
    userName: String,
    userRole: String,
    viewModel: MenuViewModel,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToDashboard: () -> Unit = {},
    onNavigateToInventory: () -> Unit = {},
    onNavigateToOrders: () -> Unit = {},
    onNavigateToMenu: () -> Unit = {},
    onNavigateToSales: () -> Unit = {},
    onNavigateToEditMenu: (String) -> Unit = {}
) {
    val userIsAdminOrManager = remember(userRole) {
        userRole.equals("admin", ignoreCase = true) || userRole.equals("manager", ignoreCase = true)
    }

    var selectedCategory by remember { mutableStateOf("Bento Bowls") }
    val categories = remember { listOf("Bento Bowls", "Donburi Bowls", "Sauces", "Extra", "Drinks") }

    val menuItems by viewModel.menuItems.collectAsState()
    
    var showAddMenuDialog by remember { mutableStateOf(false) }

    val filteredActiveItems = remember(selectedCategory, menuItems) {
        menuItems.filter { it.category?.equals(selectedCategory, ignoreCase = true) == true && it.isActive == 1 }
    }
    val filteredInactiveItems = remember(selectedCategory, menuItems) {
        menuItems.filter { it.category?.equals(selectedCategory, ignoreCase = true) == true && it.isActive == 0 }
    }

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
                            onNavigateToSales = onNavigateToSales
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFf3f4f0))
                            .padding(horizontal = if (isMobile) 16.dp else 24.dp)
                    ) {
                        Text(
                            text = "MENU",
                            fontSize = if (isMobile) 32.sp else 42.sp,
                            fontFamily = InterBold,
                            fontWeight = FontWeight.Black,
                            color = Color.Black,
                            modifier = Modifier.padding(bottom = 8.dp, top = 12.dp)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (isMobile) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
                            horizontalArrangement = if (isMobile) Arrangement.Start else Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.padding(bottom = if (isMobile) 8.dp else 0.dp),
                                horizontalArrangement = Arrangement.spacedBy(if (isMobile) 8.dp else 12.dp)
                            ) {
                                categories.forEach { category ->
                                    CategoryChip(
                                        label = category.uppercase(),
                                        isSelected = selectedCategory.equals(category, ignoreCase = true),
                                        onClick = { selectedCategory = category },
                                        isMobile = isMobile
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(if (isMobile) 8.dp else 12.dp))

                        Card(
                            modifier = Modifier.fillMaxSize(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(if (isMobile) 2 else if (isCompact) 3 else 4),
                                horizontalArrangement = Arrangement.spacedBy(if (isMobile) 12.dp else 16.dp),
                                verticalArrangement = Arrangement.spacedBy(0.dp),
                                modifier = Modifier.fillMaxSize().padding(horizontal = if (isMobile) 12.dp else 16.dp),
                            ) {

                                if (userIsAdminOrManager) {
                                    item(key = "add_menu_card") {
                                        AddMenuItemCard(isMobile = isMobile, onClick = { showAddMenuDialog = true })
                                    }
                                }

                                items(filteredActiveItems, key = { it.firebaseId }) { item ->
                                    MenuGridItem(
                                        item = item,
                                        isMobile = isMobile,
                                        onClick = {
                                            if (userIsAdminOrManager) {
                                                onNavigateToEditMenu(item.firebaseId)
                                            }
                                        }
                                    )
                                }

                                if (filteredInactiveItems.isNotEmpty()) {
                                    item(
                                        span = { GridItemSpan(maxLineSpan) },
                                        key = "inactive_header"
                                    ) {
                                        Column {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(vertical = if (isMobile) 8.dp else 16.dp),
                                                thickness = 2.dp,
                                                color = Color.LightGray
                                            )
                                            Text(
                                                "INACTIVE ITEMS",
                                                fontWeight = FontWeight.Bold,
                                                color = Color.Gray,
                                                fontSize = 12.sp
                                            )
                                            Spacer(modifier = Modifier.height(if (isMobile) 8.dp else 16.dp))
                                        }
                                    }
                                    items(filteredInactiveItems, key = { it.firebaseId }) { item ->
                                        MenuGridItem(
                                            item = item,
                                            isMobile = isMobile,
                                            onClick = {
                                                if (userIsAdminOrManager) {
                                                    onNavigateToEditMenu(item.firebaseId)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddMenuDialog) {
            AddMenuDialog(
                isMobile = isMobile,
                viewModel = viewModel,
                onDismiss = { showAddMenuDialog = false }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMenuDialog(
    isMobile: Boolean = false,
    viewModel: MenuViewModel,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Bento Bowls") }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var errorMsg by remember { mutableStateOf("") }
    var isUploading by remember { mutableStateOf(false) }

    val categories = remember { listOf("Bento Bowls", "Donburi Bowls", "Sauces", "Extra", "Drinks") }
    val allIngredients by viewModel.allActiveIngredients.collectAsState()
    val selectedIngredients = remember { mutableStateListOf<Pair<String, String>>() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        imageUri = uri
    }

    LaunchedEffect(errorMsg) {
        if (errorMsg.isNotEmpty()) {
            delay(5000)
            errorMsg = ""
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = "Add Menu",
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterBold,
                    fontSize = if (isMobile) 20.sp else 24.sp,
                    color = Color.Black,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                HorizontalDivider(modifier = Modifier.padding(bottom = 16.dp), color = Color.LightGray.copy(alpha = 0.5f))

                LazyColumn(modifier = Modifier.weight(1f)) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(120.dp)
                                    .background(Color(0xFFf3f4f0), RoundedCornerShape(12.dp))
                                    .clickable { launcher.launch("image/*") },
                                contentAlignment = Alignment.Center
                            ) {
                                if (imageUri != null) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(imageUri)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(48.dp), tint = Color.Gray)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { launcher.launch("image/*") },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFBD59)),
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)
                            ) {
                                Text("Add Image", color = Color.White, fontSize = 16.sp, fontFamily = InterRegular)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text("Product", fontFamily = DMSansBold, fontSize = if (isMobile) 16.sp else 18.sp, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp), fontWeight = FontWeight.Bold, color = Color.Black)
                        OutlinedTextField(
                            value = name,
                            onValueChange = { if (it.length <= 30) name = it },
                            modifier = Modifier.fillMaxWidth().background(Color(0xFFf3f4f0), RoundedCornerShape(12.dp)),
                            placeholder = { Text("Enter product name", fontFamily = DMSansRegular) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedTextColor = Color.Black,
                                unfocusedTextColor = Color.Black
                            ),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = DMSansRegular, fontSize = if (isMobile) 14.sp else 16.sp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text("Price", fontFamily = DMSansBold, fontSize = if (isMobile) 16.sp else 18.sp, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp), fontWeight = FontWeight.Bold, color = Color.Black)
                        OutlinedTextField(
                            value = price,
                            onValueChange = { 
                                if (it.isEmpty() || it.matches(Regex("""^\d*(\.\d{0,2})?$"""))) {
                                    val value = it.toDoubleOrNull() ?: 0.0
                                    if (value <= 999) price = it
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().background(Color(0xFFf3f4f0), RoundedCornerShape(12.dp)),
                            placeholder = { Text("Enter price") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedTextColor = Color.Black,
                                unfocusedTextColor = Color.Black
                            ),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = DMSansRegular, fontSize = if (isMobile) 14.sp else 16.sp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text("Category", fontFamily = DMSansBold, fontSize = if (isMobile) 16.sp else 18.sp, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp), fontWeight = FontWeight.Bold, color = Color.Black)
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
                                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true).fillMaxWidth().background(Color(0xFFf3f4f0), RoundedCornerShape(12.dp)),
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedTextColor = Color.Black,
                                    unfocusedTextColor = Color.Black
                                ),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true,
                                textStyle = TextStyle(fontFamily = DMSansRegular, fontSize = if (isMobile) 14.sp else 16.sp)
                            )
                            ExposedDropdownMenu(
                                expanded = catExpanded,
                                onDismissRequest = { catExpanded = false },
                                modifier = Modifier.background(Color.White),
                                matchTextFieldWidth = true
                            ) {
                                categories.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat, color = Color.Black, fontFamily = DMSansRegular, fontSize = if (isMobile) 14.sp else 16.sp)},
                                        onClick = { selectedCategory = cat; catExpanded = false },
                                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ingredient", fontFamily = DMSansBold, fontSize = if (isMobile) 16.sp else 18.sp, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp), fontWeight = FontWeight.Bold, color = Color.Black)
                            Text("Qty", fontFamily = DMSansBold, fontSize = if (isMobile) 16.sp else 18.sp, fontWeight = FontWeight.Bold, color = Color.Black, modifier = Modifier.padding(end = if (isMobile) 90.dp else 100.dp))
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
                            modifier = Modifier.clickable { selectedIngredients.add("" to "") }.padding(vertical = 8.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.AddCircleOutline, null, tint = Color.Red, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add ingredient", color = Color.Red, fontWeight = FontWeight.Bold, fontSize = if (isMobile) 14.sp else 16.sp, fontFamily = InterRegular)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                if (isUploading) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f).height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9D9D9)),
                            shape = RoundedCornerShape(25.dp)
                        ) {
                            Text("Cancel", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = if (isMobile) 14.sp else 18.sp, fontFamily = InterBold)
                        }
                        Button(
                            onClick = {
                                val priceVal = price.toDoubleOrNull() ?: 0.0
                                if (name.isBlank()) errorMsg = "Product name should be filled up"
                                else if (priceVal <= 0) errorMsg = "Price should be filled up"
                                else if (selectedIngredients.isEmpty() && selectedCategory !in listOf("Sauces", "Extra", "Drinks")) errorMsg = "Add at least one ingredient"
                                else if (selectedIngredients.any { it.first.isBlank() || it.second.isBlank() }) errorMsg = "Ingredients and Qty should be filled up"
                                else {
                                    isUploading = true
                                    scope.launch {
                                        viewModel.addMenuWithImage(
                                            context = context,
                                            name = name,
                                            price = priceVal,
                                            category = selectedCategory,
                                            imageUri = imageUri,
                                            ingredients = selectedIngredients.map { it.first to (it.second.toDoubleOrNull() ?: 0.0) },
                                            onSuccess = { onDismiss() },
                                            onError = { errorMsg = it; isUploading = false }
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF751F)),
                            shape = RoundedCornerShape(25.dp)
                        ) {
                            Text("Confirm", color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (isMobile) 14.sp else 18.sp, fontFamily = InterBold)
                        }
                    }
                }

                if (errorMsg.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(errorMsg, color = Color.Red, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontFamily = InterRegular)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IngredientSelectionRow(
    allIngredients: List<IngredientEntity>,
    selectedIngId: String,
    qty: String,
    onRemove: () -> Unit,
    onUpdate: (String, String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val currentIng = remember(selectedIngId, allIngredients) { 
        allIngredients.find { it.firebaseId == selectedIngId } 
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
            modifier = Modifier.weight(1f)
        ) {
            OutlinedTextField(
                value = currentIng?.name ?: "",
                onValueChange = {},
                readOnly = true,
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true).fillMaxWidth().background(Color(0xFFf3f4f0), RoundedCornerShape(12.dp)),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = Color.Black,
                    unfocusedTextColor = Color.Black
                ),
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                textStyle = TextStyle(fontFamily = DMSansRegular, fontSize = 16.sp)
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(Color.White).heightIn(max = 200.dp),
                matchTextFieldWidth = true
            ) {
                allIngredients.forEach { ing ->
                    DropdownMenuItem(
                        text = { Text(ing.name, color = Color.Black, fontFamily = DMSansRegular, fontSize = 16.sp) },
                        onClick = { onUpdate(ing.firebaseId, qty); expanded = false },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                    )
                }
            }
        }

        OutlinedTextField(
            value = qty,
            onValueChange = { 
                if (it.isEmpty() || it.matches(Regex("""^\d*(\.\d{0,2})?$"""))) {
                    val value = it.toDoubleOrNull() ?: 0.0
                    if (value <= 999) onUpdate(selectedIngId, it)
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.width(80.dp).background(Color(0xFFf3f4f0), RoundedCornerShape(12.dp)),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = Color.Black,
                unfocusedTextColor = Color.Black
            ),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            textStyle = TextStyle(fontFamily = DMSansRegular, fontSize = 16.sp)
        )

        IconButton(onClick = onRemove) {
            Icon(Icons.Default.RemoveCircle, null, tint = Color.Red, modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
fun AddMenuItemCard(isMobile: Boolean = false, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFBD59)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isMobile) 236.dp else 240.dp)
            .padding(vertical = 12.dp)
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("ADD MENU", color = Color.White, fontFamily = InterBold, fontSize = 20.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, lineHeight = 24.sp)
            Spacer(modifier = Modifier.height(12.dp))
            Box(modifier = Modifier.size(40.dp).background(Color.White, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(42.dp), tint = Color(0xFFFFBD59))
            }
        }
    }
}

@Composable
fun MenuGridItem(
    item: MenuItemEntity,
    isMobile: Boolean = false,
    onClick: () -> Unit = {}
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = if (item.isActive == 1) Color.White else Color(0xFFF5F5F5)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp, top = 12.dp).border(1.dp, Color.LightGray, shape = RoundedCornerShape(12.dp)).clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(if (isMobile) 8.dp else 12.dp)) {
            Box(
                modifier = Modifier.fillMaxWidth().height(150.dp).background(Color.White, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                val context = LocalContext.current
                val imageRequest = remember(item.imagePath, item.imageUrl) {
                    val data = if (!item.imagePath.isNullOrEmpty()) File(item.imagePath) else item.imageUrl
                    ImageRequest.Builder(context)
                        .data(data)
                        .crossfade(true)
                        .error(R.drawable.ic_launcher_foreground)
                        .placeholder(R.drawable.ic_launcher_foreground)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = item.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    alpha = if (item.isActive == 1) 1f else 0.5f
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth().height(32.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                val displayName = remember(item.name) {
                    val words = item.name.trim().split("""\s+""".toRegex())
                    if (words.size > 1) {
                        val firstPart = words.first()
                        val remainingPart = words.drop(1).joinToString(" ")
                        "$firstPart\n$remainingPart"
                    } else {
                        item.name
                    }
                }
                Text(
                    text = displayName.uppercase(),
                    fontWeight = FontWeight.Bold, 
                    fontSize = if (isMobile) 14.sp else 12.sp,
                    fontFamily = DMSansBold,
                    color = if (item.isActive == 1) Color.Black else Color.Gray, 
                    modifier = Modifier.weight(1f),
                    lineHeight = 14.sp,
                    maxLines = 2
                )
                Text(text = "₱${item.price.toInt()}", fontFamily = DMSansRegular, fontWeight = FontWeight.Bold, fontSize = if (isMobile) 14.sp else 12.sp, color = if (item.isActive == 1) Color.Black else Color.Gray)
            }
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
    onNavigateToSales: () -> Unit
) {
    Column(modifier = modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NavigationItem("Dashboard", R.drawable.dashboard_icon, false, onClick = onNavigateToDashboard)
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
                
                Text(
                    text = "RAKKI BENTO",
                    fontFamily = FredokaBold,
                    fontWeight = FontWeight.Black,
                    fontSize = 32.sp,
                    style = TextStyle(
                        brush = remember {
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFFD6709),
                                    Color(0xFFFF751F),
                                    Color(0xFFFFBD59)
                                )
                            )
                        }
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
    HorizontalDivider(thickness = 2.dp, color = Color.LightGray)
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
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            fontFamily = DMSansBold, 
            color = if (isSelected) Color.White else Color.Black, 
            fontWeight = FontWeight.Bold, 
            fontSize = if (isMobile) 14.sp else 12.sp
        )
    }
}
