package jp.ac.memorymart2.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun type(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, letterSpacing = .4.sp, fontWeight = weight)

val Typography = Typography(
    headlineLarge = type(30, 42, FontWeight.Bold),
    headlineSmall = type(24, 34, FontWeight.Bold),
    titleLarge = type(20, 30, FontWeight.SemiBold),
    titleMedium = type(16, 24, FontWeight.SemiBold),
    bodyLarge = type(16, 26),
    bodyMedium = type(14, 22),
    bodySmall = type(12, 18),
    labelLarge = type(14, 20, FontWeight.SemiBold),
    labelMedium = type(12, 18, FontWeight.Medium)
)
