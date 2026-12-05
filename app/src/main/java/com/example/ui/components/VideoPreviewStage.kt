package com.example.ui.components

import android.graphics.Matrix
import android.net.Uri
import android.view.TextureView
import android.view.ViewGroup
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.example.model.AspectRatioPreset
import com.example.model.CaptionAlignment
import com.example.model.CaptionAnimation
import com.example.model.CaptionPosition
import com.example.model.CaptionSegment
import com.example.model.CaptionShadowStyle
import com.example.model.CaptionStyle
import com.example.model.CaptionVisualEffect
import com.example.model.CaptionWord
import com.example.model.SoftFilterSettings
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.toComposeFontFamily
import com.example.viewmodel.SeekCommand
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Glitch-free video preview stage using TextureView + ExoPlayer with real-time
 * Soft Filter preview and full 19-animation + 14-effect synchronized caption rendering.
 */
@Composable
fun VideoPreviewStage(
    videoUri: Uri,
    aspectRatio: AspectRatioPreset,
    isPlaying: Boolean,
    playheadMs: Long,
    seekCommand: SeekCommand?,
    dialogueVolume: Float,
    captions: List<CaptionSegment>,
    captionStyle: CaptionStyle,
    softFilter: SoftFilterSettings,
    showBeforeFilter: Boolean,
    onPlayheadUpdated: (Long) -> Unit,
    onPlaybackEnded: () -> Unit,
    onTogglePlay: () -> Unit,
    onPauseForLifecycle: () -> Unit = {},
    stageHeight: Dp = 220.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnPlayheadUpdated by rememberUpdatedState(onPlayheadUpdated)
    val currentOnPlaybackEnded by rememberUpdatedState(onPlaybackEnded)
    val currentOnPauseForLifecycle by rememberUpdatedState(onPauseForLifecycle)

    var videoWidth by remember(videoUri) { mutableIntStateOf(0) }
    var videoHeight by remember(videoUri) { mutableIntStateOf(0) }
    var playbackError by remember(videoUri) { mutableStateOf<String?>(null) }

    val exoPlayer = remember(videoUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(videoUri))
            repeatMode = Player.REPEAT_MODE_OFF
            prepare()
        }
    }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    playbackError = null
                } else if (playbackState == Player.STATE_ENDED) {
                    currentOnPlaybackEnded()
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoWidth = videoSize.width
                    videoHeight = videoSize.height
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackError = error.localizedMessage
                    ?: "Playback error (${error.errorCodeName}). Try re-importing the clip."
                currentOnPauseForLifecycle()
            }
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                exoPlayer.playWhenReady = false
                currentOnPauseForLifecycle()
            }
        }
        exoPlayer.addListener(listener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(listener)
            exoPlayer.clearVideoSurface()
            exoPlayer.release()
        }
    }

    LaunchedEffect(isPlaying, dialogueVolume, exoPlayer) {
        exoPlayer.volume = dialogueVolume.coerceIn(0f, 1f)
        if (isPlaying && exoPlayer.playbackState == Player.STATE_ENDED) {
            exoPlayer.seekTo(0L)
        }
        exoPlayer.playWhenReady = isPlaying
    }

    LaunchedEffect(seekCommand?.nonce, exoPlayer) {
        seekCommand?.let { cmd ->
            exoPlayer.seekTo(cmd.positionMs.coerceAtLeast(0L))
        }
    }

    LaunchedEffect(isPlaying, exoPlayer) {
        while (isPlaying) {
            currentOnPlayheadUpdated(exoPlayer.currentPosition.coerceAtLeast(0L))
            delay(33L)
        }
    }

    val activeCaption = remember(playheadMs, captions) {
        captions.firstOrNull { playheadMs in it.startMs..it.endMs }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(stageHeight)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF05060A))
            .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        val targetRatio = aspectRatio.ratio
        val stageW = maxWidth
        val stageH = maxHeight
        val stageRatio = if (stageH.value > 0f) stageW.value / stageH.value else targetRatio
        val (fitW, fitH) = if (targetRatio > stageRatio) {
            stageW to (stageW / targetRatio)
        } else {
            (stageH * targetRatio) to stageH
        }

        Box(
            modifier = Modifier
                .size(width = fitW, height = fitH)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF05060A))
                .clickable(onClick = onTogglePlay),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        isOpaque = false
                        addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                            val tv = v as TextureView
                            val size = exoPlayer.videoSize
                            applyCenterCropMatrix(tv, size.width, size.height)
                        }
                        exoPlayer.setVideoTextureView(this)
                    }
                },
                update = { textureView ->
                    val w = if (videoWidth > 0) videoWidth else exoPlayer.videoSize.width
                    val h = if (videoHeight > 0) videoHeight else exoPlayer.videoSize.height
                    applyCenterCropMatrix(textureView, w, h)
                    textureView.post { applyCenterCropMatrix(textureView, w, h) }
                },
                onRelease = { textureView -> exoPlayer.clearVideoTextureView(textureView) },
                modifier = Modifier.fillMaxSize()
            )

            // Real-time Soft Filter preview diffusion (bypassed when Before is active)
            if (softFilter.enabled && !showBeforeFilter && softFilter.intensity > 0.01f) {
                SoftFilterPreviewOverlay(softFilter = softFilter, modifier = Modifier.fillMaxSize())
            }

            // Live Word-by-Word Animated Caption + Flash/Text Effects Overlay
            if (activeCaption != null) {
                AnimatedCaptionOverlay(
                    caption = activeCaption,
                    playheadMs = playheadMs,
                    style = captionStyle,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (playbackError != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xCC05060A))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Playback error",
                            tint = StudioCrimson,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = playbackError ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else if (!isPlaying) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x990A0C16))
                        .border(1.dp, CyanGlow.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play video",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            if (showBeforeFilter) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xCC090A12))
                        .border(1.dp, StudioAmber, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "BEFORE (ORIGINAL)",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioAmber
                    )
                }
            } else if (softFilter.enabled && softFilter.intensity > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xB3120B0D))
                        .border(1.dp, NeonViolet.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "SOFT FILTER ${(softFilter.intensity * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}

private fun applyCenterCropMatrix(
    textureView: TextureView,
    videoWidth: Int,
    videoHeight: Int
) {
    val viewW = textureView.width.toFloat()
    val viewH = textureView.height.toFloat()
    if (viewW <= 0f || viewH <= 0f || videoWidth <= 0 || videoHeight <= 0) return

    val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
    val viewRatio = viewW / viewH

    val scaleX: Float
    val scaleY: Float
    if (videoRatio > viewRatio) {
        scaleX = videoRatio / viewRatio
        scaleY = 1f
    } else {
        scaleX = 1f
        scaleY = viewRatio / videoRatio
    }

    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
    textureView.setTransform(matrix)
}

@Composable
private fun SoftFilterPreviewOverlay(
    softFilter: SoftFilterSettings,
    modifier: Modifier = Modifier
) {
    val strength = softFilter.intensity.coerceIn(0f, 1f)
    val mistAlpha = (0.04f + strength * 0.16f).coerceIn(0f, 0.22f)
    val glowAlpha = (0.06f + strength * 0.14f).coerceIn(0f, 0.22f)
    val edgeVeilAlpha = (strength * 0.10f).coerceIn(0f, 0.12f)

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFFFF8F6).copy(alpha = mistAlpha))
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFFAF8).copy(alpha = glowAlpha),
                            Color.Transparent,
                            Color(0xFF1F1619).copy(alpha = edgeVeilAlpha)
                        )
                    )
                )
        )
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnimatedCaptionOverlay(
    caption: CaptionSegment,
    playheadMs: Long,
    style: CaptionStyle,
    modifier: Modifier = Modifier
) {
    val elapsedMs = (playheadMs - caption.startMs).coerceAtLeast(0L)
    val totalMs = (caption.endMs - caption.startMs).coerceAtLeast(1L)
    val progress = (elapsedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    val speed = style.animationSpeed.coerceIn(0.4f, 2.2f)
    val intensity = style.animationIntensity.coerceIn(0.2f, 1.6f)
    val entryDurationMs = (280f / speed).coerceIn(100f, 700f)
    val entryT = (elapsedMs / entryDurationMs).coerceIn(0f, 1f)
    val exitWindowMs = (280f / speed).coerceIn(100f, 650f)
    val exitT = ((caption.endMs - playheadMs).coerceAtLeast(0L) / exitWindowMs).coerceIn(0f, 1f)

    val fxElapsedFrac = (elapsedMs.toFloat() / style.effectDurationMs.coerceAtLeast(80L).toFloat()).coerceIn(0f, 1f)
    val fxStrength = style.effectIntensity.coerceIn(0f, 1f)

    // Container-level transforms for all 19 animations
    val containerAlpha = when (style.animation) {
        CaptionAnimation.FADE_IN -> entryT
        CaptionAnimation.FADE_OUT -> exitT
        CaptionAnimation.DYNAMIC_TRANSITION -> (entryT * 1.4f).coerceAtMost(1f) * (exitT * 1.4f).coerceAtMost(1f)
        else -> 1f
    }

    val containerScale = when (style.animation) {
        CaptionAnimation.SCALE_UP -> 0.72f + (0.28f * entryT)
        CaptionAnimation.ZOOM_IN -> (1.32f - 0.32f * entryT).coerceAtLeast(1f)
        CaptionAnimation.ELASTIC -> {
            val overshoot = sin(entryT * PI * 2.5).toFloat() * (1f - entryT) * 0.25f * intensity
            (0.85f + 0.15f * entryT + overshoot).coerceIn(0.7f, 1.35f)
        }
        CaptionAnimation.DYNAMIC_TRANSITION -> 0.88f + 0.12f * entryT
        else -> 1f
    }

    val slideShift = 22f * intensity * (1f - entryT)
    val shakeWave = sin(elapsedMs * 0.045 * speed).toFloat() * 4.5f * intensity * (1f - entryT * 0.45f)
    val effectShake = if (style.visualEffect == CaptionVisualEffect.TEXT_SHAKE && fxElapsedFrac < 1f) {
        sin(elapsedMs * 0.07).toFloat() * 5.5f * fxStrength * (1f - fxElapsedFrac)
    } else 0f

    val offsetX = when (style.animation) {
        CaptionAnimation.SLIDE_LEFT -> slideShift
        CaptionAnimation.SLIDE_RIGHT -> -slideShift
        CaptionAnimation.SHAKE -> shakeWave
        CaptionAnimation.GLITCH -> if ((elapsedMs / 75L) % 3L == 0L) 3.5f * intensity else -2.5f * intensity
        else -> 0f
    } + effectShake

    val offsetY = when (style.animation) {
        CaptionAnimation.SLIDE_UP -> slideShift
        CaptionAnimation.SLIDE_DOWN -> -slideShift
        CaptionAnimation.DYNAMIC_TRANSITION -> slideShift * 0.6f
        else -> 0f
    } + (style.verticalOffsetRatio * 110f)

    val alignment = when (style.position) {
        CaptionPosition.TOP -> Alignment.TopCenter
        CaptionPosition.UPPER_MID -> Alignment.TopCenter
        CaptionPosition.CENTER -> Alignment.Center
        CaptionPosition.LOWER_THIRD -> Alignment.BottomCenter
        CaptionPosition.BOTTOM -> Alignment.BottomCenter
    }
    val extraTopPad = when {
        style.position == CaptionPosition.UPPER_MID -> 44.dp
        style.respectSafeZone -> 16.dp
        else -> 8.dp
    }
    val extraBottomPad = when {
        style.position == CaptionPosition.LOWER_THIRD -> 40.dp
        style.respectSafeZone -> 18.dp
        else -> 8.dp
    }
    val horizPad = if (style.respectSafeZone) 16.dp else 8.dp

    val words = remember(caption) {
        if (caption.words.isNotEmpty()) caption.words
        else {
            val split = caption.text.split(" ").filter { it.isNotBlank() }
            val slot = (totalMs / split.size.coerceAtLeast(1)).coerceAtLeast(60L)
            split.mapIndexed { i, w ->
                CaptionWord(
                    text = w,
                    startMs = caption.startMs + i * slot,
                    endMs = caption.startMs + (i + 1) * slot
                )
            }
        }
    }

    val visibleWords = when (style.animation) {
        CaptionAnimation.TYPEWRITER, CaptionAnimation.WORD_REVEAL -> {
            val revealed = words.filter { playheadMs >= it.startMs - 40L }
            if (revealed.isEmpty()) listOfNotNull(words.firstOrNull()) else revealed
        }
        else -> words
    }

    val fontFamily = style.font.toComposeFontFamily(caption.text)
    val isDarkText = Color(style.textColorArgb).luminance() < 0.42f
    val flowAlignment = when (style.alignment) {
        CaptionAlignment.LEFT -> Alignment.Start
        CaptionAlignment.CENTER -> Alignment.CenterHorizontally
        CaptionAlignment.RIGHT -> Alignment.End
    }

    val pulseWave = (0.5f + 0.5f * sin(elapsedMs * 0.01 * speed).toFloat()).coerceIn(0f, 1f)
    val pillCorner = style.backgroundCornerRadiusDp.coerceIn(0f, 28f).dp
    val showFlashOverlay = (style.visualEffect == CaptionVisualEffect.WHITE_FLASH ||
        style.visualEffect == CaptionVisualEffect.FLASH_TRANSITION) && fxElapsedFrac < 1f

    Box(modifier = modifier) {
        // Optional Flash Transition / White Flash / Cinematic Light stage wash
        if (showFlashOverlay) {
            val flashAlpha = ((1f - fxElapsedFrac) * fxStrength *
                if (style.visualEffect == CaptionVisualEffect.WHITE_FLASH) 0.58f else 0.34f)
                .coerceIn(0f, 0.65f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = flashAlpha))
            )
        } else if (style.visualEffect == CaptionVisualEffect.CINEMATIC_LIGHT) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(style.highlightColorArgb).copy(alpha = 0.16f * fxStrength),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = horizPad, end = horizPad, top = extraTopPad, bottom = extraBottomPad),
            contentAlignment = alignment
        ) {
            val pillBorderColor = when {
                style.visualEffect == CaptionVisualEffect.OUTLINE_ANIMATION ->
                    Color(style.highlightColorArgb).copy(alpha = (0.35f + 0.65f * pulseWave) * fxStrength)
                style.visualEffect == CaptionVisualEffect.NEON_GLOW ||
                    style.animation == CaptionAnimation.NEON_GLOW ->
                    Color(style.highlightColorArgb).copy(alpha = 0.85f)
                isDarkText -> ElectricPurple.copy(alpha = 0.85f)
                else -> Color.White.copy(alpha = 0.14f)
            }

            val pillModifier = if (style.showBackgroundPill) {
                Modifier
                    .clip(RoundedCornerShape(pillCorner))
                    .background(Color(style.backgroundColorArgb))
                    .border(
                        width = if (style.visualEffect == CaptionVisualEffect.OUTLINE_ANIMATION) 2.dp else 1.2.dp,
                        color = pillBorderColor,
                        shape = RoundedCornerShape(pillCorner)
                    )
                    .then(
                        if (style.visualEffect == CaptionVisualEffect.LIGHT_SWEEP) {
                            Modifier.drawBehind {
                                val sweepX = size.width * ((elapsedMs % 1400L) / 1400f)
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.22f * fxStrength),
                                            Color.Transparent
                                        ),
                                        startX = sweepX - size.width * 0.25f,
                                        endX = sweepX + size.width * 0.25f
                                    )
                                )
                            }
                        } else Modifier
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            } else {
                Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            }

            FlowRow(
                modifier = Modifier
                    .offset(x = offsetX.dp, y = offsetY.dp)
                    .scale(containerScale)
                    .alpha(containerAlpha)
                    .then(pillModifier),
                horizontalArrangement = Arrangement.spacedBy(5.dp, flowAlignment),
                verticalArrangement = Arrangement.spacedBy((2f * style.lineHeightMultiplier).dp)
            ) {
                visibleWords.forEachIndexed { idx, word ->
                    val isCurrentWord = playheadMs in word.startMs..word.endMs
                    val isSpokenAlready = playheadMs >= word.startMs
                    val wordScale by animateFloatAsState(
                        targetValue = when {
                            isCurrentWord && (style.animation == CaptionAnimation.POP_UP || style.animation == CaptionAnimation.BOUNCE) ->
                                1f + 0.18f * intensity
                            isCurrentWord && style.animation == CaptionAnimation.KARAOKE_HIGHLIGHT ->
                                1f + 0.10f * intensity
                            isCurrentWord && style.animation == CaptionAnimation.HIGHLIGHT_SWEEP ->
                                1f + 0.08f * intensity
                            else -> 1f
                        },
                        animationSpec = spring(dampingRatio = 0.52f, stiffness = 540f),
                        label = "word_scale_$idx"
                    )
                    val wordBounceY = if (isCurrentWord && style.animation == CaptionAnimation.BOUNCE) {
                        (-4f * intensity).dp
                    } else 0.dp

                    val effectiveColor = when {
                        word.customHighlightHex != null -> Color(word.customHighlightHex)
                        word.isUnclear -> StudioAmber
                        isCurrentWord -> Color(style.highlightColorArgb)
                        style.animation == CaptionAnimation.KARAOKE_HIGHLIGHT && isSpokenAlready -> Color(style.highlightColorArgb)
                        style.animation == CaptionAnimation.HIGHLIGHT_SWEEP && isSpokenAlready -> Color(style.highlightColorArgb)
                        word.isImportant -> Color(style.highlightColorArgb)
                        else -> Color(style.textColorArgb)
                    }

                    val shadow = when {
                        style.visualEffect == CaptionVisualEffect.NEON_GLOW ||
                            style.animation == CaptionAnimation.NEON_GLOW ||
                            style.shadowStyle == CaptionShadowStyle.NEON_BLOOM ->
                            Shadow(
                                color = Color(style.highlightColorArgb).copy(alpha = 0.9f),
                                offset = Offset.Zero,
                                blurRadius = 14f * (0.6f + 0.4f * pulseWave)
                            )
                        style.visualEffect == CaptionVisualEffect.GLOW_PULSE ->
                            Shadow(
                                color = Color(style.highlightColorArgb).copy(alpha = (0.4f + 0.6f * pulseWave) * fxStrength),
                                offset = Offset.Zero,
                                blurRadius = 16f
                            )
                        style.visualEffect == CaptionVisualEffect.SHADOW_DEPTH ||
                            style.shadowStyle == CaptionShadowStyle.DEEP_3D ->
                            Shadow(
                                color = Color(style.shadowColorArgb),
                                offset = Offset(3f, 5f),
                                blurRadius = 2f
                            )
                        style.shadowStyle == CaptionShadowStyle.HARD_CINEMA ->
                            Shadow(
                                color = Color(style.shadowColorArgb),
                                offset = Offset(2f, 2f),
                                blurRadius = 0f
                            )
                        style.shadowStyle == CaptionShadowStyle.SOFT_DROP && !isDarkText ->
                            Shadow(
                                color = Color(style.shadowColorArgb),
                                offset = Offset(0f, 2f),
                                blurRadius = 6f
                            )
                        else -> null
                    }

                    val displayText = if (style.uppercase) word.text.uppercase() else word.text
                    val scaledSp = (style.fontSizeSp * 0.72f).coerceIn(11f, 24f).sp
                    val useGradient = (style.useGradientText || style.visualEffect == CaptionVisualEffect.GRADIENT_TEXT) &&
                        !isCurrentWord && !word.isUnclear && word.customHighlightHex == null

                    val baseTextStyle = TextStyle(
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = scaledSp,
                        letterSpacing = style.letterSpacingSp.sp,
                        shadow = shadow,
                        textDecoration = if (word.isUnclear) TextDecoration.Underline else TextDecoration.None
                    )

                    val wordBgModifier = if (
                        isCurrentWord && (style.visualEffect == CaptionVisualEffect.HIGHLIGHT_BACKGROUND ||
                            style.animation == CaptionAnimation.HIGHLIGHT_SWEEP)
                    ) {
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(style.highlightColorArgb).copy(alpha = 0.28f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    } else Modifier

                    Box(
                        modifier = Modifier
                            .offset(y = wordBounceY)
                            .scale(wordScale)
                            .then(wordBgModifier)
                    ) {
                        // RGB Split / Glitch / Motion Blur ghost layers
                        if (style.visualEffect == CaptionVisualEffect.RGB_SPLIT ||
                            style.visualEffect == CaptionVisualEffect.GLITCH ||
                            style.animation == CaptionAnimation.GLITCH
                        ) {
                            val shift = (2.2f * fxStrength).coerceAtLeast(1.2f)
                            Text(
                                text = displayText,
                                style = baseTextStyle.copy(color = Color(0xCC00FFFF), shadow = null),
                                modifier = Modifier.offset(x = (-shift).dp)
                            )
                            Text(
                                text = displayText,
                                style = baseTextStyle.copy(color = Color(0xCCFF0055), shadow = null),
                                modifier = Modifier.offset(x = shift.dp)
                            )
                        } else if (style.visualEffect == CaptionVisualEffect.MOTION_BLUR && entryT < 0.9f) {
                            val trail = (6f * (1f - entryT) * fxStrength).dp
                            Text(
                                text = displayText,
                                style = baseTextStyle.copy(color = effectiveColor.copy(alpha = 0.35f), shadow = null),
                                modifier = Modifier.offset(x = -trail)
                            )
                        }

                        // Crisp outline stroke layer when enabled
                        if (style.outlineEnabled && style.outlineWidthDp > 0.2f) {
                            Text(
                                text = displayText,
                                style = baseTextStyle.copy(
                                    color = Color(style.outlineColorArgb),
                                    shadow = null,
                                    drawStyle = Stroke(width = style.outlineWidthDp * 2.1f)
                                )
                            )
                        }

                        // Primary foreground text (gradient brush or solid)
                        if (useGradient) {
                            Text(
                                text = displayText,
                                style = baseTextStyle.copy(
                                    brush = Brush.horizontalGradient(
                                        listOf(Color(style.textColorArgb), Color(style.gradientEndColorArgb))
                                    )
                                )
                            )
                        } else {
                            Text(
                                text = displayText,
                                style = baseTextStyle.copy(color = effectiveColor)
                            )
                        }
                    }
                }
            }
        }
    }
}
