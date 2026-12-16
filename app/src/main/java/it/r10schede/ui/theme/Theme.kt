package it.r10schede.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import it.r10schede.data.Category

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF2A93B),
    onPrimary = Color(0xFF1A1305),
    primaryContainer = Color(0xFF2E2614),
    onPrimaryContainer = Color(0xFFF5E7CC),
    secondary = Color(0xFFFFC468),
    onSecondary = Color(0xFF1A1305),
    background = Color(0xFF111316),
    onBackground = Color(0xFFF3F1EC),
    surface = Color(0xFF111316),
    onSurface = Color(0xFFF3F1EC),
    surfaceVariant = Color(0xFF23272E),
    onSurfaceVariant = Color(0xFFC4C9D1),
    surfaceContainerLowest = Color(0xFF0B0C0E),
    surfaceContainerLow = Color(0xFF16181C),
    surfaceContainer = Color(0xFF1B1E23),
    surfaceContainerHigh = Color(0xFF23272E),
    surfaceContainerHighest = Color(0xFF2B3038),
    outline = Color(0xFF3A4049),
    outlineVariant = Color(0xFF2A2E35),
    error = Color(0xFFFF8A80),
)

// Tema chiaro ad alto contrasto: sfondo bianco, testo quasi nero, accento blu profondo.
// Tutti i testi superano il rapporto di contrasto 7:1 (WCAG AAA) sullo sfondo.
private val LightColors = lightColorScheme(
    primary = Color(0xFF0B4FB3),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE8FC),
    onPrimaryContainer = Color(0xFF062A63),
    secondary = Color(0xFF0B4FB3),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE8FC),
    onSecondaryContainer = Color(0xFF062A63),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF0F1419),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F1419),
    surfaceVariant = Color(0xFFEEF1F5),
    onSurfaceVariant = Color(0xFF353B44),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F8FA),
    surfaceContainer = Color(0xFFF0F3F7),
    surfaceContainerHigh = Color(0xFFE8ECF1),
    surfaceContainerHighest = Color(0xFFDFE4EA),
    outline = Color(0xFF6B737E),
    outlineVariant = Color(0xFFC9D0D8),
    error = Color(0xFFB3261E),
)

/** Angoli più arrotondati per un aspetto moderno. */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Verde dello stato "in ascolto / installato". */
val LocalIsDark = staticCompositionLocalOf { false }

fun okColor(dark: Boolean) = if (dark) Color(0xFF4ADE80) else Color(0xFF13692F)

fun categoryColor(category: Category, dark: Boolean): Color = when (category) {
    Category.DAY -> if (dark) Color(0xFFF2A93B) else Color(0xFFA64B00)
    Category.ACTION -> if (dark) Color(0xFF6CB4FF) else Color(0xFFB0222A)
    Category.LOWLIGHT -> if (dark) Color(0xFFB69CFF) else Color(0xFF5634B8)
    Category.OTHER -> if (dark) Color(0xFF5FD4C4) else Color(0xFF0A6B57)
}

/** Colori delle fasce orarie nel calcolatore ora d'oro / ora blu. */
fun blueHourColor(dark: Boolean) = if (dark) Color(0xFF6C8CFF) else Color(0xFF2747C9)
fun sunColor(dark: Boolean) = if (dark) Color(0xFFFFC468) else Color(0xFFA64B00)

@Composable
fun R10Theme(dark: Boolean, content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalIsDark provides dark) {
        MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, shapes = AppShapes, content = content)
    }
}
