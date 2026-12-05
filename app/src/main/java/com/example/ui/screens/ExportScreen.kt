package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AspectRatioPreset
import com.example.model.CaptionMode
import com.example.model.ExportConfig
import com.example.model.ExportPlatformPreset
import com.example.model.ExportQuality
import com.example.model.ExportResolution
import com.example.model.ExportState
import com.example.model.SubtitleFileFormat
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StudioChipBadge
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.ClipGenBrushes
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.formatDurationShort
import com.example.ui.theme.formatFileSize
import com.example.viewmodel.ClipGenUiState

@Composable
fun ExportScreen(
    uiState: ClipGenUiState,
    exportState: ExportState,
    onSelectPlatformPreset: (ExportPlatformPreset) -> Unit,
    onUpdateConfig: ((ExportConfig) -> ExportConfig) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onExportSubtitles: (SubtitleFileFormat) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val config = uiState.exportConfig
    val isExporting = exportState is ExportState.Running

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ClipGenBrushes.studioAmbientBackdrop),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("export_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Studio",
                            tint = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Export Final Video",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Step 7 • Hardware Media3 Transformer Render",
                            style = MaterialTheme.typography.bodySmall,
                            color = CyanGlow
                        )
                    }
                }
            }

            // Export Progress / Completion / Error Status Card
            when (exportState) {
                is ExportState.Running -> {
                    item {
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = exportState.stage,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "${(exportState.progressFraction * 100).toInt()}%",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CyanGlow
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { exportState.progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = CyanGlow,
                                trackColor = ObsidianElevated
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            TextButton(
                                onClick = onCancelExport,
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Cancel Export", color = StudioCrimson)
                            }
                        }
                    }
                }

                is ExportState.Completed -> {
                    item {
                        GlassCard(
                            fillColor = StudioEmerald.copy(alpha = 0.14f),
                            borderBrush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                                listOf(StudioEmerald, CyanGlow)
                            )
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(StudioEmerald.copy(alpha = 0.24f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Export succeeded",
                                        tint = StudioEmerald,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Export Complete!",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Saved to ${exportState.galleryDisplayPath}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StudioChipBadge(
                                    text = formatFileSize(exportState.fileSizeBytes),
                                    accentColor = CyanGlow
                                )
                                StudioChipBadge(
                                    text = formatDurationShort(exportState.durationMs),
                                    accentColor = NeonViolet
                                )
                                StudioChipBadge(
                                    text = config.resolution.label,
                                    accentColor = StudioEmerald
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            GradientActionButton(
                                text = "Share to Shorts / Reels / TikTok",
                                icon = Icons.Rounded.Share,
                                onClick = {
                                    try {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "video/mp4"
                                            putExtra(Intent.EXTRA_STREAM, exportState.shareUri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(shareIntent, "Share ClipGen AI Pro Video")
                                        )
                                    } catch (_: Exception) {
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "share_exported_video_button"
                            )
                        }
                    }
                }

                is ExportState.Error -> {
                    item {
                        GlassCard(
                            fillColor = StudioCrimson.copy(alpha = 0.16f)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = "Export error",
                                    tint = StudioCrimson
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = exportState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }

                ExportState.Idle -> Unit
            }

            // Platform Quick Presets
            item {
                GlassCard {
                    StudioSectionHeader(
                        title = "Platform Presets",
                        subtitle = "One-tap optimal dimensions for YouTube Shorts, Instagram Reels & TikTok"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ExportPlatformPreset.entries) { preset ->
                            val selected = config.platformPreset == preset
                            FilterChip(
                                selected = selected,
                                enabled = !isExporting,
                                onClick = { onSelectPlatformPreset(preset) },
                                label = { Text(preset.label, style = MaterialTheme.typography.labelLarge) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricPurple,
                                    selectedLabelColor = Color.White,
                                    containerColor = ObsidianElevated,
                                    labelColor = TextPrimary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = !isExporting,
                                    selected = selected,
                                    borderColor = GlassBorder,
                                    selectedBorderColor = ElectricPurple
                                )
                            )
                        }
                    }
                }
            }

            // Aspect Ratio, Resolution & Quality
            item {
                GlassCard {
                    StudioSectionHeader(
                        title = "Format, Resolution & Bitrate",
                        subtitle = "Choose vertical 9:16, widescreen 16:9, or square 1:1"
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AspectRatioPreset.entries.forEach { ratio ->
                            val selected = config.aspectRatio == ratio
                            FilterChip(
                                selected = selected,
                                enabled = !isExporting,
                                onClick = { onUpdateConfig { it.copy(aspectRatio = ratio) } },
                                label = { Text(ratio.label.substringBefore(' '), style = MaterialTheme.typography.labelLarge) },
                                modifier = Modifier.weight(1f),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricBlue,
                                    selectedLabelColor = Color.White,
                                    containerColor = ObsidianElevated,
                                    labelColor = TextPrimary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = !isExporting,
                                    selected = selected,
                                    borderColor = GlassBorder,
                                    selectedBorderColor = ElectricBlue
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Resolution", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExportResolution.entries.forEach { res ->
                            val selected = config.resolution == res
                            FilterChip(
                                selected = selected,
                                enabled = !isExporting,
                                onClick = { onUpdateConfig { it.copy(resolution = res) } },
                                label = { Text(res.label.substringBefore(' '), style = MaterialTheme.typography.labelLarge) },
                                modifier = Modifier.weight(1f),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanGlow,
                                    selectedLabelColor = Color.White,
                                    containerColor = ObsidianElevated,
                                    labelColor = TextPrimary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = !isExporting,
                                    selected = selected,
                                    borderColor = GlassBorder,
                                    selectedBorderColor = CyanGlow
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Video Quality", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ExportQuality.entries) { qual ->
                            val selected = config.quality == qual
                            FilterChip(
                                selected = selected,
                                enabled = !isExporting,
                                onClick = { onUpdateConfig { it.copy(quality = qual) } },
                                label = { Text(qual.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonViolet,
                                    selectedLabelColor = Color.White,
                                    containerColor = ObsidianElevated,
                                    labelColor = TextPrimary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = !isExporting,
                                    selected = selected,
                                    borderColor = GlassBorder,
                                    selectedBorderColor = NeonViolet
                                )
                            )
                        }
                    }
                }
            }

            // Render Layers Summary & Toggles
            item {
                GlassCard {
                    val filterLabel = if (uiState.editor.softFilter.enabled && uiState.editor.softFilter.intensity > 0.01f) {
                        "Soft Filter: ${(uiState.editor.softFilter.intensity * 100).toInt()}%"
                    } else {
                        "Soft Filter: Off"
                    }
                    StudioSectionHeader(
                        title = "Render Composition Layers",
                        subtitle = "${uiState.editor.clips.size} clip(s) • ${uiState.editor.captions.size} captions • $filterLabel"
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Burn Styled Captions", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("Renders word-highlighted captions directly into MP4 frames", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = config.burnCaptions,
                            enabled = !isExporting,
                            onCheckedChange = { checked -> onUpdateConfig { it.copy(burnCaptions = checked) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = NeonViolet)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mix Adaptive Background Music", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("Renders dialogue-ducked background music track into your MP4", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = config.includeAudioMix,
                            enabled = !isExporting,
                            onCheckedChange = { checked -> onUpdateConfig { it.copy(includeAudioMix = checked) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = CyanGlow)
                        )
                    }
                }
            }

            // Subtitle Track Language & SRT / WebVTT Export Card
            item {
                GlassCard {
                    StudioSectionHeader(
                        title = "Subtitle Track & File Export (.SRT / .VTT)",
                        subtitle = "Choose caption language for MP4 burn-in and downloadable subtitle files"
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CaptionMode.entries) { mode ->
                            val selected = config.exportCaptionMode == mode
                            FilterChip(
                                selected = selected,
                                enabled = !isExporting,
                                onClick = { onUpdateConfig { it.copy(exportCaptionMode = mode) } },
                                label = {
                                    Text(mode.shortLabel, style = MaterialTheme.typography.labelMedium)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricPurple,
                                    selectedLabelColor = Color.White,
                                    containerColor = ObsidianElevated,
                                    labelColor = TextPrimary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = !isExporting,
                                    selected = selected,
                                    borderColor = GlassBorder,
                                    selectedBorderColor = ElectricPurple
                                ),
                                modifier = Modifier.testTag("export_caption_mode_${mode.fileTag}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val hasCaptions = uiState.editor.captions.isNotEmpty()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onExportSubtitles(SubtitleFileFormat.SRT) },
                            enabled = hasCaptions && !isExporting,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_srt_button"),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = ElectricPurple
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Subtitles,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export .SRT", style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = { onExportSubtitles(SubtitleFileFormat.VTT) },
                            enabled = hasCaptions && !isExporting,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_vtt_button"),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = NeonViolet
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export .VTT", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    uiState.subtitleExportError?.let { err ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioCrimson
                        )
                    }

                    uiState.subtitleExportArtifact?.let { artifact ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(StudioEmerald.copy(alpha = 0.12f))
                                .border(1.dp, StudioEmerald.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Subtitle file exported",
                                tint = StudioEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${artifact.format.label} • ${artifact.mode.shortLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Saved to ${artifact.displayPath}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            TextButton(
                                onClick = {
                                    try {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = artifact.format.mimeType
                                            putExtra(Intent.EXTRA_STREAM, artifact.shareUri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(shareIntent, "Share ${artifact.fileName}")
                                        )
                                    } catch (_: Exception) {
                                    }
                                },
                                modifier = Modifier.testTag("share_subtitle_file_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share subtitle file",
                                    tint = ElectricPurple,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Share", color = ElectricPurple)
                            }
                        }
                    }
                }
            }

            // Export Action Button
            item {
                GradientActionButton(
                    text = if (isExporting) "Exporting Video..." else "Export ${config.resolution.label} MP4",
                    icon = Icons.Rounded.FileUpload,
                    enabled = !isExporting && uiState.videoMetadata != null,
                    onClick = onStartExport,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "start_export_button"
                )
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
