package com.d1spell.androvanta.ui

import android.app.Activity
import android.os.Build
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val AndroVantaDark = darkColorScheme(
    primary = Color(0xFF79E0CE),
    onPrimary = Color(0xFF06251F),
    secondary = Color(0xFFB7A7FF),
    onSecondary = Color(0xFF24164C),
    tertiary = Color(0xFFFFB68C),
    onTertiary = Color(0xFF3D1D08),
    background = Color(0xFF0B1014),
    onBackground = Color(0xFFE7EEF0),
    surface = Color(0xFF121A20),
    onSurface = Color(0xFFE7EEF0),
    surfaceVariant = Color(0xFF1D2931),
    onSurfaceVariant = Color(0xFFB4C0C7),
    outline = Color(0xFF52636D),
    error = Color(0xFFFF8B80)
)

private val AndroVantaLight = lightColorScheme(
    primary = Color(0xFF006B5B),
    onPrimary = Color.White,
    secondary = Color(0xFF5546A2),
    onSecondary = Color.White,
    tertiary = Color(0xFF92501B),
    onTertiary = Color.White,
    background = Color(0xFFF6F8F8),
    onBackground = Color(0xFF171D20),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF171D20),
    surfaceVariant = Color(0xFFE1E9E8),
    onSurfaceVariant = Color(0xFF414B4B),
    outline = Color(0xFF727D7C),
    error = Color(0xFFBA1A1A)
)

private val ColorfulDark = darkColorScheme(
    primary = Color(0xFFFF83A6),
    onPrimary = Color(0xFF4A0823),
    secondary = Color(0xFF83D7FF),
    onSecondary = Color(0xFF003548),
    tertiary = Color(0xFFD7A4FF),
    onTertiary = Color(0xFF351052),
    background = Color(0xFF12101A),
    onBackground = Color(0xFFF1EAF5),
    surface = Color(0xFF1B1725),
    onSurface = Color(0xFFF1EAF5),
    surfaceVariant = Color(0xFF30283A),
    onSurfaceVariant = Color(0xFFD0C3D9),
    outline = Color(0xFF81758B),
    error = Color(0xFFFF8B80)
)

private val ColorfulLight = lightColorScheme(
    primary = Color(0xFFB51F52),
    onPrimary = Color.White,
    secondary = Color(0xFF00668A),
    onSecondary = Color.White,
    tertiary = Color(0xFF6B3FA0),
    onTertiary = Color.White,
    background = Color(0xFFFFF7FA),
    onBackground = Color(0xFF21171D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF21171D),
    surfaceVariant = Color(0xFFF1DDE6),
    onSurfaceVariant = Color(0xFF51424A),
    outline = Color(0xFF82717A),
    error = Color(0xFFBA1A1A)
)

@Composable
fun AndroVantaTheme(
    themeMode: ThemeMode,
    accentPalette: AccentPalette,
    customPalette: CustomPaletteHex,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }

    fun parseHex(value: String, fallback: Color): Color = runCatching {
        Color(AndroidColor.parseColor(value))
    }.getOrDefault(fallback)

    val customPrimary = parseHex(customPalette.primary, Color(0xFF79E0CE))
    val customSecondary = parseHex(customPalette.secondary, Color(0xFFB7A7FF))
    val customTertiary = parseHex(customPalette.tertiary, Color(0xFFFFB68C))
    val customBackground = parseHex(customPalette.background, Color(0xFF0B1014))
    val customSurface = parseHex(customPalette.surface, Color(0xFF121A20))
    fun onColor(color: Color) = if (color.luminance() > 0.5f) Color.Black else Color.White

    val baseScheme = when {
        accentPalette == AccentPalette.CUSTOM -> {
            val scheme = if (isDark) darkColorScheme() else lightColorScheme()
            scheme.copy(
                primary = customPrimary,
                onPrimary = onColor(customPrimary),
                secondary = customSecondary,
                onSecondary = onColor(customSecondary),
                tertiary = customTertiary,
                onTertiary = onColor(customTertiary),
                background = customBackground,
                onBackground = onColor(customBackground),
                surface = customSurface,
                onSurface = onColor(customSurface),
                surfaceVariant = customSurface,
                onSurfaceVariant = onColor(customSurface).copy(alpha = 0.78f),
                outline = onColor(customSurface).copy(alpha = 0.55f)
            )
        }
        accentPalette == AccentPalette.MATERIAL_YOU &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        accentPalette == AccentPalette.COLORFUL -> {
            if (isDark) ColorfulDark else ColorfulLight
        }
        else -> {
            if (isDark) AndroVantaDark else AndroVantaLight
        }
    }

    val colorScheme = if (themeMode == ThemeMode.AMOLED && accentPalette != AccentPalette.CUSTOM) {
        baseScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceVariant = Color(0xFF151515),
            surfaceTint = Color.Transparent
        )
    } else {
        baseScheme
    }

    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            window.statusBarColor = AndroidColor.TRANSPARENT
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
