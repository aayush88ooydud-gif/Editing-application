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
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.SoundCatalog
import com.example.model.CaptionAnimation
import com.example.model.CaptionFontOption
import com.example.model.CaptionLanguage
import com.example.model.CaptionPosition
import com.example.model.CaptionSegment
import com.example.model.CaptionStyle
import com.example.model.ColorGradePreset
import com.example.model.ColorGradeSettings
import com.example.model.MusicTrackAsset
import com.example.model.PlacedSoundEffect
import com.example.model.SoundEffectAsset
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricPurple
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
                title = "AI Video & Emotion Summary",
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
fun CaptionsEditorPanel(
    uiState: ClipGenUiState,
    onLanguageChange: (CaptionLanguage) -> Unit,
    onApplyPreset: (CaptionStyle) -> Unit,
    onUpdateStyle: ((CaptionStyle) -> CaptionStyle) -> Unit,
    onUpdateCaption: (String, String, Long, Long, Set<String>) -> Unit,
    onAddCaption: (String, String?) -> Unit,
    onAutoPunctuateAll: () -> Unit,
    onDeleteCaption: (String) -> Unit,
    onSeekToMs: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val style = uiState.editor.captionStyle
    var editingCaption by remember { mutableStateOf<CaptionSegment?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var speechNotice by remember { mutableStateOf<String?>(null) }

    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotBlank()) {
                speechNotice = null
                onAddCaption(spoken, "Voice Auto-Caption")
            }
        }
    }

    val launchVoiceAutoCaption: () -> Unit = {
        val localeTag = when (uiState.selectedLanguage) {
            CaptionLanguage.HINDI, CaptionLanguage.HINGLISH -> "hi-IN"
            CaptionLanguage.SPANISH -> "es-ES"
            CaptionLanguage.FRENCH -> "fr-FR"
            CaptionLanguage.JAPANESE -> "ja-JP"
            CaptionLanguage.ENGLISH, CaptionLanguage.AUTO_DETECT -> "en-US"
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to auto-caption at playhead (${uiState.selectedLanguage.displayName})")
        }
        try {
            speechNotice = null
            speechRecognizerLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            speechNotice = "On-device speech recognizer is unavailable here. Use Auto-Generate or Add manually."
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Auto-Caption Action Deck & Language / Style Presets
        GlassCard {
            StudioSectionHeader(
                title = "Multilingual Auto Captions",
                subtitle = "${uiState.editor.captions.size} synced lines • Hindi, English, Hinglish & more",
                trailing = {
                    Surface(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        color = ElectricPurple,
                        border = BorderStroke(1.dp, ElectricPurple),
                        modifier = Modifier.testTag("add_caption_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                }
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Primary Auto-Caption Controls: Voice Dictation + Auto-Generate + Auto-Punctuate
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GradientActionButton(
                    text = "Voice Auto-Caption",
                    icon = Icons.Rounded.Mic,
                    onClick = launchVoiceAutoCaption,
                    modifier = Modifier.weight(1f),
                    testTag = "voice_auto_caption_button"
                )
                Surface(
                    onClick = { onLanguageChange(uiState.selectedLanguage) },
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianElevated,
                    border = BorderStroke(1.dp, Color(0x800284C7)),
                    modifier = Modifier.testTag("auto_generate_captions_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ElectricPurple, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Auto-Gen", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Spoken Language", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Surface(
                    onClick = onAutoPunctuateAll,
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianElevated,
                    border = BorderStroke(1.dp, Color(0x807DD3FC)),
                    modifier = Modifier.testTag("auto_punctuate_captions_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = ElectricPurple, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Auto-Punctuate", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                }
            }

            if (speechNotice != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = speechNotice ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioAmber
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CaptionLanguage.entries) { lang ->
                    val selected = uiState.selectedLanguage == lang
                    FilterChip(
                        selected = selected,
                        onClick = { onLanguageChange(lang) },
                        label = { Text(lang.displayName, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue,
                            selectedLabelColor = Color.White,
                            containerColor = ObsidianElevated,
                            labelColor = TextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = Color(0x807DD3FC),
                            selectedBorderColor = ElectricBlue
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Caption Style Presets", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SoundCatalog.captionStylePresets) { preset ->
                    val selected = style.presetName == preset.presetName
                    FilterChip(
                        selected = selected,
                        onClick = { onApplyPreset(preset) },
                        label = { Text(preset.presetName, style = MaterialTheme.typography.labelMedium) },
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

            Spacer(modifier = Modifier.height(10.dp))
            Text("Font, Animation & Position", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CaptionFontOption.entries) { fontOpt ->
                    val selected = style.font == fontOpt
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdateStyle { it.copy(font = fontOpt, presetName = "Custom") } },
                        label = { Text(fontOpt.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanGlow,
                            selectedLabelColor = Color.White,
                            containerColor = ObsidianElevated,
                            labelColor = TextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = Color(0x807DD3FC),
                            selectedBorderColor = CyanGlow
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CaptionAnimation.entries) { anim ->
                    val selected = style.animation == anim
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdateStyle { it.copy(animation = anim, presetName = "Custom") } },
                        label = { Text(anim.label, style = MaterialTheme.typography.labelSmall) },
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

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CaptionPosition.entries.forEach { pos ->
                    val selected = style.position == pos
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdateStyle { it.copy(position = pos) } },
                        label = { Text(pos.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue,
                            selectedLabelColor = Color.White,
                            containerColor = ObsidianElevated,
                            labelColor = TextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = Color(0x807DD3FC),
                            selectedBorderColor = ElectricBlue
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Highlight Accent", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val palette = listOf(0xFF22D3EE, 0xFFFACC15, 0xFFC084FC, 0xFF34D399, 0xFFF43F5E, 0xFFFFFFFF)
                    palette.forEach { hex ->
                        val active = style.highlightColorArgb == hex
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) TextPrimary else Color(0x807DD3FC),
                                    shape = CircleShape
                                )
                                .clickable { onUpdateStyle { it.copy(highlightColorArgb = hex, presetName = "Custom") } }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            LabeledSlider(
                label = "Text Size (${style.fontSizeSp.toInt()}sp)",
                value = style.fontSizeSp,
                range = 14f..32f,
                onValueChange = { v -> onUpdateStyle { it.copy(fontSizeSp = v) } }
            )
        }

        // Editable Caption Segments List
        uiState.editor.captions.forEach { cap ->
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSeekToMs(cap.startMs) },
                cornerRadius = 14.dp,
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${formatTimecode(cap.startMs)} → ${formatTimecode(cap.endMs)} • ${cap.detectedLanguage}",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanGlow
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = cap.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                    IconButton(onClick = { editingCaption = cap }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit caption", tint = NeonViolet)
                    }
                    IconButton(onClick = { onDeleteCaption(cap.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete caption", tint = StudioCrimson)
                    }
                }
            }
        }
    }

    // Edit Caption Dialog
    editingCaption?.let { cap ->
        var textInput by remember(cap.id) { mutableStateOf(cap.text) }
        var highlightInput by remember(cap.id) {
            mutableStateOf(cap.words.filter { it.isImportant }.joinToString(", ") { it.text.trim(',', '.', '!', '?') })
        }
        AlertDialog(
            onDismissRequest = { editingCaption = null },
            containerColor = ObsidianSurface,
            title = { Text("Edit Caption Line", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        label = { Text("Subtitle Text") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = highlightInput,
                        onValueChange = { highlightInput = it },
                        label = { Text("Highlighted Words (comma separated)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val keywords = highlightInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                        onUpdateCaption(cap.id, textInput, cap.startMs, cap.endMs, keywords)
                        editingCaption = null
                    }
                ) { Text("Save", color = CyanGlow) }
            },
            dismissButton = {
                TextButton(onClick = { editingCaption = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (showAddDialog) {
        var newText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = ObsidianSurface,
            title = { Text("Add Caption at Playhead", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newText,
                    onValueChange = { newText = it },
                    label = { Text("Enter English, Hindi, or Hinglish text") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newText.isNotBlank()) {
                            onAddCaption(newText, null)
                            showAddDialog = false
                        }
                    }
                ) { Text("Add", color = CyanGlow) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
fun SoundFxEditorPanel(
    uiState: ClipGenUiState,
    getCurrentPlayheadMs: () -> Long,
    onPreviewSfx: (SoundEffectAsset) -> Unit,
    onStopPreview: () -> Unit,
    onOpenFullLibrary: () -> Unit,
    onAutoRegenerateSfx: () -> Unit,
    onReplaceSfx: (String, SoundEffectAsset) -> Unit,
    onMoveSfx: (String, Long) -> Unit,
    onVolumeSfx: (String, Float) -> Unit,
    onRemoveSfx: (String) -> Unit,
    onSeekToMs: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var replacingId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassCard {
            StudioSectionHeader(
                title = "Intelligent AI Sound Design",
                subtitle = "${uiState.editor.placedSfx.size} context-aware SFX • auto-ducked for speech clarity"
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GradientActionButton(
                    text = "Browse SFX Library",
                    icon = Icons.Rounded.LibraryMusic,
                    onClick = onOpenFullLibrary,
                    modifier = Modifier.weight(1f),
                    testTag = "studio_open_sfx_library"
                )
                Surface(
                    onClick = onAutoRegenerateSfx,
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianElevated,
                    border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Auto-Place", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }
        }

        if (uiState.editor.placedSfx.isEmpty()) {
            GlassCard {
                Text(
                    text = "No sound effects on timeline. Tap Browse SFX Library or Auto-Place to add context-aware effects.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        } else {
            uiState.editor.placedSfx.forEach { sfx ->
                val asset = SoundCatalog.findSfxById(sfx.assetId)
                val accent = Color(sfx.category.accentHex)
                val isPreviewing = uiState.previewingSoundId == sfx.assetId
                GlassCard(
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (isPreviewing) onStopPreview()
                                else if (asset != null) onPreviewSfx(asset)
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.2f))
                        ) {
                            Icon(
                                imageVector = if (isPreviewing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = "Preview ${sfx.assetName}",
                                tint = accent
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSeekToMs(sfx.timestampMs) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = sfx.assetName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "@ ${formatTimecode(sfx.timestampMs)}",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanGlow
                                )
                            }
                            Text(
                                text = sfx.placementReason.ifBlank { sfx.category.displayName },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(onClick = { replacingId = sfx.id }) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = "Replace SFX", tint = CyanGlow)
                        }
                        IconButton(onClick = { onRemoveSfx(sfx.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove SFX", tint = StudioCrimson)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmallTimingChip("-0.5s") { onMoveSfx(sfx.id, sfx.timestampMs - 500L) }
                        SmallTimingChip("+0.5s") { onMoveSfx(sfx.id, sfx.timestampMs + 500L) }
                        SmallTimingChip("To Playhead") { onMoveSfx(sfx.id, getCurrentPlayheadMs()) }
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "Vol ${(sfx.volume * 100).toInt()}%",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Slider(
                        value = sfx.volume,
                        onValueChange = { onVolumeSfx(sfx.id, it) },
                        valueRange = 0.1f..1f,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                    )
                }
            }
        }
    }

    // Quick Replace SFX Dialog (searchable across all real Creator Pack + synthesized SFX)
    replacingId?.let { targetId ->
        var replaceQuery by remember(targetId) { mutableStateOf("") }
        val candidates = remember(replaceQuery) {
            val q = replaceQuery.trim().lowercase()
            if (q.isEmpty()) SoundCatalog.soundEffects
            else SoundCatalog.soundEffects.filter {
                it.name.lowercase().contains(q) ||
                    it.moodTag.lowercase().contains(q) ||
                    it.category.displayName.lowercase().contains(q) ||
                    it.situationTags.any { tag -> tag.lowercase().contains(q) }
            }
        }
        AlertDialog(
            onDismissRequest = { replacingId = null },
            containerColor = ObsidianSurface,
            title = { Text("Replace Sound Effect", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = replaceQuery,
                        onValueChange = { replaceQuery = it },
                        placeholder = { Text("Search whoosh, money, shock, punch...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier.height(310.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(candidates, key = { it.id }) { candidate ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ObsidianElevated)
                                    .clickable {
                                        onReplaceSfx(targetId, candidate)
                                        replacingId = null
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = candidate.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (candidate.isRealAudio) "Real • ${candidate.moodTag}" else candidate.category.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (candidate.isRealAudio) StudioEmerald else Color(candidate.category.accentHex)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { replacingId = null }) { Text("Close", color = TextSecondary) }
            }
        )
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
    onSfxMasterChange: (Float) -> Unit,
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
                label = "Sound Effects Master (${(uiState.editor.sfxMasterVolume * 100).toInt()}%)",
                value = uiState.editor.sfxMasterVolume,
                range = 0f..1f,
                onValueChange = onSfxMasterChange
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
                            .background(if (selected) accent.copy(alpha = 0.16f) else ObsidianElevated)
                            .border(
                                1.dp,
                                if (selected) accent else Color(0x807DD3FC),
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
                                .background(accent.copy(alpha = 0.22f))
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
fun ColorGradeEditorPanel(
    colorGrade: ColorGradeSettings,
    showBeforeColor: Boolean,
    onSelectPreset: (ColorGradePreset) -> Unit,
    onUpdateGrade: ((ColorGradeSettings) -> ColorGradeSettings) -> Unit,
    onToggleBeforeAfter: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        StudioSectionHeader(
            title = "AI Cinematic Color Grading",
            subtitle = "Real-time preview + hardware Media3 export shaders",
            trailing = {
                Surface(
                    onClick = onToggleBeforeAfter,
                    shape = RoundedCornerShape(10.dp),
                    color = if (showBeforeColor) StudioAmber.copy(alpha = 0.24f) else ObsidianElevated,
                    border = BorderStroke(1.dp, if (showBeforeColor) StudioAmber else CyanGlow.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("color_before_after_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Compare,
                            contentDescription = "Before and After compare",
                            tint = if (showBeforeColor) StudioAmber else CyanGlow,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (showBeforeColor) "Original" else "Before/After",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ColorGradePreset.entries) { preset ->
                val selected = colorGrade.preset == preset && colorGrade.enabled
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPreset(preset) },
                    label = { Text(preset.label, style = MaterialTheme.typography.labelMedium) },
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

        Spacer(modifier = Modifier.height(10.dp))
        LabeledSlider(
            label = "Exposure (${String.format("%+.2f", colorGrade.exposure)})",
            value = colorGrade.exposure,
            range = -0.4f..0.4f,
            onValueChange = { v -> onUpdateGrade { it.copy(exposure = v, enabled = true) } }
        )
        LabeledSlider(
            label = "Contrast (${String.format("%+.2f", colorGrade.contrast)})",
            value = colorGrade.contrast,
            range = -0.5f..0.5f,
            onValueChange = { v -> onUpdateGrade { it.copy(contrast = v, enabled = true) } }
        )
        LabeledSlider(
            label = "Saturation (${String.format("%+.2f", colorGrade.saturation)})",
            value = colorGrade.saturation,
            range = -0.6f..0.6f,
            onValueChange = { v -> onUpdateGrade { it.copy(saturation = v, enabled = true) } }
        )
        LabeledSlider(
            label = "White Balance / Warmth (${String.format("%+.2f", colorGrade.warmth)})",
            value = colorGrade.warmth,
            range = -0.5f..0.5f,
            onValueChange = { v -> onUpdateGrade { it.copy(warmth = v, enabled = true) } }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Preserve Natural Skin Tones", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text("Limits extreme warmth shift on faces during export", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Switch(
                checked = colorGrade.preserveSkinTones,
                onCheckedChange = { checked -> onUpdateGrade { it.copy(preserveSkinTones = checked) } },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = NeonViolet)
            )
        }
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

@Composable
private fun SmallTimingChip(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        fontFamily = JetBrainsMonoFamily,
        style = MaterialTheme.typography.labelSmall,
        color = TextPrimary,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianElevated)
            .border(1.dp, Color(0x807DD3FC), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    )
}
