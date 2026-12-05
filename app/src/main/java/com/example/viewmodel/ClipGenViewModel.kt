package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiVideoAnalysisRepository
import com.example.ai.EnglishCaptionProcessor
import com.example.ai.GeminiAiVideoAnalysisRepository
import com.example.ai.GeminiCaptionEngine
import com.example.audio.CaptionPresetsCatalog
import com.example.audio.ProceduralSoundEngine
import com.example.audio.SoundCatalog
import com.example.data.ProjectStore
import com.example.media.SubtitleExporter
import com.example.media.SyncedAudioPreviewController
import com.example.media.VideoExportEngine
import com.example.media.VideoInspector
import com.example.model.AiEditPlan
import com.example.model.AnalysisProgress
import com.example.model.AppScreen
import com.example.model.AspectRatioPreset
import com.example.model.CaptionLanguage
import com.example.model.CaptionMode
import com.example.model.CaptionSegment
import com.example.model.CaptionStyle
import com.example.model.CaptionWord
import com.example.model.ClipSegment
import com.example.model.EditorSnapshot
import com.example.model.EditorToolTab
import com.example.model.ExportConfig
import com.example.model.ExportPlatformPreset
import com.example.model.ExportState
import com.example.model.MusicPlacement
import com.example.model.MusicTrackAsset
import com.example.model.RecentProjectRecord
import com.example.model.SoftFilterSettings
import com.example.model.SubtitleExportArtifact
import com.example.model.SubtitleFileFormat
import com.example.model.VideoMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "ClipGenViewModel"

data class SeekCommand(val positionMs: Long, val nonce: Long)

data class ClipGenUiState(
    val currentScreen: AppScreen = AppScreen.HOME,
    val previousScreen: AppScreen = AppScreen.HOME,
    val recentProjects: List<RecentProjectRecord> = emptyList(),
    val selectedLanguage: CaptionLanguage = CaptionLanguage.AUTO_DETECT,
    val videoMetadata: VideoMetadata? = null,
    val analysisProgress: AnalysisProgress? = null,
    val aiEditPlan: AiEditPlan? = null,
    val errorMessage: String? = null,
    val captionTaskMessage: String? = null,
    val captionErrorMessage: String? = null,
    val isCaptionBusy: Boolean = false,
    val activeToolTab: EditorToolTab = EditorToolTab.CAPTIONS,
    val isPlaying: Boolean = false,
    val showBeforeFilter: Boolean = false,
    val previewingSoundId: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val editor: EditorSnapshot = EditorSnapshot(
        clips = emptyList(),
        captions = emptyList(),
        captionMode = CaptionMode.ENGLISH_TRANSLATION,
        captionStyle = CaptionPresetsCatalog.presets.first { it.presetName == "YouTube Shorts" },
        musicPlacement = MusicPlacement(trackId = null),
        softFilter = SoftFilterSettings()
    ),
    val exportConfig: ExportConfig = ExportConfig(),
    val subtitleExportArtifact: SubtitleExportArtifact? = null,
    val subtitleExportError: String? = null,
    val isAiNoticeDismissed: Boolean = false
)

class ClipGenViewModel(application: Application) : AndroidViewModel(application) {

    private val aiRepository: AiVideoAnalysisRepository = GeminiAiVideoAnalysisRepository(application)
    private val projectStore = ProjectStore(application)
    val soundEngine = ProceduralSoundEngine(application)
    val syncedAudioController = SyncedAudioPreviewController(soundEngine)
    val exportEngine = VideoExportEngine(application, soundEngine)

    private val _uiState = MutableStateFlow(
        ClipGenUiState(recentProjects = projectStore.loadRecentProjects())
    )
    val uiState: StateFlow<ClipGenUiState> = _uiState.asStateFlow()

    private val _playheadMs = MutableStateFlow(0L)
    val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

    private val _seekCommand = MutableStateFlow<SeekCommand?>(null)
    val seekCommand: StateFlow<SeekCommand?> = _seekCommand.asStateFlow()
    private var seekNonce = 0L

    val exportState: StateFlow<ExportState> = exportEngine.exportState

    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()
    private val maxHistory = 35
    private var analysisJob: Job? = null
    private var captionTaskJob: Job? = null
    private var lastContinuousKey: String? = null
    private var lastContinuousTimestampMs: Long = 0L

    val aiStatusNotice: String
        get() = _uiState.value.aiEditPlan?.aiStatusNotice ?: aiRepository.statusNotice
    val isCloudAiConnected: Boolean get() = aiRepository.isCloudAiConnected

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearCaptionError() {
        _uiState.update { it.copy(captionErrorMessage = null) }
    }

    fun reportError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun pauseForLifecycle() {
        soundEngine.stopPreview()
        syncedAudioController.stopBgm()
        if (_uiState.value.isPlaying) {
            _uiState.update { it.copy(isPlaying = false) }
        }
    }

    fun dismissAiNotice() {
        _uiState.update { it.copy(isAiNoticeDismissed = true) }
    }

    fun setPreferredLanguage(language: CaptionLanguage) {
        _uiState.update { it.copy(selectedLanguage = language) }
    }

    fun navigateBack() {
        soundEngine.stopPreview()
        syncedAudioController.stopBgm()
        val current = _uiState.value.currentScreen
        if (current == AppScreen.ANALYZING) {
            analysisJob?.cancel()
            analysisJob = null
        }
        _uiState.update { state ->
            when (state.currentScreen) {
                AppScreen.EXPORT -> {
                    exportEngine.reset()
                    state.copy(
                        currentScreen = AppScreen.STUDIO,
                        subtitleExportArtifact = null,
                        subtitleExportError = null
                    )
                }
                AppScreen.STUDIO, AppScreen.ANALYZING -> state.copy(
                    currentScreen = AppScreen.HOME,
                    analysisProgress = null,
                    isPlaying = false
                )
                AppScreen.HOME -> state
            }
        }
    }

    fun openExportScreen() {
        soundEngine.stopPreview()
        syncedAudioController.stopBgm()
        exportEngine.reset()
        _uiState.update { state ->
            state.copy(
                currentScreen = AppScreen.EXPORT,
                isPlaying = false,
                subtitleExportArtifact = null,
                subtitleExportError = null,
                exportConfig = state.exportConfig.copy(
                    aspectRatio = state.editor.aspectRatio,
                    exportCaptionMode = state.editor.captionMode
                )
            )
        }
    }

    fun selectPresetAndImportHint(preset: ExportPlatformPreset) {
        _uiState.update {
            it.copy(
                exportConfig = it.exportConfig.copy(
                    platformPreset = preset,
                    aspectRatio = preset.aspectRatio,
                    resolution = preset.resolution,
                    quality = preset.quality
                ),
                editor = it.editor.copy(aspectRatio = preset.aspectRatio)
            )
        }
    }

    /**
     * Default Workflow:
     * UPLOAD VIDEO -> ANALYZE AUDIO -> GENERATE ACCURATE TRANSCRIPT -> TRANSLATE TO ENGLISH
     * -> APPLY SMART CAPTION STYLE -> EDIT -> EXPORT.
     */
    fun importAndAnalyzeVideo(
        uri: Uri,
        initialTab: EditorToolTab = EditorToolTab.CAPTIONS
    ) {
        soundEngine.stopPreview()
        syncedAudioController.stopBgm()
        undoStack.clear()
        redoStack.clear()

        try {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
        }

        _playheadMs.value = 0L
        _seekCommand.value = null
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.ANALYZING,
                errorMessage = null,
                captionErrorMessage = null,
                captionTaskMessage = null,
                isCaptionBusy = false,
                isPlaying = false,
                canUndo = false,
                canRedo = false,
                isAiNoticeDismissed = false,
                analysisProgress = AnalysisProgress(
                    stepIndex = 1,
                    totalSteps = 5,
                    stepTitle = "Inspecting Uploaded Video",
                    detail = "Reading container, duration, keyframes, and audio stream...",
                    fraction = 0.08f
                )
            )
        }

        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            try {
                val metadata = VideoInspector.inspectVideo(
                    context = getApplication(),
                    uri = uri
                ) { detail, frac ->
                    _uiState.update {
                        it.copy(
                            analysisProgress = AnalysisProgress(
                                stepIndex = 1,
                                totalSteps = 5,
                                stepTitle = "Inspecting Uploaded Video",
                                detail = detail,
                                fraction = (frac * 0.24f).coerceIn(0.05f, 0.24f)
                            )
                        )
                    }
                }

                val defaultMode = CaptionMode.ENGLISH_TRANSLATION
                val plan = aiRepository.analyzeVideo(
                    metadata = metadata,
                    preferredLanguage = _uiState.value.selectedLanguage,
                    captionMode = defaultMode
                ) { progress ->
                    _uiState.update { it.copy(analysisProgress = progress) }
                }

                // Restore locally saved user caption edits if reopening a previously edited video
                val savedDraft = projectStore.loadCaptionDraft(metadata.uri.toString())
                val resolvedCaptions = if (savedDraft != null && savedDraft.captions.any { it.isEdited }) {
                    savedDraft.captions
                } else {
                    plan.captions
                }
                val resolvedMode = savedDraft?.captionMode ?: defaultMode

                val initialClip = ClipSegment(
                    startMs = 0L,
                    endMs = metadata.durationMs,
                    label = "Main Clip"
                )
                val targetRatio = _uiState.value.editor.aspectRatio
                val chosenStyle = plan.recommendedCaptionStyle ?: _uiState.value.editor.captionStyle
                val initialSnapshot = EditorSnapshot(
                    clips = listOf(initialClip),
                    captions = resolvedCaptions.map {
                        GeminiCaptionEngine.applyCaptionModeToSegment(it, resolvedMode)
                    },
                    captionMode = resolvedMode,
                    captionStyle = chosenStyle,
                    musicPlacement = plan.musicPlacement,
                    softFilter = plan.recommendedSoftFilter,
                    dialogueVolume = 1.0f,
                    musicMasterVolume = 0.52f,
                    aspectRatio = targetRatio
                )

                val updatedRecent = projectStore.upsertProject(
                    RecentProjectRecord(
                        id = UUID.randomUUID().toString(),
                        title = metadata.displayName.substringBeforeLast('.'),
                        uriString = metadata.uri.toString(),
                        durationMs = metadata.durationMs,
                        aspectRatioLabel = targetRatio.label,
                        captionCount = initialSnapshot.captions.size,
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                )
                projectStore.saveCaptionDraft(
                    metadata.uri.toString(),
                    initialSnapshot.captionMode,
                    initialSnapshot.captions
                )

                _playheadMs.value = 0L
                _seekCommand.value = SeekCommand(0L, ++seekNonce)
                _uiState.update {
                    it.copy(
                        currentScreen = AppScreen.STUDIO,
                        videoMetadata = metadata,
                        aiEditPlan = plan,
                        analysisProgress = null,
                        editor = initialSnapshot,
                        recentProjects = updatedRecent,
                        activeToolTab = initialTab,
                        isPlaying = false
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: SecurityException) {
                _uiState.update {
                    it.copy(
                        currentScreen = AppScreen.HOME,
                        analysisProgress = null,
                        errorMessage = "Permission for that video expired. Please re-select it using Upload Video."
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Video import/analysis failed", e)
                _uiState.update {
                    it.copy(
                        currentScreen = AppScreen.HOME,
                        analysisProgress = null,
                        errorMessage = e.localizedMessage
                            ?: "Could not process video audio. Please verify the file and try again."
                    )
                }
            }
        }
    }

    fun deleteRecentProject(id: String) {
        val updated = projectStore.deleteProject(id)
        _uiState.update { it.copy(recentProjects = updated) }
    }

    // --- Playback & Navigation within Studio ---

    fun setActiveToolTab(tab: EditorToolTab) {
        _uiState.update { it.copy(activeToolTab = tab) }
    }

    fun setPlaying(playing: Boolean) {
        if (!playing) syncedAudioController.stopBgm()
        _uiState.update { it.copy(isPlaying = playing) }
    }

    fun togglePlayPause() {
        setPlaying(!_uiState.value.isPlaying)
    }

    fun onPlaybackEnded() {
        val state = _uiState.value
        val trimStart = state.editor.clips.minOfOrNull { it.startMs } ?: 0L
        syncedAudioController.onSeekOrReset()
        _playheadMs.value = trimStart
        _seekCommand.value = SeekCommand(trimStart, ++seekNonce)
        if (!state.isPlaying) {
            syncedAudioController.stopBgm()
        }
    }

    fun updatePlayhead(positionMs: Long, fromScrub: Boolean = false) {
        val state = _uiState.value
        val meta = state.videoMetadata ?: return
        val maxMs = meta.durationMs
        val clamped = positionMs.coerceIn(0L, maxMs)

        if (fromScrub) {
            syncedAudioController.onSeekOrReset()
            _playheadMs.value = clamped
            _seekCommand.value = SeekCommand(clamped, ++seekNonce)
        } else {
            val activeClips = state.editor.clips
            val trimStart = activeClips.minOfOrNull { it.startMs } ?: 0L
            val trimEnd = activeClips.maxOfOrNull { it.endMs } ?: maxMs
            if (state.isPlaying && (clamped < trimStart - 80L || clamped >= trimEnd)) {
                syncedAudioController.onSeekOrReset()
                _playheadMs.value = trimStart
                _seekCommand.value = SeekCommand(trimStart, ++seekNonce)
                return
            }
            _playheadMs.value = clamped
        }

        syncedAudioController.onPlaybackTick(
            positionMs = clamped,
            isPlaying = state.isPlaying,
            captions = state.editor.captions,
            speechActivity = meta.speechActivity,
            videoDurationMs = meta.durationMs,
            musicPlacement = state.editor.musicPlacement,
            musicMasterVolume = state.editor.musicMasterVolume
        )
    }

    fun toggleBeforeAfterFilter() {
        _uiState.update { it.copy(showBeforeFilter = !it.showBeforeFilter) }
    }

    // --- Undo / Redo History Engine with Automatic Local Caption Persistence ---

    private fun persistCaptionsIfLoaded(snapshot: EditorSnapshot) {
        val uri = _uiState.value.videoMetadata?.uri?.toString() ?: return
        projectStore.saveCaptionDraft(uri, snapshot.captionMode, snapshot.captions)
    }

    private fun applyEditorChange(transform: (EditorSnapshot) -> EditorSnapshot) {
        lastContinuousKey = null
        val current = _uiState.value.editor
        val next = transform(current)
        if (next == current) return
        undoStack.addLast(current)
        while (undoStack.size > maxHistory) undoStack.removeFirst()
        redoStack.clear()
        persistCaptionsIfLoaded(next)
        _uiState.update {
            it.copy(
                editor = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
    }

    private fun applyContinuousEditorChange(
        key: String,
        transform: (EditorSnapshot) -> EditorSnapshot
    ) {
        val current = _uiState.value.editor
        val next = transform(current)
        if (next == current) return
        val now = System.currentTimeMillis()
        if (lastContinuousKey != key || now - lastContinuousTimestampMs > 550L) {
            undoStack.addLast(current)
            while (undoStack.size > maxHistory) undoStack.removeFirst()
            redoStack.clear()
            lastContinuousKey = key
        }
        lastContinuousTimestampMs = now
        _uiState.update {
            it.copy(
                editor = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_uiState.value.editor)
        persistCaptionsIfLoaded(previous)
        _uiState.update {
            it.copy(
                editor = previous,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_uiState.value.editor)
        persistCaptionsIfLoaded(next)
        _uiState.update {
            it.copy(
                editor = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    // --- Aspect Ratio, Trim & Split Clips ---

    fun setAspectRatio(ratio: AspectRatioPreset) {
        applyEditorChange { it.copy(aspectRatio = ratio) }
    }

    fun splitClipAtPlayhead() {
        val pos = _playheadMs.value
        applyEditorChange { snap ->
            val targetIdx = snap.clips.indexOfFirst { pos > it.startMs + 350L && pos < it.endMs - 350L }
            if (targetIdx < 0) return@applyEditorChange snap
            val clip = snap.clips[targetIdx]
            val firstHalf = clip.copy(endMs = pos, label = "${clip.label} A")
            val secondHalf = ClipSegment(startMs = pos, endMs = clip.endMs, label = "Clip ${snap.clips.size + 1}")
            val updated = snap.clips.toMutableList().apply {
                this[targetIdx] = firstHalf
                add(targetIdx + 1, secondHalf)
            }
            snap.copy(clips = updated)
        }
    }

    fun trimClip(clipId: String, newStartMs: Long, newEndMs: Long) {
        val maxDur = (_uiState.value.videoMetadata?.durationMs ?: return).coerceAtLeast(400L)
        val safeStart = newStartMs.coerceIn(0L, (maxDur - 400L).coerceAtLeast(0L))
        val minEnd = (safeStart + 400L).coerceAtMost(maxDur)
        val safeEnd = newEndMs.coerceIn(minEnd, maxDur)
        applyEditorChange { snap ->
            snap.copy(
                clips = snap.clips.map {
                    if (it.id == clipId) it.copy(startMs = safeStart, endMs = safeEnd) else it
                }
            )
        }
    }

    fun deleteClip(clipId: String) {
        applyEditorChange { snap ->
            if (snap.clips.size <= 1) return@applyEditorChange snap
            snap.copy(clips = snap.clips.filterNot { it.id == clipId })
        }
    }

    // --- Advanced AI Auto Captions, Modes, Translation & Editing ---

    fun setCaptionMode(mode: CaptionMode) {
        val currentSnap = _uiState.value.editor
        val needsAiTranslation = currentSnap.captions.any { seg ->
            when (mode) {
                CaptionMode.ORIGINAL -> false
                CaptionMode.ENGLISH_TRANSLATION -> seg.englishText.isBlank()
                CaptionMode.HINDI -> seg.hindiText.isBlank()
                CaptionMode.MARATHI -> seg.marathiText.isBlank()
                CaptionMode.HINGLISH -> seg.hinglishText.isBlank()
            }
        }

        // Immediately switch display for segments that already have translations
        applyEditorChange { snap ->
            snap.copy(
                captionMode = mode,
                captions = snap.captions.map { seg ->
                    GeminiCaptionEngine.applyCaptionModeToSegment(seg, mode)
                }
            )
        }

        if (needsAiTranslation && currentSnap.captions.isNotEmpty()) {
            syncAllCaptionTranslations(mode)
        }
    }

    fun syncAllCaptionTranslations(targetMode: CaptionMode = _uiState.value.editor.captionMode) {
        val captions = _uiState.value.editor.captions
        if (captions.isEmpty()) return
        captionTaskJob?.cancel()
        captionTaskJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCaptionBusy = true,
                    captionTaskMessage = "Translating captions to ${targetMode.displayName}...",
                    captionErrorMessage = null
                )
            }
            try {
                val translated = aiRepository.syncTranslations(captions, targetMode)
                applyEditorChange { snap ->
                    snap.copy(captionMode = targetMode, captions = translated)
                }
                _uiState.update { it.copy(isCaptionBusy = false, captionTaskMessage = null) }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.e(TAG, "Translation sync failed", e)
                _uiState.update {
                    it.copy(
                        isCaptionBusy = false,
                        captionTaskMessage = null,
                        captionErrorMessage = "Translation failed: ${e.localizedMessage ?: "Please check network and retry."}"
                    )
                }
            }
        }
    }

    fun retranscribeCurrentVideo(languageHint: CaptionLanguage = _uiState.value.selectedLanguage) {
        val meta = _uiState.value.videoMetadata ?: return
        val activeMode = _uiState.value.editor.captionMode
        _uiState.update { it.copy(selectedLanguage = languageHint) }

        captionTaskJob?.cancel()
        captionTaskJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCaptionBusy = true,
                    captionTaskMessage = "Extracting audio from video...",
                    captionErrorMessage = null
                )
            }
            try {
                val result = aiRepository.transcribeVideoAudio(
                    metadata = meta,
                    preferredLanguage = languageHint,
                    captionMode = activeMode
                ) { detail, _ ->
                    _uiState.update { it.copy(captionTaskMessage = detail) }
                }
                applyEditorChange { snap ->
                    snap.copy(captions = result.segments)
                }
                _uiState.update {
                    it.copy(
                        isCaptionBusy = false,
                        captionTaskMessage = null,
                        aiEditPlan = it.aiEditPlan?.copy(
                            detectedLanguage = result.detectedPrimaryLanguage,
                            overallMood = result.dominantEmotion
                        )
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.e(TAG, "Re-transcription failed", e)
                _uiState.update {
                    it.copy(
                        isCaptionBusy = false,
                        captionTaskMessage = null,
                        captionErrorMessage = e.localizedMessage ?: "Audio transcription failed."
                    )
                }
            }
        }
    }

    fun applySmartAiCaptionStyle() {
        val mood = _uiState.value.aiEditPlan?.overallMood
            ?: _uiState.value.editor.captions.firstOrNull()?.emotion
            ?: com.example.model.SceneEmotion.NEUTRAL
        val (smartStyle, _) = CaptionPresetsCatalog.smartRecommendStyle(mood)
        applyEditorChange { it.copy(captionStyle = smartStyle) }
    }

    fun updateCaptionStyle(transform: (CaptionStyle) -> CaptionStyle) {
        applyContinuousEditorChange("caption_style") { it.copy(captionStyle = transform(it.captionStyle)) }
    }

    fun applyCaptionPreset(preset: CaptionStyle) {
        applyEditorChange { it.copy(captionStyle = preset) }
    }

    /**
     * Updates a caption's text, timing, duration, and individual word-level edits/highlights.
     * In ORIGINAL mode, updates `originalText`/`originalWords`; in translated modes, updates
     * that translation track WITHOUT silently overwriting `originalText`.
     */
    fun updateCaptionSegmentFull(
        id: String,
        newText: String,
        newStartMs: Long,
        newEndMs: Long,
        editedWords: List<CaptionWord>
    ) {
        val maxDur = (_uiState.value.videoMetadata?.durationMs ?: 10_000L).coerceAtLeast(250L)
        val safeStart = newStartMs.coerceIn(0L, (maxDur - 250L).coerceAtLeast(0L))
        val minEnd = (safeStart + 250L).coerceAtMost(maxDur)
        val safeEnd = newEndMs.coerceIn(minEnd, maxDur)
        val trimmedText = newText.trim()
        val finalWords = if (editedWords.isNotEmpty()) {
            editedWords.map { w ->
                val ws = w.startMs.coerceIn(safeStart, safeEnd)
                val we = w.endMs.coerceIn((ws + 40L).coerceAtMost(safeEnd), safeEnd)
                w.copy(startMs = ws, endMs = we)
            }
        } else {
            EnglishCaptionProcessor.buildTimedCaptionWords(trimmedText, safeStart, safeEnd)
        }

        applyEditorChange { snap ->
            val mode = snap.captionMode
            snap.copy(
                captions = snap.captions.map { seg ->
                    if (seg.id != id) seg
                    else {
                        when (mode) {
                            CaptionMode.ORIGINAL -> seg.copy(
                                startMs = safeStart,
                                endMs = safeEnd,
                                text = trimmedText,
                                words = finalWords,
                                originalText = trimmedText,
                                originalWords = finalWords,
                                isEdited = true
                            )
                            CaptionMode.ENGLISH_TRANSLATION -> seg.copy(
                                startMs = safeStart,
                                endMs = safeEnd,
                                text = trimmedText,
                                words = finalWords,
                                englishText = trimmedText,
                                englishWords = finalWords,
                                isEdited = true
                            )
                            CaptionMode.HINDI -> seg.copy(
                                startMs = safeStart,
                                endMs = safeEnd,
                                text = trimmedText,
                                words = finalWords,
                                hindiText = trimmedText,
                                isEdited = true
                            )
                            CaptionMode.MARATHI -> seg.copy(
                                startMs = safeStart,
                                endMs = safeEnd,
                                text = trimmedText,
                                words = finalWords,
                                marathiText = trimmedText,
                                isEdited = true
                            )
                            CaptionMode.HINGLISH -> seg.copy(
                                startMs = safeStart,
                                endMs = safeEnd,
                                text = trimmedText,
                                words = finalWords,
                                hinglishText = trimmedText,
                                isEdited = true
                            )
                        }
                    }
                }.sortedBy { it.startMs }
            )
        }
    }

    fun splitCaptionSegment(id: String) {
        applyEditorChange { snap ->
            val idx = snap.captions.indexOfFirst { it.id == id }
            if (idx < 0) return@applyEditorChange snap
            val seg = snap.captions[idx]
            val words = seg.words.ifEmpty {
                EnglishCaptionProcessor.buildTimedCaptionWords(seg.text, seg.startMs, seg.endMs)
            }
            if (words.size < 2) return@applyEditorChange snap
            val mid = words.size / 2
            val firstWords = words.subList(0, mid)
            val secondWords = words.subList(mid, words.size)
            val segMidMs = (seg.startMs + seg.endMs) / 2L
            val splitTimeMs = if (seg.endMs - seg.startMs >= 400L) {
                firstWords.last().endMs.coerceIn(seg.startMs + 200L, seg.endMs - 200L)
            } else {
                segMidMs.coerceIn(seg.startMs, seg.endMs)
            }
            val firstText = firstWords.joinToString(" ") { it.text }
            val secondText = secondWords.joinToString(" ") { it.text }

            val firstSeg = seg.copy(
                id = UUID.randomUUID().toString(),
                startMs = seg.startMs,
                endMs = splitTimeMs,
                text = firstText,
                words = firstWords,
                originalText = if (snap.captionMode == CaptionMode.ORIGINAL) firstText else seg.originalText,
                originalWords = if (snap.captionMode == CaptionMode.ORIGINAL) firstWords else seg.originalWords,
                englishText = if (snap.captionMode == CaptionMode.ENGLISH_TRANSLATION) firstText else seg.englishText,
                englishWords = if (snap.captionMode == CaptionMode.ENGLISH_TRANSLATION) firstWords else seg.englishWords,
                isEdited = true
            )
            val secondSeg = seg.copy(
                id = UUID.randomUUID().toString(),
                startMs = splitTimeMs,
                endMs = seg.endMs,
                text = secondText,
                words = secondWords,
                originalText = if (snap.captionMode == CaptionMode.ORIGINAL) secondText else seg.originalText,
                originalWords = if (snap.captionMode == CaptionMode.ORIGINAL) secondWords else seg.originalWords,
                englishText = if (snap.captionMode == CaptionMode.ENGLISH_TRANSLATION) secondText else seg.englishText,
                englishWords = if (snap.captionMode == CaptionMode.ENGLISH_TRANSLATION) secondWords else seg.englishWords,
                isEdited = true
            )
            val mutable = snap.captions.toMutableList()
            mutable[idx] = firstSeg
            mutable.add(idx + 1, secondSeg)
            snap.copy(captions = mutable.sortedBy { it.startMs })
        }
    }

    fun mergeCaptionWithNext(id: String) {
        applyEditorChange { snap ->
            val sorted = snap.captions.sortedBy { it.startMs }
            val idx = sorted.indexOfFirst { it.id == id }
            if (idx < 0 || idx >= sorted.lastIndex) return@applyEditorChange snap
            val a = sorted[idx]
            val b = sorted[idx + 1]
            val mergedText = "${a.text.trim()} ${b.text.trim()}".trim()
            val mergedOrig = "${a.originalText.trim()} ${b.originalText.trim()}".trim()
            val mergedEng = "${a.englishText.trim()} ${b.englishText.trim()}".trim()
            val mergedHi = "${a.hindiText.trim()} ${b.hindiText.trim()}".trim()
            val mergedMr = "${a.marathiText.trim()} ${b.marathiText.trim()}".trim()
            val mergedHing = "${a.hinglishText.trim()} ${b.hinglishText.trim()}".trim()

            val merged = a.copy(
                endMs = b.endMs.coerceAtLeast(a.endMs),
                text = mergedText,
                words = (a.words + b.words).ifEmpty {
                    EnglishCaptionProcessor.buildTimedCaptionWords(mergedText, a.startMs, b.endMs)
                },
                originalText = mergedOrig,
                originalWords = (a.originalWords + b.originalWords),
                englishText = mergedEng,
                englishWords = (a.englishWords + b.englishWords),
                hindiText = mergedHi,
                marathiText = mergedMr,
                hinglishText = mergedHing,
                isEdited = true
            )
            val updated = sorted.toMutableList()
            updated[idx] = merged
            updated.removeAt(idx + 1)
            snap.copy(captions = updated)
        }
    }

    fun addCaptionAtPlayhead(text: String, sourceLabel: String? = null) {
        val meta = _uiState.value.videoMetadata ?: return
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return

        val rawWords = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (rawWords.isEmpty()) return
        val chunks = rawWords.chunked(6)
        val safeDuration = meta.durationMs.coerceAtLeast(800L)
        val remainingMs = (safeDuration - _playheadMs.value).coerceAtLeast(1600L)
        val totalSpan = (rawWords.size * 360L).coerceIn(1600L, remainingMs)
        val chunkSpan = (totalSpan / chunks.size.coerceAtLeast(1)).coerceAtLeast(850L)
        var cursor = _playheadMs.value.coerceIn(0L, (safeDuration - 700L).coerceAtLeast(0L))

        val newSegments = chunks.map { chunkWords ->
            val start = cursor.coerceIn(0L, (safeDuration - 450L).coerceAtLeast(0L))
            val end = (start + chunkSpan - 70L).coerceIn((start + 250L).coerceAtMost(safeDuration), safeDuration)
            cursor = (end + 70L).coerceAtMost(safeDuration)
            val lineText = chunkWords.joinToString(" ")
            val timedWords = EnglishCaptionProcessor.buildTimedCaptionWords(lineText, start, end)
            CaptionSegment(
                startMs = start,
                endMs = end,
                text = lineText,
                detectedLanguage = sourceLabel ?: "Spoken",
                words = timedWords,
                originalText = lineText,
                originalWords = timedWords,
                englishText = if (_uiState.value.editor.captionMode == CaptionMode.ENGLISH_TRANSLATION) lineText else "",
                englishWords = if (_uiState.value.editor.captionMode == CaptionMode.ENGLISH_TRANSLATION) timedWords else emptyList(),
                isEdited = true
            )
        }

        applyEditorChange { snap ->
            snap.copy(captions = (snap.captions + newSegments).sortedBy { it.startMs })
        }
    }

    fun autoPunctuateAllCaptions() {
        applyEditorChange { snap ->
            val mode = snap.captionMode
            snap.copy(
                captions = snap.captions.map { seg ->
                    val polished = EnglishCaptionProcessor.polishEnglishCaption(seg.text)
                    val updatedWords = EnglishCaptionProcessor.buildTimedCaptionWords(
                        text = polished,
                        startMs = seg.startMs,
                        endMs = seg.endMs
                    )
                    when (mode) {
                        CaptionMode.ENGLISH_TRANSLATION -> seg.copy(
                            text = polished,
                            words = updatedWords,
                            englishText = polished,
                            englishWords = updatedWords,
                            isEdited = true
                        )
                        CaptionMode.ORIGINAL -> seg.copy(
                            text = polished,
                            words = updatedWords,
                            originalText = polished,
                            originalWords = updatedWords,
                            isEdited = true
                        )
                        else -> seg.copy(text = polished, words = updatedWords, isEdited = true)
                    }
                }
            )
        }
    }

    fun splitLongCaptions() {
        applyEditorChange { snap ->
            snap.copy(
                captions = EnglishCaptionProcessor.splitLongCaptionSegments(
                    segments = snap.captions,
                    maxWordsPerLine = 5
                )
            )
        }
    }

    fun deleteCaption(id: String) {
        applyEditorChange { snap ->
            snap.copy(captions = snap.captions.filterNot { it.id == id })
        }
    }

    // --- Background Music & Audio Mixer ---

    fun previewMusicTrack(track: MusicTrackAsset) {
        _uiState.update { it.copy(previewingSoundId = track.id) }
        soundEngine.previewMusicTrack(track) {
            _uiState.update { state ->
                if (state.previewingSoundId == track.id) state.copy(previewingSoundId = null) else state
            }
        }
    }

    fun stopSoundPreview() {
        soundEngine.stopPreview()
        _uiState.update { it.copy(previewingSoundId = null) }
    }

    fun selectMusicTrack(trackId: String?) {
        applyEditorChange { snap ->
            snap.copy(musicPlacement = snap.musicPlacement.copy(trackId = trackId))
        }
    }

    fun setAutoDucking(enabled: Boolean) {
        applyEditorChange { snap ->
            snap.copy(musicPlacement = snap.musicPlacement.copy(autoDucking = enabled))
        }
    }

    fun setDuckingStrength(strength: Float) {
        applyContinuousEditorChange("duck_strength") { snap ->
            snap.copy(musicPlacement = snap.musicPlacement.copy(duckingStrength = strength.coerceIn(0f, 1f)))
        }
    }

    fun setDialogueVolume(volume: Float) {
        applyContinuousEditorChange("dialogue_vol") { it.copy(dialogueVolume = volume.coerceIn(0f, 1f)) }
    }

    fun setMusicMasterVolume(volume: Float) {
        applyContinuousEditorChange("music_master_vol") { it.copy(musicMasterVolume = volume.coerceIn(0f, 1f)) }
    }

    // --- Soft Filter ---

    fun setSoftFilterEnabled(enabled: Boolean) {
        applyEditorChange { snap ->
            snap.copy(softFilter = snap.softFilter.copy(enabled = enabled))
        }
    }

    fun setSoftFilterIntensity(intensity: Float) {
        applyContinuousEditorChange("soft_filter") { snap ->
            snap.copy(
                softFilter = snap.softFilter.copy(
                    intensity = intensity.coerceIn(0f, 1f),
                    enabled = true
                )
            )
        }
    }

    // --- Export Configuration, MP4 Render & SRT/VTT Export ---

    fun updateExportConfig(transform: (ExportConfig) -> ExportConfig) {
        _uiState.update { it.copy(exportConfig = transform(it.exportConfig)) }
    }

    fun selectExportPlatformPreset(preset: ExportPlatformPreset) {
        _uiState.update {
            it.copy(
                exportConfig = it.exportConfig.copy(
                    platformPreset = preset,
                    aspectRatio = preset.aspectRatio,
                    resolution = preset.resolution,
                    quality = preset.quality
                )
            )
        }
    }

    fun startVideoExport() {
        val state = _uiState.value
        val meta = state.videoMetadata ?: return
        val exportMode = state.exportConfig.exportCaptionMode
        val captionsForExport = state.editor.captions.map { seg ->
            GeminiCaptionEngine.applyCaptionModeToSegment(seg, exportMode)
        }
        exportEngine.startExport(
            scope = viewModelScope,
            metadata = meta,
            clips = state.editor.clips,
            captions = captionsForExport,
            captionStyle = state.editor.captionStyle,
            musicPlacement = state.editor.musicPlacement,
            softFilter = state.editor.softFilter,
            musicMasterVolume = state.editor.musicMasterVolume,
            config = state.exportConfig
        )
    }

    fun exportSubtitles(format: SubtitleFileFormat) {
        val state = _uiState.value
        val meta = state.videoMetadata ?: return
        val mode = state.exportConfig.exportCaptionMode
        viewModelScope.launch {
            _uiState.update { it.copy(subtitleExportError = null) }
            try {
                val artifact = SubtitleExporter.exportSubtitleFile(
                    context = getApplication(),
                    projectTitle = meta.displayName.substringBeforeLast('.'),
                    captions = state.editor.captions,
                    mode = mode,
                    format = format
                )
                _uiState.update { it.copy(subtitleExportArtifact = artifact) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(subtitleExportError = e.localizedMessage ?: "Failed to export ${format.label}.")
                }
            }
        }
    }

    fun cancelVideoExport() {
        exportEngine.cancelExport()
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.stopPreview()
        syncedAudioController.release()
        exportEngine.cancelExport()
    }
}
