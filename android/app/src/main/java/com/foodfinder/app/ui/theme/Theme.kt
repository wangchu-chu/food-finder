package com.foodfinder.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFFE86A33),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBD0),
    secondary = Color(0xFF4CAF50),
    background = Color(0xFFFFFBF9),
    surface = Color.White,
    error = Color(0xFFBA1A1A)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFB59A),
    onPrimary = Color(0xFF5C1A00),
    primaryContainer = Color(0xFF7B2D00),
    secondary = Color(0xFF81C784),
    background = Color(0xFF1C1B1A),
    surface = Color(0xFF2C2C2C),
    error = Color(0xFFFFB4AB)
)

@Composable
fun FoodFinderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
