package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.CaptionSegment
import com.example.model.ClipSegment
import com.example.model.MusicPlacement
import com.example.model.PlacedSoundEffect
import com.example.model.VideoMetadata
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.formatTimecode

@Composable
fun MultiTrackTimelinePanel(
    metadata: VideoMetadata,
    clips: List<ClipSegment>,
    captions: List<CaptionSegment>,
    placedSfx: List<PlacedSoundEffect>,
    musicPlacement: MusicPlacement,
    playheadMs: Long,
    onSeekMs: (Long) -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onTrimClip: (String, Long, Long) -> Unit,
    onDeleteClip: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalMs = metadata.durationMs.coerceAtLeast(1000L)
    val thumbBitmaps = remember(metadata.thumbnails) {
        metadata.thumbnails.map { it.asImageBitmap() }
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 16.dp
    ) {
        // Timeline header & clip action row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "MULTI-TRACK TIMELINE",
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelSmall,
                color = CyanGlow
            )

            Surface(
                onClick = onSplitAtPlayhead,
                shape = RoundedCornerShape(8.dp),
                color = ElectricPurple,
                modifier = Modifier
                    .testTag("split_clip_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCut,
                        contentDescription = "Split clip at playhead",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Split Here",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Interactive scrubbable multi-track area
        val latestOnSeek = androidx.compose.runtime.rememberUpdatedState(onSeekMs)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFE6F4FF))
                .border(1.dp, Color(0x997DD3FC), RoundedCornerShape(12.dp))
                .pointerInput(totalMs) {
                    detectTapGestures { offset ->
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val frac = (offset.x / widthPx).coerceIn(0f, 1f)
                        latestOnSeek.value((frac * totalMs).toLong())
                    }
                }
                .pointerInput(totalMs) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val frac = (change.position.x / widthPx).coerceIn(0f, 1f)
                        latestOnSeek.value((frac * totalMs).toLong())
                    }
                }
                .testTag("timeline_scrub_area")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // Track 1: Video Filmstrip Thumbnails
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                        .padding(horizontal = 2.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianElevated)
                ) {
                    if (thumbBitmaps.isNotEmpty()) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            thumbBitmaps.forEach { img ->
                                Image(
                                    bitmap = img,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    }
                    // Draw clip boundaries & inactive dimmed trim zones
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        clips.forEach { clip ->
                            val sx = (clip.startMs.toFloat() / totalMs) * w
                            val ex = (clip.endMs.toFloat() / totalMs) * w
                            drawRoundRect(
                                color = CyanGlow.copy(alpha = 0.85f),
                                topLeft = Offset(sx, 1f),
                                size = Size((ex - sx).coerceAtLeast(4f), h - 2f),
                                cornerRadius = CornerRadius(6f, 6f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                            )
                        }
                    }
                }

                // Track 2: Captions Bars
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .padding(horizontal = 2.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    drawRoundRect(
                        color = Color(0x240284C7),
                        size = size,
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    captions.forEach { cap ->
                        val sx = (cap.startMs.toFloat() / totalMs) * w
                        val ex = (cap.endMs.toFloat() / totalMs) * w
                        drawRoundRect(
                            color = Color(0xFF0284C7).copy(alpha = 0.85f),
                            topLeft = Offset(sx, 2f),
                            size = Size((ex - sx).coerceAtLeast(6f), h - 4f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }

                // Track 3: Context-Aware Sound Effects Markers
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .padding(horizontal = 2.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    drawRoundRect(
                        color = Color(0x1E0284C7),
                        size = size,
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    placedSfx.forEach { sfx ->
                        val sx = (sfx.timestampMs.toFloat() / totalMs) * w
                        val durW = ((sfx.durationMs.toFloat() / totalMs) * w).coerceAtLeast(10.dp.toPx())
                        drawRoundRect(
                            color = Color(sfx.category.accentHex).copy(alpha = 0.90f),
                            topLeft = Offset(sx, 2f),
                            size = Size(durW.coerceAtMost(w - sx), h - 4f),
                            cornerRadius = CornerRadius(5f, 5f)
                        )
                    }
                }

                // Track 4: Real Audio Waveform & Adaptive Music Ducking Bar
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 2.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val peaks = metadata.waveformPeaks
                    if (peaks.isNotEmpty()) {
                        val barW = w / peaks.size.toFloat()
                        peaks.forEachIndexed { idx, amp ->
                            val barH = (amp * h * 0.9f).coerceAtLeast(2f)
                            val isSpeech = metadata.speechActivity.getOrNull(idx) == true
                            drawRect(
                                color = if (isSpeech) Color(0xFF0284C7) else Color(0xFF38BDF8).copy(alpha = 0.72f),
                                topLeft = Offset(idx * barW + 1f, (h - barH) / 2f),
                                size = Size((barW - 2f).coerceAtLeast(1.5f), barH)
                            )
                        }
                    }
                    if (musicPlacement.trackId != null) {
                        drawLine(
                            color = StudioEmerald,
                            start = Offset(0f, h - 3f),
                            end = Offset(w, h - 3f),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }
            }

            // Playhead vertical needle across all 4 tracks
            Canvas(modifier = Modifier.fillMaxSize()) {
                val x = (playheadMs.toFloat() / totalMs).coerceIn(0f, 1f) * size.width
                drawLine(
                    color = Color(0xFF0B1F3A),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 2.dp.toPx()
                )
                drawCircle(
                    color = Color(0xFF0284C7),
                    radius = 5.5.dp.toPx(),
                    center = Offset(x, 6.dp.toPx())
                )
            }
        }

        // Clip Trim & Split Segment Pills
        if (clips.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(clips, key = { it.id }) { clip ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianElevated)
                            .border(1.dp, Color(0x807DD3FC), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${clip.label} (${formatTimecode(clip.startMs)}–${formatTimecode(clip.endMs)})",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.clickable { onSeekMs(clip.startMs) }
                        )
                        Text(
                            text = "Trim In",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanGlow,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(CyanGlow.copy(alpha = 0.14f))
                                .clickable {
                                    if (playheadMs < clip.endMs - 400L) {
                                        onTrimClip(clip.id, playheadMs, clip.endMs)
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        Text(
                            text = "Trim Out",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonViolet,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(NeonViolet.copy(alpha = 0.16f))
                                .clickable {
                                    if (playheadMs > clip.startMs + 400L) {
                                        onTrimClip(clip.id, clip.startMs, playheadMs)
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        if (clips.size > 1) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete clip segment",
                                tint = StudioCrimson,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { onDeleteClip(clip.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
