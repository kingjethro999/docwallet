package com.docwallet.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightScheme = lightColorScheme(
    primary = Color(0xFF0B5394),
    onPrimary = Color.White,
    background = Color(0xFFF7F9FC),
    surface = Color.White
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF7FB3E0),
    onPrimary = Color(0xFF06283D),
    primaryContainer = Color(0xFF14456E),
    onPrimaryContainer = Color(0xFFD6E9FA),
    secondaryContainer = Color(0xFF1D4E79),
    onSecondaryContainer = Color(0xFFD6E9FA),
    background = Color(0xFF0E141B),
    surface = Color(0xFF182230)
)

@Composable
fun DocWalletTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) DarkScheme else LightScheme
    MaterialTheme(colorScheme = scheme, content = content)
}
