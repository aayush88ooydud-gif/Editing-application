package com.example.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Modular DSP waveform synthesizer for all 64 original royalty-free sound effects.
 * Each assetId produces a distinct, sculpted acoustic or electronic signature.
 */
object SfxSynthesizer {

    private const val TWO_PI = 2.0 * PI

    fun synthesize(assetId: String, durationMs: Long, sampleRate: Int): FloatArray {
        val count = ((durationMs.coerceIn(140L, 2600L) * sampleRate) / 1000L).toInt()
        val out = FloatArray(count)
        val rng = Random(assetId.hashCode())
        var phase = 0.0
        var phase2 = 0.0
        var lpState = 0.0
        var hpState = 0.0
        var prevNoise = 0.0

        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val u = i.toDouble() / count.toDouble()
            val env = sin(PI * u.coerceIn(0.0, 1.0))
            val quickAttack = minOf(1.0, u * 40.0)

            val sample: Double = when (assetId) {
                // ================= FUNNY & MEME (12) =================
                "sfx_funny_boing" -> {
                    val freq = 140.0 + 260.0 * exp(-u * 2.5) + 45.0 * sin(TWO_PI * 14.0 * t)
                    phase += TWO_PI * freq / sampleRate
                    sin(phase) * exp(-u * 3.0) * 0.85
                }
                "sfx_funny_pop" -> {
                    val freq = 260.0 + 780.0 * u * u
                    phase += TWO_PI * freq / sampleRate
                    sin(phase) * exp(-u * 6.5) * 0.9
                }
                "sfx_funny_whistle" -> {
                    val freq = 520.0 + 1350.0 * u
                    phase += TWO_PI * freq / sampleRate
                    (sin(phase) + 0.15 * sin(phase * 2.0)) * env * 0.72
                }
                "sfx_funny_whistle_down" -> {
                    val freq = 1880.0 - 1420.0 * u
                    phase += TWO_PI * freq / sampleRate
                    (sin(phase) + 0.14 * sin(phase * 2.0)) * env * 0.72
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
                    phase += TWO_PI * freq / sampleRate
                    (sin(phase) + 0.4 * sin(phase * 2.7)) * exp(-u * 7.0) * 0.92
                }
                "sfx_funny_sad_trombone" -> {
                    // Classic 4-step descending wah-wah-wah-waaaah brass glide
                    val baseFreq = when {
                        u < 0.22 -> 311.13 // D#4
                        u < 0.44 -> 293.66 // D4
                        u < 0.66 -> 277.18 // C#4
                        else -> 261.63 - 38.0 * ((u - 0.66) / 0.34) // C4 droop
                    }
                    val vib = if (u >= 0.66) 8.0 * sin(TWO_PI * 6.5 * t) else 0.0
                    phase += TWO_PI * (baseFreq + vib) / sampleRate
                    val saw = ((phase / TWO_PI) % 1.0) * 2.0 - 1.0
                    val brass = sin(phase) * 0.55 + saw * 0.35 + sin(phase * 2.0) * 0.2
                    lpState += (brass - lpState) * 0.22
                    val stepLocal = when {
                        u < 0.22 -> u / 0.22
                        u < 0.44 -> (u - 0.22) / 0.22
                        u < 0.66 -> (u - 0.44) / 0.22
                        else -> (u - 0.66) / 0.34
                    }
                    lpState * sin(PI * stepLocal.coerceIn(0.0, 1.0)).pow(0.4) * 0.85
                }
                "sfx_funny_cartoon_slip" -> {
                    val freq = if (u < 0.65) {
                        340.0 + 1600.0 * (u / 0.65).pow(2.0)
                    } else {
                        val lt = (u - 0.65) / 0.35
                        95.0 * exp(-lt * 6.0) + 42.0
                    }
                    phase += TWO_PI * freq / sampleRate
                    val thud = if (u >= 0.65) rng.nextDouble(-0.5, 0.5) * exp(-(u - 0.65) * 16.0) else 0.0
                    (sin(phase) * 0.8 + thud) * quickAttack * (1.0 - u * 0.3)
                }
                "sfx_funny_record_scratch" -> {
                    val mod = 650.0 + 950.0 * sin(TWO_PI * 9.0 * t) * (1.0 - u * 0.5)
                    phase += TWO_PI * mod / sampleRate
                    val grit = rng.nextDouble(-1.0, 1.0)
                    hpState = 0.88 * (hpState + grit - prevNoise)
                    prevNoise = grit
                    (tanh(sin(phase) * 2.4) * 0.65 + hpState * 0.45) * env * 0.88
                }
                "sfx_funny_airhorn" -> {
                    // Punchy multi-detuned horn cluster (re-triggered hype burst)
                    val gate = when {
                        u < 0.16 -> 1.0
                        u in 0.20..0.36 -> 1.0
                        u > 0.40 -> 1.0 - (u - 0.40) * 0.55
                        else -> 0.0
                    }
                    val f1 = 440.0
                    val f2 = 447.0
                    val f3 = 554.37
                    val s = tanh((sin(TWO_PI * f1 * t) + sin(TWO_PI * f2 * t) + sin(TWO_PI * f3 * t) * 0.7) * 2.2)
                    s * gate * 0.72
                }
                "sfx_funny_clown_honk" -> {
                    val f = 370.0 + 60.0 * sin(PI * u)
                    phase += TWO_PI * f / sampleRate
                    val nasal = sin(phase) * 0.5 + sin(phase * 3.0) * 0.35 + sin(phase * 5.0) * 0.2
                    val burst = if (u < 0.42 || u > 0.52) 1.0 else 0.0
                    nasal * burst * env * 0.85
                }
                "sfx_funny_quack" -> {
                    val f = 290.0 + 180.0 * exp(-u * 6.0)
                    phase += TWO_PI * f / sampleRate
                    val formant = sin(TWO_PI * 1150.0 * t) * 0.45
                    val raw = tanh((sin(phase) + formant) * 1.9)
                    raw * env * exp(-u * 2.4) * 0.85
                }

                // ================= SUSPENSE (8) =================
                "sfx_suspense_riser", "sfx_trans_riser_hit" -> {
                    val freq = 80.0 + 920.0 * u * u
                    phase += TWO_PI * freq / sampleRate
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
                "sfx_suspense_plot_twist" -> {
                    val subFreq = 110.0 * exp(-u * 4.5) + 42.0
                    phase += TWO_PI * subFreq / sampleRate
                    val bell = sin(TWO_PI * 622.25 * t) * 0.35 + sin(TWO_PI * 880.0 * t) * 0.2
                    (sin(phase) * 0.85 + bell * exp(-u * 4.0)) * exp(-u * 2.5) * quickAttack * 0.95
                }
                "sfx_suspense_tension_build" -> {
                    val pulseRate = 2.0 + 7.0 * u * u
                    phase2 += TWO_PI * pulseRate / sampleRate
                    val thump = maxOf(0.0, sin(phase2)).pow(4.0)
                    val tone = sin(TWO_PI * (72.0 + 180.0 * u) * t)
                    (tone * (0.35 + 0.65 * thump)) * (0.3 + 0.7 * u) * 0.85
                }
                "sfx_suspense_detective_pluck" -> {
                    val notes = doubleArrayOf(110.0, 123.47, 130.81, 116.54)
                    val idx = (u * notes.size).toInt().coerceIn(0, notes.lastIndex)
                    val localU = (u * notes.size) - idx
                    val f = notes[idx]
                    (sin(TWO_PI * f * t) * 0.7 + sin(TWO_PI * f * 2.0 * t) * 0.25) * exp(-localU * 6.5) * 0.88
                }

                // ================= SCARY & TENSION (8) =================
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
                    (sin(TWO_PI * f1 * t) + sin(TWO_PI * f2 * t) * 0.9) * exp(-u * 3.8) * 0.48
                }
                "sfx_scary_impact", "sfx_action_impact" -> {
                    val freq = 135.0 * exp(-u * 8.0) + 38.0
                    phase += TWO_PI * freq / sampleRate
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
                "sfx_scary_creaky_door" -> {
                    val base = 240.0 + 120.0 * sin(TWO_PI * 1.6 * t) + 30.0 * sin(TWO_PI * 19.0 * t)
                    phase += TWO_PI * base / sampleRate
                    val pulse = 0.5 + 0.5 * sin(TWO_PI * (14.0 + 22.0 * u) * t)
                    (sin(phase) * 0.6 + sin(phase * 2.3) * 0.35) * pulse * env * 0.72
                }
                "sfx_scary_radio_static" -> {
                    val n = rng.nextDouble(-1.0, 1.0)
                    hpState = 0.75 * (hpState + n - prevNoise)
                    prevNoise = n
                    val crackle = if (rng.nextDouble() > 0.96) rng.nextDouble(-1.0, 1.0) * 1.4 else 0.0
                    val carrier = sin(TWO_PI * 1450.0 * t) * 0.12 * sin(TWO_PI * 7.0 * t)
                    (hpState * 0.55 + crackle * 0.4 + carrier) * env * 0.72
                }
                "sfx_scary_jumpscare" -> {
                    val f1 = 880.0 + 720.0 * exp(-u * 2.5)
                    val f2 = 932.0 + 640.0 * exp(-u * 2.2)
                    val sub = sin(TWO_PI * (90.0 * exp(-u * 6.0) + 36.0) * t)
                    val n = rng.nextDouble(-1.0, 1.0)
                    val shriek = tanh((sin(TWO_PI * f1 * t) + sin(TWO_PI * f2 * t) + n * 0.6) * 2.0)
                    (shriek * 0.65 + sub * 0.6) * exp(-u * 3.0) * quickAttack * 0.88
                }

                // ================= SAD & EMOTIONAL (8) =================
                "sfx_sad_piano" -> {
                    val chord = sin(TWO_PI * 220.0 * t) * 0.38 +
                        sin(TWO_PI * 261.63 * t) * 0.30 +
                        sin(TWO_PI * 329.63 * t) * 0.26 +
                        sin(TWO_PI * 493.88 * t) * 0.16
                    chord * exp(-u * 2.8) * quickAttack * 0.85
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
                "sfx_sad_violin" -> {
                    val freq = 392.0 - 62.37 * u + 4.5 * sin(TWO_PI * 5.2 * t)
                    phase += TWO_PI * freq / sampleRate
                    val bowed = sin(phase) * 0.6 + sin(phase * 2.0) * 0.25 + sin(phase * 3.0) * 0.12
                    bowed * env * 0.72
                }
                "sfx_sad_thunder" -> {
                    val n = rng.nextDouble(-1.0, 1.0)
                    lpState += (n - lpState) * (0.045 * (1.0 - u * 0.5))
                    val rumble = sin(TWO_PI * 42.0 * t) * 0.4 + sin(TWO_PI * 58.0 * t) * 0.3
                    val swell = (0.5 + 0.5 * sin(TWO_PI * 2.2 * t))
                    (lpState * 1.1 + rumble) * env * swell * 0.85
                }
                "sfx_sad_vinyl" -> {
                    val n = rng.nextDouble(-1.0, 1.0)
                    lpState += (n - lpState) * 0.08
                    val pop = if (rng.nextDouble() > 0.992) rng.nextDouble(-1.0, 1.0) * 0.85 else 0.0
                    val warmChord = (sin(TWO_PI * 196.0 * t) + sin(TWO_PI * 246.94 * t) * 0.7) * 0.18
                    (lpState * 0.25 + pop + warmChord) * env * 0.82
                }

                // ================= ACTION & GAMING (10) =================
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
                    val freq = 330.0 * 1.12246.pow(step.toDouble())
                    val sq = if (sin(TWO_PI * freq * t) >= 0) 0.5 else -0.5
                    (sq * 0.45 + sin(TWO_PI * freq * t) * 0.55) * (1.0 - u * 0.3) * 0.7
                }
                "sfx_action_laser" -> {
                    val freq = 1650.0 * exp(-u * 5.5) + 140.0
                    phase += TWO_PI * freq / sampleRate
                    sin(phase) * (1.0 - u * 0.65) * 0.85
                }
                "sfx_action_sword_clash" -> {
                    val n = rng.nextDouble(-1.0, 1.0) * exp(-u * 12.0)
                    val ring = sin(TWO_PI * 2410.0 * t) * 0.45 +
                        sin(TWO_PI * 3790.0 * t) * 0.35 +
                        sin(TWO_PI * 5120.0 * t) * 0.25
                    (ring * exp(-u * 4.5) + n * 0.7) * quickAttack * 0.85
                }
                "sfx_action_coin" -> {
                    val freq = if (u < 0.28) 987.77 else 1318.51 // B5 -> E6 classic arcade coin
                    val localEnv = if (u < 0.28) 1.0 else exp(-(u - 0.28) * 5.0)
                    (sin(TWO_PI * freq * t) * 0.75 + sin(TWO_PI * freq * 2.0 * t) * 0.22) * localEnv * 0.8
                }
                "sfx_action_gameover" -> {
                    val notes = doubleArrayOf(392.0, 349.23, 329.63, 261.63)
                    val idx = (u * notes.size).toInt().coerceIn(0, notes.lastIndex)
                    val localU = (u * notes.size) - idx
                    val f = notes[idx] * (1.0 - if (idx == 3) localU * 0.14 else 0.0)
                    val sq = if (sin(TWO_PI * f * t) >= 0) 0.6 else -0.6
                    (sq * 0.5 + sin(TWO_PI * f * t) * 0.5) * exp(-localU * 3.2) * 0.72
                }
                "sfx_action_shield_charge" -> {
                    val freq = 180.0 + 780.0 * u.pow(1.6)
                    phase += TWO_PI * freq / sampleRate
                    val shimmer = sin(TWO_PI * (freq * 1.5) * t) * 0.35
                    (sin(phase) * 0.65 + shimmer) * env * 0.82
                }
                "sfx_action_headshot_ping" -> {
                    val impact = sin(TWO_PI * 180.0 * t) * exp(-u * 26.0) * 0.7
                    val ping = (sin(TWO_PI * 2240.0 * t) * 0.6 + sin(TWO_PI * 4480.0 * t) * 0.3) * exp(-u * 6.5)
                    (impact + ping) * quickAttack * 0.9
                }

                // ================= TRANSITIONS (10) =================
                "sfx_trans_glitch" -> {
                    val gate = if (((u * 14).toInt() % 2) == 0) 1.0 else 0.15
                    val bit = sin(TWO_PI * (440.0 + ((u * 9).toInt() * 190.0)) * t)
                    val quantized = ((bit * 4.0).toInt() / 4.0)
                    (quantized * 0.6 + rng.nextDouble(-0.4, 0.4)) * gate * env * 0.8
                }
                "sfx_trans_bassdrop" -> {
                    val freq = 130.0 * exp(-u * 3.4) + 34.0
                    phase += TWO_PI * freq / sampleRate
                    tanh(sin(phase) * 1.45) * (1.0 - u * 0.5) * 0.9
                }
                "sfx_trans_reverse_cymbal" -> {
                    val n = rng.nextDouble(-1.0, 1.0)
                    hpState = 0.84 * (hpState + n - prevNoise)
                    prevNoise = n
                    val shimmer = sin(TWO_PI * 4200.0 * t) * 0.18 + sin(TWO_PI * 6100.0 * t) * 0.14
                    val revEnv = u.pow(2.8) * if (u > 0.96) (1.0 - u) / 0.04 else 1.0
                    (hpState * 0.75 + shimmer) * revEnv * 0.92
                }
                "sfx_trans_tape_rewind" -> {
                    val freq = 280.0 + 1850.0 * sin(PI * u) + 180.0 * sin(TWO_PI * 26.0 * t)
                    phase += TWO_PI * freq / sampleRate
                    (sin(phase) * 0.65 + rng.nextDouble(-0.25, 0.25)) * env * 0.8
                }
                "sfx_trans_camera_shutter" -> {
                    val n = rng.nextDouble(-1.0, 1.0)
                    val click1 = if (u < 0.24) (n * 0.75 + sin(TWO_PI * 2400.0 * t) * 0.4) * exp(-u * 36.0) else 0.0
                    val click2 = if (u in 0.42..0.78) {
                        val lt = u - 0.42
                        (n * 0.65 + sin(TWO_PI * 1900.0 * t) * 0.45) * exp(-lt * 32.0)
                    } else 0.0
                    (click1 + click2) * 0.95
                }
                "sfx_trans_vinyl_down" -> {
                    val speed = (1.0 - u).pow(1.8).coerceAtLeast(0.05)
                    val freq = 420.0 * speed
                    phase += TWO_PI * freq / sampleRate
                    (sin(phase) * 0.65 + sin(phase * 1.5) * 0.3) * (1.0 - u * 0.65) * 0.82
                }
                "sfx_trans_page_flip" -> {
                    val n = rng.nextDouble(-1.0, 1.0)
                    lpState += (n - lpState) * (0.14 + 0.42 * env)
                    val flutter = 0.65 + 0.35 * sin(TWO_PI * 28.0 * t)
                    lpState * flutter * env * 0.92
                }

                // ================= ALERTS & SOCIAL UI (8) =================
                "sfx_social_bell_ping" -> {
                    val tone = sin(TWO_PI * 1046.5 * t) * 0.55 +
                        sin(TWO_PI * 2093.0 * t) * 0.30 +
                        sin(TWO_PI * 3139.5 * t) * 0.15
                    tone * exp(-u * 4.2) * quickAttack * 0.82
                }
                "sfx_social_subscribe_click" -> {
                    val click = sin(TWO_PI * (520.0 + 980.0 * u) * t) * exp(-u * 14.0) * 0.7
                    val confirm = if (u > 0.32) {
                        val lt = u - 0.32
                        sin(TWO_PI * 1174.66 * t) * exp(-lt * 7.5) * 0.72
                    } else 0.0
                    (click + confirm) * 0.88
                }
                "sfx_social_cash_register" -> {
                    val clack = if (u < 0.25) rng.nextDouble(-0.8, 0.8) * exp(-u * 26.0) else 0.0
                    val ring = if (u >= 0.22) {
                        val lt = u - 0.22
                        (sin(TWO_PI * 1567.98 * t) * 0.5 + sin(TWO_PI * 3135.96 * t) * 0.35 + sin(TWO_PI * 4700.0 * t) * 0.2) *
                            exp(-lt * 4.5)
                    } else 0.0
                    (clack + ring) * 0.88
                }
                "sfx_social_typewriter" -> {
                    val hitPos = (u * 5.0) % 1.0
                    val n = rng.nextDouble(-1.0, 1.0)
                    val key = if (hitPos < 0.22) {
                        (n * 0.6 + sin(TWO_PI * 2800.0 * t) * 0.45) * exp(-hitPos * 32.0)
                    } else 0.0
                    key * 0.9
                }
                "sfx_social_msg_bloop" -> {
                    val freq = if (u < 0.42) 587.33 else 880.0
                    phase += TWO_PI * freq / sampleRate
                    val localEnv = if (u < 0.42) exp(-u * 6.0) else exp(-(u - 0.42) * 5.5)
                    sin(phase) * localEnv * quickAttack * 0.82
                }
                "sfx_social_correct" -> {
                    val notes = doubleArrayOf(587.33, 880.0, 1174.66)
                    val idx = (u * notes.size).toInt().coerceIn(0, notes.lastIndex)
                    val localU = (u * notes.size) - idx
                    (sin(TWO_PI * notes[idx] * t) * 0.7 + sin(TWO_PI * notes[idx] * 2.0 * t) * 0.2) *
                        exp(-localU * 4.0) * 0.82
                }
                "sfx_social_wrong_buzzer" -> {
                    val f1 = 138.0
                    val f2 = 146.5
                    val saw1 = ((t * f1) % 1.0) * 2.0 - 1.0
                    val saw2 = ((t * f2) % 1.0) * 2.0 - 1.0
                    val gate = if (u < 0.44 || u > 0.52) 1.0 else 0.0
                    lpState += (((saw1 + saw2) * 0.5) - lpState) * 0.25
                    lpState * gate * quickAttack * 0.8
                }
                "sfx_social_sparkle" -> {
                    val notes = doubleArrayOf(1046.5, 1318.5, 1567.98, 2093.0, 2637.02, 3135.96)
                    val idx = (u * notes.size).toInt().coerceIn(0, notes.lastIndex)
                    val localU = (u * notes.size) - idx
                    (sin(TWO_PI * notes[idx] * t) * 0.6 + cos(TWO_PI * notes[idx] * 2.0 * t) * 0.25) *
                        exp(-localU * 5.0) * 0.75
                }

                else -> sin(TWO_PI * 440.0 * t) * env * 0.6
            }

            out[i] = tanh(sample).toFloat()
        }
        return out
    }
}
