package jp.ac.memorymart2.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

val ControlShape = RoundedCornerShape(8.dp)
val CardShape = RoundedCornerShape(12.dp)
val SheetShape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)

private val Neutral = lightColorScheme(
    primary = Ink, onPrimary = Paper, primaryContainer = Mist, onPrimaryContainer = Ink,
    secondary = Ink, onSecondary = Paper, secondaryContainer = Mist, onSecondaryContainer = Ink,
    tertiary = Ink, onTertiary = Paper, tertiaryContainer = Mist, onTertiaryContainer = Ink,
    background = CanvasGray, onBackground = Ink, surface = Paper, onSurface = Ink, surfaceTint = Paper,
    surfaceVariant = Mist, onSurfaceVariant = Muted, outline = Muted, outlineVariant = Line,
    surfaceContainerLowest = Paper, surfaceContainerLow = CanvasGray, surfaceContainer = Mist,
    surfaceContainerHigh = Paper, surfaceContainerHighest = Mist, surfaceBright = Paper, surfaceDim = Mist,
    inverseSurface = Ink, inverseOnSurface = Paper, inversePrimary = Mist, scrim = Ink,
    error = Alert
)

private val Shapes = Shapes(
    extraSmall = ControlShape, small = ControlShape, medium = CardShape,
    large = CardShape, extraLarge = CardShape
)

@Composable
fun MemoryMartTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Neutral, typography = Typography, shapes = Shapes, content = content)
}
