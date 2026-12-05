package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.SoundCatalog
import com.example.model.MusicTrackAsset
import com.example.model.SoundCategory
import com.example.model.SoundEffectAsset
import com.example.ui.components.GlassCard
import com.example.ui.components.StudioChipBadge
import com.example.ui.theme.ClipGenBrushes
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private enum class LibraryMode(val label: String) {
    SFX("Sound Effects (30)"),
    MUSIC("Music Stems (6)"),
    TRENDING("Trending Feed")
}

@Composable
fun SoundLibraryScreen(
    previewingSoundId: String?,
    hasActiveVideo: Boolean,
    selectedMusicTrackId: String?,
    onPreviewSfx: (SoundEffectAsset) -> Unit,
    onPreviewMusic: (MusicTrackAsset) -> Unit,
    onStopPreview: () -> Unit,
    onAddSfxToTimeline: (SoundEffectAsset) -> Unit,
    onSelectMusicForTimeline: (MusicTrackAsset) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var mode by remember { mutableStateOf(LibraryMode.SFX) }
    var selectedCategory by remember { mutableStateOf<SoundCategory?>(null) }

    val filteredSfx = remember(selectedCategory) {
        if (selectedCategory == null) SoundCatalog.soundEffects
        else SoundCatalog.soundEffects.filter { it.category == selectedCategory }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ClipGenBrushes.studioAmbientBackdrop),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("sound_library_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Original Sound & SFX Library",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "100% original synthesized royalty-free DSP audio",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioEmerald
                    )
                }
            }

            // Mode Tabs
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LibraryMode.entries) { item ->
                    val selected = mode == item
                    FilterChip(
                        selected = selected,
                        onClick = { mode = item },
                        label = { Text(item.label, style = MaterialTheme.typography.labelLarge) },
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
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (mode) {
                LibraryMode.SFX -> {
                    // Category filter bar
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            val allSelected = selectedCategory == null
                            FilterChip(
                                selected = allSelected,
                                onClick = { selectedCategory = null },
                                label = { Text("All Categories", style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanGlow,
                                    selectedLabelColor = Color.White,
                                    containerColor = ObsidianElevated,
                                    labelColor = TextPrimary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = allSelected,
                                    borderColor = Color(0x807DD3FC),
                                    selectedBorderColor = CyanGlow
                                )
                            )
                        }
                        items(SoundCategory.entries) { cat ->
                            val selected = selectedCategory == cat
                            val accent = Color(cat.accentHex)
                            FilterChip(
                                selected = selected,
                                onClick = { selectedCategory = if (selected) null else cat },
                                label = { Text(cat.displayName, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accent,
                                    selectedLabelColor = Color.White,
                                    containerColor = ObsidianElevated,
                                    labelColor = TextPrimary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = Color(0x807DD3FC),
                                    selectedBorderColor = accent
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredSfx, key = { it.id }) { sfx ->
                            val isPlaying = previewingSoundId == sfx.id
                            val accent = Color(sfx.category.accentHex)
                            GlassCard(
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { if (isPlaying) onStopPreview() else onPreviewSfx(sfx) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = if (isPlaying) 0.34f else 0.16f))
                                            .border(1.dp, accent.copy(alpha = 0.6f), CircleShape)
                                            .testTag("preview_${sfx.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                            contentDescription = if (isPlaying) "Stop preview" else "Preview ${sfx.name}",
                                            tint = accent
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = sfx.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TextPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "${sfx.durationMs}ms",
                                                fontFamily = JetBrainsMonoFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CyanGlow
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = sfx.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StudioChipBadge(text = sfx.category.displayName, accentColor = accent)
                                            StudioChipBadge(
                                                text = "Verified Original",
                                                accentColor = StudioEmerald,
                                                icon = Icons.Rounded.VerifiedUser
                                            )
                                        }
                                    }

                                    if (hasActiveVideo) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            onClick = {
                                                onAddSfxToTimeline(sfx)
                                                onBack()
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            color = ElectricPurple,
                                            border = BorderStroke(1.dp, ElectricPurple)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "Add to timeline",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "Add",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }

                LibraryMode.MUSIC -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(SoundCatalog.musicTracks, key = { it.id }) { track ->
                            val isPlaying = previewingSoundId == track.id
                            val isSelected = selectedMusicTrackId == track.id
                            val accent = Color(track.mood.accentHex)
                            GlassCard(
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { if (isPlaying) onStopPreview() else onPreviewMusic(track) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.2f))
                                            .border(1.dp, accent, CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.MusicNote,
                                            contentDescription = "Preview ${track.title}",
                                            tint = accent
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "${track.mood.label} • ${track.bpm} BPM • ${track.keySignature}",
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanGlow
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = track.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                    if (hasActiveVideo) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            onClick = {
                                                onSelectMusicForTimeline(track)
                                                onBack()
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSelected) StudioEmerald else ElectricPurple,
                                            border = BorderStroke(1.dp, if (isSelected) StudioEmerald else ElectricPurple)
                                        ) {
                                            Text(
                                                text = if (isSelected) "Active" else "Use",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                LibraryMode.TRENDING -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        GlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.TrendingUp,
                                    contentDescription = null,
                                    tint = StudioAmber,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Live Trending Sounds Integration",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "ClipGen AI Pro never displays fabricated trending rankings or unverified copyrighted tracks. Live viral trend charts require connecting an authorized external catalog API (such as TikTok Commercial Music Library, YouTube Audio Library, or Epidemic Sound API).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            StudioChipBadge(
                                text = "All 36 built-in sounds are 100% original synthesized audio",
                                accentColor = StudioEmerald,
                                icon = Icons.Rounded.GraphicEq
                            )
                        }
                    }
                }
            }
        }
    }
}
