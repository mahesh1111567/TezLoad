package com.tezload.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0B0F17)
val SurfaceDark = Color(0xFF141B29)
val SurfaceVariantDark = Color(0xFF1C2638)
val BrandOrange = Color(0xFFFF5722)
val BrandCyan = Color(0xFF00D4FF)
val BrandEmerald = Color(0xFF10B981)
val BrandAmber = Color(0xFFF59E0B)
val BrandRed = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)

private val TezLoadDarkScheme = darkColorScheme(
    primary = BrandCyan,
    onPrimary = Color(0xFF001F28),
    secondary = BrandOrange,
    onSecondary = Color.White,
    tertiary = BrandEmerald,
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondary,
    error = BrandRed
)

@Composable
fun TezLoadTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TezLoadDarkScheme,
        content = content
    )
}
