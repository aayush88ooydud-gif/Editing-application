package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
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
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.model.AspectRatioPreset
import com.example.model.CaptionAnimation
import com.example.model.CaptionPosition
import com.example.model.CaptionSegment
import com.example.model.CaptionStyle
import com.example.model.ColorGradeSettings
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.toComposeFontFamily
import kotlinx.coroutines.delay
import kotlin.math.abs

@OptIn(UnstableApi::class)
@Composable
fun VideoPreviewStage(
    videoUri: Uri,
    aspectRatio: AspectRatioPreset,
    isPlaying: Boolean,
    playheadMs: Long,
    dialogueVolume: Float,
    captions: List<CaptionSegment>,
    captionStyle: CaptionStyle,
    colorGrade: ColorGradeSettings,
    showBeforeColor: Boolean,
    onPlayheadUpdated: (Long) -> Unit,
    onPlaybackEnded: () -> Unit,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val exoPlayer = remember(videoUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(videoUri))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    onPlaybackEnded()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Sync play/pause and volume
    LaunchedEffect(isPlaying, dialogueVolume) {
        exoPlayer.volume = dialogueVolume.coerceIn(0f, 1f)
        exoPlayer.playWhenReady = isPlaying
    }

    // Sync external seeks from timeline scrubber
    LaunchedEffect(playheadMs) {
        if (abs(exoPlayer.currentPosition - playheadMs) > 260L) {
            exoPlayer.seekTo(playheadMs)
        }
    }

    // Emit smooth playhead updates during active playback
    LaunchedEffect(isPlaying, exoPlayer) {
        while (isPlaying) {
            onPlayheadUpdated(exoPlayer.currentPosition.coerceAtLeast(0L))
            delay(50L)
        }
    }

    val activeCaption = remember(playheadMs, captions) {
        captions.firstOrNull { playheadMs in it.startMs..it.endMs }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(260.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF05060A))
            .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center
    ) {
        val targetRatio = aspectRatio.ratio
        val frameModifier = if (targetRatio < 1f) {
            Modifier
                .fillMaxHeight()
                .aspectRatio(targetRatio)
        } else {
            Modifier
                .fillMaxWidth()
                .aspectRatio(targetRatio, matchHeightConstraintsFirst = true)
        }

        Box(
            modifier = frameModifier
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianBlack)
                .clickable(onClick = onTogglePlay),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        player = exoPlayer
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Real-time Color Grade visual preview tint/contrast wash (bypassed when Before is held)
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

            // Center translucent Play indicator when paused
            if (!isPlaying) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0x990A0C16))
                        .border(1.dp, CyanGlow.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play video",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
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

@Composable
private fun ColorGradePreviewOverlay(
    colorGrade: ColorGradeSettings,
    modifier: Modifier = Modifier
) {
    // Translates warmth, exposure, contrast, and saturation into a live non-destructive preview wash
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tintColor)
            )
        }
        if (expColor.alpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(expColor)
            )
        }
        if (desatAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1A1E2E).copy(alpha = desatAlpha))
            )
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

    Box(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 14.dp),
        contentAlignment = alignment
    ) {
        val pillModifier = if (style.showBackgroundPill) {
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color(style.backgroundColorArgb))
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
                        isCurrentWord && (style.animation == CaptionAnimation.POP || style.animation == CaptionAnimation.BOUNCE) -> 1.18f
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

                Text(
                    text = displayText,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (style.fontSizeSp * 0.72f).coerceIn(12f, 22f).sp,
                    color = wordColor,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.85f),
                            offset = Offset(0f, 2f),
                            blurRadius = 6f
                        )
                    ),
                    modifier = Modifier.scale(scale)
                )
            }
        }
    }
}
