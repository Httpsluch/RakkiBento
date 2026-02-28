package com.rakkibento.pos.ui.add_order

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rakkibento.pos.data.local.entities.MenuItemEntity
import com.rakkibento.pos.data.local.entities.StockStatus
import com.rakkibento.pos.ui.PosViewModelFactory

@Composable
fun AddOrderScreen(
    userName: String,
    onBack: () -> Unit,
    viewModel: AddOrderViewModel
) {
    var selectedCategory by remember { mutableStateOf("Bento Bowls") }
    val categories = listOf("Bento Bowls", "Donburi Bowls", "Sauces", "Extra", "Drinks")

    val menuItems by viewModel.menuItems.collectAsState()

    val filteredItems = remember(selectedCategory, menuItems) {
        menuItems.filter { it.category?.equals(selectedCategory, ignoreCase = true) == true }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        // Top Header (Fixed)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.White
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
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

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp)
                .background(Color(0xFFf8fbf4), shape = RoundedCornerShape(12.dp)),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Left Content (Grid is the only scrollable part)
            Column(
                modifier = Modifier.weight(2.5f).padding(horizontal = 24.dp).padding(top = 24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NEW ORDER",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.Black
                    )
                    Button(
                        onClick = onBack,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE21A22)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("CANCEL", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Category Chips (Fixed)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    categories.forEach { category ->
                        CategoryChip(
                            label = category.uppercase(),
                            isSelected = selectedCategory.equals(category, ignoreCase = true),
                            onClick = { selectedCategory = category }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Scrollable Menu Grid
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredItems) { item ->
                        MenuItemCard(item)
                    }
                }
            }

            // Right Content (Static Order Summary)
            OrderSummarySection(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun CategoryChip(label: String, isSelected: Boolean, onClick: () -> Unit) {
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
fun MenuItemCard(item: MenuItemEntity) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
    ) {
        Box {
            Column(modifier = Modifier.padding(12.dp)) {
                // Image Placeholder
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .background(Color(0xFFF0F0F0), RoundedCornerShape(8.dp))
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = if (item.name.length > 18) item.name.take(18) + "..." else item.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.Black)
                    Text(text = "₱${item.price.toInt()}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.Black)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .background(Color(0xFFE21A22), CircleShape)
                            .clickable{},
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    
                    Text(text = "NONE ADDED", fontSize = 10.sp, color = Color.Gray)

                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .background(Color(0xFF4CAF50), CircleShape)
                            .clickable{},
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Low Stock Indicator
            val (icon, color, contentDescription) = when (item.stockStatus) {
                StockStatus.LOW_STOCK -> Triple(Icons.Default.Warning, Color(0xFFFFBD59), "Low Stock")
                StockStatus.NO_STOCK -> Triple(Icons.Default.Warning, Color.Red, "No Stock")
                else -> Triple(null, null, null)
            }

            if (icon != null && color != null && contentDescription != null) {
                Surface(
                    color = color,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(24.dp)
                ) {
                    Icon(
                        icon,
                        contentDescription = contentDescription,
                        tint = Color.White,
                        modifier = Modifier.padding(4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun OrderSummarySection(modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier.fillMaxHeight().padding(16.dp)
    ) {
        Column(modifier = Modifier
            .padding(20.dp)
            .fillMaxSize()) {
            Text("Order Summary", fontWeight = FontWeight.Black, fontSize = 20.sp)
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Item List
            SummaryRow("2  Katsu Curry", "₱178.00")
            SummaryRow("1  Shanghai", "₱89.00")
            
            Spacer(modifier = Modifier.height(16.dp))
            Text("Add ons", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            SummaryRow("1  Rice", "₱15.00")
            
            Spacer(modifier = Modifier.weight(1f))
            
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color.LightGray)
            
            SummaryRow("Cash Tendered", "₱200.00", Color.Gray)
            SummaryRow("Total", "₱178.00", Color.Black, true)
            SummaryRow("Change", "₱22.00", Color.Gray)
            
            Spacer(modifier = Modifier.height(20.dp))
            
            Button(
                onClick = { },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8CD36A)),
                shape = RoundedCornerShape(28.dp)
            ) {
                Text("Add Order", fontWeight = FontWeight.Black, fontSize = 18.sp, color = Color.White)
            }
        }
    }
}

@Composable
fun SummaryRow(label: String, value: String, color: Color = Color.Black, isBold: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = color, fontWeight = if (isBold) FontWeight.Black else FontWeight.Normal)
        Text(text = value, color = color, fontWeight = if (isBold) FontWeight.Black else FontWeight.Normal)
    }
}
