package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.EnglishCaptionProcessor
import com.example.model.CaptionMode
import com.example.model.CaptionSegment
import com.example.model.CaptionWord
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.formatTimecode

/**
 * Full word-level & sentence-level caption editor dialog:
 * - Preserves visibility of the faithful original transcript
 * - Edits full sentence OR individual words
 * - Adjusts segment start/end/duration and per-word start/end timing
 * - Toggles word importance, clears unclear flags after review, and sets individual word highlight color
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CaptionSegmentEditorDialog(
    caption: CaptionSegment,
    activeMode: CaptionMode,
    maxVideoDurationMs: Long,
    onSave: (newText: String, newStartMs: Long, newEndMs: Long, editedWords: List<CaptionWord>) -> Unit,
    onDismiss: () -> Unit
) {
    var startMs by remember(caption.id) { mutableLongStateOf(caption.startMs) }
    var endMs by remember(caption.id) { mutableLongStateOf(caption.endMs) }
    var sentenceText by remember(caption.id) { mutableStateOf(caption.text) }
    var words by remember(caption.id) {
        mutableStateOf(
            caption.words.ifEmpty {
                EnglishCaptionProcessor.buildTimedCaptionWords(caption.text, caption.startMs, caption.endMs)
            }
        )
    }
    var selectedWordIndex by remember(caption.id) { mutableIntStateOf(0) }

    val safeWordIdx = selectedWordIndex.coerceIn(0, (words.lastIndex).coerceAtLeast(0))
    val activeWord = words.getOrNull(safeWordIdx)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = {
            Column {
                Text("Edit Caption & Word Timing", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Mode: ${activeMode.shortLabel} • Spoken: ${caption.detectedLanguage}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeMode != CaptionMode.ORIGINAL && caption.originalText.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianElevated)
                            .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "FAITHFUL ORIGINAL (${caption.detectedLanguage})",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricPurple
                        )
                        Text(
                            text = caption.originalText,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }

                // Sentence editor
                OutlinedTextField(
                    value = sentenceText,
                    onValueChange = { updated ->
                        sentenceText = updated
                        val rebuilt = EnglishCaptionProcessor.buildTimedCaptionWords(updated, startMs, endMs)
                        words = rebuilt.mapIndexed { idx, w ->
                            val prev = words.getOrNull(idx)
                            if (prev != null && prev.text.equals(w.text, ignoreCase = true)) {
                                w.copy(
                                    isImportant = prev.isImportant,
                                    isUnclear = prev.isUnclear,
                                    customHighlightHex = prev.customHighlightHex
                                )
                            } else w
                        }
                    },
                    label = { Text("Complete Sentence") },
                    modifier = Modifier.fillMaxWidth()
                )

                // Segment Timing & Duration Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianElevated)
                        .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val durationSec = ((endMs - startMs).coerceAtLeast(0L)) / 1000f
                    Text(
                        text = "Segment Timing • Duration ${String.format("%.2fs", durationSec)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TimingStepper(
                            label = "Start ${formatTimecode(startMs)}",
                            onMinus = {
                                startMs = (startMs - 100L).coerceAtLeast(0L)
                                words = EnglishCaptionProcessor.buildTimedCaptionWords(sentenceText, startMs, endMs)
                            },
                            onPlus = {
                                startMs = (startMs + 100L).coerceAtMost((endMs - 250L).coerceAtLeast(0L))
                                words = EnglishCaptionProcessor.buildTimedCaptionWords(sentenceText, startMs, endMs)
                            }
                        )
                        TimingStepper(
                            label = "End ${formatTimecode(endMs)}",
                            onMinus = {
                                endMs = (endMs - 100L).coerceAtLeast(startMs + 250L)
                                words = EnglishCaptionProcessor.buildTimedCaptionWords(sentenceText, startMs, endMs)
                            },
                            onPlus = {
                                endMs = (endMs + 100L).coerceAtMost(maxVideoDurationMs.coerceAtLeast(startMs + 300L))
                                words = EnglishCaptionProcessor.buildTimedCaptionWords(sentenceText, startMs, endMs)
                            }
                        )
                    }
                }

                // Individual Words Tap-to-Edit Section
                if (words.isNotEmpty()) {
                    Text(
                        text = "Tap Individual Word to Edit, Highlight, or Adjust Timing",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        words.forEachIndexed { idx, w ->
                            val isSel = idx == safeWordIdx
                            val borderColor = when {
                                isSel -> ElectricPurple
                                w.isUnclear -> StudioAmber
                                w.isImportant -> NeonViolet
                                else -> GlassBorder
                            }
                            Surface(
                                onClick = { selectedWordIndex = idx },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSel) ElectricPurple.copy(alpha = 0.14f) else ObsidianElevated,
                                border = BorderStroke(if (isSel) 1.5.dp else 1.dp, borderColor)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (w.isUnclear) {
                                        Icon(
                                            imageVector = Icons.Rounded.WarningAmber,
                                            contentDescription = "Unclear word",
                                            tint = StudioAmber,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                    }
                                    Text(
                                        text = w.text,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = w.customHighlightHex?.let { Color(it) } ?: TextPrimary,
                                        fontWeight = if (w.isImportant || isSel) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }

                    if (activeWord != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianElevated)
                                .border(1.dp, ElectricPurple.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = activeWord.text,
                                onValueChange = { newWordTxt ->
                                    val updated = words.toMutableList()
                                    updated[safeWordIdx] = activeWord.copy(text = newWordTxt, isUnclear = false)
                                    words = updated
                                    sentenceText = updated.joinToString(" ") { it.text }
                                },
                                label = { Text("Word #${safeWordIdx + 1} Text") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = activeWord.isImportant,
                                    onClick = {
                                        val updated = words.toMutableList()
                                        updated[safeWordIdx] = activeWord.copy(isImportant = !activeWord.isImportant)
                                        words = updated
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(14.dp))
                                    },
                                    label = { Text("Highlight Word", style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricPurple,
                                        selectedLabelColor = Color.White,
                                        selectedLeadingIconColor = Color.White
                                    )
                                )
                                if (activeWord.isUnclear) {
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val updated = words.toMutableList()
                                            updated[safeWordIdx] = activeWord.copy(isUnclear = false)
                                            words = updated
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StudioEmerald, modifier = Modifier.size(14.dp))
                                        },
                                        label = { Text("Mark Verified", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            // Individual word custom highlight color
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Word Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val wordColors = listOf<Long?>(null, 0xFFEF4444, 0xFFFACC15, 0xFF34D399, 0xFF38BDF8, 0xFFF472B6)
                                    wordColors.forEach { hex ->
                                        val isChosen = activeWord.customHighlightHex == hex
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(hex?.let { Color(it) } ?: Color.White)
                                                .border(
                                                    width = if (isChosen) 2.5.dp else 1.dp,
                                                    color = if (isChosen) TextPrimary else GlassBorder,
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    val updated = words.toMutableList()
                                                    updated[safeWordIdx] = activeWord.copy(
                                                        customHighlightHex = hex,
                                                        isImportant = hex != null || activeWord.isImportant
                                                    )
                                                    words = updated
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (hex == null) {
                                                Text("A", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                            }
                                        }
                                    }
                                }
                            }

                            // Word-level timing adjustment
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                TimingStepper(
                                    label = "W.Start ${formatTimecode(activeWord.startMs)}",
                                    onMinus = {
                                        val updated = words.toMutableList()
                                        updated[safeWordIdx] = activeWord.copy(
                                            startMs = (activeWord.startMs - 60L).coerceAtLeast(startMs)
                                        )
                                        words = updated
                                    },
                                    onPlus = {
                                        val updated = words.toMutableList()
                                        val maxWordStart = (activeWord.endMs - 40L).coerceAtLeast(startMs)
                                        updated[safeWordIdx] = activeWord.copy(
                                            startMs = (activeWord.startMs + 60L).coerceIn(startMs, maxWordStart)
                                        )
                                        words = updated
                                    }
                                )
                                TimingStepper(
                                    label = "W.End ${formatTimecode(activeWord.endMs)}",
                                    onMinus = {
                                        val updated = words.toMutableList()
                                        val minWordEnd = (activeWord.startMs + 40L).coerceAtMost(endMs)
                                        updated[safeWordIdx] = activeWord.copy(
                                            endMs = (activeWord.endMs - 60L).coerceIn(minWordEnd, endMs)
                                        )
                                        words = updated
                                    },
                                    onPlus = {
                                        val updated = words.toMutableList()
                                        updated[safeWordIdx] = activeWord.copy(
                                            endMs = (activeWord.endMs + 60L).coerceAtMost(endMs)
                                        )
                                        words = updated
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (sentenceText.isNotBlank()) {
                        onSave(sentenceText, startMs, endMs, words)
                    }
                }
            ) {
                Text("Save Changes", color = ElectricPurple, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun TimingStepper(
    label: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = CyanGlow
        )
        Spacer(modifier = Modifier.height(3.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Surface(
                onClick = onMinus,
                shape = RoundedCornerShape(6.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Text("-", modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), color = TextPrimary)
            }
            Surface(
                onClick = onPlus,
                shape = RoundedCornerShape(6.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Text("+", modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), color = TextPrimary)
            }
        }
    }
}

/**
 * Full custom ARGB / RGB color picker dialog with quick swatches and fine sliders.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomColorPickerDialog(
    title: String,
    initialColorArgb: Long,
    allowAlpha: Boolean = false,
    onColorSelected: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val initColor = Color(initialColorArgb)
    var red by remember(initialColorArgb) { mutableFloatStateOf(initColor.red) }
    var green by remember(initialColorArgb) { mutableFloatStateOf(initColor.green) }
    var blue by remember(initialColorArgb) { mutableFloatStateOf(initColor.blue) }
    var alpha by remember(initialColorArgb) { mutableFloatStateOf(if (allowAlpha) initColor.alpha else 1f) }

    val previewColor = Color(red, green, blue, alpha)
    val argbLong = previewColor.toArgb().toLong() and 0xFFFFFFFFL
    val hexLabel = String.format("#%08X", argbLong)

    val quickSwatches = listOf(
        0xFFFFFFFF, 0xFF18181B, 0xFFDC2626, 0xFFEF4444,
        0xFFFACC15, 0xFFFB923C, 0xFF34D399, 0xFF22D3EE,
        0xFF38BDF8, 0xFF818CF8, 0xFFA855F7, 0xFFF472B6,
        0xD809090B, 0xE60F172A, 0xF5FFFFFF, 0x88000000
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = { Text(title, color = TextPrimary, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(previewColor)
                            .border(1.5.dp, GlassBorder, RoundedCornerShape(12.dp))
                    )
                    Column {
                        Text("Selected Color", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Text(
                            text = hexLabel,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickSwatches.forEach { swatch ->
                        val c = Color(swatch)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(1.dp, GlassBorder, CircleShape)
                                .clickable {
                                    red = c.red
                                    green = c.green
                                    blue = c.blue
                                    if (allowAlpha) alpha = c.alpha
                                }
                        )
                    }
                }

                ColorChannelSlider("Red (${(red * 255).toInt()})", red, Color(0xFFEF4444)) { red = it }
                ColorChannelSlider("Green (${(green * 255).toInt()})", green, Color(0xFF10B981)) { green = it }
                ColorChannelSlider("Blue (${(blue * 255).toInt()})", blue, Color(0xFF3B82F6)) { blue = it }
                if (allowAlpha) {
                    ColorChannelSlider("Opacity (${(alpha * 100).toInt()}%)", alpha, TextPrimary) { alpha = it }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onColorSelected(argbLong) }) {
                Text("Apply", color = ElectricPurple, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun ColorChannelSlider(
    label: String,
    value: Float,
    tint: Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(thumbColor = tint, activeTrackColor = tint, inactiveTrackColor = ObsidianElevated)
        )
    }
}
