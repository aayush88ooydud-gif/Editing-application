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
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.automirrored.rounded.ShortText
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.CaptionPresetsCatalog
import com.example.model.CaptionAlignment
import com.example.model.CaptionAnimation
import com.example.model.CaptionFontCategory
import com.example.model.CaptionFontOption
import com.example.model.CaptionLanguage
import com.example.model.CaptionMode
import com.example.model.CaptionPosition
import com.example.model.CaptionSegment
import com.example.model.CaptionShadowStyle
import com.example.model.CaptionStyle
import com.example.model.CaptionVisualEffect
import com.example.model.CaptionWord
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
import com.example.ui.theme.toComposeFontFamily
import com.example.viewmodel.ClipGenUiState

private enum class CaptionSubTab(val label: String) {
    TRANSCRIPT("Transcript"),
    PRESETS("13 Presets"),
    STYLE("Font & Color"),
    ANIM_FX("Animate & FX")
}

private enum class ColorPickerTarget(val title: String, val allowAlpha: Boolean) {
    TEXT("Caption Text Color", false),
    GRADIENT_END("Gradient End Color", false),
    HIGHLIGHT("Highlight Accent Color", false),
    BACKGROUND("Background Box Color", true),
    OUTLINE("Text Outline Color", false),
    SHADOW("Shadow Color", true)
}

@Composable
fun AdvancedCaptionsStudioPanel(
    uiState: ClipGenUiState,
    onCaptionModeChange: (CaptionMode) -> Unit,
    onRetranscribeAudio: (CaptionLanguage) -> Unit,
    onApplySmartAiStyle: () -> Unit,
    onApplyPreset: (CaptionStyle) -> Unit,
    onUpdateStyle: ((CaptionStyle) -> CaptionStyle) -> Unit,
    onUpdateCaptionFull: (String, String, Long, Long, List<CaptionWord>) -> Unit,
    onSplitCaptionSegment: (String) -> Unit,
    onMergeCaptionWithNext: (String) -> Unit,
    onAddCaption: (String, String?) -> Unit,
    onAutoPunctuateAll: () -> Unit,
    onSplitLongCaptions: () -> Unit,
    onDeleteCaption: (String) -> Unit,
    onClearCaptionError: () -> Unit,
    onSeekToMs: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val style = uiState.editor.captionStyle
    val activeMode = uiState.editor.captionMode
    val captions = uiState.editor.captions
    val maxDurMs = uiState.videoMetadata?.durationMs ?: 30_000L

    var activeSubTab by remember { mutableStateOf(CaptionSubTab.TRANSCRIPT) }
    var selectedFontCategory by remember { mutableStateOf(CaptionFontCategory.ALL) }
    var editingCaption by remember { mutableStateOf<CaptionSegment?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var colorPickerTarget by remember { mutableStateOf<ColorPickerTarget?>(null) }
    var speechNotice by remember { mutableStateOf<String?>(null) }

    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotBlank()) {
                speechNotice = null
                onAddCaption(spoken, "Voice Dictation")
            }
        }
    }

    val launchVoiceDictation: () -> Unit = {
        val localeTag = when (activeMode) {
            CaptionMode.HINDI, CaptionMode.HINGLISH -> "hi-IN"
            CaptionMode.MARATHI -> "mr-IN"
            CaptionMode.ENGLISH_TRANSLATION, CaptionMode.ORIGINAL -> "en-IN"
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to add a live caption at the current playhead")
        }
        try {
            speechNotice = null
            speechRecognizerLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            speechNotice = "Live voice dictation is unavailable on this device. Use AI Transcribe or Add manually."
        }
    }

    val unclearSegments = remember(captions) { captions.filter { it.hasUnclearWords } }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Caption Mode Switcher + AI Controls Card
        GlassCard {
            StudioSectionHeader(
                title = "AI Auto Captions Studio",
                subtitle = "${captions.size} synced lines • Mode: ${activeMode.shortLabel} • Changes apply globally",
                trailing = {
                    Surface(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        color = ElectricPurple,
                        modifier = Modifier.testTag("add_caption_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Add", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Mode A / Mode B (Default) / Mode C + Marathi & Hinglish Switcher
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Translate, contentDescription = null, tint = ElectricPurple, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Caption Mode (Original Preserved)", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            }
            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CaptionMode.entries) { mode ->
                    val selected = activeMode == mode
                    FilterChip(
                        selected = selected,
                        enabled = !uiState.isCaptionBusy,
                        onClick = { onCaptionModeChange(mode) },
                        label = { Text(mode.shortLabel, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricPurple,
                            selectedLabelColor = Color.White,
                            containerColor = ObsidianElevated,
                            labelColor = TextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = !uiState.isCaptionBusy,
                            selected = selected,
                            borderColor = GlassBorder,
                            selectedBorderColor = ElectricPurple
                        ),
                        modifier = Modifier.testTag("caption_mode_${mode.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Primary AI Actions: Re-Transcribe Real Audio + Smart AI Style + Voice Dictation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GradientActionButton(
                    text = if (uiState.isCaptionBusy) "Transcribing..." else "AI Transcribe",
                    icon = Icons.Rounded.Refresh,
                    enabled = !uiState.isCaptionBusy,
                    onClick = { onRetranscribeAudio(uiState.selectedLanguage) },
                    modifier = Modifier.weight(1f),
                    testTag = "ai_retranscribe_button"
                )
                Surface(
                    onClick = onApplySmartAiStyle,
                    enabled = !uiState.isCaptionBusy,
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianElevated,
                    border = BorderStroke(1.dp, ElectricPurple.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("smart_ai_style_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ElectricPurple, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Smart Style", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }
                }
                IconButton(
                    onClick = launchVoiceDictation,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianElevated)
                        .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                        .testTag("voice_auto_caption_button")
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = "Voice Dictation", tint = ElectricPurple)
                }
            }

            // Live Transcription / Translation Progress Indicator
            if (uiState.isCaptionBusy && uiState.captionTaskMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = uiState.captionTaskMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricPurple
                )
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50)),
                    color = ElectricPurple,
                    trackColor = ObsidianElevated
                )
            }

            // Transparent Error Banner (never silent)
            if (uiState.captionErrorMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioCrimson.copy(alpha = 0.12f))
                        .border(1.dp, StudioCrimson.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StudioCrimson, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = uiState.captionErrorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClearCaptionError) {
                        Text("OK", color = ElectricPurple)
                    }
                }
            }

            // Unclear Words Review Prompt
            if (unclearSegments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioAmber.copy(alpha = 0.14f))
                        .border(1.dp, StudioAmber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .clickable {
                            val first = unclearSegments.first()
                            onSeekToMs(first.startMs)
                            editingCaption = first
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StudioAmber, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${unclearSegments.size} line(s) contain unclear audio words — tap to review & confirm",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
            }

            if (speechNotice != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = speechNotice ?: "", style = MaterialTheme.typography.bodySmall, color = StudioAmber)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 4-Tab Caption Studio Sub-Navigation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CaptionSubTab.entries.forEach { subTab ->
                    val selected = activeSubTab == subTab
                    Surface(
                        onClick = { activeSubTab = subTab },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) ElectricPurple else ObsidianElevated,
                        border = BorderStroke(1.dp, if (selected) ElectricPurple else GlassBorder),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("caption_subtab_${subTab.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = subTab.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 2. Active Sub-Tab Workspace
        when (activeSubTab) {
            CaptionSubTab.TRANSCRIPT -> {
                TranscriptSubTab(
                    captions = captions,
                    activeMode = activeMode,
                    onSeekToMs = onSeekToMs,
                    onEdit = { editingCaption = it },
                    onSplit = onSplitCaptionSegment,
                    onMergeNext = onMergeCaptionWithNext,
                    onDelete = onDeleteCaption,
                    onAutoPunctuateAll = onAutoPunctuateAll,
                    onSplitLongCaptions = onSplitLongCaptions
                )
            }

            CaptionSubTab.PRESETS -> {
                PresetsLibrarySubTab(
                    activeStyle = style,
                    onApplyPreset = onApplyPreset
                )
            }

            CaptionSubTab.STYLE -> {
                FontAndColorSubTab(
                    style = style,
                    selectedCategory = selectedFontCategory,
                    onCategorySelected = { selectedFontCategory = it },
                    onUpdateStyle = onUpdateStyle,
                    onOpenColorPicker = { colorPickerTarget = it }
                )
            }

            CaptionSubTab.ANIM_FX -> {
                AnimationAndEffectsSubTab(
                    style = style,
                    onUpdateStyle = onUpdateStyle
                )
            }
        }
    }

    // Sentence + Individual Word + Timing Editor Dialog
    editingCaption?.let { cap ->
        CaptionSegmentEditorDialog(
            caption = cap,
            activeMode = activeMode,
            maxVideoDurationMs = maxDurMs,
            onSave = { newText, newStart, newEnd, editedWords ->
                onUpdateCaptionFull(cap.id, newText, newStart, newEnd, editedWords)
                editingCaption = null
            },
            onDismiss = { editingCaption = null }
        )
    }

    // Custom Color Picker Dialog
    colorPickerTarget?.let { target ->
        val currentHex = when (target) {
            ColorPickerTarget.TEXT -> style.textColorArgb
            ColorPickerTarget.GRADIENT_END -> style.gradientEndColorArgb
            ColorPickerTarget.HIGHLIGHT -> style.highlightColorArgb
            ColorPickerTarget.BACKGROUND -> style.backgroundColorArgb
            ColorPickerTarget.OUTLINE -> style.outlineColorArgb
            ColorPickerTarget.SHADOW -> style.shadowColorArgb
        }
        CustomColorPickerDialog(
            title = target.title,
            initialColorArgb = currentHex,
            allowAlpha = target.allowAlpha,
            onColorSelected = { chosenHex ->
                onUpdateStyle { s ->
                    when (target) {
                        ColorPickerTarget.TEXT -> s.copy(textColorArgb = chosenHex, presetName = "Custom")
                        ColorPickerTarget.GRADIENT_END -> s.copy(gradientEndColorArgb = chosenHex, useGradientText = true, presetName = "Custom")
                        ColorPickerTarget.HIGHLIGHT -> s.copy(highlightColorArgb = chosenHex, presetName = "Custom")
                        ColorPickerTarget.BACKGROUND -> s.copy(backgroundColorArgb = chosenHex, showBackgroundPill = true, presetName = "Custom")
                        ColorPickerTarget.OUTLINE -> s.copy(outlineColorArgb = chosenHex, outlineEnabled = true, presetName = "Custom")
                        ColorPickerTarget.SHADOW -> s.copy(shadowColorArgb = chosenHex, presetName = "Custom")
                    }
                }
                colorPickerTarget = null
            },
            onDismiss = { colorPickerTarget = null }
        )
    }

    // Add Manual Caption Dialog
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
                    label = { Text("Type English, Hindi, Marathi, or Hinglish subtitle") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newText.isNotBlank()) {
                            onAddCaption(newText, "Manual")
                            showAddDialog = false
                        }
                    }
                ) { Text("Add", color = ElectricPurple, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun TranscriptSubTab(
    captions: List<CaptionSegment>,
    activeMode: CaptionMode,
    onSeekToMs: (Long) -> Unit,
    onEdit: (CaptionSegment) -> Unit,
    onSplit: (String) -> Unit,
    onMergeNext: (String) -> Unit,
    onDelete: (String) -> Unit,
    onAutoPunctuateAll: () -> Unit,
    onSplitLongCaptions: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Batch utilities
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onAutoPunctuateAll,
                shape = RoundedCornerShape(10.dp),
                color = ObsidianElevated,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .weight(1f)
                    .testTag("auto_punctuate_captions_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = ElectricPurple, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Polish Punctuation", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                }
            }
            Surface(
                onClick = onSplitLongCaptions,
                shape = RoundedCornerShape(10.dp),
                color = ObsidianElevated,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .weight(1f)
                    .testTag("split_long_captions_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ShortText, contentDescription = null, tint = ElectricPurple, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Split 5-Word Lines", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                }
            }
        }

        if (captions.isEmpty()) {
            GlassCard {
                Text(
                    text = "No spoken captions yet. Tap \"AI Transcribe\" above to transcribe real speech from this video's audio, or use Voice Dictation / Add.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        } else {
            captions.forEachIndexed { idx, cap ->
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSeekToMs(cap.startMs) },
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${formatTimecode(cap.startMs)} → ${formatTimecode(cap.endMs)}",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanGlow
                                )
                                StudioChipBadge(text = cap.detectedLanguage, accentColor = ElectricPurple)
                                if (cap.hasUnclearWords) {
                                    StudioChipBadge(
                                        text = "Review",
                                        accentColor = StudioAmber,
                                        icon = Icons.Rounded.WarningAmber
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = cap.text,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                            if (activeMode != CaptionMode.ORIGINAL && cap.originalText.isNotBlank() && cap.originalText != cap.text) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Orig: ${cap.originalText}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { onEdit(cap) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = ElectricPurple, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Edit / Words", style = MaterialTheme.typography.labelSmall, color = ElectricPurple)
                        }
                        if (cap.words.size >= 2) {
                            TextButton(onClick = { onSplit(cap.id) }) {
                                Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Split", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                        if (idx < captions.lastIndex) {
                            TextButton(onClick = { onMergeNext(cap.id) }) {
                                Icon(Icons.AutoMirrored.Rounded.CallMerge, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Merge", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                        IconButton(onClick = { onDelete(cap.id) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete caption", tint = StudioCrimson, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetsLibrarySubTab(
    activeStyle: CaptionStyle,
    onApplyPreset: (CaptionStyle) -> Unit
) {
    GlassCard {
        StudioSectionHeader(
            title = "13 Professional Caption Presets",
            subtitle = "Each preset sets font, colors, outline, shadow, animation, FX & position"
        )
        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CaptionPresetsCatalog.presets.chunked(2).forEach { rowPair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowPair.forEach { preset ->
                        val selected = activeStyle.presetName == preset.presetName
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) ElectricPurple.copy(alpha = 0.12f) else ObsidianElevated)
                                .border(
                                    width = if (selected) 1.8.dp else 1.dp,
                                    color = if (selected) ElectricPurple else GlassBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onApplyPreset(preset) }
                                .padding(10.dp)
                                .testTag("caption_preset_${preset.presetName.lowercase().replace(" ", "_")}")
                        ) {
                            // Mini live preview pill
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF12131A))
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (preset.uppercase) "SAMPLE CAPTION" else "Sample Caption",
                                    fontFamily = preset.font.toComposeFontFamily(),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(preset.highlightColorArgb),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = preset.presetName,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${preset.font.label} • ${preset.animation.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (rowPair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun FontAndColorSubTab(
    style: CaptionStyle,
    selectedCategory: CaptionFontCategory,
    onCategorySelected: (CaptionFontCategory) -> Unit,
    onUpdateStyle: ((CaptionStyle) -> CaptionStyle) -> Unit,
    onOpenColorPicker: (ColorPickerTarget) -> Unit
) {
    val filteredFonts = remember(selectedCategory) {
        if (selectedCategory == CaptionFontCategory.ALL) CaptionFontOption.entries
        else CaptionFontOption.entries.filter { it.category == selectedCategory }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 19-Font Library Card
        GlassCard {
            StudioSectionHeader(
                title = "Trending Creator & Devanagari Fonts",
                subtitle = "19 bundled fonts • Full Hindi & Marathi Unicode support"
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CaptionFontCategory.entries) { cat ->
                    val selected = selectedCategory == cat
                    FilterChip(
                        selected = selected,
                        onClick = { onCategorySelected(cat) },
                        label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricPurple,
                            selectedLabelColor = Color.White,
                            containerColor = ObsidianElevated,
                            labelColor = TextPrimary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredFonts) { fontOpt ->
                    val selected = style.font == fontOpt
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) ElectricPurple.copy(alpha = 0.14f) else ObsidianElevated)
                            .border(
                                width = if (selected) 1.6.dp else 1.dp,
                                color = if (selected) ElectricPurple else GlassBorder,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onUpdateStyle { it.copy(font = fontOpt, presetName = "Custom") } }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = if (fontOpt.supportsDevanagari) "Aa हिन्दी" else "Aa Bb",
                            fontFamily = fontOpt.toComposeFontFamily(),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) ElectricPurple else TextPrimary
                        )
                        Text(
                            text = fontOpt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = fontOpt.styleTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Custom Colors, Gradient, Outline, Shadow & Background Box Card
        GlassCard {
            StudioSectionHeader(
                title = "Colors, Outline, Shadow & Box",
                subtitle = "Tap any swatch for full RGB/Alpha color picker"
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ColorSwatchButton("Text", style.textColorArgb, Modifier.weight(1f)) {
                    onOpenColorPicker(ColorPickerTarget.TEXT)
                }
                ColorSwatchButton("Highlight", style.highlightColorArgb, Modifier.weight(1f)) {
                    onOpenColorPicker(ColorPickerTarget.HIGHLIGHT)
                }
                ColorSwatchButton("Box BG", style.backgroundColorArgb, Modifier.weight(1f)) {
                    onOpenColorPicker(ColorPickerTarget.BACKGROUND)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ColorSwatchButton("Outline", style.outlineColorArgb, Modifier.weight(1f)) {
                    onOpenColorPicker(ColorPickerTarget.OUTLINE)
                }
                ColorSwatchButton("Gradient 2", style.gradientEndColorArgb, Modifier.weight(1f)) {
                    onOpenColorPicker(ColorPickerTarget.GRADIENT_END)
                }
                ColorSwatchButton("Shadow", style.shadowColorArgb, Modifier.weight(1f)) {
                    onOpenColorPicker(ColorPickerTarget.SHADOW)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ToggleChipCompact("Gradient", style.useGradientText, Modifier.weight(1f)) {
                    onUpdateStyle { it.copy(useGradientText = !it.useGradientText, presetName = "Custom") }
                }
                ToggleChipCompact("Outline", style.outlineEnabled, Modifier.weight(1f)) {
                    onUpdateStyle { it.copy(outlineEnabled = !it.outlineEnabled, presetName = "Custom") }
                }
                ToggleChipCompact("Box Pill", style.showBackgroundPill, Modifier.weight(1f)) {
                    onUpdateStyle { it.copy(showBackgroundPill = !it.showBackgroundPill, presetName = "Custom") }
                }
                ToggleChipCompact("CAPS", style.uppercase, Modifier.weight(1f)) {
                    onUpdateStyle { it.copy(uppercase = !it.uppercase, presetName = "Custom") }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text("Shadow Style", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CaptionShadowStyle.entries) { sh ->
                    val sel = style.shadowStyle == sh
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdateStyle { it.copy(shadowStyle = sh, presetName = "Custom") } },
                        label = { Text(sh.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricPurple,
                            selectedLabelColor = Color.White,
                            containerColor = ObsidianElevated,
                            labelColor = TextPrimary
                        )
                    )
                }
            }

            if (style.outlineEnabled) {
                CaptionSlider("Outline Width (${String.format("%.1f", style.outlineWidthDp)}dp)", style.outlineWidthDp, 0.5f..5f) { v ->
                    onUpdateStyle { it.copy(outlineWidthDp = v, presetName = "Custom") }
                }
            }
            if (style.showBackgroundPill) {
                CaptionSlider("Box Corner Radius (${style.backgroundCornerRadiusDp.toInt()}dp)", style.backgroundCornerRadiusDp, 0f..26f) { v ->
                    onUpdateStyle { it.copy(backgroundCornerRadiusDp = v, presetName = "Custom") }
                }
            }
        }

        // Typography Layout, Alignment, Safe Zone & Placement Card
        GlassCard {
            StudioSectionHeader(
                title = "Size, Spacing & Safe-Zone Placement",
                subtitle = "Fine-tune readability for 9:16, 16:9, and 1:1 frames"
            )
            Spacer(modifier = Modifier.height(8.dp))

            CaptionSlider("Font Size (${style.fontSizeSp.toInt()}sp)", style.fontSizeSp, 14f..34f) { v ->
                onUpdateStyle { it.copy(fontSizeSp = v) }
            }
            CaptionSlider("Letter Spacing (${String.format("%.1f", style.letterSpacingSp)}sp)", style.letterSpacingSp, -0.5f..4f) { v ->
                onUpdateStyle { it.copy(letterSpacingSp = v) }
            }
            CaptionSlider("Line Spacing (${String.format("%.2fx", style.lineHeightMultiplier)})", style.lineHeightMultiplier, 0.95f..1.6f) { v ->
                onUpdateStyle { it.copy(lineHeightMultiplier = v) }
            }

            Text("Text Alignment", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CaptionAlignment.entries.forEach { align ->
                    val sel = style.alignment == align
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdateStyle { it.copy(alignment = align) } },
                        label = { Text(align.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue,
                            selectedLabelColor = Color.White,
                            containerColor = ObsidianElevated,
                            labelColor = TextPrimary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text("Placement Presets", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CaptionPosition.entries) { pos ->
                    val sel = style.position == pos
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdateStyle { it.copy(position = pos, verticalOffsetRatio = 0f) } },
                        label = { Text(pos.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricPurple,
                            selectedLabelColor = Color.White,
                            containerColor = ObsidianElevated,
                            labelColor = TextPrimary
                        )
                    )
                }
            }

            CaptionSlider("Vertical Fine-Tune (${(style.verticalOffsetRatio * 100).toInt()}%)", style.verticalOffsetRatio, -0.18f..0.18f) { v ->
                onUpdateStyle { it.copy(verticalOffsetRatio = v) }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Safe-Zone Positioning", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("Keeps captions clear of Shorts/Reels/TikTok buttons", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Switch(
                    checked = style.respectSafeZone,
                    onCheckedChange = { checked -> onUpdateStyle { it.copy(respectSafeZone = checked) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = StudioEmerald)
                )
            }
        }
    }
}

@Composable
private fun AnimationAndEffectsSubTab(
    style: CaptionStyle,
    onUpdateStyle: ((CaptionStyle) -> CaptionStyle) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 19 Caption Animations
        GlassCard {
            StudioSectionHeader(
                title = "Caption Animations (${CaptionAnimation.entries.size - 1})",
                subtitle = "Word-synced motion with speed & intensity controls"
            )
            Spacer(modifier = Modifier.height(8.dp))

            CaptionAnimation.entries.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowItems.forEach { anim ->
                        val selected = style.animation == anim
                        Surface(
                            onClick = { onUpdateStyle { it.copy(animation = anim, presetName = "Custom") } },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) ElectricPurple else ObsidianElevated,
                            border = BorderStroke(1.dp, if (selected) ElectricPurple else GlassBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = anim.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    repeat(3 - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            CaptionSlider("Animation Speed (${String.format("%.2fx", style.animationSpeed)})", style.animationSpeed, 0.5f..2.0f) { v ->
                onUpdateStyle { it.copy(animationSpeed = v) }
            }
            CaptionSlider("Animation Intensity (${(style.animationIntensity * 100).toInt()}%)", style.animationIntensity, 0.3f..1.5f) { v ->
                onUpdateStyle { it.copy(animationIntensity = v) }
            }
        }

        // 14 Flash & Visual Text Effects
        GlassCard {
            StudioSectionHeader(
                title = "Flash & Text Effects (${CaptionVisualEffect.entries.size - 1})",
                subtitle = "Optional dynamic overlays with duration & intensity controls"
            )
            Spacer(modifier = Modifier.height(8.dp))

            CaptionVisualEffect.entries.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowItems.forEach { fx ->
                        val selected = style.visualEffect == fx
                        Surface(
                            onClick = { onUpdateStyle { it.copy(visualEffect = fx, presetName = "Custom") } },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) NeonViolet else ObsidianElevated,
                            border = BorderStroke(1.dp, if (selected) NeonViolet else GlassBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = fx.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    repeat(3 - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }

            if (style.visualEffect != CaptionVisualEffect.NONE) {
                Spacer(modifier = Modifier.height(6.dp))
                CaptionSlider("Effect Duration (${style.effectDurationMs}ms)", style.effectDurationMs.toFloat(), 120f..800f) { v ->
                    onUpdateStyle { it.copy(effectDurationMs = v.toLong()) }
                }
                CaptionSlider("Effect Intensity (${(style.effectIntensity * 100).toInt()}%)", style.effectIntensity, 0.1f..1.0f) { v ->
                    onUpdateStyle { it.copy(effectIntensity = v) }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchButton(
    label: String,
    colorArgb: Long,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = ObsidianElevated,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color(colorArgb))
                    .border(1.dp, GlassBorder, CircleShape)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Rounded.Palette, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
private fun ToggleChipCompact(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = if (checked) ElectricPurple else ObsidianElevated,
        border = BorderStroke(1.dp, if (checked) ElectricPurple else GlassBorder),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (checked) Color.White else TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CaptionSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = ElectricPurple,
                activeTrackColor = NeonViolet,
                inactiveTrackColor = ObsidianElevated
            )
        )
    }
}
