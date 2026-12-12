package com.fluid.vpn.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Ink = Color(0xFF05070F)
val Mist = Color(0xFFEAF2FF)
val Aqua = Color(0xFF8FE9FF)
val Mint = Color(0xFF67F5C8)
val Rose = Color(0xFFFF8FA3)
val Violet = Color(0xFFB79BFF)

private val FluidColors = darkColorScheme(
    primary = Aqua,
    onPrimary = Color(0xFF04202B),
    secondary = Violet,
    onSecondary = Color(0xFF140A2B),
    background = Ink,
    onBackground = Mist,
    surface = Color(0xFF0B1020),
    onSurface = Mist,
)

@Composable
fun FluidTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = FluidColors, content = content)
}
