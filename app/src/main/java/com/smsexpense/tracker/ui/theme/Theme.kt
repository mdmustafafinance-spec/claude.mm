package com.smsexpense.tracker.ui.theme

import android.app.Activity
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

private val BrandGreen = Color(0xFF1B873F)
private val BrandGreenDark = Color(0xFF5BD37C)
private val Expense = Color(0xFFE5484D)
private val Income = Color(0xFF30A46C)

val ExpenseColor @Composable get() = Expense
val IncomeColor @Composable get() = Income

private val LightColors = lightColorScheme(
    primary = BrandGreen,
    secondary = Color(0xFF4C662B),
    tertiary = Color(0xFF386667)
)

private val DarkColors = darkColorScheme(
    primary = BrandGreenDark,
    secondary = Color(0xFFB1D18A),
    tertiary = Color(0xFFA0CFD0)
)

@Composable
fun SMSExpenseTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = androidx.compose.material3.Typography(),
        content = content
    )
}
