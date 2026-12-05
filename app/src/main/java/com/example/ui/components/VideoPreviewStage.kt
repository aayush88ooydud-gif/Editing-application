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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.model.CaptionAnimation
import com.example.model.CaptionPosition
import com.example.model.CaptionSegment
import com.example.model.CaptionStyle
import com.example.model.ColorGradeSettings
import androidx.compose.ui.graphics.luminance
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.toComposeFontFamily
import com.example.viewmodel.SeekCommand
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Glitch-free video preview stage using TextureView + ExoPlayer (eliminates SurfaceView
 * z-ordering flicker, rounded-corner clipping tears, aspect-ratio overflow, and seek feedback loops).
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
    colorGrade: ColorGradeSettings,
    showBeforeColor: Boolean,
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

    // Sync play/pause & dialogue volume cleanly
    LaunchedEffect(isPlaying, dialogueVolume, exoPlayer) {
        exoPlayer.volume = dialogueVolume.coerceIn(0f, 1f)
        if (isPlaying && exoPlayer.playbackState == Player.STATE_ENDED) {
            exoPlayer.seekTo(0L)
        }
        exoPlayer.playWhenReady = isPlaying
    }

    // Only seek ExoPlayer on explicit user scrub / jump commands — never during poll loop!
    LaunchedEffect(seekCommand?.nonce, exoPlayer) {
        seekCommand?.let { cmd ->
            exoPlayer.seekTo(cmd.positionMs.coerceAtLeast(0L))
        }
    }

    // Smooth 30fps playhead emission during playback without triggering seek loops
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
        // Compute exact fitted width & height inside the available stage bounds so 9:16, 16:9, and 1:1 never clip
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
                    textureView.post {
                        applyCenterCropMatrix(textureView, w, h)
                    }
                },
                onRelease = { textureView ->
                    exoPlayer.clearVideoTextureView(textureView)
                },
                modifier = Modifier.fillMaxSize()
            )

            // Real-time Color Grade visual preview wash (bypassed when Before is active)
            if (colorGrade.enabled && !showBeforeColor) {
                ColorGradePreviewOverlay(colorGrade = colorGrade, modifier = Modifier.fillMaxSize())
            }

            // Live Word-by-Word Animated Caption Overlay
            if (activeCaption != null) {
                AnimatedCaptionOverlay(
                    caption = activeCaption,
                    playheadMs = playheadMs,
                    style = captionStyle,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Playback error overlay if codec/URI cannot be decoded
            if (playbackError != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xCC05060A))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.layout.Column(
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
                // Center translucent Play indicator when paused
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

            // Before / After Indicator Badge
            if (showBeforeColor) {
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
            } else if (colorGrade.enabled) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xA6090A12))
                        .border(1.dp, NeonViolet.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = colorGrade.preset.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanGlow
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
private fun ColorGradePreviewOverlay(
    colorGrade: ColorGradeSettings,
    modifier: Modifier = Modifier
) {
    val warmAlpha = (abs(colorGrade.warmth) * 0.28f).coerceIn(0f, 0.30f)
    val tintColor = when {
        colorGrade.warmth > 0.02f -> Color(0xFFFF9E44).copy(alpha = warmAlpha)
        colorGrade.warmth < -0.02f -> Color(0xFF22A6F2).copy(alpha = warmAlpha)
        else -> Color.Transparent
    }
    val expAlpha = (abs(colorGrade.exposure) * 0.38f).coerceIn(0f, 0.35f)
    val expColor = when {
        colorGrade.exposure > 0.01f -> Color.White.copy(alpha = expAlpha)
        colorGrade.exposure < -0.01f -> Color.Black.copy(alpha = expAlpha)
        else -> Color.Transparent
    }
    val desatAlpha = if (colorGrade.saturation < -0.05f) {
        (abs(colorGrade.saturation) * 0.42f).coerceIn(0f, 0.45f)
    } else 0f

    Box(modifier = modifier) {
        if (tintColor.alpha > 0.005f) {
            Box(modifier = Modifier.fillMaxSize().background(tintColor))
        }
        if (expColor.alpha > 0.005f) {
            Box(modifier = Modifier.fillMaxSize().background(expColor))
        }
        if (desatAlpha > 0.01f) {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF1A1E2E).copy(alpha = desatAlpha)))
        }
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
    val alignment = when (style.position) {
        CaptionPosition.TOP -> Alignment.TopCenter
        CaptionPosition.CENTER -> Alignment.Center
        CaptionPosition.BOTTOM -> Alignment.BottomCenter
    }
    val fontFamily = style.font.toComposeFontFamily()
    val progress = ((playheadMs - caption.startMs).toFloat() /
        (caption.endMs - caption.startMs).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

    val slideOffsetDp by animateFloatAsState(
        targetValue = if (style.animation == CaptionAnimation.SLIDE_UP && progress < 0.14f) 10f else 0f,
        animationSpec = spring(stiffness = 400f),
        label = "caption_slide"
    )

    val words = remember(caption) {
        if (caption.words.isNotEmpty()) caption.words
        else {
            val split = caption.text.split(" ").filter { it.isNotBlank() }
            val slot = ((caption.endMs - caption.startMs) / split.size.coerceAtLeast(1)).coerceAtLeast(60L)
            split.mapIndexed { i, w ->
                com.example.model.CaptionWord(
                    text = w,
                    startMs = caption.startMs + i * slot,
                    endMs = caption.startMs + (i + 1) * slot
                )
            }
        }
    }

    val visibleWords = if (style.animation == CaptionAnimation.TYPEWRITER) {
        val count = ((words.size * progress).toInt() + 1).coerceIn(1, words.size)
        words.take(count)
    } else words

    val isDarkText = Color(style.textColorArgb).luminance() < 0.42f

    Box(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 14.dp),
        contentAlignment = alignment
    ) {
        val pillModifier = if (style.showBackgroundPill) {
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color(style.backgroundColorArgb))
                .then(
                    if (isDarkText) {
                        Modifier.border(1.5.dp, ElectricPurple.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                    } else {
                        Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                    }
                )
                .padding(horizontal = 10.dp, vertical = 6.dp)
        } else {
            Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        }

        FlowRow(
            modifier = Modifier
                .offset(y = slideOffsetDp.dp)
                .then(pillModifier),
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            visibleWords.forEach { word ->
                val isCurrentWord = playheadMs in word.startMs..word.endMs
                val scale by animateFloatAsState(
                    targetValue = when {
                        isCurrentWord && (style.animation == CaptionAnimation.POP || style.animation == CaptionAnimation.BOUNCE) -> 1.16f
                        isCurrentWord && style.animation == CaptionAnimation.KARAOKE_GLOW -> 1.09f
                        else -> 1.0f
                    },
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
                    label = "word_scale"
                )
                val wordColor = when {
                    isCurrentWord || word.isImportant -> Color(style.highlightColorArgb)
                    else -> Color(style.textColorArgb)
                }
                val displayText = if (style.uppercase) word.text.uppercase() else word.text
                val textStyle = if (isDarkText) {
                    MaterialTheme.typography.bodyLarge
                } else {
                    MaterialTheme.typography.bodyLarge.copy(
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.85f),
                            offset = Offset(0f, 2f),
                            blurRadius = 6f
                        )
                    )
                }

                Text(
                    text = displayText,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (style.fontSizeSp * 0.72f).coerceIn(12f, 22f).sp,
                    color = wordColor,
                    style = textStyle,
                    modifier = Modifier.scale(scale)
                )
            }
        }
    }
}
