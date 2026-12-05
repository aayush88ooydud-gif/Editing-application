package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppScreen
import com.example.ui.screens.EditorStudioScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ProcessingPipelineScreen
import com.example.ui.screens.SoundLibraryScreen
import com.example.ui.theme.ClipGenTheme
import com.example.ui.theme.ObsidianBlack
import com.example.viewmodel.ClipGenViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            ClipGenTheme {
                ClipGenApp()
            }
        }
    }
}

@Composable
private fun ClipGenApp(
    viewModel: ClipGenViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ObsidianBlack,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        when (uiState.currentScreen) {
            AppScreen.HOME -> HomeDashboardScreen(
                uiState = uiState,
                aiStatusNotice = viewModel.aiStatusNotice,
                onVideoSelected = { uri -> viewModel.importAndAnalyzeVideo(uri) },
                onAutoCaptionVideoSelected = { uri ->
                    viewModel.importAndAnalyzeVideo(uri, com.example.model.EditorToolTab.CAPTIONS)
                },
                onLanguageSelected = viewModel::setPreferredLanguage,
                onPlatformPresetSelected = viewModel::selectPresetAndImportHint,
                onOpenSoundLibrary = viewModel::openSoundLibrary,
                onDeleteRecent = viewModel::deleteRecentProject,
                onDismissError = viewModel::clearError,
                onReportError = viewModel::reportError,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )

            AppScreen.ANALYZING -> ProcessingPipelineScreen(
                progress = uiState.analysisProgress,
                onCancel = viewModel::navigateBack,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )

            AppScreen.STUDIO -> EditorStudioScreen(
                uiState = uiState,
                playheadMsFlow = viewModel.playheadMs,
                seekCommandFlow = viewModel.seekCommand,
                aiStatusNotice = viewModel.aiStatusNotice,
                    onBack = viewModel::navigateBack,
                    onUndo = viewModel::undo,
                    onRedo = viewModel::redo,
                    onOpenExport = viewModel::openExportScreen,
                    onDismissAiNotice = viewModel::dismissAiNotice,
                    onTogglePlay = viewModel::togglePlayPause,
                    onSetPlaying = viewModel::setPlaying,
                    onPlaybackEnded = viewModel::onPlaybackEnded,
                    onPauseForLifecycle = viewModel::pauseForLifecycle,
                    onSeekMs = viewModel::updatePlayhead,
                    onToggleBeforeAfter = viewModel::toggleBeforeAfterColor,
                    onAspectRatioChange = viewModel::setAspectRatio,
                    onSplitClip = viewModel::splitClipAtPlayhead,
                    onTrimClip = viewModel::trimClip,
                    onDeleteClip = viewModel::deleteClip,
                    onSelectToolTab = viewModel::setActiveToolTab,
                    onLanguageChange = viewModel::regenerateCaptionsForLanguage,
                    onApplyCaptionPreset = viewModel::applyCaptionPreset,
                    onUpdateCaptionStyle = viewModel::updateCaptionStyle,
                    onUpdateCaption = viewModel::updateCaptionSegment,
                    onAddCaption = { text, source -> viewModel.addCaptionAtPlayhead(text, source) },
                    onAutoPunctuateCaptions = viewModel::autoPunctuateAllCaptions,
                    onDeleteCaption = viewModel::deleteCaption,
                    onPreviewSfx = viewModel::previewSoundEffect,
                    onPreviewMusic = viewModel::previewMusicTrack,
                    onStopPreview = viewModel::stopSoundPreview,
                    onOpenSoundLibrary = viewModel::openSoundLibrary,
                    onAutoRegenerateSfx = viewModel::autoRegenerateSfx,
                    onReplaceSfx = viewModel::replacePlacedSfx,
                    onMoveSfx = viewModel::repositionPlacedSfx,
                    onVolumeSfx = viewModel::updatePlacedSfxVolume,
                    onRemoveSfx = viewModel::removePlacedSfx,
                    onSelectMusicTrack = viewModel::selectMusicTrack,
                    onAutoDuckingChange = viewModel::setAutoDucking,
                    onDuckingStrengthChange = viewModel::setDuckingStrength,
                    onDialogueVolumeChange = viewModel::setDialogueVolume,
                    onSfxMasterChange = viewModel::setSfxMasterVolume,
                    onMusicMasterChange = viewModel::setMusicMasterVolume,
                    onSelectColorPreset = viewModel::selectColorPreset,
                    onUpdateColorGrade = viewModel::updateColorGrade,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )

            AppScreen.EXPORT -> ExportScreen(
                uiState = uiState,
                exportState = exportState,
                onSelectPlatformPreset = viewModel::selectExportPlatformPreset,
                onUpdateConfig = viewModel::updateExportConfig,
                onStartExport = viewModel::startVideoExport,
                onCancelExport = viewModel::cancelVideoExport,
                onBack = viewModel::navigateBack,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )

            AppScreen.SOUND_LIBRARY -> SoundLibraryScreen(
                previewingSoundId = uiState.previewingSoundId,
                hasActiveVideo = uiState.videoMetadata != null,
                selectedMusicTrackId = uiState.editor.musicPlacement.trackId,
                onPreviewSfx = viewModel::previewSoundEffect,
                onPreviewMusic = viewModel::previewMusicTrack,
                onStopPreview = viewModel::stopSoundPreview,
                onAddSfxToTimeline = viewModel::addSfxAtPlayhead,
                onSelectMusicForTimeline = { track -> viewModel.selectMusicTrack(track.id) },
                onBack = viewModel::navigateBack,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
    }
}
