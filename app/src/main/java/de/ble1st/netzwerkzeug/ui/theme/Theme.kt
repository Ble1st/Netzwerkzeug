package de.ble1st.netzwerkzeug.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Blau als Grundton (Netzwerk), falls keine dynamischen Farben verfügbar sind.
private val LightColors = lightColorScheme(
    primary = Color(0xFF1D4E89),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5E3FF),
    onPrimaryContainer = Color(0xFF001B3C),
    secondary = Color(0xFF545F71),
    secondaryContainer = Color(0xFFD8E3F8),
    tertiary = Color(0xFF6D5677),
    background = Color(0xFFF5F8FB),
    surface = Color(0xFFF5F8FB),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA8C8FF),
    onPrimary = Color(0xFF003061),
    primaryContainer = Color(0xFF004788),
    onPrimaryContainer = Color(0xFFD5E3FF),
    secondary = Color(0xFFBCC7DC),
    secondaryContainer = Color(0xFF3D4758),
    tertiary = Color(0xFFD8BDE3),
    background = Color(0xFF111418),
    surface = Color(0xFF111418),
)

/**
 * Material 3 Expressive: [MaterialExpressiveTheme] mit expressivem Motion-Scheme (federnde
 * Übergänge) und dynamischen Farben (Android 12+, bei minSdk 35 immer vorhanden). Braucht
 * material3 1.5.0-alpha, siehe libs.versions.toml.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NetzwerkzeugTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor -> if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}
