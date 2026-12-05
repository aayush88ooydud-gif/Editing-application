package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ClipGenRedWhiteColorScheme = lightColorScheme(
    primary = ElectricPurple,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF2F2),
    onPrimaryContainer = Color(0xFF7F1D1D),
    secondary = NeonViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEE2E2),
    onSecondaryContainer = Color(0xFF991B1B),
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
        colors = listOf(Color(0xFFEF4444), Color(0xFFDC2626), Color(0xFFB91C1C))
    )

    val subtleAccentGradient = Brush.horizontalGradient(
        colors = listOf(
            Color(0xFFFEE2E2).copy(alpha = 0.80f),
            Color(0xFFFEF2F2).copy(alpha = 0.92f),
            Color(0xFFFFFFFF).copy(alpha = 0.95f)
        )
    )

    val glassBorderGradient = Brush.linearGradient(
        colors = listOf(
            Color(0xFFFCA5A5).copy(alpha = 0.80f),
            Color(0xFFFECACA).copy(alpha = 0.65f),
            Color(0xFFFEE2E2).copy(alpha = 0.85f)
        )
    )

    val studioAmbientBackdrop = Brush.verticalGradient(
        colors = listOf(
            Color(0xFFFFF5F5),
            Color(0xFFFFFFFF),
            Color(0xFFFAFAFB)
        )
    )
}

@Composable
fun ClipGenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ClipGenRedWhiteColorScheme,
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
