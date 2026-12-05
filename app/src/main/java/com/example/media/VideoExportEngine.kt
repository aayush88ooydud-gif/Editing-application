package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.R
import com.example.audio.ProceduralSoundEngine
import com.example.model.AspectRatioPreset
import com.example.model.CaptionFontOption
import com.example.model.CaptionPosition
import com.example.model.CaptionSegment
import com.example.model.CaptionStyle
import com.example.model.ClipSegment
import com.example.model.ColorGradeSettings
import com.example.model.ExportConfig
import com.example.model.ExportState
import com.example.model.MusicPlacement
import com.example.model.VideoMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Real on-device video rendering and export engine powered by Jetpack Media3 Transformer.
 * Supports multi-clip trim/split sequences, 9:16 / 16:9 / 1:1 presentation scaling up to 1080p,
 * GPU color grading effects, dynamic burned-in animated captions via BitmapOverlay,
 * and mixed SFX + ducked background music WAV composition.
 */
@OptIn(UnstableApi::class)
class VideoExportEngine(
    private val context: Context,
    private val soundEngine: ProceduralSoundEngine
) {
    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeTransformer: Transformer? = null
    private var progressRunnable: Runnable? = null
    private var prepJob: Job? = null

    fun reset() {
        cancelExport()
        _exportState.value = ExportState.Idle
    }

    fun cancelExport() {
        prepJob?.cancel()
        prepJob = null
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
        try {
            activeTransformer?.cancel()
        } catch (_: Exception) {
        }
        activeTransformer = null
    }

    fun startExport(
        scope: CoroutineScope,
        metadata: VideoMetadata,
        clips: List<ClipSegment>,
        captions: List<CaptionSegment>,
        captionStyle: CaptionStyle,
        musicPlacement: MusicPlacement,
        colorGrade: ColorGradeSettings,
        musicMasterVolume: Float,
        config: ExportConfig
    ) {
        cancelExport()
        _exportState.value = ExportState.Running("Preparing timeline & audio mix...", 0.04f)

        prepJob = scope.launch {
            try {
                val validClips = clips.filter { it.durationMs >= 250L }.ifEmpty {
                    listOf(ClipSegment(startMs = 0L, endMs = metadata.durationMs, label = "Clip 1"))
                }
                val totalExportDurationMs = validClips.sumOf { it.durationMs }.coerceAtLeast(500L)
                val firstClipOffsetMs = validClips.first().startMs
                val remappedCaptions = captions.mapNotNull { cap ->
                    val newStart = (cap.startMs - firstClipOffsetMs).coerceAtLeast(0L)
                    val newEnd = (cap.endMs - firstClipOffsetMs).coerceAtMost(totalExportDurationMs)
                    if (newEnd > newStart + 100L) {
                        cap.copy(
                            startMs = newStart,
                            endMs = newEnd,
                            words = cap.words.map { w ->
                                w.copy(
                                    startMs = (w.startMs - firstClipOffsetMs).coerceIn(newStart, newEnd),
                                    endMs = (w.endMs - firstClipOffsetMs).coerceIn(newStart, newEnd)
                                )
                            }
                        )
                    } else null
                }

                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val outputFile = File(exportDir, "ClipGen_${config.platformPreset.name}_$timestamp.mp4")
                if (outputFile.exists()) outputFile.delete()

                // 1. Render adaptive ducked BGM mix into a WAV file if enabled
                val shouldMixExtraAudio = config.includeAudioMix && musicPlacement.trackId != null
                val mixedAudioWav: File? = if (shouldMixExtraAudio) {
                    _exportState.value = ExportState.Running("Mixing adaptive ducked background music...", 0.12f)
                    val wavFile = File(exportDir, "mix_$timestamp.wav")
                    soundEngine.renderTimelineAudioMixWav(
                        outputFile = wavFile,
                        totalDurationMs = totalExportDurationMs,
                        musicPlacement = musicPlacement,
                        musicMasterVolume = musicMasterVolume,
                        speechActivity = metadata.speechActivity,
                        sourceDurationMs = metadata.durationMs
                    )
                } else null

                // 2. Compute exact target resolution for chosen aspect ratio & resolution tier
                val (targetW, targetH) = computeOutputDimensions(config)

                // 3. Build GPU video effects list
                val videoEffects = mutableListOf<Effect>()
                videoEffects.add(
                    Presentation.createForWidthAndHeight(
                        targetW,
                        targetH,
                        Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                    )
                )

                if (colorGrade.enabled) {
                    if (kotlin.math.abs(colorGrade.contrast) > 0.01f) {
                        videoEffects.add(Contrast(colorGrade.contrast.coerceIn(-0.9f, 0.9f)))
                    }
                    if (kotlin.math.abs(colorGrade.saturation) > 0.01f) {
                        val satDelta = (colorGrade.saturation * 80f).coerceIn(-90f, 90f)
                        videoEffects.add(
                            HslAdjustment.Builder()
                                .adjustSaturation(satDelta)
                                .build()
                        )
                    }
                    val expFactor = (1f + colorGrade.exposure * 0.6f).coerceIn(0.55f, 1.55f)
                    val warmShift = colorGrade.warmth * if (colorGrade.preserveSkinTones) 0.14f else 0.22f
                    val rScale = (expFactor + warmShift).coerceIn(0.4f, 1.8f)
                    val gScale = (expFactor + warmShift * 0.2f).coerceIn(0.4f, 1.8f)
                    val bScale = (expFactor - warmShift).coerceIn(0.4f, 1.8f)
                    if (kotlin.math.abs(rScale - 1f) > 0.01f ||
                        kotlin.math.abs(gScale - 1f) > 0.01f ||
                        kotlin.math.abs(bScale - 1f) > 0.01f
                    ) {
                        videoEffects.add(
                            RgbAdjustment.Builder()
                                .setRedScale(rScale)
                                .setGreenScale(gScale)
                                .setBlueScale(bScale)
                                .build()
                        )
                    }
                }

                if (config.burnCaptions && remappedCaptions.isNotEmpty()) {
                    val captionOverlay = DynamicCaptionBitmapOverlay(
                        context = context,
                        captions = remappedCaptions,
                        style = captionStyle,
                        videoWidth = targetW,
                        videoHeight = targetH
                    )
                    videoEffects.add(OverlayEffect(listOf(captionOverlay)))
                }

                val clipEffects = Effects(emptyList(), videoEffects)

                val editedVideoItems = validClips.map { clip ->
                    val mediaItem = MediaItem.Builder()
                        .setUri(metadata.uri)
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(clip.startMs)
                                .setEndPositionMs(clip.endMs)
                                .build()
                        )
                        .build()
                    EditedMediaItem.Builder(mediaItem)
                        .setEffects(clipEffects)
                        .build()
                }

                val videoSequence = EditedMediaItemSequence.Builder(editedVideoItems).build()
                val sequences = mutableListOf(videoSequence)

                if (mixedAudioWav != null && mixedAudioWav.exists() && mixedAudioWav.length() > 44L) {
                    val audioItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(mixedAudioWav)))
                        .setRemoveVideo(true)
                        .build()
                    val audioSequence = EditedMediaItemSequence.Builder(listOf(audioItem)).build()
                    sequences.add(audioSequence)
                }

                val composition = Composition.Builder(sequences).build()

                // 4. Start Media3 Transformer on the main thread (Media3 requirement)
                withContext(Dispatchers.Main) {
                    _exportState.value = ExportState.Running("Rendering ${config.resolution.label} video...", 0.18f)

                    val transformer = Transformer.Builder(context)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                stopPolling()
                                activeTransformer = null
                                scope.launch {
                                    try {
                                        val savedPath = copyToDeviceGallery(outputFile)
                                        val shareUri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            outputFile
                                        )
                                        mixedAudioWav?.delete()
                                        _exportState.value = ExportState.Completed(
                                            outputPath = outputFile.absolutePath,
                                            shareUri = shareUri,
                                            galleryDisplayPath = savedPath,
                                            fileSizeBytes = outputFile.length(),
                                            durationMs = totalExportDurationMs
                                        )
                                    } catch (e: Exception) {
                                        mixedAudioWav?.delete()
                                        _exportState.value = ExportState.Error(
                                            e.localizedMessage ?: "Export rendered but could not be saved."
                                        )
                                    }
                                }
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                stopPolling()
                                activeTransformer = null
                                mixedAudioWav?.delete()
                                _exportState.value = ExportState.Error(
                                    exportException.localizedMessage
                                        ?: "Video export failed (${exportException.errorCodeName})."
                                )
                            }
                        })
                        .build()

                    activeTransformer = transformer
                    transformer.start(composition, outputFile.absolutePath)
                    startPollingProgress(transformer)
                }
            } catch (e: Exception) {
                _exportState.value = ExportState.Error(
                    e.localizedMessage ?: "Failed to prepare video export."
                )
            }
        }
    }

    private fun startPollingProgress(transformer: Transformer) {
        val holder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                val state = try {
                    transformer.getProgress(holder)
                } catch (_: Exception) {
                    Transformer.PROGRESS_STATE_NOT_STARTED
                }
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val mapped = 0.18f + (holder.progress / 100f) * 0.80f
                    _exportState.value = ExportState.Running(
                        stage = "Encoding video & audio (${holder.progress}%)...",
                        progressFraction = mapped.coerceIn(0.18f, 0.98f)
                    )
                }
                if (activeTransformer === transformer) {
                    mainHandler.postDelayed(this, 250L)
                }
            }
        }
        progressRunnable = runnable
        mainHandler.postDelayed(runnable, 250L)
    }

    private fun stopPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    private fun computeOutputDimensions(config: ExportConfig): Pair<Int, Int> {
        val shortSide = config.resolution.shortSidePx
        return when (config.aspectRatio) {
            AspectRatioPreset.VERTICAL_9_16 -> {
                val h = ((shortSide * 16) / 9) and 0xFFFFFFFE.toInt()
                shortSide to h
            }
            AspectRatioPreset.LANDSCAPE_16_9 -> {
                val w = ((shortSide * 16) / 9) and 0xFFFFFFFE.toInt()
                w to shortSide
            }
            AspectRatioPreset.SQUARE_1_1 -> shortSide to shortSide
        }
    }

    private suspend fun copyToDeviceGallery(sourceFile: File): String = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, sourceFile.name)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/ClipGenAIPro")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        sourceFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return@withContext "Movies/ClipGenAIPro/${sourceFile.name}"
                }
            } catch (_: Exception) {
            }
        }
        sourceFile.absolutePath
    }
}

/**
 * Dynamic Media3 BitmapOverlay that burns synchronized word-highlighted captions directly into
 * exported video frames with zero per-frame allocations when text hasn't changed.
 */
@OptIn(UnstableApi::class)
private class DynamicCaptionBitmapOverlay(
    context: Context,
    private val captions: List<CaptionSegment>,
    private val style: CaptionStyle,
    private val videoWidth: Int,
    private val videoHeight: Int
) : BitmapOverlay() {

    private val bitmap: Bitmap = Bitmap.createBitmap(
        videoWidth.coerceIn(360, 1080),
        videoHeight.coerceIn(360, 1920),
        Bitmap.Config.ARGB_8888
    )
    private val canvas = Canvas(bitmap)
    private var lastRenderKey: String = "__init__"

    private val typeface: Typeface = try {
        val fontRes = when (style.font) {
            CaptionFontOption.SPACE_GROTESK -> R.font.space_grotesk
            CaptionFontOption.MONTSERRAT -> R.font.montserrat
            CaptionFontOption.BANGERS -> R.font.bangers
            CaptionFontOption.PLUS_JAKARTA -> R.font.plus_jakarta_sans
            CaptionFontOption.JETBRAINS_MONO -> R.font.jetbrains_mono
        }
        ResourcesCompat.getFont(context, fontRes) ?: Typeface.DEFAULT_BOLD
    } catch (_: Exception) {
        Typeface.DEFAULT_BOLD
    }

    private val isDarkText: Boolean = run {
        val c = style.textColorArgb.toInt()
        val lum = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0
        lum < 0.45
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = Typeface.create(this@DynamicCaptionBitmapOverlay.typeface, Typeface.BOLD)
        textSize = (this@DynamicCaptionBitmapOverlay.style.fontSizeSp / 360f) * bitmap.width * 0.92f
        if (!isDarkText) {
            setShadowLayer(8f, 0f, 3f, Color.argb(210, 0, 0, 0))
        }
    }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = this@DynamicCaptionBitmapOverlay.style.backgroundColorArgb.toInt()
    }

    private val pillStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.style = Paint.Style.STROKE
        strokeWidth = (bitmap.width * 0.0045f).coerceAtLeast(2f)
        color = Color.argb(220, 220, 38, 38)
    }

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val timeMs = presentationTimeUs / 1000L
        val activeCaption = captions.firstOrNull { timeMs in it.startMs..it.endMs }
        val activeWordIdx = activeCaption?.words?.indexOfFirst { timeMs in it.startMs..it.endMs } ?: -1
        val renderKey = "${activeCaption?.id ?: "none"}:$activeWordIdx"

        if (renderKey != lastRenderKey) {
            lastRenderKey = renderKey
            bitmap.eraseColor(Color.TRANSPARENT)
            if (activeCaption != null) {
                drawCaption(activeCaption, activeWordIdx)
            }
        }
        return bitmap
    }

    private fun drawCaption(caption: CaptionSegment, activeWordIdx: Int) {
        val words = if (caption.words.isNotEmpty()) {
            caption.words.map { w ->
                val txt = if (style.uppercase) w.text.uppercase() else w.text
                txt to w.isImportant
            }
        } else {
            val txt = if (style.uppercase) caption.text.uppercase() else caption.text
            txt.split(" ").filter { it.isNotBlank() }.map { it to false }
        }
        if (words.isEmpty()) return

        val maxLineWidth = bitmap.width * 0.84f
        val spaceW = textPaint.measureText(" ")
        val lines = mutableListOf<MutableList<Triple<String, Boolean, Int>>>()
        var currentLine = mutableListOf<Triple<String, Boolean, Int>>()
        var currentWidth = 0f

        words.forEachIndexed { idx, (word, important) ->
            val w = textPaint.measureText(word)
            if (currentLine.isNotEmpty() && currentWidth + spaceW + w > maxLineWidth) {
                lines.add(currentLine)
                currentLine = mutableListOf()
                currentWidth = 0f
            }
            currentLine.add(Triple(word, important, idx))
            currentWidth += w + spaceW
        }
        if (currentLine.isNotEmpty()) lines.add(currentLine)

        val fm = textPaint.fontMetrics
        val lineHeight = (fm.descent - fm.ascent) * 1.25f
        val totalHeight = lineHeight * lines.size
        val centerY = when (style.position) {
            CaptionPosition.TOP -> bitmap.height * 0.16f
            CaptionPosition.CENTER -> bitmap.height * 0.50f
            CaptionPosition.BOTTOM -> bitmap.height * 0.80f
        }
        val startTop = centerY - totalHeight / 2f

        if (style.showBackgroundPill) {
            val widest = lines.maxOf { line ->
                line.sumOf { textPaint.measureText(it.first).toDouble() }.toFloat() +
                    spaceW * (line.size - 1).coerceAtLeast(0)
            }
            val padX = bitmap.width * 0.045f
            val padY = lineHeight * 0.25f
            val rect = RectF(
                (bitmap.width - widest) / 2f - padX,
                startTop - padY,
                (bitmap.width + widest) / 2f + padX,
                startTop + totalHeight + padY
            )
            canvas.drawRoundRect(rect, 28f, 28f, bgPaint)
            if (isDarkText) {
                canvas.drawRoundRect(rect, 28f, 28f, pillStrokePaint)
            }
        }

        lines.forEachIndexed { lineIdx, line ->
            val lineW = line.sumOf { textPaint.measureText(it.first).toDouble() }.toFloat() +
                spaceW * (line.size - 1).coerceAtLeast(0)
            var x = (bitmap.width - lineW) / 2f
            val baseline = startTop + (lineIdx * lineHeight) - fm.ascent

            line.forEach { (word, important, wordIdx) ->
                val isActive = wordIdx == activeWordIdx
                textPaint.color = if (isActive || important) {
                    style.highlightColorArgb.toInt()
                } else {
                    style.textColorArgb.toInt()
                }
                canvas.drawText(word, x, baseline, textPaint)
                x += textPaint.measureText(word) + spaceW
            }
        }
    }

    override fun release() {
        super.release()
        if (!bitmap.isRecycled) {
            bitmap.recycle()
        }
    }
}
