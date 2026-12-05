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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AspectRatioPreset
import com.example.model.CaptionLanguage
import com.example.model.CaptionMode
import com.example.model.CaptionStyle
import com.example.model.CaptionWord
import com.example.model.EditorToolTab
import com.example.model.MusicTrackAsset
import com.example.ui.components.AdvancedCaptionsStudioPanel
import com.example.ui.components.AiFirebaseNoticeBanner
import com.example.ui.components.AiInsightsPanel
import com.example.ui.components.MultiTrackTimelinePanel
import com.example.ui.components.MusicAndMixPanel
import com.example.ui.components.SoftFilterEditorPanel
import com.example.ui.components.TimecodeBadge
import com.example.ui.components.VideoPreviewStage
import com.example.ui.theme.ClipGenBrushes
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassFill
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.formatTimecode
import com.example.viewmodel.ClipGenUiState
import com.example.viewmodel.SeekCommand
import kotlinx.coroutines.flow.StateFlow

@Composable
fun EditorStudioScreen(
    uiState: ClipGenUiState,
    playheadMsFlow: StateFlow<Long>,
    seekCommandFlow: StateFlow<SeekCommand?>,
    aiStatusNotice: String,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenExport: () -> Unit,
    onDismissAiNotice: () -> Unit,
    onTogglePlay: () -> Unit,
    onPlaybackEnded: () -> Unit,
    onPauseForLifecycle: () -> Unit,
    onSeekMs: (Long, Boolean) -> Unit,
    onToggleBeforeAfter: () -> Unit,
    onAspectRatioChange: (AspectRatioPreset) -> Unit,
    onSplitClip: () -> Unit,
    onTrimClip: (String, Long, Long) -> Unit,
    onDeleteClip: (String) -> Unit,
    onSelectToolTab: (EditorToolTab) -> Unit,
    onCaptionModeChange: (CaptionMode) -> Unit,
    onRetranscribeAudio: (CaptionLanguage) -> Unit,
    onApplySmartAiStyle: () -> Unit,
    onApplyCaptionPreset: (CaptionStyle) -> Unit,
    onUpdateCaptionStyle: ((CaptionStyle) -> CaptionStyle) -> Unit,
    onUpdateCaptionFull: (String, String, Long, Long, List<CaptionWord>) -> Unit,
    onSplitCaptionSegment: (String) -> Unit,
    onMergeCaptionWithNext: (String) -> Unit,
    onAddCaption: (String, String?) -> Unit,
    onAutoPunctuateCaptions: () -> Unit,
    onSplitLongCaptions: () -> Unit,
    onDeleteCaption: (String) -> Unit,
    onClearCaptionError: () -> Unit,
    onPreviewMusic: (MusicTrackAsset) -> Unit,
    onStopPreview: () -> Unit,
    onSelectMusicTrack: (String?) -> Unit,
    onAutoDuckingChange: (Boolean) -> Unit,
    onDuckingStrengthChange: (Float) -> Unit,
    onDialogueVolumeChange: (Float) -> Unit,
    onMusicMasterChange: (Float) -> Unit,
    onSoftFilterEnabledChange: (Boolean) -> Unit,
    onSoftFilterIntensityChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val metadata = uiState.videoMetadata ?: return

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ClipGenBrushes.studioAmbientBackdrop),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Studio Top Bar with Undo / Redo / Before-After / Export
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("studio_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Home",
                    tint = TextPrimary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = metadata.displayName.substringBeforeLast('.'),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${metadata.effectiveWidth}x${metadata.effectiveHeight} • ${uiState.editor.aspectRatio.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            IconButton(
                onClick = onUndo,
                enabled = uiState.canUndo,
                modifier = Modifier.testTag("studio_undo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Undo",
                    tint = if (uiState.canUndo) TextPrimary else TextSecondary.copy(alpha = 0.35f)
                )
            }

            IconButton(
                onClick = onRedo,
                enabled = uiState.canRedo,
                modifier = Modifier.testTag("studio_redo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Redo,
                    contentDescription = "Redo",
                    tint = if (uiState.canRedo) TextPrimary else TextSecondary.copy(alpha = 0.35f)
                )
            }

            IconButton(
                onClick = onToggleBeforeAfter,
                modifier = Modifier.testTag("studio_before_after_icon")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Compare,
                    contentDescription = "Toggle before and after soft filter",
                    tint = if (uiState.showBeforeFilter) StudioAmber else CyanGlow
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(ClipGenBrushes.primaryGradient)
                    .clickable(onClick = onOpenExport)
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .testTag("studio_export_button")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = "Export video",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Export",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }

        // Pinned Studio Deck: Preview + Transport
        PinnedPreviewDeck(
            uiState = uiState,
            playheadMsFlow = playheadMsFlow,
            seekCommandFlow = seekCommandFlow,
            onTogglePlay = onTogglePlay,
            onPlaybackEnded = onPlaybackEnded,
            onPauseForLifecycle = onPauseForLifecycle,
            onSeekMs = onSeekMs,
            onAspectRatioChange = onAspectRatioChange,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .padding(horizontal = 12.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Scrollable Timeline + Active Tool Inspector Panel
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!uiState.isAiNoticeDismissed) {
                item(key = "ai_notice") {
                    AiFirebaseNoticeBanner(
                        notice = aiStatusNotice,
                        onDismiss = onDismissAiNotice
                    )
                }
            }

            item(key = "timeline") {
                val playheadMs by playheadMsFlow.collectAsStateWithLifecycle()
                MultiTrackTimelinePanel(
                    metadata = metadata,
                    clips = uiState.editor.clips,
                    captions = uiState.editor.captions,
                    musicPlacement = uiState.editor.musicPlacement,
                    playheadMs = playheadMs,
                    onSeekMs = { ms -> onSeekMs(ms, true) },
                    onSplitAtPlayhead = onSplitClip,
                    onTrimClip = onTrimClip,
                    onDeleteClip = onDeleteClip
                )
            }

            item(key = "tool_panel_${uiState.activeToolTab.name}") {
                when (uiState.activeToolTab) {
                    EditorToolTab.AI_INSIGHTS -> AiInsightsPanel(
                        uiState = uiState,
                        onSeekToMs = { ms -> onSeekMs(ms, true) }
                    )

                    EditorToolTab.CAPTIONS -> AdvancedCaptionsStudioPanel(
                        uiState = uiState,
                        onCaptionModeChange = onCaptionModeChange,
                        onRetranscribeAudio = onRetranscribeAudio,
                        onApplySmartAiStyle = onApplySmartAiStyle,
                        onApplyPreset = onApplyCaptionPreset,
                        onUpdateStyle = onUpdateCaptionStyle,
                        onUpdateCaptionFull = onUpdateCaptionFull,
                        onSplitCaptionSegment = onSplitCaptionSegment,
                        onMergeCaptionWithNext = onMergeCaptionWithNext,
                        onAddCaption = onAddCaption,
                        onAutoPunctuateAll = onAutoPunctuateCaptions,
                        onSplitLongCaptions = onSplitLongCaptions,
                        onDeleteCaption = onDeleteCaption,
                        onClearCaptionError = onClearCaptionError,
                        onSeekToMs = { ms -> onSeekMs(ms, true) }
                    )

                    EditorToolTab.MUSIC_MIX -> MusicAndMixPanel(
                        uiState = uiState,
                        onSelectTrack = onSelectMusicTrack,
                        onPreviewMusic = onPreviewMusic,
                        onStopPreview = onStopPreview,
                        onAutoDuckingChange = onAutoDuckingChange,
                        onDuckingStrengthChange = onDuckingStrengthChange,
                        onDialogueVolumeChange = onDialogueVolumeChange,
                        onMusicMasterChange = onMusicMasterChange
                    )

                    EditorToolTab.SOFT_FILTER -> SoftFilterEditorPanel(
                        softFilter = uiState.editor.softFilter,
                        showBeforeFilter = uiState.showBeforeFilter,
                        onEnabledChange = onSoftFilterEnabledChange,
                        onIntensityChange = onSoftFilterIntensityChange,
                        onToggleBeforeAfter = onToggleBeforeAfter
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }

        // Bottom Red & White Studio Tool Dock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .background(GlassFill)
                .border(1.dp, GlassBorder)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            EditorToolTab.entries.forEach { tab ->
                val selected = uiState.activeToolTab == tab
                val icon: ImageVector = when (tab) {
                    EditorToolTab.AI_INSIGHTS -> Icons.Rounded.AutoAwesome
                    EditorToolTab.CAPTIONS -> Icons.Rounded.Subtitles
                    EditorToolTab.MUSIC_MIX -> Icons.Rounded.MusicNote
                    EditorToolTab.SOFT_FILTER -> Icons.Rounded.BlurOn
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) ObsidianElevated else Color.Transparent)
                        .border(
                            width = if (selected) 1.dp else 0.dp,
                            color = if (selected) NeonViolet.copy(alpha = 0.7f) else Color.Transparent,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectToolTab(tab) }
                        .padding(vertical = 7.dp)
                        .testTag("tool_tab_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = if (selected) ElectricPurple else TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) ElectricPurple else TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun PinnedPreviewDeck(
    uiState: ClipGenUiState,
    playheadMsFlow: StateFlow<Long>,
    seekCommandFlow: StateFlow<SeekCommand?>,
    onTogglePlay: () -> Unit,
    onPlaybackEnded: () -> Unit,
    onPauseForLifecycle: () -> Unit,
    onSeekMs: (Long, Boolean) -> Unit,
    onAspectRatioChange: (AspectRatioPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val metadata = uiState.videoMetadata ?: return
    val playheadMs by playheadMsFlow.collectAsStateWithLifecycle()
    val seekCommand by seekCommandFlow.collectAsStateWithLifecycle()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        VideoPreviewStage(
            videoUri = metadata.uri,
            aspectRatio = uiState.editor.aspectRatio,
            isPlaying = uiState.isPlaying,
            playheadMs = playheadMs,
            seekCommand = seekCommand,
            dialogueVolume = uiState.editor.dialogueVolume,
            captions = uiState.editor.captions,
            captionStyle = uiState.editor.captionStyle,
            softFilter = uiState.editor.softFilter,
            showBeforeFilter = uiState.showBeforeFilter,
            onPlayheadUpdated = { pos -> onSeekMs(pos, false) },
            onPlaybackEnded = onPlaybackEnded,
            onTogglePlay = onTogglePlay,
            onPauseForLifecycle = onPauseForLifecycle,
            stageHeight = 216.dp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TimecodeBadge(
                current = formatTimecode(playheadMs),
                total = formatTimecode(metadata.durationMs)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = { onSeekMs((playheadMs - 2000L).coerceAtLeast(0L), true) }
                ) {
                    Icon(Icons.Rounded.Replay5, contentDescription = "Back 2 seconds", tint = TextPrimary)
                }
                IconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(ClipGenBrushes.primaryGradient)
                        .testTag("studio_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                IconButton(
                    onClick = { onSeekMs((playheadMs + 2000L).coerceAtMost(metadata.durationMs), true) }
                ) {
                    Icon(Icons.Rounded.Forward5, contentDescription = "Forward 2 seconds", tint = TextPrimary)
                }
            }

            Surface(
                onClick = {
                    val entries = AspectRatioPreset.entries
                    val nextIdx = (entries.indexOf(uiState.editor.aspectRatio) + 1) % entries.size
                    onAspectRatioChange(entries[nextIdx])
                },
                shape = RoundedCornerShape(10.dp),
                color = ObsidianElevated,
                border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("studio_aspect_ratio_toggle")
            ) {
                Text(
                    text = uiState.editor.aspectRatio.label.substringBefore(' '),
                    style = MaterialTheme.typography.labelLarge,
                    color = CyanGlow,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
    }
}
