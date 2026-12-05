package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.theme.GlassFill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private enum class LibraryMode {
    SFX,
    SFX_PAD,
    MUSIC,
    TRENDING;

    fun label(): String = when (this) {
        SFX -> "All SFX (${SoundCatalog.soundEffects.size})"
        SFX_PAD -> "Live SFX Pad"
        MUSIC -> "Music Stems (${SoundCatalog.musicTracks.size})"
        TRENDING -> "Trending Feed"
    }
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
    var realPackOnly by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val totalSounds = SoundCatalog.soundEffects.size + SoundCatalog.musicTracks.size
    val realSfxCount = remember { SoundCatalog.soundEffects.count { it.isRealAudio } }

    val filteredSfx = remember(selectedCategory, realPackOnly, searchQuery) {
        val q = searchQuery.trim().lowercase()
        SoundCatalog.soundEffects.filter { sfx ->
            val matchesReal = !realPackOnly || sfx.isRealAudio
            val matchesCat = selectedCategory == null || sfx.category == selectedCategory
            val matchesQuery = q.isEmpty() ||
                sfx.name.lowercase().contains(q) ||
                sfx.moodTag.lowercase().contains(q) ||
                sfx.category.displayName.lowercase().contains(q) ||
                sfx.description.lowercase().contains(q) ||
                sfx.situationTags.any { it.lowercase().contains(q) }
            matchesReal && matchesCat && matchesQuery
        }
    }

    val filteredMusic = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) SoundCatalog.musicTracks
        else SoundCatalog.musicTracks.filter { track ->
            track.title.lowercase().contains(q) ||
                track.mood.label.lowercase().contains(q) ||
                track.description.lowercase().contains(q)
        }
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
                .widthIn(max = 760.dp)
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
                        text = "Studio Sound & SFX Library",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "$realSfxCount real studio SFX + ${SoundCatalog.musicTracks.size} BGM & synth tools ($totalSounds total)",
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
                        label = { Text(item.label(), style = MaterialTheme.typography.labelLarge) },
                        modifier = Modifier.testTag("library_mode_${item.name.lowercase()}"),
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

            // Search Bar (shown for SFX, SFX Pad, and Music Stems)
            if (mode != LibraryMode.TRENDING) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = if (mode == LibraryMode.MUSIC) {
                                "Search ${SoundCatalog.musicTracks.size} music tracks (podcast, comedy, 808, vlog...)"
                            } else {
                                "Search ${SoundCatalog.soundEffects.size} sounds (whoosh, money, shock, typing, punch...)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = ElectricPurple)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = TextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = GlassFill,
                        unfocusedContainerColor = GlassFill,
                        focusedBorderColor = ElectricPurple,
                        unfocusedBorderColor = Color(0x997DD3FC),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("sound_library_search_input")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Category Filter Bar (shared between SFX List and Live SFX Pad)
            if (mode == LibraryMode.SFX || mode == LibraryMode.SFX_PAD) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = realPackOnly,
                            onClick = { realPackOnly = !realPackOnly },
                            label = {
                                Text(
                                    "Creator Pack ($realSfxCount)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            modifier = Modifier.testTag("filter_creator_pack"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioEmerald,
                                selectedLabelColor = Color.White,
                                containerColor = ObsidianElevated,
                                labelColor = TextPrimary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = realPackOnly,
                                borderColor = StudioEmerald.copy(alpha = 0.55f),
                                selectedBorderColor = StudioEmerald
                            )
                        )
                    }
                    item {
                        val allSelected = selectedCategory == null
                        FilterChip(
                            selected = allSelected,
                            onClick = { selectedCategory = null },
                            label = {
                                Text(
                                    "All (${SoundCatalog.soundEffects.size})",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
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
                        val count = remember(cat, realPackOnly) {
                            SoundCatalog.soundEffects.count { it.category == cat && (!realPackOnly || it.isRealAudio) }
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCategory = if (selected) null else cat },
                            label = {
                                Text(
                                    "${cat.displayName} ($count)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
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
                Spacer(modifier = Modifier.height(8.dp))
            }

            when (mode) {
                LibraryMode.SFX -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filteredSfx.isEmpty()) {
                            item {
                                GlassCard {
                                    Text(
                                        text = "No sound effects match \"$searchQuery\". Try searching for whoosh, money, shock, punch, typing, bell, or clear the search.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        } else {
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
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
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
                                                    text = if (sfx.isRealAudio) "Real • ${sfx.moodTag}" else sfx.moodTag,
                                                    accentColor = if (sfx.isRealAudio) StudioEmerald else CyanGlow,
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
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }

                LibraryMode.SFX_PAD -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = "Tap any pad to audition live. Tap + to stamp onto your video playhead.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                        items(filteredSfx, key = { "pad_${it.id}" }) { sfx ->
                            val isPlaying = previewingSoundId == sfx.id
                            val accent = Color(sfx.category.accentHex)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isPlaying) accent.copy(alpha = 0.22f) else GlassFill)
                                    .border(
                                        width = if (isPlaying) 2.dp else 1.dp,
                                        color = if (isPlaying) accent else Color(0x997DD3FC),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clickable {
                                        if (isPlaying) onStopPreview() else onPreviewSfx(sfx)
                                    }
                                    .padding(12.dp)
                                    .testTag("sfx_pad_${sfx.id}"),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.20f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                            contentDescription = "Play ${sfx.name}",
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (hasActiveVideo) {
                                        Surface(
                                            onClick = { onAddSfxToTimeline(sfx) },
                                            shape = RoundedCornerShape(8.dp),
                                            color = ElectricPurple
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Add ${sfx.name} to timeline",
                                                tint = Color.White,
                                                modifier = Modifier
                                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                                    .size(16.dp)
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "${sfx.durationMs}ms",
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                Text(
                                    text = sfx.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                StudioChipBadge(
                                    text = sfx.moodTag,
                                    accentColor = accent
                                )
                            }
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }

                LibraryMode.MUSIC -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredMusic, key = { it.id }) { track ->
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
                        item { Spacer(modifier = Modifier.height(16.dp)) }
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
                                text = "$totalSounds built-in sounds ($realSfxCount real studio SFX + BGM & synth)",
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
