package com.autoflow.moneymanager.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
data class MoneyThemeColors(
    val isDark: Boolean = false,
    val accent: Color = ActiveCoral,
    val headerBg: Color = SurfaceWhite,
    val canvasBg: Color = CanvasBackground,
    val surfaceBg: Color = SurfaceWhite,
    val navBg: Color = NavBackground,
    val borderMain: Color = BorderMain,
    val borderSub: Color = BorderSub,
    val incomeColor: Color = IncomeBlue,
    val expenseColor: Color = ExpenseRed,
    val textPrimary: Color = TextReversal,
    val textStrong: Color = TextStrong,
    val textMedium: Color = TextMedium,
    val textLight: Color = TextLight,
    val iconMuted: Color = IconMuted
)

val LocalMoneyColors = staticCompositionLocalOf { MoneyThemeColors() }

fun accentForName(name: String, darkTheme: Boolean = false): Color = when (name.uppercase()) {
    "BLUE" -> BlueThemeAccent
    "BLACK" -> if (darkTheme) Color(0xFF626D8A) else BlackThemeAccent
    "GREEN" -> GreenThemeAccent
    "PINK" -> PinkThemeAccent
    else -> ActiveCoral
}

@Composable
fun MoneyManagerTheme(
    darkTheme: Boolean = false,
    themeAccentName: String = "RED",
    invertColors: Boolean = false,
    content: @Composable () -> Unit
) {
    val accent = accentForName(themeAccentName, darkTheme)
    val incomeCol = if (invertColors) ExpenseRed else IncomeBlue
    val expenseCol = if (invertColors) IncomeBlue else ExpenseRed

    val moneyColors = if (darkTheme) {
        MoneyThemeColors(
            isDark = true,
            accent = accent,
            headerBg = DarkSurface,
            canvasBg = DarkCanvas,
            surfaceBg = DarkSurface,
            navBg = DarkNavBg,
            borderMain = DarkBorder,
            borderSub = DarkBorder,
            incomeColor = incomeCol,
            expenseColor = expenseCol,
            textPrimary = DarkTextPrimary,
            textStrong = DarkTextPrimary,
            textMedium = DarkTextSecondary,
            textLight = DarkTextSecondary,
            iconMuted = DarkTextSecondary
        )
    } else {
        MoneyThemeColors(
            isDark = false,
            accent = accent,
            headerBg = SurfaceWhite,
            canvasBg = CanvasBackground,
            surfaceBg = SurfaceWhite,
            navBg = NavBackground,
            borderMain = BorderMain,
            borderSub = BorderSub,
            incomeColor = incomeCol,
            expenseColor = expenseCol,
            textPrimary = TextReversal,
            textStrong = TextStrong,
            textMedium = TextMedium,
            textLight = TextLight,
            iconMuted = IconMuted
        )
    }

    val materialScheme = if (darkTheme) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            background = DarkCanvas,
            surface = DarkSurface,
            onBackground = DarkTextPrimary,
            onSurface = DarkTextPrimary,
            surfaceVariant = DarkNavBg,
            onSurfaceVariant = DarkTextSecondary,
            outline = DarkBorder
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFEBEE),
            onPrimaryContainer = RedThemePrimary,
            background = CanvasBackground,
            surface = SurfaceWhite,
            onBackground = TextReversal,
            onSurface = TextReversal,
            surfaceVariant = NavBackground,
            onSurfaceVariant = TextMedium,
            outline = BorderMain
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = moneyColors.headerBg.toArgb()
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalMoneyColors provides moneyColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = Typography,
            content = content
        )
    }
}
