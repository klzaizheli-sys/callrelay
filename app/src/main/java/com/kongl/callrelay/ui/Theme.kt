package com.kongl.callrelay.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AppColors = lightColorScheme(
    primary = Color(0xFF1668FF),
    onPrimary = Color.White,
    secondary = Color(0xFF0F9D8A),
    background = Color(0xFFF5F6FA),
    surface = Color.White,
    onSurface = Color(0xFF18243A),
    error = Color(0xFFD93025)
)

@Composable
fun RelayTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColors, content = content)
}
