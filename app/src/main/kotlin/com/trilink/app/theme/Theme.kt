package com.trilink.app.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import com.trilink.app.platform.findActivity
import com.trilink.app.settings.ThemeMode

private val LightColors =
    lightColorScheme(
        primary = Color(0xFF00696B),
        onPrimary = Color.White,
        primaryContainer = Color(0xFF9EF1F2),
        onPrimaryContainer = Color(0xFF002020),
        secondary = Color(0xFF4A6363),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFCCE8E8),
        onSecondaryContainer = Color(0xFF041F20),
        tertiary = Color(0xFF4B607C),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFD3E4FF),
        onTertiaryContainer = Color(0xFF041C35),
        background = Color(0xFFFAFDFC),
        onBackground = Color(0xFF191C1C),
        surface = Color(0xFFFAFDFC),
        onSurface = Color(0xFF191C1C),
        surfaceVariant = Color(0xFFDAE4E4),
        onSurfaceVariant = Color(0xFF3F4949),
        surfaceDim = Color(0xFFD7DBDA),
        surfaceBright = Color(0xFFFAFDFC),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF4F8F7),
        surfaceContainer = Color(0xFFEEF2F1),
        surfaceContainerHigh = Color(0xFFE8ECEB),
        surfaceContainerHighest = Color(0xFFE2E6E5),
        outline = Color(0xFF6F7979),
        outlineVariant = Color(0xFFBEC8C8),
        inverseSurface = Color(0xFF2D3131),
        inverseOnSurface = Color(0xFFEFF1F0),
        inversePrimary = Color(0xFF82D4D5),
        error = Color(0xFFBA1A1A),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFF82D4D5),
        onPrimary = Color(0xFF003737),
        primaryContainer = Color(0xFF004F50),
        onPrimaryContainer = Color(0xFF9EF1F2),
        secondary = Color(0xFFB0CCCC),
        onSecondary = Color(0xFF1B3435),
        secondaryContainer = Color(0xFF324B4B),
        onSecondaryContainer = Color(0xFFCCE8E8),
        tertiary = Color(0xFFB3C8E8),
        onTertiary = Color(0xFF1C314B),
        tertiaryContainer = Color(0xFF334863),
        onTertiaryContainer = Color(0xFFD3E4FF),
        background = Color(0xFF0F1414),
        onBackground = Color(0xFFDEE4E3),
        surface = Color(0xFF0F1414),
        onSurface = Color(0xFFDEE4E3),
        surfaceVariant = Color(0xFF3F4949),
        onSurfaceVariant = Color(0xFFBEC8C8),
        surfaceDim = Color(0xFF0F1414),
        surfaceBright = Color(0xFF353A3A),
        surfaceContainerLowest = Color(0xFF0A0F0F),
        surfaceContainerLow = Color(0xFF171C1C),
        surfaceContainer = Color(0xFF1B2020),
        surfaceContainerHigh = Color(0xFF252A2A),
        surfaceContainerHighest = Color(0xFF303535),
        outline = Color(0xFF899393),
        outlineVariant = Color(0xFF3F4949),
        inverseSurface = Color(0xFFDEE4E3),
        inverseOnSurface = Color(0xFF2D3131),
        inversePrimary = Color(0xFF00696B),
        error = Color(0xFFFFB4AB),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
    )

/** Material 3 Expressive theme with Monet dynamic colour and a brand fallback. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FrequentumTheme(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    content: @Composable () -> Unit,
) {
    val dark =
        when (themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    val context = LocalContext.current
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colors =
        when {
            dynamicColor && supportsDynamic -> {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            dark -> {
                DarkColors
            }

            else -> {
                LightColors
            }
        }

    val window = context.findActivity()?.window
    SideEffect {
        if (window != null) {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    MaterialExpressiveTheme(
        colorScheme = colors,
        motionScheme = MotionScheme.expressive(),
        typography = FrequentumTypography,
        content = content,
    )
}
