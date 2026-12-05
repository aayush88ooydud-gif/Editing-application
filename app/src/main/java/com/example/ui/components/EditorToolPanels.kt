package com.example.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.ShortText
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.example.audio.SoundCatalog
import com.example.model.CaptionAnimation
import com.example.model.CaptionFontOption
import com.example.model.CaptionLanguage
import com.example.model.CaptionPosition
import com.example.model.CaptionSegment
import com.example.model.CaptionStyle
import com.example.model.MusicTrackAsset
import com.example.model.SoftFilterSettings
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.formatTimecode
import com.example.viewmodel.ClipGenUiState

@Composable
fun AiInsightsPanel(
    uiState: ClipGenUiState,
    onSeekToMs: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val plan = uiState.aiEditPlan ?: return
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassCard {
            StudioSectionHeader(
                title = "Smart Video & Scene Summary",
                subtitle = "Language: ${plan.detectedLanguage} • Dominant Mood: ${plan.overallMood.label}"
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = plan.summary,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        plan.scenes.forEachIndexed { idx, scene ->
            val accent = Color(scene.emotion.accentHex)
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSeekToMs(scene.startMs) },
                cornerRadius = 14.dp,
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "SCENE ${idx + 1}",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanGlow
                        )
                        StudioChipBadge(text = scene.emotion.label, accentColor = accent)
                        if (scene.isBestMoment) {
                            StudioChipBadge(
                                text = "Best Moment",
                                accentColor = StudioAmber,
                                icon = Icons.Rounded.Star
                            )
                        }
                    }
                    Text(
                        text = "${formatTimecode(scene.startMs)}–${formatTimecode(scene.endMs)}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = scene.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
            }
        }
    }
}

@Composable
fun MusicAndMixPanel(
    uiState: ClipGenUiState,
    onSelectTrack: (String?) -> Unit,
    onPreviewMusic: (MusicTrackAsset) -> Unit,
    onStopPreview: () -> Unit,
    onAutoDuckingChange: (Boolean) -> Unit,
    onDuckingStrengthChange: (Float) -> Unit,
    onDialogueVolumeChange: (Float) -> Unit,
    onMusicMasterChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val music = uiState.editor.musicPlacement
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassCard {
            StudioSectionHeader(
                title = "Studio Audio Mixer & Speech Ducking",
                subtitle = "Automatically lowers music when dialogue is detected"
            )
            Spacer(modifier = Modifier.height(8.dp))
            LabeledSlider(
                label = "Original Dialogue (${(uiState.editor.dialogueVolume * 100).toInt()}%)",
                value = uiState.editor.dialogueVolume,
                range = 0f..1f,
                onValueChange = onDialogueVolumeChange
            )
            LabeledSlider(
                label = "Background Music (${(uiState.editor.musicMasterVolume * 100).toInt()}%)",
                value = uiState.editor.musicMasterVolume,
                range = 0f..1f,
                onValueChange = onMusicMasterChange
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Smart Dialogue Auto-Ducking", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("Dips music during speech and swells on highlights", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Switch(
                    checked = music.autoDucking,
                    onCheckedChange = onAutoDuckingChange,
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = StudioEmerald)
                )
            }
            if (music.autoDucking) {
                LabeledSlider(
                    label = "Ducking Strength (${(music.duckingStrength * 100).toInt()}%)",
                    value = music.duckingStrength,
                    range = 0.2f..1f,
                    onValueChange = onDuckingStrengthChange
                )
            }
        }

        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Adaptive Background Music", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                TextButton(onClick = { onSelectTrack(null) }) {
                    Icon(Icons.Rounded.MusicOff, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Mute BGM", color = TextSecondary)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SoundCatalog.musicTracks.forEach { track ->
                    val selected = music.trackId == track.id
                    val previewing = uiState.previewingSoundId == track.id
                    val accent = Color(track.mood.accentHex)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) accent.copy(alpha = 0.14f) else ObsidianElevated)
                            .border(
                                1.dp,
                                if (selected) accent else GlassBorder,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectTrack(track.id) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { if (previewing) onStopPreview() else onPreviewMusic(track) },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.18f))
                        ) {
                            Icon(
                                imageVector = if (previewing) Icons.Rounded.Stop else Icons.Rounded.MusicNote,
                                contentDescription = "Preview ${track.title}",
                                tint = accent
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                "${track.mood.label} • ${track.bpm} BPM • ${if (track.isRealAudio) "Real Studio Audio" else "Synthesized Royalty-Free"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (track.isRealAudio) StudioEmerald else TextSecondary
                            )
                        }
                        if (selected) {
                            StudioChipBadge(text = "Active", accentColor = StudioEmerald)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SoftFilterEditorPanel(
    softFilter: SoftFilterSettings,
    showBeforeFilter: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onToggleBeforeAfter: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        StudioSectionHeader(
            title = "Soft Filter",
            subtitle = "Gentle dreamy softness & smooth highlight glow",
            trailing = {
                Surface(
                    onClick = onToggleBeforeAfter,
                    shape = RoundedCornerShape(10.dp),
                    color = if (showBeforeFilter) StudioAmber.copy(alpha = 0.24f) else ObsidianElevated,
                    border = BorderStroke(1.dp, if (showBeforeFilter) StudioAmber else CyanGlow.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("filter_before_after_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Compare,
                            contentDescription = "Before and After compare",
                            tint = if (showBeforeFilter) StudioAmber else CyanGlow,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (showBeforeFilter) "Original" else "Before/After",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Enable Soft Filter", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text("Smooths harsh edges for a soft, flattering finish", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Switch(
                checked = softFilter.enabled,
                onCheckedChange = onEnabledChange,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = ElectricPurple),
                modifier = Modifier.testTag("soft_filter_toggle")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val quickLevels = listOf("Light" to 0.25f, "Balanced" to 0.50f, "Dreamy" to 0.80f)
            quickLevels.forEach { (label, level) ->
                val selected = softFilter.enabled && kotlin.math.abs(softFilter.intensity - level) < 0.06f
                FilterChip(
                    selected = selected,
                    onClick = { onIntensityChange(level) },
                    label = { Text("$label ${(level * 100).toInt()}%", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.weight(1f),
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
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LabeledSlider(
            label = "Softness Intensity (${(softFilter.intensity * 100).toInt()}%)",
            value = softFilter.intensity,
            range = 0f..1f,
            onValueChange = onIntensityChange
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = CyanGlow,
                activeTrackColor = NeonViolet,
                inactiveTrackColor = ObsidianElevated
            )
        )
    }
}
