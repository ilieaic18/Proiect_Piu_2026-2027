package ro.solarcasa.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import android.provider.Settings
import ro.solarcasa.data.AppSettings
import ro.solarcasa.data.Balance

private val Light = lightColorScheme(
    primary = Color(0xFF1E5B3A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB4EFC8),
    onPrimaryContainer = Color(0xFF00210F),
    secondary = Color(0xFF7A5900),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDF9E),
    onSecondaryContainer = Color(0xFF261A00),
    tertiary = Color(0xFF2B5F86),
    tertiaryContainer = Color(0xFFCCE5FF),
    onTertiaryContainer = Color(0xFF001D31),
    background = Color(0xFFF7FAF5),
    surface = Color(0xFFF7FAF5),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF98D3AD),
    onPrimary = Color(0xFF00391D),
    primaryContainer = Color(0xFF00522C),
    onPrimaryContainer = Color(0xFFB4EFC8),
    secondary = Color(0xFFF0C048),
    onSecondary = Color(0xFF402D00),
    secondaryContainer = Color(0xFF5C4300),
    onSecondaryContainer = Color(0xFFFFDF9E),
    tertiary = Color(0xFF99CBF4),
    tertiaryContainer = Color(0xFF0B4A6E),
    onTertiaryContainer = Color(0xFFCCE5FF),
)

/** "Contrast ridicat": black text on white and darker accents, at least 7:1 (WCAG 1.4.6). */
private val LightContrast = Light.copy(
    primary = Color(0xFF00391D),
    secondary = Color(0xFF4A3500),
    tertiary = Color(0xFF00344F),
    onPrimaryContainer = Color.Black,
    onSecondaryContainer = Color.Black,
    onTertiaryContainer = Color.Black,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    onSurfaceVariant = Color.Black,
    surfaceContainerLow = Color.White,
    outline = Color(0xFF2B2B2B),
    outlineVariant = Color(0xFF2B2B2B),
    error = Color(0xFF7A0007),
)

private val DarkContrast = Dark.copy(
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    onSurfaceVariant = Color.White,
    surfaceContainerLow = Color.Black,
    outline = Color(0xFFE6E6E6),
    outlineVariant = Color(0xFFE6E6E6),
    primary = Color(0xFFC9FFDA),
    secondary = Color(0xFFFFE9B8),
    tertiary = Color(0xFFD6ECFF),
)

/** Cards get a border when the user asks for high contrast. */
val LocalHighContrast = staticCompositionLocalOf { false }

/** True when the user or the phone turned animations off. */
val LocalReduceMotion = staticCompositionLocalOf { false }

private const val LARGE_TEXT = 1.3f

/** High contrast scheme for the emergency mode (dark room, stress). */
val EmergencyColors = darkColorScheme(
    primary = Color(0xFFFFD54F),
    onPrimary = Color.Black,
    background = Color.Black,
    surface = Color(0xFF121212),
    onSurface = Color.White,
    onBackground = Color.White,
    surfaceVariant = Color(0xFF242424),
    onSurfaceVariant = Color(0xFFE6E6E6),
    error = Color(0xFFFF8A80),
)

@Composable
fun SolarCasaTheme(settings: AppSettings = AppSettings(), content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = when {
        settings.highContrast -> if (dark) DarkContrast else LightContrast
        dark -> Dark
        else -> Light
    }
    val density = LocalDensity.current
    val resolver = LocalContext.current.contentResolver
    val systemMotion = remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
    CompositionLocalProvider(
        LocalHighContrast provides settings.highContrast,
        LocalReduceMotion provides (settings.reduceMotion || !systemMotion),
        // "Text mare" adds to the text size of the phone; it never makes the text smaller.
        LocalDensity provides if (settings.largeText) Density(density.density, density.fontScale * LARGE_TEXT) else density,
    ) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}

/** Semantic status colors. They always appear together with an icon and a text (WCAG 1.4.1). */
data class StatusColors(val container: Color, val content: Color)

@Composable
fun statusColors(balance: Balance): StatusColors {
    val dark = isSystemInDarkTheme()
    return when (balance) {
        Balance.Surplus -> if (dark) StatusColors(Color(0xFF0F3D22), Color(0xFFA6F2BF)) else StatusColors(Color(0xFFD3F5DD), Color(0xFF0B5A2B))
        Balance.Even -> if (dark) StatusColors(Color(0xFF4A3800), Color(0xFFFFE08A)) else StatusColors(Color(0xFFFFF0C2), Color(0xFF6A4B00))
        Balance.Deficit -> if (dark) StatusColors(Color(0xFF5C1A15), Color(0xFFFFB4AB)) else StatusColors(Color(0xFFFFDAD6), Color(0xFF93000A))
    }
}
