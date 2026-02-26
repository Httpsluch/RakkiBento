package com.rakkibento.pos.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakkibento.pos.ui.menu.Header
import com.rakkibento.pos.ui.menu.NavigationItem
import com.rakkibento.pos.ui.menu.Sidebar

@Composable
fun MenuScreen(
    userName: String,
    userRole: String,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToDashboard: () -> Unit = {}
) {
    val lightGrayBg = Color(0xFFF8F9FA)

    val userIsAdmin = userRole == "admin"

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val isCompact = screenWidth < 900.dp
        val isLowHeight = screenHeight < 480.dp
        val isMobile = screenWidth < 600.dp

        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
        ) {
            // 1. Sidebar - Independent scrolling, hidden on mobile
            if (!isMobile) {
                Sidebar(
                    modifier = Modifier.width(if (isCompact) 200.dp else 240.dp),
                    onNavigateToSettings = onNavigateToSettings,
                    onNavigateToDashboard = onNavigateToDashboard,
                    userIsAdmin = userIsAdmin
                )
            }
            // 2. Main Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(lightGrayBg)
                    .padding(if (isMobile) 16.dp else 24.dp)
            ) {
                // Header
                Header(userName = userName)

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun Sidebar(
    modifier: Modifier = Modifier,
    onNavigateToSettings: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    userIsAdmin: Boolean
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "RAKKI BENTO",
            style = TextStyle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFF751F),
                        Color(0xFFFFBD59),
                        Color(0xFFE21A22)
                    ),
                ),
            ),
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 32.dp, top = 8.dp)
        )

        NavigationItem("Dashboard", Icons.Default.Home, false, onClick = onNavigateToDashboard)
        NavigationItem("Menu", Icons.Default.Book, true)
        NavigationItem("Orders", Icons.Default.ListAlt, false)
        NavigationItem("Inventory", Icons.Default.Storage, false)
        NavigationItem("Sales", Icons.Default.TrendingUp, false)
        NavigationItem("Settings", Icons.Default.Settings, false, onClick = onNavigateToSettings)

        if (userIsAdmin) {
            NavigationItem("Admin Panel", Icons.Default.AdminPanelSettings, false)
        }

        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
fun NavigationItem(
    label: String,
    icon: ImageVector,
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
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(16.dp))
            Text(text = label, color = contentColor, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
    }
}

@Composable
fun Header(userName: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = userName, fontWeight = FontWeight.Bold, color = Color(0xFFFF751F), fontSize = 30.sp)
    }
}