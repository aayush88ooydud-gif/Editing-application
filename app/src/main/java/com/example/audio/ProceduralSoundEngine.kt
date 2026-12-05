package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.MusicMood
import com.example.model.MusicPlacement
import com.example.model.MusicTrackAsset
import com.example.model.PlacedSoundEffect
import com.example.model.SoundEffectAsset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Original on-device DSP sound synthesizer and timeline audio mixer.
 * Generates 100% original, royalty-free PCM waveforms for every SFX preset and BGM loop,
 * provides real-time AudioTrack previewing, and renders timeline-synchronized WAV mixes
 * with dialogue ducking and smooth audio fades for Media3 Transformer export.
 */
class ProceduralSoundEngine {

    companion object {
        const val SAMPLE_RATE = 44100
        private const val TWO_PI = 2.0 * PI
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var previewJob: Job? = null
    @Volatile
    private var activePreviewTrack: AudioTrack? = null

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        val track = activePreviewTrack
        activePreviewTrack = null
        try {
            track?.pause()
            track?.flush()
            track?.stop()
            track?.release()
        } catch (_: Exception) {
        }
    }

    fun previewSoundEffect(asset: SoundEffectAsset, volume: Float = 0.85f, onDone: () -> Unit = {}) {
        stopPreview()
        previewJob = scope.launch {
            val samples = synthesizeSfxSamples(asset.id, asset.durationMs)
            playPcmSamples(samples, volume.coerceIn(0f, 1f))
            withContext(Dispatchers.Main) { onDone() }
        }
    }

    fun previewMusicTrack(track: MusicTrackAsset, durationMs: Long = 5500L, volume: Float = 0.6f, onDone: () -> Unit = {}) {
        stopPreview()
        previewJob = scope.launch {
            val samples = synthesizeMusicLoop(track.mood, durationMs)
            playPcmSamples(samples, volume.coerceIn(0f, 1f))
            withContext(Dispatchers.Main) { onDone() }
        }
    }

    /**
     * One-shot non-blocking SFX trigger for synchronized timeline playback preview.
     */
    fun triggerOneShotSfx(assetId: String, durationMs: Long, gain: Float) {
        scope.launch {
            val samples = synthesizeSfxSamples(assetId, durationMs)
            playOneShotSamples(samples, gain.coerceIn(0f, 1f))
        }
    }

    private fun playPcmSamples(samples: FloatArray, gain: Float) {
        val pcm = floatToPcm16(samples, gain)
        val bufferSize = maxOf(
            pcm.size * 2,
            AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
        )
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bufferSize)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        activePreviewTrack = track
        try {
            track.play()
            var offset = 0
            val chunkSize = 2048
            while (offset < pcm.size && activePreviewTrack === track) {
                val len = minOf(chunkSize, pcm.size - offset)
                val written = track.write(pcm, offset, len)
                if (written <= 0) break
                offset += written
            }
        } catch (_: Exception) {
        } finally {
            try {
                if (activePreviewTrack === track) {
                    track.stop()
                    activePreviewTrack = null
                }
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun playOneShotSamples(samples: FloatArray, gain: Float) {
        val pcm = floatToPcm16(samples, gain)
        val byteLen = (pcm.size * 2).coerceAtLeast(4096)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteLen)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (_: Exception) {
            return
        }
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            val sleepMs = (samples.size * 1000L / SAMPLE_RATE) + 80L
            Thread.sleep(sleepMs)
            track.stop()
        } catch (_: Exception) {
        } finally {
            try {
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Renders the complete edited SFX + adaptive ducked Background Music timeline into a 16-bit WAV file
     * for Media3 Transformer multi-track audio composition export.
     */
    suspend fun renderTimelineAudioMixWav(
        outputFile: File,
        totalDurationMs: Long,
        placedSfx: List<PlacedSoundEffect>,
        musicPlacement: MusicPlacement,
        sfxMasterVolume: Float,
        musicMasterVolume: Float,
        speechActivity: List<Boolean>,
        sourceDurationMs: Long
    ): File = withContext(Dispatchers.IO) {
        val safeDurationMs = totalDurationMs.coerceIn(500L, 180_000L)
        val totalSamples = ((safeDurationMs * SAMPLE_RATE) / 1000L).toInt()
        val mixBuffer = FloatArray(totalSamples)

        // 1. Background music layer with dialogue ducking, dramatic swells, and smooth fades
        val musicAsset = SoundCatalog.findMusicById(musicPlacement.trackId)
        if (musicAsset != null && musicMasterVolume > 0.01f && musicPlacement.volume > 0.01f) {
            val bgmRaw = synthesizeMusicLoop(musicAsset.mood, safeDurationMs)
            val baseGain = (musicPlacement.volume * musicMasterVolume).coerceIn(0f, 1f)
            val fadeInSamples = ((musicPlacement.fadeInMs * SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)
            val fadeOutSamples = ((musicPlacement.fadeOutMs * SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)

            var smoothDuck = 1f
            for (i in 0 until minOf(totalSamples, bgmRaw.size)) {
                val timeMs = (i * 1000L) / SAMPLE_RATE
                val speechBucket = if (speechActivity.isNotEmpty() && sourceDurationMs > 0L) {
                    ((timeMs.toFloat() / sourceDurationMs.toFloat()) * speechActivity.size)
                        .toInt()
                        .coerceIn(0, speechActivity.lastIndex)
                } else -1

                val isSpeaking = speechBucket >= 0 && speechActivity[speechBucket]
                val targetDuck = if (musicPlacement.autoDucking && isSpeaking) {
                    1f - (musicPlacement.duckingStrength * 0.65f)
                } else {
                    1f
                }
                // Smooth envelope follower (~80ms attack/release) to prevent abrupt volume steps
                smoothDuck += (targetDuck - smoothDuck) * 0.0008f

                // Subtle dramatic swell boost around key moments
                val swellBoost = if (musicPlacement.swellTimestampsMs.any { abs(it - timeMs) < 900L }) 1.22f else 1.0f

                val fadeIn = if (i < fadeInSamples) i.toFloat() / fadeInSamples else 1f
                val fadeOut = if (i > totalSamples - fadeOutSamples) {
                    (totalSamples - i).coerceAtLeast(0).toFloat() / fadeOutSamples
                } else 1f

                mixBuffer[i] += bgmRaw[i] * baseGain * smoothDuck * swellBoost * fadeIn * fadeOut
            }
        }

        // 2. Context-aware SFX layer with smooth fades and dialogue-aware gain
        if (sfxMasterVolume > 0.01f) {
            for (sfx in placedSfx) {
                if (!isActive) break
                val startSample = ((sfx.timestampMs * SAMPLE_RATE) / 1000L).toInt()
                if (startSample >= totalSamples) continue
                val sfxSamples = synthesizeSfxSamples(sfx.assetId, sfx.durationMs)
                val fadeInSamples = ((sfx.fadeInMs * SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)
                val fadeOutSamples = ((sfx.fadeOutMs * SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)
                val dialogueFactor = if (sfx.duckedForDialogue) 0.58f else 1.0f
                val gain = (sfx.volume * sfxMasterVolume * dialogueFactor).coerceIn(0f, 1.15f)

                for (j in sfxSamples.indices) {
                    val dst = startSample + j
                    if (dst < 0 || dst >= totalSamples) continue
                    val fIn = if (j < fadeInSamples) j.toFloat() / fadeInSamples else 1f
                    val fOut = if (j > sfxSamples.size - fadeOutSamples) {
                        (sfxSamples.size - j).coerceAtLeast(0).toFloat() / fadeOutSamples
                    } else 1f
                    mixBuffer[dst] += sfxSamples[j] * gain * fIn * fOut
                }
            }
        }

        // 3. Soft limiter & write standard RIFF WAV file
        val pcm16 = floatToPcm16(mixBuffer, 1.0f)
        writeWavFile(outputFile, pcm16, SAMPLE_RATE)
        outputFile
    }

    fun synthesizeSfxSamples(assetId: String, durationMs: Long): FloatArray {
        val count = ((durationMs.coerceIn(180L, 2500L) * SAMPLE_RATE) / 1000L).toInt()
        val out = FloatArray(count)
        val rng = Random(assetId.hashCode())
        var phase = 0.0
        var lpState = 0.0

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = i.toDouble() / count.toDouble() // 0..1 progress
            val env = sin(PI * u.coerceIn(0.0, 1.0))

            val sample: Double = when (assetId) {
                "sfx_funny_boing" -> {
                    val freq = 140.0 + 260.0 * exp(-u * 2.5) + 45.0 * sin(TWO_PI * 14.0 * t)
                    phase += TWO_PI * freq / SAMPLE_RATE
                    sin(phase) * exp(-u * 3.0) * 0.85
                }
                "sfx_funny_pop" -> {
                    val freq = 260.0 + 780.0 * u * u
                    phase += TWO_PI * freq / SAMPLE_RATE
                    sin(phase) * exp(-u * 6.5) * 0.9
                }
                "sfx_funny_whistle" -> {
                    val freq = 520.0 + 1350.0 * u
                    phase += TWO_PI * freq / SAMPLE_RATE
                    (sin(phase) + 0.15 * sin(phase * 2.0)) * env * 0.7
                }
                "sfx_funny_rimshot" -> {
                    val n = rng.nextDouble(-1.0, 1.0)
                    when {
                        u < 0.18 -> (sin(TWO_PI * 190.0 * t) * 0.6 + n * 0.4) * exp(-u * 24.0)
                        u in 0.24..0.44 -> {
                            val lt = u - 0.24
                            (sin(TWO_PI * 140.0 * t) * 0.7 + n * 0.3) * exp(-lt * 22.0)
                        }
                        u > 0.50 -> {
                            val lt = u - 0.50
                            (n * 0.65 + sin(TWO_PI * 3400.0 * t) * 0.25) * exp(-lt * 5.0)
                        }
                        else -> 0.0
                    }
                }
                "sfx_funny_meme_bonk" -> {
                    val freq = 420.0 * exp(-u * 3.5) + 180.0
                    phase += TWO_PI * freq / SAMPLE_RATE
                    (sin(phase) + 0.4 * sin(phase * 2.7)) * exp(-u * 7.0) * 0.9
                }
                "sfx_suspense_riser", "sfx_trans_riser_hit" -> {
                    val freq = 80.0 + 920.0 * u * u
                    phase += TWO_PI * freq / SAMPLE_RATE
                    val noise = rng.nextDouble(-1.0, 1.0)
                    lpState += (noise - lpState) * (0.04 + 0.35 * u)
                    val hit = if (assetId == "sfx_trans_riser_hit" && u > 0.88) {
                        sin(TWO_PI * 65.0 * t) * exp(-(u - 0.88) * 30.0) * 1.1
                    } else 0.0
                    (sin(phase) * 0.45 + lpState * 0.55) * (u * u) + hit
                }
                "sfx_suspense_drone", "sfx_scary_rumble" -> {
                    val f1 = if (assetId == "sfx_scary_rumble") 48.0 else 64.0
                    val f2 = f1 * 1.03
                    (sin(TWO_PI * f1 * t) * 0.55 + sin(TWO_PI * f2 * t) * 0.45 +
                        0.2 * sin(TWO_PI * (f1 * 1.5) * t)) * env * 0.8
                }
                "sfx_suspense_tick" -> {
                    val beatPos = (t * 4.0) % 1.0
                    val click = if (beatPos < 0.06) {
                        (sin(TWO_PI * 1950.0 * t) + rng.nextDouble(-0.5, 0.5)) * exp(-beatPos * 60.0)
                    } else 0.0
                    click * 0.85
                }
                "sfx_suspense_shimmer" -> {
                    val s = sin(TWO_PI * 1320.0 * t) * 0.4 +
                        sin(TWO_PI * 1987.0 * t) * 0.35 +
                        sin(TWO_PI * 2645.0 * t) * 0.25
                    s * env * (0.6 + 0.4 * sin(TWO_PI * 5.0 * t)) * 0.65
                }
                "sfx_suspense_braam" -> {
                    val base = 58.0
                    val saw = ((t * base) % 1.0) * 2.0 - 1.0
                    val saw2 = ((t * (base * 1.015)) % 1.0) * 2.0 - 1.0
                    val raw = (saw + saw2) * 0.5 + sin(TWO_PI * base * 0.5 * t) * 0.6
                    lpState += (raw - lpState) * 0.12
                    lpState * (1.0 - u * 0.55) * minOf(1.0, u * 16.0) * 0.9
                }
                "sfx_scary_heartbeat" -> {
                    val lub = if (u < 0.22) sin(TWO_PI * 56.0 * t) * exp(-u * 18.0) else 0.0
                    val dub = if (u in 0.28..0.62) {
                        val lt = u - 0.28
                        sin(TWO_PI * 48.0 * t) * exp(-lt * 15.0) * 0.85
                    } else 0.0
                    (lub + dub) * 0.95
                }
                "sfx_scary_sting" -> {
                    val f1 = 1120.0 + 180.0 * u
                    val f2 = 1185.0 + 210.0 * u
                    (sin(TWO_PI * f1 * t) + sin(TWO_PI * f2 * t) * 0.9) * exp(-u * 3.8) * 0.45
                }
                "sfx_scary_impact", "sfx_action_impact" -> {
                    val freq = 135.0 * exp(-u * 8.0) + 38.0
                    phase += TWO_PI * freq / SAMPLE_RATE
                    val noise = rng.nextDouble(-1.0, 1.0) * exp(-u * 10.0)
                    (sin(phase) * 0.85 + noise * 0.45) * exp(-u * 3.2)
                }
                "sfx_scary_whisper", "sfx_trans_whoosh", "sfx_trans_swish" -> {
                    val noise = rng.nextDouble(-1.0, 1.0)
                    val cutoff = when (assetId) {
                        "sfx_trans_swish" -> 0.08 + 0.55 * env
                        "sfx_scary_whisper" -> 0.03 + 0.18 * env
                        else -> 0.05 + 0.32 * env
                    }
                    lpState += (noise - lpState) * cutoff
                    val body = sin(TWO_PI * (90.0 + 160.0 * env) * t) * 0.22
                    (lpState * 0.95 + body) * env * 0.9
                }
                "sfx_sad_piano" -> {
                    // A minor 9 chord: A3, C4, E4, B4
                    val chord = sin(TWO_PI * 220.0 * t) * 0.38 +
                        sin(TWO_PI * 261.63 * t) * 0.30 +
                        sin(TWO_PI * 329.63 * t) * 0.26 +
                        sin(TWO_PI * 493.88 * t) * 0.16
                    chord * exp(-u * 2.8) * minOf(1.0, u * 45.0) * 0.85
                }
                "sfx_sad_swell", "sfx_sad_ambience" -> {
                    val chord = sin(TWO_PI * 146.83 * t) * 0.45 +
                        sin(TWO_PI * 220.0 * t) * 0.35 +
                        sin(TWO_PI * 261.63 * t) * 0.25
                    val air = if (assetId == "sfx_sad_ambience") {
                        val n = rng.nextDouble(-1.0, 1.0)
                        lpState += (n - lpState) * 0.05
                        lpState * 0.35
                    } else 0.0
                    (chord * 0.75 + air) * env * 0.75
                }
                "sfx_sad_harp" -> {
                    val notes = doubleArrayOf(523.25, 440.0, 392.0, 329.63)
                    val idx = (u * notes.size).toInt().coerceIn(0, notes.lastIndex)
                    val localU = (u * notes.size) - idx
                    sin(TWO_PI * notes[idx] * t) * exp(-localU * 4.5) * 0.75
                }
                "sfx_sad_chime" -> {
                    (sin(TWO_PI * 880.0 * t) * 0.55 + sin(TWO_PI * 1760.0 * t) * 0.25) *
                        exp(-u * 3.5) * 0.75
                }
                "sfx_action_explosion" -> {
                    val noise = rng.nextDouble(-1.0, 1.0)
                    lpState += (noise - lpState) * (0.28 * (1.0 - u * 0.8))
                    val sub = sin(TWO_PI * (82.0 * exp(-u * 5.0) + 32.0) * t)
                    (lpState * 0.85 + sub * 0.65) * exp(-u * 2.6) * 0.95
                }
                "sfx_action_victory" -> {
                    val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5)
                    val idx = (u * notes.size).toInt().coerceIn(0, notes.lastIndex)
                    val localU = (u * notes.size) - idx
                    val tone = sin(TWO_PI * notes[idx] * t) * 0.65 + sin(TWO_PI * notes[idx] * 2.0 * t) * 0.25
                    tone * exp(-localU * 3.0) * 0.8
                }
                "sfx_action_powerup" -> {
                    val step = (u * 8).toInt()
                    val freq = 330.0 * Math.pow(1.12246, step.toDouble())
                    val sq = if (sin(TWO_PI * freq * t) >= 0) 0.5 else -0.5
                    (sq * 0.45 + sin(TWO_PI * freq * t) * 0.55) * (1.0 - u * 0.3) * 0.7
                }
                "sfx_action_laser" -> {
                    val freq = 1650.0 * exp(-u * 5.5) + 140.0
                    phase += TWO_PI * freq / SAMPLE_RATE
                    sin(phase) * (1.0 - u * 0.65) * 0.85
                }
                "sfx_trans_glitch" -> {
                    val gate = if (((u * 14).toInt() % 2) == 0) 1.0 else 0.15
                    val bit = sin(TWO_PI * (440.0 + ((u * 9).toInt() * 190.0)) * t)
                    val quantized = ((bit * 4.0).toInt() / 4.0)
                    (quantized * 0.6 + rng.nextDouble(-0.4, 0.4)) * gate * env * 0.8
                }
                "sfx_trans_bassdrop" -> {
                    val freq = 130.0 * exp(-u * 3.4) + 34.0
                    phase += TWO_PI * freq / SAMPLE_RATE
                    tanh(sin(phase) * 1.45) * (1.0 - u * 0.5) * 0.9
                }
                else -> sin(TWO_PI * 440.0 * t) * env * 0.6
            }

            out[i] = tanh(sample).toFloat()
        }
        return out
    }

    fun synthesizeMusicLoop(mood: MusicMood, durationMs: Long, seamlessLoop: Boolean = false): FloatArray {
        val bpm = when (mood) {
            MusicMood.UPBEAT_REELS -> 122.0
            MusicMood.CINEMATIC_EPIC -> 96.0
            MusicMood.EMOTIONAL_PIANO -> 74.0
            MusicMood.DARK_SUSPENSE -> 88.0
            MusicMood.LOFI_CHILL -> 82.0
            MusicMood.GAMING_HYPE -> 132.0
        }
        val beatDuration = 60.0 / bpm
        val effectiveDurationMs = if (seamlessLoop) {
            // Exact 4-bar cycle (16 beats) for seamless zero-pop looping
            (beatDuration * 16.0 * 1000.0).toLong().coerceIn(4000L, 16000L)
        } else {
            durationMs.coerceIn(500L, 180_000L)
        }
        val count = ((effectiveDurationMs * SAMPLE_RATE) / 1000L).toInt()
        val out = FloatArray(count)

        // Chord root frequencies (4-bar loop)
        val progression = when (mood) {
            MusicMood.UPBEAT_REELS -> doubleArrayOf(220.0, 174.61, 261.63, 196.0)
            MusicMood.CINEMATIC_EPIC -> doubleArrayOf(146.83, 116.54, 174.61, 130.81)
            MusicMood.EMOTIONAL_PIANO -> doubleArrayOf(130.81, 103.83, 155.56, 116.54)
            MusicMood.DARK_SUSPENSE -> doubleArrayOf(92.50, 98.00, 82.41, 87.31)
            MusicMood.LOFI_CHILL -> doubleArrayOf(196.0, 164.81, 130.81, 146.83)
            MusicMood.GAMING_HYPE -> doubleArrayOf(164.81, 130.81, 146.83, 196.0)
        }

        val isMinor = mood != MusicMood.LOFI_CHILL
        val thirdRatio = if (isMinor) 1.1892 else 1.2599
        val edgeFadeSamples = if (seamlessLoop) (SAMPLE_RATE * 0.02).toInt() else 1

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val beatNum = (t / beatDuration).toInt()
            val beatFrac = (t / beatDuration) - beatNum
            val barIdx = (beatNum / 4) % progression.size
            val root = progression[barIdx]

            // Warm harmonic pad
            val pad = (
                sin(TWO_PI * root * t) * 0.32 +
                    sin(TWO_PI * root * thirdRatio * t) * 0.22 +
                    sin(TWO_PI * root * 1.4983 * t) * 0.22
                ) * (0.72 + 0.28 * cos(TWO_PI * 0.25 * t))

            // Rhythmic bass / pulse
            val pulseEnv = exp(-beatFrac * when (mood) {
                MusicMood.EMOTIONAL_PIANO, MusicMood.LOFI_CHILL -> 3.0
                else -> 6.5
            })
            val bass = sin(TWO_PI * (root * 0.5) * t) * pulseEnv * when (mood) {
                MusicMood.EMOTIONAL_PIANO -> 0.20
                MusicMood.DARK_SUSPENSE -> 0.45
                else -> 0.36
            }

            // Gentle melodic arpeggio / top line
            val arpNote = when (beatNum % 4) {
                0 -> root * 2.0
                1 -> root * 2.0 * thirdRatio
                2 -> root * 2.0 * 1.4983
                else -> root * 2.0 * thirdRatio
            }
            val arpEnv = exp(-beatFrac * 4.8)
            val melody = sin(TWO_PI * arpNote * t) * arpEnv * when (mood) {
                MusicMood.DARK_SUSPENSE -> 0.08
                MusicMood.EMOTIONAL_PIANO -> 0.28
                MusicMood.UPBEAT_REELS, MusicMood.GAMING_HYPE -> 0.24
                else -> 0.18
            }

            // Soft kick transient on beats for energetic moods
            val kick = if (mood == MusicMood.UPBEAT_REELS || mood == MusicMood.GAMING_HYPE || mood == MusicMood.CINEMATIC_EPIC) {
                if (beatFrac < 0.18) {
                    sin(TWO_PI * (95.0 * exp(-beatFrac * 24.0) + 42.0) * t) * exp(-beatFrac * 22.0) * 0.30
                } else 0.0
            } else 0.0

            val loopEdgeEnv = if (seamlessLoop) {
                val fi = if (i < edgeFadeSamples) i.toDouble() / edgeFadeSamples else 1.0
                val fo = if (i >= count - edgeFadeSamples) (count - 1 - i).coerceAtLeast(0).toDouble() / edgeFadeSamples else 1.0
                fi * fo
            } else 1.0

            out[i] = (tanh((pad * 0.5 + bass + melody + kick) * 0.65) * loopEdgeEnv).toFloat()
        }
        return out
    }

    private fun floatToPcm16(samples: FloatArray, gain: Float): ShortArray {
        val pcm = ShortArray(samples.size)
        for (i in samples.indices) {
            val v = tanh((samples[i] * gain).toDouble()).toFloat()
            pcm[i] = (v * 32767f).toInt().coerceIn(-32768, 32767).toShort()
        }
        return pcm
    }

    private fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        val dataSize = pcm.size * 2
        val byteRate = sampleRate * 2
        file.parentFile?.mkdirs()
        BufferedOutputStream(FileOutputStream(file)).use { out ->
            fun writeString(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
            fun writeIntLE(v: Int) {
                out.write(v and 0xFF)
                out.write((v shr 8) and 0xFF)
                out.write((v shr 16) and 0xFF)
                out.write((v shr 24) and 0xFF)
            }
            fun writeShortLE(v: Int) {
                out.write(v and 0xFF)
                out.write((v shr 8) and 0xFF)
            }

            writeString("RIFF")
            writeIntLE(36 + dataSize)
            writeString("WAVE")
            writeString("fmt ")
            writeIntLE(16) // PCM chunk size
            writeShortLE(1) // PCM audio format
            writeShortLE(1) // Mono
            writeIntLE(sampleRate)
            writeIntLE(byteRate)
            writeShortLE(2) // Block align
            writeShortLE(16) // Bits per sample
            writeString("data")
            writeIntLE(dataSize)

            for (sample in pcm) {
                writeShortLE(sample.toInt())
            }
        }
    }
}
