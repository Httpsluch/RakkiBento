package com.rakkibento.pos.ui.edit_menu

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import com.rakkibento.pos.R
import com.rakkibento.pos.ui.menu.IngredientSelectionRow
import com.rakkibento.pos.ui.theme.*
import kotlinx.coroutines.delay
import java.io.File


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
    val userIsAdminOrManager = userRole.equals("admin", ignoreCase = true) || userRole.equals("manager", ignoreCase = true)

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

    LaunchedEffect(menuItemId) {
        viewModel.loadMenuItem(menuItemId)
    }

    LaunchedEffect(menuItem, recipes) {
        menuItem?.let {
            name = it.name
            price = it.price.toString()
            selectedCategory = it.category ?: "Bento Bowls"
            
            selectedIngredients.clear()
            recipes.forEach { recipe ->
                selectedIngredients.add(recipe.ingredientId to recipe.quantityRequired.toInt().toString())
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
                        fontSize = 24.sp,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Start
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = Color(0xFFEEEEEE), thickness = 1.dp)
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = if (isActive) "You can show it again anytime from\nthe Edit menu."
                        else "This will make the menu item visible to customers again.",
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 28.sp,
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
                            Text("Cancel", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 18.sp)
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
                            Text(if (isActive) "Hide" else "Show", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                    }
                }
            }
        }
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
                        modifier = Modifier.width(if (isCompact) 200.dp else 250.dp),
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
                            fontSize = 50.sp,
                            fontFamily = InterBold,
                            fontWeight = FontWeight.Black,
                            color = Color.Black
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = onBack,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEE2222)),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.padding(end = 12.dp).height(40.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Cancel, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("CANCEL", color = Color.White, fontWeight = FontWeight.Bold, fontFamily = DMSansBold, fontSize = 18.sp)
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
                                contentPadding = PaddingValues(horizontal = 16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("SAVE", color = Color.White, fontWeight = FontWeight.Bold, fontFamily = DMSansBold, fontSize = 18.sp)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Card(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(32.dp)) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                // Left side: Image selection
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(220.dp)
                                            .background(Color(0xFFf3f4f0), RoundedCornerShape(12.dp))
                                            .clickable { launcher.launch("image/*") },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (imageUri != null) {
                                            AsyncImage(
                                                model = imageUri,
                                                contentDescription = null,
                                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else if (!menuItem?.imagePath.isNullOrEmpty()) {
                                            AsyncImage(
                                                model = File(menuItem!!.imagePath!!),
                                                contentDescription = null,
                                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else if (!menuItem?.imageUrl.isNullOrEmpty()) {
                                            AsyncImage(
                                                model = menuItem!!.imageUrl,
                                                contentDescription = null,
                                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(100.dp), tint = Color.Gray.copy(alpha = 0.5f))
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(
                                        onClick = { launcher.launch("image/*") },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFBD59)),
                                        shape = RoundedCornerShape(24.dp),
                                        modifier = Modifier.width(250.dp).height(48.dp)
                                    ) {
                                        Text("Change Image", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                    }
                                }

                                Spacer(modifier = Modifier.width(48.dp))

                                // Right side: Name, Category, Price
                                Column(modifier = Modifier.weight(1.5f)) {
                                    Text("Name", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = 24.sp, fontFamily = DMSansBold, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
                                    Spacer(modifier = Modifier.height(4.dp))
                                    OutlinedTextField(
                                        value = name,
                                        onValueChange = { if (it.length <= 30) name = it },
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
                                        textStyle = TextStyle(fontSize = 20.sp, fontFamily = DMSansRegular)
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Text("Category", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = 24.sp, fontFamily = DMSansBold, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
                                    Spacer(modifier = Modifier.height(4.dp))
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
                                            textStyle = TextStyle(fontSize = 20.sp, fontFamily = DMSansRegular)
                                        )
                                        ExposedDropdownMenu(
                                            expanded = catExpanded,
                                            onDismissRequest = { catExpanded = false },
                                            modifier = Modifier.background(Color.White),
                                            matchTextFieldWidth = true
                                        ) {
                                            categories.forEach { cat ->
                                                DropdownMenuItem(
                                                    text = { Text(cat, color = Color.Black, fontSize = 20.sp, fontFamily = DMSansRegular) },
                                                    onClick = {
                                                        selectedCategory = cat
                                                        catExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Text("Price", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = 24.sp, fontFamily = DMSansBold, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
                                    Spacer(modifier = Modifier.height(4.dp))
                                    OutlinedTextField(
                                        value = price,
                                        onValueChange = { 
                                            if (it.isEmpty() || it.matches(Regex("^\\d*(\\.\\d{0,2})?$"))) {
                                                val value = it.toDoubleOrNull() ?: 0.0
                                                if (value <= 999) price = it
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                                        textStyle = TextStyle(fontSize = 20.sp, fontFamily = DMSansRegular)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(32.dp))

                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("Ingredients", fontWeight = FontWeight.Bold, color = Color.Black, modifier = Modifier.weight(1f).padding(start = 8.dp, bottom = 8.dp), fontSize = 24.sp, fontFamily = DMSansBold)
                                Text("Qty", fontWeight = FontWeight.Bold, color = Color.Black, modifier = Modifier.weight(0.15f).padding(start = 42.dp), fontSize = 24.sp, fontFamily = DMSansBold)
                                Spacer(modifier = Modifier.width(48.dp)) // Aligns with delete icon
                            }

                            selectedIngredients.forEachIndexed { index, pair ->
                                IngredientSelectionRow(
                                    allIngredients = allIngredients,
                                    selectedIngId = pair.first,
                                    qty = pair.second,
                                    onRemove = { selectedIngredients.removeAt(index) },
                                    onUpdate = { id, q -> selectedIngredients[index] = id to q }
                                )
                            }

                            Row(
                                modifier = Modifier.padding(vertical = 12.dp).clickable { selectedIngredients.add("" to "") },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.AddCircleOutline, null, tint = Color.Red, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add ingredients", color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            if (isUpdating) {
                                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                            } else {
                                val isActive = pendingIsActive == 1
                                Button(
                                    onClick = { showConfirmDialog = true },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = if (isActive) Color(0xFFEE2222) else Color(0xFF4CAF50)),
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    Text(if (isActive) "HIDE ITEM" else "SHOW ITEM", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, fontFamily = InterBold)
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

@Composable
fun Header(userName: String) {
    Surface(modifier = Modifier.fillMaxWidth(), color = Color.White) {
        Row(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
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

            Text(
                text = userName,
                fontFamily = DMSansBold,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFF751F),
                fontSize = 24.sp
            )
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
            Icon(painter = painterResource(id = icon), contentDescription = null, tint = contentColor, modifier = Modifier.size(30.dp))
            Spacer(modifier = Modifier.width(20.dp))
            Text(text = label, color = contentColor, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
        }
    }
}
