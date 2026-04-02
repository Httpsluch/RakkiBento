package com.rakkibento.pos.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.rakkibento.pos.R

// Define Font Families
val FredokaBold = FontFamily(
    Font(R.font.fredoka_bold, FontWeight.Normal),
    Font(R.font.fredoka_bold, FontWeight.Medium),
    Font(R.font.fredoka_bold, FontWeight.SemiBold),
    Font(R.font.fredoka_bold, FontWeight.Bold),
    Font(R.font.fredoka_bold, FontWeight.ExtraBold)
)

val InterBold = FontFamily(
    Font(R.font.inter_bold, FontWeight.Normal),
    Font(R.font.inter_bold, FontWeight.Medium),
    Font(R.font.inter_bold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_bold, FontWeight.ExtraBold)
)

val InterRegular = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_regular, FontWeight.Medium),
    Font(R.font.inter_regular, FontWeight.SemiBold),
    Font(R.font.inter_regular, FontWeight.Bold),
    Font(R.font.inter_regular, FontWeight.ExtraBold)
)

val DMSansRegular = FontFamily(
    Font(R.font.dmsans_regular, FontWeight.Normal),
    Font(R.font.dmsans_regular, FontWeight.Medium),
    Font(R.font.dmsans_regular, FontWeight.SemiBold),
    Font(R.font.dmsans_regular, FontWeight.Bold),
    Font(R.font.dmsans_regular, FontWeight.ExtraBold)
)

val DMSansBold = FontFamily(
    Font(R.font.dmsans_bold, FontWeight.Normal),
    Font(R.font.dmsans_bold, FontWeight.Medium),
    Font(R.font.dmsans_bold, FontWeight.SemiBold),
    Font(R.font.dmsans_bold, FontWeight.Bold),
    Font(R.font.dmsans_bold, FontWeight.ExtraBold)
)

// Set of Material typography styles to start with
val Typography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )
)
