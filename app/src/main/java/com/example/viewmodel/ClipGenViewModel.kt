package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiVideoAnalysisRepository
import com.example.ai.PlaceholderAiVideoAnalysisRepository
import com.example.audio.ProceduralSoundEngine
import com.example.audio.SoundCatalog
import com.example.data.ProjectStore
import com.example.media.SyncedAudioPreviewController
import com.example.media.VideoExportEngine
import com.example.media.VideoInspector
import com.example.model.AiEditPlan
import com.example.model.AnalysisProgress
import com.example.model.AppScreen
import com.example.model.AspectRatioPreset
import com.example.model.CaptionAnimation
import com.example.model.CaptionFontOption
import com.example.model.CaptionLanguage
import com.example.model.CaptionPosition
import com.example.model.CaptionSegment
import com.example.model.CaptionStyle
import com.example.model.CaptionWord
import com.example.model.ClipSegment
import com.example.model.ColorGradePreset
import com.example.model.ColorGradeSettings
import com.example.model.EditorSnapshot
import com.example.model.EditorToolTab
import com.example.model.ExportConfig
import com.example.model.ExportPlatformPreset
import com.example.model.ExportQuality
import com.example.model.ExportResolution
import com.example.model.ExportState
import com.example.model.MusicPlacement
import com.example.model.MusicTrackAsset
import com.example.model.PlacedSoundEffect
import com.example.model.RecentProjectRecord
import com.example.model.SoundCategory
import com.example.model.SoundEffectAsset
import com.example.model.VideoMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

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
    val activeToolTab: EditorToolTab = EditorToolTab.AI_INSIGHTS,
    val isPlaying: Boolean = false,
    val showBeforeColor: Boolean = false,
    val previewingSoundId: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val editor: EditorSnapshot = EditorSnapshot(
        clips = emptyList(),
        captions = emptyList(),
        captionStyle = SoundCatalog.captionStylePresets.first(),
        placedSfx = emptyList(),
        musicPlacement = MusicPlacement(trackId = null),
        colorGrade = ColorGradeSettings()
    ),
    val exportConfig: ExportConfig = ExportConfig(),
    val isAiNoticeDismissed: Boolean = false
)

class ClipGenViewModel(application: Application) : AndroidViewModel(application) {

    private val aiRepository: AiVideoAnalysisRepository = PlaceholderAiVideoAnalysisRepository()
    private val projectStore = ProjectStore(application)
    val soundEngine = ProceduralSoundEngine(application)
    val syncedAudioController = SyncedAudioPreviewController(soundEngine)
    val exportEngine = VideoExportEngine(application, soundEngine)

    private val _uiState = MutableStateFlow(
        ClipGenUiState(recentProjects = projectStore.loadRecentProjects())
    )
    val uiState: StateFlow<ClipGenUiState> = _uiState.asStateFlow()

    // Dedicated high-frequency playhead flow so 20Hz playback ticks never recompose tool panels/sliders
    private val _playheadMs = MutableStateFlow(0L)
    val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

    // Explicit user-driven seek commands so ExoPlayer never enters a seek feedback loop
    private val _seekCommand = MutableStateFlow<SeekCommand?>(null)
    val seekCommand: StateFlow<SeekCommand?> = _seekCommand.asStateFlow()
    private var seekNonce = 0L

    val exportState: StateFlow<ExportState> = exportEngine.exportState

    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()
    private val maxHistory = 30
    private var analysisJob: Job? = null
    private var lastContinuousKey: String? = null
    private var lastContinuousTimestampMs: Long = 0L

    val aiStatusNotice: String get() = aiRepository.statusNotice
    val isCloudAiConnected: Boolean get() = aiRepository.isCloudAiConnected

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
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

    fun openSoundLibrary() {
        soundEngine.stopPreview()
        syncedAudioController.stopBgm()
        _uiState.update {
            it.copy(
                previousScreen = it.currentScreen,
                currentScreen = AppScreen.SOUND_LIBRARY,
                isPlaying = false
            )
        }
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
                AppScreen.SOUND_LIBRARY -> state.copy(currentScreen = state.previousScreen)
                AppScreen.EXPORT -> {
                    exportEngine.reset()
                    state.copy(currentScreen = AppScreen.STUDIO)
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
                exportConfig = state.exportConfig.copy(aspectRatio = state.editor.aspectRatio)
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
     * Step 1 -> Steps 2..6: Inspect uploaded MP4/MOV/WebM video and execute the AI editing pipeline.
     */
    fun importAndAnalyzeVideo(
        uri: Uri,
        initialTab: EditorToolTab = EditorToolTab.AI_INSIGHTS
    ) {
        soundEngine.stopPreview()
        syncedAudioController.stopBgm()
        undoStack.clear()
        redoStack.clear()

        // Try persisting read permission for SAF documents if available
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
                isPlaying = false,
                canUndo = false,
                canRedo = false,
                analysisProgress = AnalysisProgress(
                    stepIndex = 1,
                    stepTitle = "Inspecting Uploaded Video",
                    detail = "Reading codec, duration, keyframes, and audio waveform...",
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
                                stepTitle = "Inspecting Uploaded Video",
                                detail = detail,
                                fraction = (frac * 0.22f).coerceIn(0.05f, 0.22f)
                            )
                        )
                    }
                }

                val plan = aiRepository.analyzeVideo(
                    metadata = metadata,
                    preferredLanguage = _uiState.value.selectedLanguage
                ) { progress ->
                    _uiState.update { it.copy(analysisProgress = progress) }
                }

                val initialClip = ClipSegment(
                    startMs = 0L,
                    endMs = metadata.durationMs,
                    label = "Main Clip"
                )
                val targetRatio = _uiState.value.editor.aspectRatio
                val initialSnapshot = EditorSnapshot(
                    clips = listOf(initialClip),
                    captions = plan.captions,
                    captionStyle = _uiState.value.editor.captionStyle,
                    placedSfx = plan.placedSfx,
                    musicPlacement = plan.musicPlacement,
                    colorGrade = plan.recommendedColorGrade,
                    dialogueVolume = 1.0f,
                    sfxMasterVolume = 0.85f,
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
                        captionCount = plan.captions.size,
                        sfxCount = plan.placedSfx.size,
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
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
                _uiState.update {
                    it.copy(
                        currentScreen = AppScreen.HOME,
                        analysisProgress = null,
                        errorMessage = "Could not load video: ${e.localizedMessage ?: "Unsupported or inaccessible file."}"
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
            // Respect active trim range during continuous playback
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
            placedSfx = state.editor.placedSfx,
            captions = state.editor.captions,
            speechActivity = meta.speechActivity,
            videoDurationMs = meta.durationMs,
            musicPlacement = state.editor.musicPlacement,
            sfxMasterVolume = state.editor.sfxMasterVolume,
            musicMasterVolume = state.editor.musicMasterVolume
        )
    }

    fun toggleBeforeAfterColor() {
        _uiState.update { it.copy(showBeforeColor = !it.showBeforeColor) }
    }

    // --- Undo / Redo History Engine ---

    private fun applyEditorChange(transform: (EditorSnapshot) -> EditorSnapshot) {
        lastContinuousKey = null
        val current = _uiState.value.editor
        val next = transform(current)
        if (next == current) return
        undoStack.addLast(current)
        while (undoStack.size > maxHistory) undoStack.removeFirst()
        redoStack.clear()
        _uiState.update {
            it.copy(
                editor = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
    }

    /**
     * Coalesces rapid continuous slider updates (volume, ducking, color, font size) into a single
     * Undo checkpoint so dragging sliders stays smooth and preserves meaningful Undo history.
     */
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
        val maxDur = _uiState.value.videoMetadata?.durationMs ?: return
        val safeStart = newStartMs.coerceIn(0L, (maxDur - 400L).coerceAtLeast(0L))
        val safeEnd = newEndMs.coerceIn(safeStart + 400L, maxDur)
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

    // --- Captions Editing & Styling ---

    fun regenerateCaptionsForLanguage(language: CaptionLanguage) {
        val meta = _uiState.value.videoMetadata ?: return
        _uiState.update { it.copy(selectedLanguage = language) }
        viewModelScope.launch {
            val newCaptions = aiRepository.generateCaptions(meta, language)
            applyEditorChange { it.copy(captions = newCaptions) }
        }
    }

    fun updateCaptionStyle(transform: (CaptionStyle) -> CaptionStyle) {
        applyContinuousEditorChange("caption_style") { it.copy(captionStyle = transform(it.captionStyle)) }
    }

    fun applyCaptionPreset(preset: CaptionStyle) {
        applyEditorChange { it.copy(captionStyle = preset) }
    }

    fun updateCaptionSegment(
        id: String,
        newText: String,
        newStartMs: Long,
        newEndMs: Long,
        highlightedKeywords: Set<String>
    ) {
        val maxDur = _uiState.value.videoMetadata?.durationMs ?: 10_000L
        val safeStart = newStartMs.coerceIn(0L, (maxDur - 250L).coerceAtLeast(0L))
        val safeEnd = newEndMs.coerceIn(safeStart + 250L, maxDur)
        val rawWords = newText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val slot = ((safeEnd - safeStart) / rawWords.size.coerceAtLeast(1)).coerceAtLeast(60L)
        val words = rawWords.mapIndexed { idx, w ->
            val wStart = safeStart + idx * slot
            val wEnd = (wStart + slot).coerceAtMost(safeEnd)
            val clean = w.trim(',', '.', '!', '?')
            CaptionWord(
                text = w,
                startMs = wStart,
                endMs = wEnd,
                isImportant = highlightedKeywords.any { it.equals(clean, ignoreCase = true) }
            )
        }
        applyEditorChange { snap ->
            snap.copy(
                captions = snap.captions.map { seg ->
                    if (seg.id == id) {
                        seg.copy(startMs = safeStart, endMs = safeEnd, text = newText.trim(), words = words)
                    } else seg
                }.sortedBy { it.startMs }
            )
        }
    }

    fun addCaptionAtPlayhead(text: String, sourceLabel: String? = null) {
        val meta = _uiState.value.videoMetadata ?: return
        val cleaned = autoFormatCaptionText(text)
        val rawWords = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (rawWords.isEmpty()) return

        // Split long dictated speech cleanly into punchy short-form 6-word caption chunks
        val chunks = rawWords.chunked(6)
        val totalSpan = (rawWords.size * 380L).coerceIn(1800L, (meta.durationMs - _playheadMs.value).coerceAtLeast(1400L))
        val chunkSpan = (totalSpan / chunks.size).coerceAtLeast(900L)
        var cursor = _playheadMs.value.coerceIn(0L, (meta.durationMs - 800L).coerceAtLeast(0L))

        val newSegments = chunks.map { chunkWords ->
            val start = cursor.coerceAtMost((meta.durationMs - 500L).coerceAtLeast(0L))
            val end = (start + chunkSpan - 80L).coerceAtMost(meta.durationMs)
            cursor = (end + 80L).coerceAtMost(meta.durationMs)
            val slot = ((end - start) / chunkWords.size).coerceAtLeast(80L)
            val longestIdx = chunkWords.indices.maxByOrNull { chunkWords[it].length } ?: chunkWords.lastIndex
            val words = chunkWords.mapIndexed { idx, w ->
                CaptionWord(
                    text = w,
                    startMs = start + idx * slot,
                    endMs = (start + (idx + 1) * slot).coerceAtMost(end),
                    isImportant = idx == longestIdx || w.endsWith("!") || w.endsWith("?")
                )
            }
            CaptionSegment(
                startMs = start,
                endMs = end,
                text = chunkWords.joinToString(" "),
                detectedLanguage = sourceLabel ?: _uiState.value.selectedLanguage.displayName,
                words = words
            )
        }

        applyEditorChange { snap ->
            snap.copy(captions = (snap.captions + newSegments).sortedBy { it.startMs })
        }
    }

    fun autoPunctuateAllCaptions() {
        applyEditorChange { snap ->
            snap.copy(
                captions = snap.captions.map { seg ->
                    val formatted = autoFormatCaptionText(seg.text)
                    val rawWords = formatted.split(Regex("\\s+")).filter { it.isNotBlank() }
                    val slot = ((seg.endMs - seg.startMs) / rawWords.size.coerceAtLeast(1)).coerceAtLeast(60L)
                    val longestIdx = rawWords.indices.maxByOrNull { rawWords[it].length } ?: 0
                    val updatedWords = rawWords.mapIndexed { idx, w ->
                        CaptionWord(
                            text = w,
                            startMs = seg.startMs + idx * slot,
                            endMs = (seg.startMs + (idx + 1) * slot).coerceAtMost(seg.endMs),
                            isImportant = idx == longestIdx || w.endsWith("!") || w.endsWith("?")
                        )
                    }
                    seg.copy(text = formatted, words = updatedWords)
                }
            )
        }
    }

    private fun autoFormatCaptionText(raw: String): String {
        val trimmed = raw.trim().replace(Regex("\\s+"), " ")
        if (trimmed.isEmpty()) return ""
        val capitalized = trimmed.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        val lastChar = capitalized.last()
        return if (lastChar == '.' || lastChar == '!' || lastChar == '?' || lastChar == '।') {
            capitalized
        } else {
            "$capitalized."
        }
    }

    fun deleteCaption(id: String) {
        applyEditorChange { snap ->
            snap.copy(captions = snap.captions.filterNot { it.id == id })
        }
    }

    // --- Sound Effects Management & Library Preview ---

    fun previewSoundEffect(asset: SoundEffectAsset) {
        _uiState.update { it.copy(previewingSoundId = asset.id) }
        soundEngine.previewSoundEffect(asset) {
            _uiState.update { state ->
                if (state.previewingSoundId == asset.id) state.copy(previewingSoundId = null) else state
            }
        }
    }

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

    fun addSfxAtPlayhead(asset: SoundEffectAsset) {
        val meta = _uiState.value.videoMetadata ?: return
        val ts = _playheadMs.value.coerceIn(0L, (meta.durationMs - 200L).coerceAtLeast(0L))
        val placed = PlacedSoundEffect(
            assetId = asset.id,
            assetName = asset.name,
            category = asset.category,
            timestampMs = ts,
            durationMs = asset.durationMs,
            volume = 0.78f,
            placementReason = "Added manually at playhead"
        )
        applyEditorChange { snap ->
            snap.copy(placedSfx = (snap.placedSfx + placed).sortedBy { it.timestampMs })
        }
    }

    fun replacePlacedSfx(placedId: String, newAsset: SoundEffectAsset) {
        applyEditorChange { snap ->
            snap.copy(
                placedSfx = snap.placedSfx.map { sfx ->
                    if (sfx.id == placedId) {
                        sfx.copy(
                            assetId = newAsset.id,
                            assetName = newAsset.name,
                            category = newAsset.category,
                            durationMs = newAsset.durationMs,
                            placementReason = "Replaced with ${newAsset.name}"
                        )
                    } else sfx
                }
            )
        }
    }

    fun repositionPlacedSfx(placedId: String, newTimestampMs: Long) {
        val maxDur = _uiState.value.videoMetadata?.durationMs ?: return
        val clamped = newTimestampMs.coerceIn(0L, (maxDur - 200L).coerceAtLeast(0L))
        applyEditorChange { snap ->
            snap.copy(
                placedSfx = snap.placedSfx.map {
                    if (it.id == placedId) it.copy(timestampMs = clamped) else it
                }.sortedBy { it.timestampMs }
            )
        }
    }

    fun updatePlacedSfxVolume(placedId: String, volume: Float) {
        applyContinuousEditorChange("sfx_vol_$placedId") { snap ->
            snap.copy(
                placedSfx = snap.placedSfx.map {
                    if (it.id == placedId) it.copy(volume = volume.coerceIn(0f, 1f)) else it
                }
            )
        }
    }

    fun removePlacedSfx(placedId: String) {
        applyEditorChange { snap ->
            snap.copy(placedSfx = snap.placedSfx.filterNot { it.id == placedId })
        }
    }

    fun autoRegenerateSfx() {
        val meta = _uiState.value.videoMetadata ?: return
        val scenes = _uiState.value.aiEditPlan?.scenes.orEmpty()
        val captions = _uiState.value.editor.captions
        viewModelScope.launch {
            val fresh = aiRepository.generateContextAwareSfx(meta, scenes, captions)
            applyEditorChange { it.copy(placedSfx = fresh) }
        }
    }

    // --- Background Music & Audio Mixer ---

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

    fun setSfxMasterVolume(volume: Float) {
        applyContinuousEditorChange("sfx_master_vol") { it.copy(sfxMasterVolume = volume.coerceIn(0f, 1f)) }
    }

    fun setMusicMasterVolume(volume: Float) {
        applyContinuousEditorChange("music_master_vol") { it.copy(musicMasterVolume = volume.coerceIn(0f, 1f)) }
    }

    // --- Color Grading ---

    fun selectColorPreset(preset: ColorGradePreset) {
        applyEditorChange { snap ->
            snap.copy(
                colorGrade = ColorGradeSettings(
                    preset = preset,
                    exposure = preset.exposure,
                    contrast = preset.contrast,
                    saturation = preset.saturation,
                    warmth = preset.warmth,
                    preserveSkinTones = preset.preserveSkinTones,
                    enabled = true
                )
            )
        }
    }

    fun updateColorGrade(transform: (ColorGradeSettings) -> ColorGradeSettings) {
        applyContinuousEditorChange("color_grade") { snap -> snap.copy(colorGrade = transform(snap.colorGrade)) }
    }

    // --- Export Configuration & Execution ---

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
        exportEngine.startExport(
            scope = viewModelScope,
            metadata = meta,
            clips = state.editor.clips,
            captions = state.editor.captions,
            captionStyle = state.editor.captionStyle,
            placedSfx = state.editor.placedSfx,
            musicPlacement = state.editor.musicPlacement,
            colorGrade = state.editor.colorGrade,
            sfxMasterVolume = state.editor.sfxMasterVolume,
            musicMasterVolume = state.editor.musicMasterVolume,
            config = state.exportConfig
        )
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
