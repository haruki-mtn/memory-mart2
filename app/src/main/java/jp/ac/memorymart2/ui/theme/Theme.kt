package jp.ac.memorymart2.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Paper = Color.White
val Mist = Color(0xFFF5F8F9)
val Ink = Color(0xFF13222A)
val Muted = Color(0xFF5B6B73)
val InkMuted = Color(0xFF8A979E)
val Line = Color(0xFFE4EAED)
val Primary = Color(0xFF07798A)
val ChipText = Color(0xFF07788A)
val PrimaryBright = Color(0xFF14A3B8)
val PrimaryContainer = Color(0xFFE4F3F6)
val PrimaryContainerBorder = Color(0xFFBFE3EA)
val Alert = Color(0xFFD93F3F)
val Shade = Ink.copy(.72f)
val Covers = listOf(Color(0xFFDCEBEF), Color(0xFFE3ECE8), Color(0xFFEDE9E0),
    Color(0xFFE2E7ED), Color(0xFFDDE8E5), Color(0xFFECE5E3))

val BarHeight = 52.dp
val ButtonHeight = 48.dp
val ChipHeight = 32.dp
val ImageRadius = 6.dp
val ImageShape = RoundedCornerShape(ImageRadius)
val ChipShape = RoundedCornerShape(16.dp)
val PriceShape = RoundedCornerShape(4.dp)
private fun type(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, letterSpacing = 0.sp, fontWeight = weight)

val Heading = type(20,30,FontWeight.Bold)
val PriceStyle = type(28,36,FontWeight.Bold)
val BrandStyle = PriceStyle.copy(letterSpacing = (-.6).sp)
val Caption = type(12,18)
val SectionStyle = type(14,21,FontWeight.Bold)
val TagStyle = type(12,18,FontWeight.SemiBold)
val TabStyle = type(10,13,FontWeight.Medium)
val EnglishLabel = TabStyle.copy(letterSpacing = 1.2.sp)
private val MartType = Typography(
    headlineLarge = Heading, headlineSmall = Heading, titleLarge = Heading,
    titleMedium = type(15,22,FontWeight.Medium),
    bodyLarge = type(14,21), bodyMedium = type(14,21), bodySmall = Caption,
    labelLarge = SectionStyle, labelMedium = TagStyle, labelSmall = Caption
)

val ControlShape = RoundedCornerShape(8.dp)
val DialogShape = RoundedCornerShape(12.dp)
val SheetShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)

private val MartColors = lightColorScheme(
    primary = Primary, onPrimary = Paper, primaryContainer = PrimaryContainer, onPrimaryContainer = Ink,
    secondary = Primary, onSecondary = Paper, secondaryContainer = PrimaryContainer, onSecondaryContainer = Ink,
    tertiary = Primary, onTertiary = Paper, tertiaryContainer = PrimaryContainer, onTertiaryContainer = Ink,
    background = Paper, onBackground = Ink, surface = Paper, onSurface = Ink, surfaceTint = Color.Transparent,
    surfaceVariant = Mist, onSurfaceVariant = Muted, outline = Muted, outlineVariant = Line,
    surfaceContainerLowest = Paper, surfaceContainerLow = Paper, surfaceContainer = Mist,
    surfaceContainerHigh = Paper, surfaceContainerHighest = Mist, surfaceBright = Paper, surfaceDim = Mist,
    inverseSurface = Ink, inverseOnSurface = Paper, inversePrimary = Mist, scrim = Ink,
    error = Alert
)

private val Shapes = Shapes(
    extraSmall = ControlShape, small = ControlShape, medium = DialogShape,
    large = DialogShape, extraLarge = DialogShape
)

@Composable
fun MemoryMartTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = MartColors, typography = MartType, shapes = Shapes, content = content)
}
