package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

@Immutable
data class FinanceSemanticColors(
    val income: Color,
    val expense: Color,
    val transfer: Color,
    val warning: Color,
    val goldAccent: Color,
    val heroStart: Color,
    val heroEnd: Color
)

val LocalFinanceColors = staticCompositionLocalOf {
    FinanceSemanticColors(
        income = IncomeGreenLight,
        expense = ExpenseCoralLight,
        transfer = TransferBlueLight,
        warning = WarningAmberLight,
        goldAccent = Gold500,
        heroStart = Emerald900,
        heroEnd = Emerald700
    )
}

private val LightColorScheme = lightColorScheme(
    primary = Emerald700,
    onPrimary = Color.White,
    primaryContainer = Emerald100,
    onPrimaryContainer = Emerald950,
    secondary = Gold700,
    onSecondary = Color.White,
    secondaryContainer = Gold100,
    onSecondaryContainer = Color(0xFF3E2C00),
    tertiary = TransferBlueLight,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    error = ExpenseCoralLight,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = Emerald500,
    onPrimary = Emerald950,
    primaryContainer = Emerald800,
    onPrimaryContainer = Emerald100,
    secondary = Gold300,
    onSecondary = Color(0xFF2D2000),
    secondaryContainer = Color(0xFF4B3704),
    onSecondaryContainer = Gold100,
    tertiary = TransferBlueDark,
    onTertiary = Color(0xFF002438),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = ExpenseCoralDark,
    onError = Color(0xFF3F0A0A)
)

private val DompetKuShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DompetKuTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val semanticColors = if (isDark) {
        FinanceSemanticColors(
            income = IncomeGreenDark,
            expense = ExpenseCoralDark,
            transfer = TransferBlueDark,
            warning = WarningAmberDark,
            goldAccent = Gold300,
            heroStart = Color(0xFF0A3224),
            heroEnd = Color(0xFF0F4C38)
        )
    } else {
        FinanceSemanticColors(
            income = IncomeGreenLight,
            expense = ExpenseCoralLight,
            transfer = TransferBlueLight,
            warning = WarningAmberLight,
            goldAccent = Gold500,
            heroStart = Emerald900,
            heroEnd = Emerald700
        )
    }

    CompositionLocalProvider(LocalFinanceColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DompetKuTypography,
            shapes = DompetKuShapes,
            content = content
        )
    }
}
