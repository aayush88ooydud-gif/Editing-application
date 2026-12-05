package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ClipGenSkyLightColorScheme = lightColorScheme(
    primary = ElectricPurple,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = NeonViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFBAE6FD),
    onSecondaryContainer = Color(0xFF082F49),
    tertiary = NeonMagenta,
    onTertiary = Color.White,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    outlineVariant = SubtleHairline,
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
        colors = listOf(Color(0xFF38BDF8), Color(0xFF0EA5E9), Color(0xFF0284C7), Color(0xFF2563EB))
    )

    val subtleAccentGradient = Brush.horizontalGradient(
        colors = listOf(
            Color(0xFFBAE6FD).copy(alpha = 0.72f),
            Color(0xFFE0F2FE).copy(alpha = 0.85f),
            Color(0xFFCFFAFE).copy(alpha = 0.75f)
        )
    )

    val glassBorderGradient = Brush.linearGradient(
        colors = listOf(
            Color(0xFF7DD3FC).copy(alpha = 0.85f),
            Color(0xFF38BDF8).copy(alpha = 0.55f),
            Color(0xFFBAE6FD).copy(alpha = 0.75f)
        )
    )

    val studioAmbientBackdrop = Brush.verticalGradient(
        colors = listOf(
            Color(0xFFD9F0FF),
            Color(0xFFEEF8FF),
            Color(0xFFF7FCFF)
        )
    )
}

@Composable
fun ClipGenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ClipGenSkyLightColorScheme,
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
