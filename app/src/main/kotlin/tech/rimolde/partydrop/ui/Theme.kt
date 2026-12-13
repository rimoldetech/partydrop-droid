package tech.rimolde.partydrop.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import tech.rimolde.partydrop.settings.ThemeMode

// The icon's indigo and amber.
private val Indigo = Color(0xFF2B2D6E)
private val IndigoLight = Color(0xFFBFC2FF)
private val Amber = Color(0xFFFFB547)
private val AmberDark = Color(0xFF7A4F00)

private val Light = lightColorScheme(
    primary = Color(0xFF4A4EA8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E0FF),
    onPrimaryContainer = Indigo,
    secondary = AmberDark,
    secondaryContainer = Color(0xFFFFDDB3),
    onSecondaryContainer = Color(0xFF291800),
)

private val Dark = darkColorScheme(
    primary = IndigoLight,
    onPrimary = Indigo,
    primaryContainer = Color(0xFF3A3D8E),
    onPrimaryContainer = Color(0xFFE0E0FF),
    secondary = Amber,
    secondaryContainer = Color(0xFF5C3B00),
    onSecondaryContainer = Color(0xFFFFDDB3),
)

/** Light, dark or the phone's choice, with the wallpaper's colors (Material You) as an option. */
@Composable
fun PartydropTheme(mode: ThemeMode, materialYou: Boolean, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val scheme = when {
        materialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
