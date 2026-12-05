package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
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
import com.example.audio.ProceduralSoundEngine
import com.example.model.AspectRatioPreset
import com.example.model.CaptionAlignment
import com.example.model.CaptionPosition
import com.example.model.CaptionSegment
import com.example.model.CaptionShadowStyle
import com.example.model.CaptionStyle
import com.example.model.CaptionVisualEffect
import com.example.model.ClipSegment
import com.example.model.ExportConfig
import com.example.model.ExportState
import com.example.model.MusicPlacement
import com.example.model.SoftFilterSettings
import com.example.model.VideoMetadata
import com.example.ui.theme.toFontResId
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
 * gentle GPU soft-filter diffusion, dynamic burned-in animated captions via BitmapOverlay,
 * and adaptive ducked background music WAV composition.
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
        softFilter: SoftFilterSettings,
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

                if (softFilter.enabled && softFilter.intensity > 0.01f) {
                    val s = softFilter.intensity.coerceIn(0f, 1f)
                    // Gentle dreamy soft-filter pass: smooth contrast roll-off, subtle saturation calm, warm-pearl lift
                    videoEffects.add(Contrast((-0.14f * s).coerceIn(-0.20f, 0f)))
                    videoEffects.add(
                        HslAdjustment.Builder()
                            .adjustSaturation((-10f * s).coerceIn(-16f, 0f))
                            .build()
                    )
                    videoEffects.add(
                        RgbAdjustment.Builder()
                            .setRedScale(1f + 0.055f * s)
                            .setGreenScale(1f + 0.045f * s)
                            .setBlueScale(1f + 0.035f * s)
                            .build()
                    )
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
 * exported video frames with full support for all 19 fonts (plus automatic Devanagari fallback
 * for Hindi/Marathi), 5 positions + vertical offset + safe zone, alignment, custom outlines,
 * 5 shadow styles, gradient text, per-word highlight colors, and flash/RGB-split effects.
 */
@OptIn(UnstableApi::class)
private class DynamicCaptionBitmapOverlay(
    private val context: Context,
    private val captions: List<CaptionSegment>,
    private val style: CaptionStyle,
    private val videoWidth: Int,
    private val videoHeight: Int
) : BitmapOverlay() {

    private data class WordRenderToken(
        val text: String,
        val isImportant: Boolean,
        val customHighlightHex: Long?,
        val index: Int
    )

    private val bitmap: Bitmap = Bitmap.createBitmap(
        videoWidth.coerceIn(360, 1080),
        videoHeight.coerceIn(360, 1920),
        Bitmap.Config.ARGB_8888
    )
    private val canvas = Canvas(bitmap)
    private var lastRenderKey: String = "__init__"

    private val typefaceCache = mutableMapOf<Int, Typeface>()

    private fun resolveTypeface(text: String): Typeface {
        val fontRes = style.font.toFontResId(forText = text)
        return typefaceCache.getOrPut(fontRes) {
            try {
                val base = ResourcesCompat.getFont(context, fontRes) ?: Typeface.DEFAULT_BOLD
                Typeface.create(base, Typeface.BOLD)
            } catch (_: Exception) {
                Typeface.DEFAULT_BOLD
            }
        }
    }

    private val scaleFactor: Float = bitmap.width / 360f
    private val baseTextSizePx: Float = (style.fontSizeSp * scaleFactor * 0.92f).coerceIn(18f, bitmap.width * 0.14f)

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        val cs = this@DynamicCaptionBitmapOverlay.style
        textSize = baseTextSizePx
        letterSpacing = (cs.letterSpacingSp / cs.fontSizeSp.coerceAtLeast(10f)).coerceIn(-0.08f, 0.35f)
        applyShadowToPaint(this)
    }

    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        val cs = this@DynamicCaptionBitmapOverlay.style
        this.style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        textSize = baseTextSizePx
        letterSpacing = textPaint.letterSpacing
        strokeWidth = (cs.outlineWidthDp * scaleFactor * 1.9f).coerceIn(2f, 24f)
        color = cs.outlineColorArgb.toInt()
    }

    private val rgbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = baseTextSizePx
        letterSpacing = textPaint.letterSpacing
    }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = this@DynamicCaptionBitmapOverlay.style.backgroundColorArgb.toInt()
    }

    private val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun applyShadowToPaint(paint: Paint) {
        val sc = style.shadowColorArgb.toInt()
        when (style.shadowStyle) {
            CaptionShadowStyle.NONE -> paint.clearShadowLayer()
            CaptionShadowStyle.SOFT_DROP -> paint.setShadowLayer(8f * scaleFactor, 0f, 3f * scaleFactor, sc)
            CaptionShadowStyle.HARD_CINEMA -> paint.setShadowLayer(1.5f * scaleFactor, 3.5f * scaleFactor, 3.5f * scaleFactor, sc)
            CaptionShadowStyle.DEEP_3D -> paint.setShadowLayer(4f * scaleFactor, 0f, 6f * scaleFactor, sc)
            CaptionShadowStyle.NEON_BLOOM -> paint.setShadowLayer(14f * scaleFactor, 0f, 0f, style.highlightColorArgb.toInt())
        }
    }

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val timeMs = presentationTimeUs / 1000L
        val activeCaption = captions.firstOrNull { timeMs in it.startMs..it.endMs }
        val activeWordIdx = activeCaption?.words?.indexOfFirst { timeMs in it.startMs..it.endMs } ?: -1

        // Quantize effect phase to ~50ms buckets so animated flash/RGB effects stay crisp without excess redraws
        val elapsedInSeg = if (activeCaption != null) (timeMs - activeCaption.startMs).coerceAtLeast(0L) else 0L
        val effectActive = activeCaption != null &&
            style.visualEffect != CaptionVisualEffect.NONE &&
            elapsedInSeg <= style.effectDurationMs.coerceAtLeast(80L)
        val effectBucket = if (effectActive) (elapsedInSeg / 50L) else -1L

        val renderKey = "${activeCaption?.id ?: "none"}:$activeWordIdx:$effectBucket"
        if (renderKey != lastRenderKey) {
            lastRenderKey = renderKey
            bitmap.eraseColor(Color.TRANSPARENT)
            if (activeCaption != null) {
                val effectProgress = if (effectActive) {
                    (elapsedInSeg.toFloat() / style.effectDurationMs.coerceAtLeast(80L).toFloat()).coerceIn(0f, 1f)
                } else 1f
                drawCaption(activeCaption, activeWordIdx, effectActive, effectProgress)
            }
        }
        return bitmap
    }

    private fun drawCaption(
        caption: CaptionSegment,
        activeWordIdx: Int,
        effectActive: Boolean,
        effectProgress: Float
    ) {
        val sampleText = caption.text.ifBlank { caption.words.joinToString(" ") { it.text } }
        val resolvedTypeface = resolveTypeface(sampleText)
        textPaint.typeface = resolvedTypeface
        outlinePaint.typeface = resolvedTypeface
        rgbPaint.typeface = resolvedTypeface

        val words = if (caption.words.isNotEmpty()) {
            caption.words.mapIndexed { idx, w ->
                val txt = if (style.uppercase) w.text.uppercase() else w.text
                WordRenderToken(
                    text = txt,
                    isImportant = w.isImportant,
                    customHighlightHex = w.customHighlightHex,
                    index = idx
                )
            }
        } else {
            val txt = if (style.uppercase) caption.text.uppercase() else caption.text
            txt.split(Regex("\\s+")).filter { it.isNotBlank() }.mapIndexed { idx, token ->
                WordRenderToken(token, false, null, idx)
            }
        }
        if (words.isEmpty()) return

        val horizontalMargin = if (style.respectSafeZone) bitmap.width * 0.10f else bitmap.width * 0.05f
        val maxLineWidth = (bitmap.width - horizontalMargin * 2f).coerceAtLeast(bitmap.width * 0.5f)
        val spaceW = textPaint.measureText(" ")

        val lines = mutableListOf<MutableList<WordRenderToken>>()
        var currentLine = mutableListOf<WordRenderToken>()
        var currentWidth = 0f

        words.forEach { token ->
            val w = textPaint.measureText(token.text)
            if (currentLine.isNotEmpty() && currentWidth + spaceW + w > maxLineWidth) {
                lines.add(currentLine)
                currentLine = mutableListOf()
                currentWidth = 0f
            }
            currentLine.add(token)
            currentWidth += w + spaceW
        }
        if (currentLine.isNotEmpty()) lines.add(currentLine)

        val fm = textPaint.fontMetrics
        val lineHeight = (fm.descent - fm.ascent) * style.lineHeightMultiplier.coerceIn(1.0f, 1.65f)
        val totalHeight = lineHeight * lines.size

        val baseRatio = when (style.position) {
            CaptionPosition.TOP -> if (style.respectSafeZone) 0.17f else 0.11f
            CaptionPosition.UPPER_MID -> 0.32f
            CaptionPosition.CENTER -> 0.50f
            CaptionPosition.LOWER_THIRD -> 0.67f
            CaptionPosition.BOTTOM -> if (style.respectSafeZone) 0.77f else 0.85f
        }
        val minRatio = if (style.respectSafeZone) 0.13f else 0.08f
        val maxRatio = if (style.respectSafeZone) 0.82f else 0.90f
        val centerY = bitmap.height * (baseRatio + style.verticalOffsetRatio * 0.25f).coerceIn(minRatio, maxRatio)
        val minTop = bitmap.height * 0.05f
        val maxTop = (bitmap.height - totalHeight - minTop).coerceAtLeast(minTop)
        val startTop = (centerY - totalHeight / 2f).coerceIn(minTop, maxTop)

        val lineWidths = lines.map { line ->
            line.sumOf { textPaint.measureText(it.text).toDouble() }.toFloat() +
                spaceW * (line.size - 1).coerceAtLeast(0)
        }
        val widest = lineWidths.maxOrNull() ?: 0f

        // Optional White Flash / Flash Transition full-frame overlay burst
        if (effectActive && (style.visualEffect == CaptionVisualEffect.WHITE_FLASH || style.visualEffect == CaptionVisualEffect.FLASH_TRANSITION)) {
            val flashAlpha = ((1f - effectProgress) * style.effectIntensity * 0.42f * 255f).toInt().coerceIn(0, 140)
            if (flashAlpha > 2) {
                flashPaint.color = Color.argb(flashAlpha, 255, 255, 255)
                canvas.drawRect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(), flashPaint)
            }
        }

        // Background pill / rounded box
        if (style.showBackgroundPill || style.visualEffect == CaptionVisualEffect.HIGHLIGHT_BACKGROUND) {
            val padX = bitmap.width * 0.042f
            val padY = lineHeight * 0.22f
            val left = when (style.alignment) {
                CaptionAlignment.LEFT -> horizontalMargin - padX * 0.6f
                CaptionAlignment.CENTER -> (bitmap.width - widest) / 2f - padX
                CaptionAlignment.RIGHT -> (bitmap.width - horizontalMargin - widest) - padX * 0.6f
            }.coerceAtLeast(bitmap.width * 0.02f)
            val right = (left + widest + padX * 2f).coerceAtMost(bitmap.width * 0.98f)
            val rect = RectF(left, startTop - padY, right, startTop + totalHeight + padY)
            val cornerPx = (style.backgroundCornerRadiusDp * scaleFactor * 1.4f).coerceAtLeast(0f)
            canvas.drawRoundRect(rect, cornerPx, cornerPx, bgPaint)
        }

        val useRgbSplit = style.visualEffect == CaptionVisualEffect.RGB_SPLIT ||
            style.visualEffect == CaptionVisualEffect.GLITCH
        val rgbOffset = (3.5f * scaleFactor * style.effectIntensity).coerceIn(1.5f, 12f)

        lines.forEachIndexed { lineIdx, line ->
            val lineW = lineWidths[lineIdx]
            var x = when (style.alignment) {
                CaptionAlignment.LEFT -> horizontalMargin
                CaptionAlignment.CENTER -> (bitmap.width - lineW) / 2f
                CaptionAlignment.RIGHT -> bitmap.width - horizontalMargin - lineW
            }
            val baseline = startTop + (lineIdx * lineHeight) - fm.ascent

            line.forEach { token ->
                val wordW = textPaint.measureText(token.text)
                val isActive = token.index == activeWordIdx

                // RGB split chromatic channels behind main word
                if (useRgbSplit) {
                    rgbPaint.color = Color.argb(175, 255, 45, 85)
                    canvas.drawText(token.text, x - rgbOffset, baseline, rgbPaint)
                    rgbPaint.color = Color.argb(175, 0, 229, 255)
                    canvas.drawText(token.text, x + rgbOffset, baseline, rgbPaint)
                }

                // Outline stroke pass
                if (style.outlineEnabled && style.outlineWidthDp > 0.1f) {
                    canvas.drawText(token.text, x, baseline, outlinePaint)
                }

                // Fill color or gradient shader
                val explicitHex = token.customHighlightHex
                if (explicitHex != null) {
                    textPaint.shader = null
                    textPaint.color = explicitHex.toInt()
                } else if (isActive || token.isImportant) {
                    textPaint.shader = null
                    textPaint.color = style.highlightColorArgb.toInt()
                } else if (style.useGradientText || style.visualEffect == CaptionVisualEffect.GRADIENT_TEXT) {
                    textPaint.shader = LinearGradient(
                        x,
                        baseline + fm.ascent,
                        x + wordW.coerceAtLeast(1f),
                        baseline + fm.descent,
                        style.textColorArgb.toInt(),
                        style.gradientEndColorArgb.toInt(),
                        Shader.TileMode.CLAMP
                    )
                } else {
                    textPaint.shader = null
                    textPaint.color = style.textColorArgb.toInt()
                }

                canvas.drawText(token.text, x, baseline, textPaint)
                x += wordW + spaceW
            }
        }
        textPaint.shader = null
    }

    override fun release() {
        super.release()
        if (!bitmap.isRecycled) {
            bitmap.recycle()
        }
    }
}
