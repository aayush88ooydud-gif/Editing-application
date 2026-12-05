package com.example.media

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.audio.ProceduralSoundEngine
import com.example.audio.SoundCatalog
import com.example.model.CaptionSegment
import com.example.model.MusicPlacement
import com.example.model.PlacedSoundEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Synchronizes real-time SFX triggers and seamless bar-aligned dialogue-ducked background music
 * playback with ExoPlayer during Studio Preview without blocking the UI thread.
 */
class SyncedAudioPreviewController(
    private val soundEngine: ProceduralSoundEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bgmLock = Any()
    private val firedSfxIds = mutableSetOf<String>()
    private var lastPositionMs = -1L

    private var bgmJob: Job? = null
    @Volatile
    private var bgmTrack: AudioTrack? = null
    @Volatile
    private var currentBgmTrackId: String? = null
    @Volatile
    private var currentGain: Float = 0.25f

    fun onSeekOrReset() {
        firedSfxIds.clear()
        lastPositionMs = -1L
        soundEngine.stopAllOneShots()
    }

    fun onPlaybackTick(
        positionMs: Long,
        isPlaying: Boolean,
        placedSfx: List<PlacedSoundEffect>,
        captions: List<CaptionSegment>,
        speechActivity: List<Boolean>,
        videoDurationMs: Long,
        musicPlacement: MusicPlacement,
        sfxMasterVolume: Float,
        musicMasterVolume: Float
    ) {
        if (!isPlaying) {
            if (bgmTrack != null || bgmJob != null) stopBgm()
            return
        }

        if (lastPositionMs >= 0L && positionMs + 300L < lastPositionMs) {
            firedSfxIds.clear()
        }
        lastPositionMs = positionMs

        // 1. Trigger SFX cleanly once per pass
        if (sfxMasterVolume > 0.02f) {
            for (sfx in placedSfx) {
                if (sfx.id !in firedSfxIds && positionMs in sfx.timestampMs..(sfx.timestampMs + 220L)) {
                    firedSfxIds.add(sfx.id)
                    val duckFactor = if (sfx.duckedForDialogue) 0.6f else 1f
                    soundEngine.triggerOneShotSfx(
                        assetId = sfx.assetId,
                        durationMs = sfx.durationMs,
                        gain = (sfx.volume * sfxMasterVolume * duckFactor).coerceIn(0f, 1f)
                    )
                }
            }
        }

        // 2. Smooth adaptive ducked BGM loop
        val trackId = musicPlacement.trackId
        if (trackId == null || musicMasterVolume <= 0.02f || musicPlacement.volume <= 0.02f) {
            if (bgmTrack != null || bgmJob != null) stopBgm()
            return
        }

        val isSpeaking = isSpeechActive(positionMs, captions, speechActivity, videoDurationMs)
        val duck = if (musicPlacement.autoDucking && isSpeaking) {
            1f - (musicPlacement.duckingStrength * 0.65f)
        } else 1f
        val swell = if (musicPlacement.swellTimestampsMs.any { abs(it - positionMs) < 900L }) 1.18f else 1f
        val targetGain = (musicPlacement.volume * musicMasterVolume * duck * swell).coerceIn(0.02f, 0.95f)
        // Smooth volume ramp to prevent zipper/click noise
        currentGain += (targetGain - currentGain) * 0.25f
        val activeTrack = bgmTrack
        if (activeTrack != null) {
            try {
                if (activeTrack.state == AudioTrack.STATE_INITIALIZED) {
                    activeTrack.setVolume(currentGain)
                }
            } catch (_: Exception) {
            }
        }

        val needsStart = synchronized(bgmLock) {
            currentBgmTrackId != trackId || bgmJob?.isActive != true
        }
        if (needsStart) {
            startBgmLoop(trackId)
        }
    }

    private fun startBgmLoop(trackId: String) {
        stopBgm()
        val asset = SoundCatalog.findMusicById(trackId) ?: return
        val job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            val samples = soundEngine.loadMusicSamples(
                track = asset,
                durationMs = if (asset.isRealAudio) 36_000L else 8_000L,
                seamlessLoop = true
            )
            if (!isActive) return@launch
            val pcm = ShortArray(samples.size) { i ->
                (samples[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
            }
            val minBuf = AudioTrack.getMinBufferSize(
                ProceduralSoundEngine.SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return@launch

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(ProceduralSoundEngine.SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf * 2, 16384))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                return@launch
            }

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                try { track.release() } catch (_: Exception) {}
                return@launch
            }

            val registered = synchronized(bgmLock) {
                if (isActive && currentBgmTrackId == trackId) {
                    bgmTrack = track
                    true
                } else {
                    false
                }
            }
            if (!registered) {
                try { track.release() } catch (_: Exception) {}
                return@launch
            }

            try {
                track.setVolume(currentGain)
                track.play()
                var offset = 0
                val chunk = 2048
                while (isActive && bgmTrack === track) {
                    val len = minOf(chunk, pcm.size - offset)
                    val written = track.write(pcm, offset, len)
                    if (written <= 0) break
                    offset += written
                    if (offset >= pcm.size) offset = 0
                }
            } catch (_: Exception) {
            } finally {
                synchronized(bgmLock) {
                    if (bgmTrack === track) {
                        bgmTrack = null
                    }
                }
                try {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.pause()
                    }
                    track.flush()
                    track.stop()
                } catch (_: Exception) {
                }
                try {
                    track.release()
                } catch (_: Exception) {
                }
            }
        }
        synchronized(bgmLock) {
            currentBgmTrackId = trackId
            bgmJob = job
        }
        job.start()
    }

    fun stopBgm() {
        val jobToCancel: Job?
        val trackToStop: AudioTrack?
        synchronized(bgmLock) {
            jobToCancel = bgmJob
            trackToStop = bgmTrack
            bgmJob = null
            bgmTrack = null
            currentBgmTrackId = null
        }
        jobToCancel?.cancel()
        soundEngine.stopAllOneShots()
        if (trackToStop != null) {
            // Only pause/stop to unblock write(); the streaming coroutine's finally block releases the track once.
            scope.launch {
                try {
                    if (trackToStop.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        trackToStop.pause()
                    }
                    trackToStop.flush()
                    trackToStop.stop()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun release() {
        stopBgm()
        firedSfxIds.clear()
    }

    private fun isSpeechActive(
        positionMs: Long,
        captions: List<CaptionSegment>,
        speechActivity: List<Boolean>,
        durationMs: Long
    ): Boolean {
        if (captions.any { positionMs in it.startMs..it.endMs }) return true
        if (speechActivity.isNotEmpty() && durationMs > 0L) {
            val idx = ((positionMs.toFloat() / durationMs.toFloat()) * speechActivity.size)
                .toInt()
                .coerceIn(0, speechActivity.lastIndex)
            return speechActivity[idx]
        }
        return false
    }
}
