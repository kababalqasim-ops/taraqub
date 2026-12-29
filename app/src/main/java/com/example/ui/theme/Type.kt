package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

// Primary Display & Identity Font: The Year of The Camel (خط عام الإبل — وزارة الثقافة السعودية)
val YearOfTheCamelFont = FontFamily(
    Font(R.font.year_of_camel_regular, FontWeight.Normal),
    Font(R.font.year_of_camel_medium, FontWeight.Medium),
    Font(R.font.year_of_camel_bold, FontWeight.Bold),
    Font(R.font.year_of_camel_extrabold, FontWeight.ExtraBold)
)

// Secondary Body & Ultra-Legible Numeric Timing Font: Readex Pro (bundled locally via font-util)
val ReadexProFont = FontFamily(
    Font(R.font.readex_pro, FontWeight.Normal),
    Font(R.font.readex_pro, FontWeight.Medium),
    Font(R.font.readex_pro, FontWeight.SemiBold),
    Font(R.font.readex_pro, FontWeight.Bold)
)

/** Readex Pro is the UI face. Use YearOfTheCamelFont explicitly for the brand wordmark only. */
private fun uiStyle(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = ReadexProFont, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp
)

val TaraqqubTypography = Typography(
    displayLarge = uiStyle(34, 46, FontWeight.Bold),
    displayMedium = uiStyle(30, 42, FontWeight.Bold),
    displaySmall = uiStyle(26, 37, FontWeight.Bold),
    headlineLarge = uiStyle(28, 40, FontWeight.Bold),
    headlineMedium = uiStyle(24, 34, FontWeight.SemiBold),
    headlineSmall = uiStyle(20, 30, FontWeight.SemiBold),
    titleLarge = uiStyle(18, 27, FontWeight.SemiBold),
    titleMedium = uiStyle(16, 24, FontWeight.Medium),
    titleSmall = uiStyle(14, 22, FontWeight.Medium),
    bodyLarge = uiStyle(16, 25),
    bodyMedium = uiStyle(14, 23),
    bodySmall = uiStyle(12, 19),
    labelLarge = uiStyle(14, 22, FontWeight.Medium),
    labelMedium = uiStyle(12, 18, FontWeight.Medium),
    labelSmall = uiStyle(11, 17, FontWeight.Medium)
)
