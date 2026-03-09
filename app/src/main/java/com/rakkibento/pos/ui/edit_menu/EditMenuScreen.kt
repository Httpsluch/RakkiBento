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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.rakkibento.pos.ui.menu.IngredientSelectionRow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditMenuScreen(
    viewModel: EditMenuViewModel,
    menuItemId: String,
    onBack: () -> Unit
) {
    val menuItem by viewModel.menuItem.collectAsState()
    val recipes by viewModel.recipes.collectAsState()
    val allIngredients by viewModel.allActiveIngredients.collectAsState()

    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Bento Bowls") }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var errorMsg by remember { mutableStateOf("") }
    var isUpdating by remember { mutableStateOf(false) }

    val categories = remember { listOf("Bento Bowls", "Donburi Bowls", "Sauces", "Extra", "Drinks") }
    val selectedIngredients = remember { mutableStateListOf<Pair<String, String>>() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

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
                selectedIngredients.add(recipe.ingredientId to recipe.quantityRequired.toString())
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit Menu Item", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions =  {
                    IconButton(onClick = {
                        if (menuItem?.isActive == 1) {
                            viewModel.archiveMenuItem()
                        } else if (menuItem?.isActive == 0) {
                            viewModel.activateMenuItem()
                        }
                        onBack()
                    }) {
                        Icon(if (menuItem?.isActive == 1) Icons.Default.Delete else Icons.Default.Restore,
                            contentDescription = if  (menuItem?.isActive == 1)"Delete" else "Restore",
                            tint = if (menuItem?.isActive == 1) Color.Red else Color.Green
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(0xFFf3f4f0))
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    // Image Selection
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(150.dp)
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
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(64.dp), tint = Color.Gray)
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { launcher.launch("image/*") },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFBD59)),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text("Change Image", color = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text("Product Name", fontWeight = FontWeight.Bold, color = Color.Black)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.fillMaxWidth().background(Color(0xFFf3f4f0), RoundedCornerShape(12.dp)),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Price", fontWeight = FontWeight.Bold, color = Color.Black)
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        modifier = Modifier.fillMaxWidth().background(Color(0xFFf3f4f0), RoundedCornerShape(12.dp)),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Category", fontWeight = FontWeight.Bold, color = Color.Black)
                    var catExpanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedTextField(
                            value = selectedCategory,
                            onValueChange = {},
                            readOnly = true,
                            modifier = Modifier.fillMaxWidth().background(Color(0xFFf3f4f0), RoundedCornerShape(12.dp)),
                            trailingIcon = { Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.clickable { catExpanded = true }) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedTextColor = Color.Black,
                                unfocusedTextColor = Color.Black
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                        DropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                            categories.forEach { cat ->
                                DropdownMenuItem(text = { Text(cat) }, onClick = { selectedCategory = cat; catExpanded = false })
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text("Ingredients", fontWeight = FontWeight.Bold, color = Color.Black)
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
                        modifier = Modifier.padding(vertical = 8.dp).clickable { selectedIngredients.add("" to "") },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.AddCircleOutline, null, tint = Color.Red, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add ingredient", color = Color.Red, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(32.dp))

                    if (isUpdating) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                    } else {
                        Button(
                            onClick = {
                                val priceVal = price.toDoubleOrNull() ?: 0.0
                                if (name.isBlank()) errorMsg = "Product name should be filled up"
                                else if (priceVal <= 0) errorMsg = "Price should be filled up"
                                else if (selectedIngredients.isEmpty() && selectedCategory != "Sauces" && selectedCategory != "Extra") errorMsg = "Add at least one ingredient"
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
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF751F)),
                            shape = RoundedCornerShape(28.dp)
                        ) {
                            Text("Update Menu Item", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                    }

                    if (errorMsg.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(errorMsg, color = Color.Red, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
