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

@Composable
fun AddOrderScreen(
    userName: String,
    onBack: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf("BENTO BOWLS") }
    val categories = listOf("BENTO BOWLS", "DONBURI BOWLS", "SAUCES", "EXTRAS")

    // Placeholder data
    val menuItems = listOf(
        MenuData("TONKATSU", 79.0, false),
        MenuData("KATSU CURRY", 89.0, true),
        MenuData("SHANGHAI", 89.0, false),
        MenuData("SHANGHAI", 89.0, false),
        MenuData("SHANGHAI", 89.0, false),
        MenuData("SHANGHAI", 89.0, false)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8F9FA))
    ) {
        // Top Header (Fixed)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val strokeWidth = 1.dp.toPx()
                    drawLine(
                        color = Color.LightGray,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = strokeWidth
                    )
                },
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

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Left Content (Grid is the only scrollable part)
            Column(
                modifier = Modifier.weight(2.5f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NEW ORDER",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black
                    )
                    Button(
                        onClick = onBack,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE21A22)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("CANCEL", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Category Chips (Fixed)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    categories.forEach { category ->
                        CategoryChip(
                            label = category,
                            isSelected = selectedCategory == category,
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
                    items(menuItems) { item ->
                        MenuItemCard(item)
                    }
                }
            }

            // Right Content (Static Order Summary)
            OrderSummarySection(modifier = Modifier.weight(1f))
        }
    }
}

data class MenuData(val name: String, val price: Double, val lowStock: Boolean)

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
            color = if (isSelected) Color.White else Color.Gray,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
    }
}

@Composable
fun MenuItemCard(item: MenuData) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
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
                    Text(text = item.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(text = "₱${item.price.toInt()}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { },
                        modifier = Modifier.size(32.dp).background(Color(0xFFE21A22), CircleShape)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    
                    Text(text = "NONE ADDED", fontSize = 10.sp, color = Color.Gray)

                    IconButton(
                        onClick = { },
                        modifier = Modifier.size(32.dp).background(Color(0xFF4CAF50), CircleShape)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Low Stock Indicator (Visible only if lowStock is true)
            if (item.lowStock) {
                Surface(
                    color = Color(0xFFFFBD59),
                    shape = CircleShape,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp)
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = "Low Stock",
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
        modifier = modifier.fillMaxHeight()
    ) {
        Column(modifier = Modifier.padding(20.dp).fillMaxSize()) {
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
                modifier = Modifier.fillMaxWidth().height(56.dp),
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
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = color, fontWeight = if (isBold) FontWeight.Black else FontWeight.Normal)
        Text(text = value, color = color, fontWeight = if (isBold) FontWeight.Black else FontWeight.Normal)
    }
}
