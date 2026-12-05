package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ClipGenDarkColorScheme = darkColorScheme(
    primary = NeonViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2E1065),
    onPrimaryContainer = Color(0xFFE9D5FF),
    secondary = CyanGlow,
    onSecondary = ObsidianBlack,
    secondaryContainer = Color(0xFF0E2A47),
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = NeonMagenta,
    onTertiary = Color.White,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    outlineVariant = Color(0x26FFFFFF),
    error = StudioCrimson,
    onError = Color.White
)

private val ClipGenShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object ClipGenBrushes {
    val primaryGradient = Brush.horizontalGradient(
        colors = listOf(ElectricPurple, DeepIndigo, ElectricBlue, CyanGlow)
    )

    val subtleAccentGradient = Brush.horizontalGradient(
        colors = listOf(
            ElectricPurple.copy(alpha = 0.24f),
            ElectricBlue.copy(alpha = 0.20f),
            CyanGlow.copy(alpha = 0.16f)
        )
    )

    val glassBorderGradient = Brush.linearGradient(
        colors = listOf(
            NeonViolet.copy(alpha = 0.42f),
            CyanGlow.copy(alpha = 0.30f),
            Color.White.copy(alpha = 0.08f)
        )
    )

    val studioAmbientBackdrop = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0B0A1A),
            ObsidianBlack,
            Color(0xFF060914)
        )
    )
}

@Composable
fun ClipGenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ClipGenDarkColorScheme,
        typography = ClipGenTypography,
        shapes = ClipGenShapes,
        content = content
    )
}

fun formatTimecode(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSec = safe / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val tenths = (safe % 1000L) / 100L
    return String.format("%02d:%02d.%d", mins, secs, tenths)
}

fun formatDurationShort(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSec = safe / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format("%d:%02d", mins, secs)
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "Unknown size"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format("%.1f MB", mb) else String.format("%.0f KB", bytes / 1024.0)
}
