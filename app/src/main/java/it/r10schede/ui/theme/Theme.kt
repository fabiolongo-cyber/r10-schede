package it.r10schede.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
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
    onSurfaceVariant = Color(0xFFA3A9B3),
    surfaceContainerLowest = Color(0xFF0B0C0E),
    surfaceContainerLow = Color(0xFF16181C),
    surfaceContainer = Color(0xFF1B1E23),
    surfaceContainerHigh = Color(0xFF23272E),
    surfaceContainerHighest = Color(0xFF2B3038),
    outline = Color(0xFF3A4049),
    outlineVariant = Color(0xFF2A2E35),
    error = Color(0xFFFF8A80),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF8A5300),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFCE7C4),
    onPrimaryContainer = Color(0xFF2B1700),
    secondary = Color(0xFF8A5300),
    background = Color(0xFFFAF8F4),
    onBackground = Color(0xFF1B1C1F),
    surface = Color(0xFFFAF8F4),
    onSurface = Color(0xFF1B1C1F),
    surfaceVariant = Color(0xFFEDE9E2),
    onSurfaceVariant = Color(0xFF4F535A),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F3EE),
    surfaceContainer = Color(0xFFF0ECE6),
    surfaceContainerHigh = Color(0xFFE9E5DE),
    surfaceContainerHighest = Color(0xFFE2DED7),
    outline = Color(0xFF8C9097),
    outlineVariant = Color(0xFFD5D1CA),
    error = Color(0xFFB3261E),
)

/** Verde dello stato "in ascolto / installato". */
val LocalIsDark = staticCompositionLocalOf { true }

fun okColor(dark: Boolean) = if (dark) Color(0xFF4ADE80) else Color(0xFF1B7F3B)

fun categoryColor(category: Category, dark: Boolean): Color = when (category) {
    Category.DAY -> if (dark) Color(0xFFF2A93B) else Color(0xFFA35F00)
    Category.ACTION -> if (dark) Color(0xFF6CB4FF) else Color(0xFF1F63B0)
    Category.LOWLIGHT -> if (dark) Color(0xFFB69CFF) else Color(0xFF6343C4)
    Category.OTHER -> if (dark) Color(0xFF5FD4C4) else Color(0xFF0D7A6C)
}

@Composable
fun R10Theme(dark: Boolean, content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalIsDark provides dark) {
        MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
    }
}
