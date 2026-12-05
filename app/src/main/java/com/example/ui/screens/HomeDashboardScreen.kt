package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.audio.SoundCatalog
import com.example.model.CaptionLanguage
import com.example.model.ExportPlatformPreset
import com.example.model.RecentProjectRecord
import com.example.ui.components.AiFirebaseNoticeBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StudioChipBadge
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.ClipGenBrushes
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassFill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.formatDurationShort
import com.example.viewmodel.ClipGenUiState
import java.io.File

@Composable
fun HomeDashboardScreen(
    uiState: ClipGenUiState,
    aiStatusNotice: String,
    onVideoSelected: (Uri) -> Unit,
    onAutoCaptionVideoSelected: (Uri) -> Unit,
    onLanguageSelected: (CaptionLanguage) -> Unit,
    onPlatformPresetSelected: (ExportPlatformPreset) -> Unit,
    onDeleteRecent: (String) -> Unit,
    onDismissError: () -> Unit,
    onReportError: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCaptureFile by remember { mutableStateOf<File?>(null) }
    var launchIntoCaptions by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val openCaptions = launchIntoCaptions
        launchIntoCaptions = false
        if (uri != null) {
            if (openCaptions) onAutoCaptionVideoSelected(uri) else onVideoSelected(uri)
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onVideoSelected(uri)
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        val uri = pendingCaptureUri
        val file = pendingCaptureFile
        pendingCaptureUri = null
        pendingCaptureFile = null
        if (success && uri != null && (file == null || (file.exists() && file.length() > 0L))) {
            onVideoSelected(uri)
        } else {
            file?.delete()
        }
    }

    val safeLaunchPhotoPicker: (Boolean) -> Unit = { openCaptions ->
        launchIntoCaptions = openCaptions
        try {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
            )
        } catch (_: Exception) {
            launchIntoCaptions = false
            try {
                filePickerLauncher.launch(arrayOf("video/mp4", "video/quicktime", "video/webm", "video/*"))
            } catch (_: Exception) {
                onReportError("No video picker app is available on this device.")
            }
        }
    }

    val safeLaunchFilePicker: () -> Unit = {
        try {
            filePickerLauncher.launch(
                arrayOf("video/mp4", "video/quicktime", "video/webm", "video/*")
            )
        } catch (_: Exception) {
            onReportError("No file browser app is available to pick videos.")
        }
    }

    val safeLaunchCamera: () -> Unit = {
        try {
            val captureDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val videoFile = File(captureDir, "capture_${System.currentTimeMillis()}.mp4")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                videoFile
            )
            pendingCaptureFile = videoFile
            pendingCaptureUri = uri
            cameraCaptureLauncher.launch(uri)
        } catch (_: Exception) {
            pendingCaptureFile = null
            pendingCaptureUri = null
            onReportError("Camera video recorder is unavailable on this device. Use Upload Video instead.")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ClipGenBrushes.studioAmbientBackdrop),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Brand Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(ClipGenBrushes.primaryGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MovieCreation,
                                contentDescription = "ClipGen AI Pro logo",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "CLIPGEN AI PRO",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Red Studio • Shorts, Reels & TikTok",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricPurple
                            )
                        }
                    }

                    StudioChipBadge(
                        text = "AI CAPTIONS",
                        accentColor = ElectricPurple,
                        icon = Icons.Rounded.Subtitles
                    )
                }
            }

            // Error banner if video failed to load
            if (uiState.errorMessage != null) {
                item {
                    GlassCard(
                        fillColor = StudioCrimson.copy(alpha = 0.10f),
                        borderBrush = Brush.horizontalGradient(listOf(StudioCrimson, NeonMagenta))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Dismiss",
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricPurple,
                                modifier = Modifier
                                    .clickable(onClick = onDismissError)
                                    .padding(8.dp)
                            )
                        }
                    }
                }
            }

            // Hero Studio Upload Card — Crisp Red & White Architectural Canvas
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .border(1.2.dp, ClipGenBrushes.glassBorderGradient, RoundedCornerShape(24.dp))
                        .background(Color.White)
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        // Soft rose ambient glow in top-right corner
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0x28DC2626),
                                    Color(0x12EF4444),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.92f, size.height * 0.12f),
                                radius = size.width * 0.65f
                            ),
                            center = Offset(size.width * 0.92f, size.height * 0.12f),
                            radius = size.width * 0.65f
                        )
                        // Subtle geometric studio rings
                        drawCircle(
                            color = Color(0x18DC2626),
                            radius = size.width * 0.34f,
                            center = Offset(size.width * 0.94f, size.height * 0.16f),
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                        drawCircle(
                            color = Color(0x14EF4444),
                            radius = size.width * 0.48f,
                            center = Offset(size.width * 0.94f, size.height * 0.16f),
                            style = Stroke(width = 1.dp.toPx())
                        )
                        // Subtle red accent bar on left edge
                        drawRect(
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFFDC2626), Color(0xFFEF4444), Color(0x44FCA5A5))
                            ),
                            topLeft = Offset(0f, 20.dp.toPx()),
                            size = androidx.compose.ui.geometry.Size(4.dp.toPx(), size.height * 0.42f)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StudioChipBadge(
                                text = "MP4 • MOV • WebM",
                                accentColor = ElectricPurple,
                                icon = Icons.Rounded.AutoAwesome
                            )
                            StudioChipBadge(
                                text = "Hi • Mr • En • Hinglish",
                                accentColor = NeonViolet
                            )
                        }

                        Text(
                            text = "Advanced AI Captions &\nViral Short-Form Studio",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )

                        Text(
                            text = "Real AI speech recognition for Hindi, Marathi, English & Hinglish with auto English translation, 19 creator fonts, 13 presets, animations, and MP4 / SRT / VTT export.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GradientActionButton(
                                text = "Upload Video",
                                icon = Icons.Rounded.UploadFile,
                                onClick = { safeLaunchPhotoPicker(false) },
                                modifier = Modifier.weight(1f),
                                testTag = "upload_gallery_button"
                            )
                            GradientActionButton(
                                text = "Auto Captions",
                                icon = Icons.Rounded.Subtitles,
                                onClick = { safeLaunchPhotoPicker(true) },
                                modifier = Modifier.weight(1f),
                                testTag = "home_auto_caption_button"
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SecondaryGlassAction(
                                text = "Files (MOV/WebM)",
                                icon = Icons.Rounded.FolderOpen,
                                onClick = safeLaunchFilePicker,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("upload_files_button")
                            )
                            SecondaryGlassAction(
                                text = "Record Clip",
                                icon = Icons.Rounded.Videocam,
                                onClick = safeLaunchCamera,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("record_video_button")
                            )
                        }
                    }
                }
            }

            // Transparent Studio Notice Banner
            item {
                AiFirebaseNoticeBanner(notice = aiStatusNotice)
            }

            // Format & Caption Language Quick Setup
            item {
                GlassCard {
                    StudioSectionHeader(
                        title = "Target Format & Spoken Audio Hint",
                        subtitle = "Auto-detects Hindi, Marathi, English & Hinglish and translates to English by default"
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ExportPlatformPreset.entries) { preset ->
                            val selected = uiState.exportConfig.platformPreset == preset
                            FilterChip(
                                selected = selected,
                                onClick = { onPlatformPresetSelected(preset) },
                                label = {
                                    Text(
                                        text = "${preset.label} (${preset.aspectRatio.label.substringBefore(' ')})",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricPurple,
                                    selectedLabelColor = Color.White,
                                    containerColor = ObsidianElevated,
                                    labelColor = TextPrimary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = GlassBorder,
                                    selectedBorderColor = ElectricPurple
                                ),
                                modifier = Modifier.testTag("preset_${preset.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = ElectricPurple,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Spoken Audio Language Hint (Output defaults to English):",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CaptionLanguage.entries) { lang ->
                            val selected = uiState.selectedLanguage == lang
                            FilterChip(
                                selected = selected,
                                onClick = { onLanguageSelected(lang) },
                                label = {
                                    Text(
                                        text = lang.displayName,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonViolet,
                                    selectedLabelColor = Color.White,
                                    containerColor = ObsidianElevated,
                                    labelColor = TextPrimary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = GlassBorder,
                                    selectedBorderColor = NeonViolet
                                )
                            )
                        }
                    }
                }
            }

            // 7-Step Automated Studio Pipeline Overview
            item {
                GlassCard {
                    StudioSectionHeader(
                        title = "7-Step Smart Edit Pipeline",
                        subtitle = "Every step runs asynchronously with full manual studio control"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    val steps = listOf(
                        Triple("01", "Upload", "MP4, MOV, WebM"),
                        Triple("02", "Decode Audio", "16kHz Speech"),
                        Triple("03", "AI Transcript", "Hi/Mr/En Sync"),
                        Triple("04", "Auto English", "5 Caption Modes"),
                        Triple("05", "Smart Style", "19 Fonts • 13 FX"),
                        Triple("06", "Pro Edit", "Words & Timing"),
                        Triple("07", "Export", "MP4 • SRT • VTT")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(steps) { (num, title, desc) ->
                            Column(
                                modifier = Modifier
                                    .width(118.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ObsidianElevated)
                                    .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                                    .padding(11.dp)
                            ) {
                                Text(
                                    text = "STEP $num",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricPurple
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Core Studio Capabilities Highlights
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CapabilityTile(
                        title = "AI Captions",
                        subtitle = "19 fonts & 13 styles",
                        icon = Icons.Rounded.Subtitles,
                        accent = ElectricPurple,
                        onClick = { safeLaunchPhotoPicker(true) },
                        modifier = Modifier.weight(1f)
                    )
                    CapabilityTile(
                        title = "Adaptive Music",
                        subtitle = "${SoundCatalog.musicTracks.size} ducked tracks",
                        icon = Icons.Rounded.MusicNote,
                        accent = NeonViolet,
                        onClick = { safeLaunchPhotoPicker(false) },
                        modifier = Modifier.weight(1f)
                    )
                    CapabilityTile(
                        title = "Soft Filter",
                        subtitle = "Smooth dreamy glow",
                        icon = Icons.Rounded.BlurOn,
                        accent = StudioEmerald,
                        onClick = { safeLaunchPhotoPicker(false) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Recent Projects Section
            item {
                StudioSectionHeader(
                    title = "Recent Studio Projects",
                    subtitle = if (uiState.recentProjects.isEmpty()) {
                        "Your edited videos will appear here for quick reopening"
                    } else {
                        "${uiState.recentProjects.size} saved local project(s)"
                    }
                )
            }

            if (uiState.recentProjects.isEmpty()) {
                item {
                    GlassCard(
                        fillColor = GlassFill.copy(alpha = 0.85f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(ElectricPurple.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MovieCreation,
                                    contentDescription = null,
                                    tint = ElectricPurple
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "No projects yet",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Upload an MP4, MOV, or WebM clip above to launch the editing timeline.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            } else {
                items(uiState.recentProjects, key = { it.id }) { project ->
                    RecentProjectCard(
                        project = project,
                        onOpen = { onVideoSelected(Uri.parse(project.uriString)) },
                        onDelete = { onDeleteRecent(project.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SecondaryGlassAction(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(Color.White)
            .border(1.dp, GlassBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ElectricPurple,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CapabilityTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.clickable(onClick = onClick),
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RecentProjectCard(
    project: RecentProjectRecord,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ClipGenBrushes.subtleAccentGradient)
                    .border(1.dp, GlassBorder, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Open project",
                    tint = ElectricPurple,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${formatDurationShort(project.durationMs)} • ${project.aspectRatioLabel} • ${project.captionCount} captions",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete recent project",
                    tint = TextSecondary
                )
            }
        }
    }
}
