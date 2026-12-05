package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Palette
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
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
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.GlassFill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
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
    onOpenSoundLibrary: () -> Unit,
    onDeleteRecent: (String) -> Unit,
    onDismissError: () -> Unit,
    onReportError: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCaptureFile by remember { mutableStateOf<File?>(null) }
    var launchIntoCaptions by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker for videos
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val openCaptions = launchIntoCaptions
        launchIntoCaptions = false
        if (uri != null) {
            if (openCaptions) onAutoCaptionVideoSelected(uri) else onVideoSelected(uri)
        }
    }

    // Zero-permission SAF Document Picker specifically supporting MP4, MOV, and WebM
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onVideoSelected(uri)
    }

    // Zero-permission System Camera Video Capture via FileProvider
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
            // Fallback to SAF document picker if Photo Picker is unavailable on this device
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
                                text = "Autonomous Shorts, Reels & TikTok Studio",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanGlow
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenSoundLibrary,
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianElevated,
                        border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.4f)),
                        modifier = Modifier.testTag("home_sound_library_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LibraryMusic,
                                contentDescription = "Open sound library",
                                tint = CyanGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "SFX Lab",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            // Error banner if video failed to load
            if (uiState.errorMessage != null) {
                item {
                    GlassCard(
                        fillColor = StudioCrimson.copy(alpha = 0.16f),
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
                                color = CyanGlow,
                                modifier = Modifier
                                    .clickable(onClick = onDismissError)
                                    .padding(8.dp)
                            )
                        }
                    }
                }
            }

            // Hero Studio Upload Card with light sky-blue studio visual art
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .border(1.dp, ClipGenBrushes.glassBorderGradient, RoundedCornerShape(24.dp))
                        .background(Color.White)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_sky_studio_hero_1796472318533),
                        contentDescription = "ClipGen AI Sky Blue Studio banner",
                        contentScale = ContentScale.Crop,
                        alpha = 0.90f,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xEEFFFFFF),
                                        Color(0xD8F0F9FF),
                                        Color(0x55E0F2FE)
                                    )
                                )
                            )
                    )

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
                                accentColor = CyanGlow,
                                icon = Icons.Rounded.AutoAwesome
                            )
                            StudioChipBadge(
                                text = "Auto Captions • 1080p",
                                accentColor = NeonViolet
                            )
                        }

                        Text(
                            text = "Turn Raw Clips Into\nViral Short-Form Edits",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )

                        Text(
                            text = "Upload your video for instant Auto Captions (Hindi, English, Hinglish), context-aware sound effects, ducked music, and cinematic color grading.",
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

            // Transparent AI Notice Banner
            item {
                AiFirebaseNoticeBanner(notice = aiStatusNotice)
            }

            // Format & Caption Language Quick Setup
            item {
                GlassCard {
                    StudioSectionHeader(
                        title = "Target Format & Caption Language",
                        subtitle = "Pre-configure output ratio and speech language before AI analysis"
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
                                    borderColor = Color(0x807DD3FC),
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
                            tint = CyanGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Caption Language (Hindi, English, Hinglish & Global):",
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
                                    borderColor = Color(0x807DD3FC),
                                    selectedBorderColor = NeonViolet
                                )
                            )
                        }
                    }
                }
            }

            // 8-Step Automated Studio Pipeline Overview
            item {
                GlassCard {
                    StudioSectionHeader(
                        title = "8-Step Autonomous Edit Pipeline",
                        subtitle = "Every step runs asynchronously with manual studio override"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    val steps = listOf(
                        Triple("01", "Upload", "MP4, MOV, WebM"),
                        Triple("02", "AI Analysis", "Scenes & Emotions"),
                        Triple("03", "Captions", "Word-by-Word"),
                        Triple("04", "Sound FX", "Context-Aware"),
                        Triple("05", "Music", "Speech Ducking"),
                        Triple("06", "Color Grade", "Cinematic LUT"),
                        Triple("07", "Timeline", "Trim, Split, Undo"),
                        Triple("08", "Export", "9:16 • 1080p")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(steps) { (num, title, desc) ->
                            Column(
                                modifier = Modifier
                                    .width(118.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ObsidianElevated)
                                    .border(1.dp, Color(0x807DD3FC), RoundedCornerShape(14.dp))
                                    .padding(11.dp)
                            ) {
                                Text(
                                    text = "STEP $num",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanGlow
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
                        title = "AI Sound Engine",
                        subtitle = "${com.example.audio.SoundCatalog.soundEffects.size} SFX + ${com.example.audio.SoundCatalog.musicTracks.size} BGM",
                        icon = Icons.Rounded.GraphicEq,
                        accent = NeonViolet,
                        onClick = onOpenSoundLibrary,
                        modifier = Modifier.weight(1f)
                    )
                    CapabilityTile(
                        title = "Auto Captions",
                        subtitle = "Hinglish + voice sync",
                        icon = Icons.Rounded.Subtitles,
                        accent = CyanGlow,
                        onClick = { safeLaunchPhotoPicker(true) },
                        modifier = Modifier.weight(1f)
                    )
                    CapabilityTile(
                        title = "Cinema Grade",
                        subtitle = "Before/After LUTs",
                        icon = Icons.Rounded.Palette,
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
                        fillColor = GlassFill.copy(alpha = 0.55f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(ElectricPurple.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MovieCreation,
                                    contentDescription = null,
                                    tint = NeonViolet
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
                                    text = "Upload an MP4, MOV, or WebM clip above to launch the AI editing timeline.",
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
            .background(Color(0xEEFFFFFF))
            .border(1.dp, Color(0x997DD3FC), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CyanGlow,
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
                .background(accent.copy(alpha = 0.18f)),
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
                    .border(1.dp, NeonViolet.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Open project",
                    tint = CyanGlow,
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
                    text = "${formatDurationShort(project.durationMs)} • ${project.aspectRatioLabel} • ${project.captionCount} captions • ${project.sfxCount} SFX",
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
