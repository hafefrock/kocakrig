package com.example.audio

import android.content.Context
import com.example.model.BgmPreset
import com.example.model.SfxPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates clean, real PCM WAV audio assets locally for built-in cartoon SFX
 * and seamlessly looping background music presets (no external downloads needed).
 */
object SoundSynthesizer {
    private const val SAMPLE_RATE = 22_050
    private const val TWO_PI = 2.0 * PI

    private fun assetsDir(context: Context): File =
        File(context.filesDir, "audio_assets").apply { mkdirs() }

    suspend fun ensureSfxFile(context: Context, preset: SfxPreset): File? = withContext(Dispatchers.IO) {
        if (preset == SfxPreset.CUSTOM) return@withContext null
        val out = File(assetsDir(context), "sfx_${preset.name.lowercase()}_v1.wav")
        if (out.exists() && out.length() > 44L) return@withContext out
        val pcm = synthesizeSfx(preset)
        writeWavFile(out, pcm, SAMPLE_RATE)
        out
    }

    suspend fun ensureBgmFile(context: Context, preset: BgmPreset): File? = withContext(Dispatchers.IO) {
        if (preset == BgmPreset.NONE || preset == BgmPreset.CUSTOM) return@withContext null
        val out = File(assetsDir(context), "bgm_${preset.name.lowercase()}_v1.wav")
        if (out.exists() && out.length() > 44L) return@withContext out
        val pcm = synthesizeBgm(preset)
        writeWavFile(out, pcm, SAMPLE_RATE)
        out
    }

    private fun synthesizeSfx(preset: SfxPreset): ShortArray {
        val rng = Random(preset.ordinal * 1337 + 7)
        return when (preset) {
            SfxPreset.BOING -> gen(0.55f) { t, dur ->
                val p = t / dur
                val freq = 180.0 + 360.0 * p + sin(TWO_PI * 14.0 * t) * (120.0 * (1.0 - p))
                val env = (1.0 - p) * exp(-2.2 * p) * minOf(1.0, t / 0.01)
                sin(TWO_PI * freq * t * 0.65) * env * 0.85
            }

            SfxPreset.BONK -> gen(0.28f) { t, _ ->
                val freq = 340.0 * exp(-18.0 * t) + 125.0
                val body = sin(TWO_PI * freq * t) * exp(-14.0 * t)
                val click = (rng.nextDouble() * 2.0 - 1.0) * exp(-90.0 * t) * 0.55
                (body * 0.9 + click).coerceIn(-1.0, 1.0)
            }

            SfxPreset.WHOOSH -> {
                var lp = 0.0
                gen(0.42f) { t, dur ->
                    val p = t / dur
                    val env = sin(PI * p) * sin(PI * p)
                    val white = rng.nextDouble() * 2.0 - 1.0
                    val alpha = 0.04 + 0.35 * sin(PI * p)
                    lp += alpha * (white - lp)
                    lp * env * 1.4
                }
            }

            SfxPreset.POP -> gen(0.16f) { t, _ ->
                val freq = 260.0 + 820.0 * (1.0 - exp(-28.0 * t))
                val env = exp(-28.0 * t) * minOf(1.0, t / 0.004)
                sin(TWO_PI * freq * t * 0.55) * env * 0.95
            }

            SfxPreset.DING -> gen(0.85f) { t, _ ->
                val env = exp(-3.8 * t) * minOf(1.0, t / 0.006)
                val tone = sin(TWO_PI * 1046.5 * t) * 0.62 +
                    sin(TWO_PI * 2093.0 * t) * 0.28 * exp(-5.0 * t) +
                    sin(TWO_PI * 3136.0 * t) * 0.14 * exp(-8.0 * t)
                tone * env * 0.85
            }

            SfxPreset.RIMSHOT -> gen(1.05f) { t, _ ->
                var sample = 0.0
                // Kick/tom 1 ("Ba") at 0.0s
                if (t < 0.22) {
                    val f = 140.0 * exp(-18.0 * t) + 58.0
                    sample += sin(TWO_PI * f * t) * exp(-16.0 * t) * 0.85
                }
                // Snare ("Dum") at 0.18s
                if (t in 0.18..0.42) {
                    val lt = t - 0.18
                    val noise = (rng.nextDouble() * 2.0 - 1.0) * exp(-22.0 * lt)
                    val tone = sin(TWO_PI * 210.0 * lt) * exp(-26.0 * lt)
                    sample += (noise * 0.55 + tone * 0.55)
                }
                // Cymbal crash ("Tss!") at 0.36s
                if (t >= 0.36) {
                    val lt = t - 0.36
                    val env = exp(-4.8 * lt) * minOf(1.0, lt / 0.008)
                    val hiss = (rng.nextDouble() * 2.0 - 1.0) * 0.45 +
                        sin(TWO_PI * 3400.0 * lt) * 0.1 +
                        sin(TWO_PI * 5120.0 * lt) * 0.08
                    sample += hiss * env * 0.85
                }
                sample.coerceIn(-1.0, 1.0)
            }

            SfxPreset.BOOM -> gen(0.95f) { t, _ ->
                val f = 92.0 * exp(-3.5 * t) + 36.0
                val sub = sin(TWO_PI * f * t) * exp(-3.2 * t)
                val punch = sin(TWO_PI * 190.0 * t) * exp(-18.0 * t) * 0.5
                val rumble = (rng.nextDouble() * 2.0 - 1.0) * exp(-12.0 * t) * 0.25
                val raw = (sub * 1.15 + punch + rumble) * 1.25
                kotlin.math.tanh(raw)
            }

            SfxPreset.SLIP -> {
                var phase = 0.0
                gen(0.55f) { t, dur ->
                    val p = t / dur
                    val freq = if (p < 0.45) {
                        420.0 + (p / 0.45) * 980.0
                    } else {
                        1400.0 - ((p - 0.45) / 0.55) * 1080.0
                    }
                    phase += TWO_PI * freq / SAMPLE_RATE
                    val env = minOf(1.0, t / 0.015) * (1.0 - p * 0.75) * exp(-1.2 * p)
                    sin(phase) * env * 0.75
                }
            }

            SfxPreset.ERROR -> gen(0.55f) { t, _ ->
                val beep1 = if (t < 0.20) 1.0 else 0.0
                val beep2 = if (t in 0.24..0.52) 1.0 else 0.0
                val env = beep1 * exp(-4.0 * t) + beep2 * exp(-3.8 * (t - 0.24))
                val f = if (t < 0.22) 220.0 else 175.0
                val sq = sin(TWO_PI * f * t) + 0.35 * sin(TWO_PI * f * 3.0 * t) + 0.18 * sin(TWO_PI * f * 5.0 * t)
                (sq * 0.42 * env).coerceIn(-1.0, 1.0)
            }

            SfxPreset.SPARKLE -> gen(0.75f) { t, _ ->
                val notes = doubleArrayOf(1046.5, 1318.5, 1568.0, 2093.0, 2637.0)
                var sum = 0.0
                notes.forEachIndexed { idx, freq ->
                    val start = idx * 0.075
                    if (t >= start) {
                        val lt = t - start
                        val env = exp(-5.5 * lt) * minOf(1.0, lt / 0.008)
                        sum += sin(TWO_PI * freq * lt) * env * 0.35
                    }
                }
                sum.coerceIn(-1.0, 1.0)
            }

            SfxPreset.DRAMA -> gen(1.1f) { t, _ ->
                val env = minOf(1.0, t / 0.02) * exp(-2.2 * t)
                val chord = sin(TWO_PI * 110.0 * t) * 0.55 +
                    sin(TWO_PI * 130.8 * t) * 0.45 +
                    sin(TWO_PI * 164.8 * t) * 0.35 +
                    sin(TWO_PI * 220.0 * t) * 0.25 +
                    sin(TWO_PI * 311.1 * t) * 0.18
                kotlin.math.tanh(chord * env * 1.1)
            }

            SfxPreset.CRICKET -> gen(1.05f) { t, _ ->
                // Three delicate cricket chirps for awkward comedy silence
                val bursts = doubleArrayOf(0.05, 0.38, 0.72)
                var sum = 0.0
                for (b in bursts) {
                    val lt = t - b
                    if (lt in 0.0..0.22) {
                        val pulse = (sin(TWO_PI * 28.0 * lt) * 0.5 + 0.5).let { it * it }
                        val env = sin(PI * (lt / 0.22))
                        sum += sin(TWO_PI * 4150.0 * lt) * pulse * env * 0.42
                    }
                }
                sum.coerceIn(-1.0, 1.0)
            }

            SfxPreset.CUSTOM -> ShortArray(0)
        }
    }

    private fun synthesizeBgm(preset: BgmPreset): ShortArray {
        val durSec = 8.0f
        return when (preset) {
            BgmPreset.SANTAI -> {
                // Warm ukulele-style C - Am - F - G chord groove (120 BPM, 8s loop)
                val chords = arrayOf(
                    doubleArrayOf(261.63, 329.63, 392.00),
                    doubleArrayOf(220.00, 261.63, 329.63),
                    doubleArrayOf(174.61, 220.00, 261.63),
                    doubleArrayOf(196.00, 246.94, 293.66),
                )
                val melody = doubleArrayOf(
                    523.25, 0.0, 659.25, 587.33, 523.25, 0.0, 392.00, 440.00,
                    523.25, 0.0, 440.00, 392.00, 349.23, 0.0, 392.00, 440.00,
                )
                val beat = 0.5
                gen(durSec) { t, _ ->
                    val barIdx = ((t / 2.0).toInt()) % chords.size
                    val chord = chords[barIdx]
                    val beatLocal = t % beat
                    val strumEnv = exp(-5.2 * beatLocal) * minOf(1.0, beatLocal / 0.008)
                    var s = 0.0
                    chord.forEachIndexed { idx, f ->
                        val offset = (beatLocal - idx * 0.015).coerceAtLeast(0.0)
                        s += sin(TWO_PI * f * offset) * strumEnv * 0.22
                    }
                    // Soft bass
                    val bassEnv = exp(-3.5 * (t % 1.0))
                    s += sin(TWO_PI * (chord[0] * 0.5) * t) * bassEnv * 0.28
                    // Light melody plucks
                    val mIdx = ((t / 0.5).toInt()) % melody.size
                    val mFreq = melody[mIdx]
                    if (mFreq > 0.0) {
                        val mEnv = exp(-7.5 * beatLocal) * minOf(1.0, beatLocal / 0.006)
                        s += sin(TWO_PI * mFreq * beatLocal) * mEnv * 0.22
                    }
                    (s * 0.85).coerceIn(-1.0, 1.0)
                }
            }

            BgmPreset.KEPO -> {
                // Bouncy comedy pizzicato walking tune
                val bassNotes = doubleArrayOf(
                    130.81, 164.81, 196.00, 185.00, 174.61, 196.00, 220.00, 196.00,
                    146.83, 174.61, 220.00, 196.00, 164.81, 146.83, 130.81, 196.00,
                )
                val leadNotes = doubleArrayOf(
                    523.25, 0.0, 659.25, 0.0, 587.33, 622.25, 659.25, 0.0,
                    698.46, 0.0, 659.25, 587.33, 523.25, 0.0, 392.00, 0.0,
                )
                val step = 0.25
                gen(durSec) { t, _ ->
                    val idx = (t / step).toInt() % bassNotes.size
                    val lt = t % step
                    val env = exp(-12.0 * lt) * minOf(1.0, lt / 0.005)
                    val bass = sin(TWO_PI * bassNotes[idx] * lt) * env * 0.48
                    val lf = leadNotes[(t / 0.5).toInt() % leadNotes.size]
                    val llt = t % 0.5
                    val lead = if (lf > 0.0) {
                        val lenv = exp(-10.0 * llt) * minOf(1.0, llt / 0.005)
                        (sin(TWO_PI * lf * llt) + 0.3 * sin(TWO_PI * lf * 2.0 * llt)) * lenv * 0.25
                    } else 0.0
                    (bass + lead).coerceIn(-1.0, 1.0)
                }
            }

            BgmPreset.DRAMA -> {
                // Tense minor suspense ostinato
                val arp = doubleArrayOf(110.0, 110.0, 130.81, 110.0, 155.56, 110.0, 130.81, 103.83)
                val step = 0.25
                gen(durSec) { t, _ ->
                    val idx = (t / step).toInt() % arp.size
                    val lt = t % step
                    val f = arp[idx]
                    val env = exp(-7.5 * lt) * minOf(1.0, lt / 0.008)
                    val bass = (sin(TWO_PI * f * lt) + 0.25 * sin(TWO_PI * f * 2.0 * lt)) * env * 0.42
                    // Deep pulse drone
                    val droneEnv = 0.5 + 0.5 * sin(TWO_PI * 0.5 * t)
                    val drone = (sin(TWO_PI * 55.0 * t) + 0.35 * sin(TWO_PI * 82.41 * t)) * droneEnv * 0.22
                    // Subtle tick percussion
                    val tick = if (lt < 0.03) sin(TWO_PI * 880.0 * lt) * exp(-100.0 * lt) * 0.14 else 0.0
                    (bass + drone + tick).coerceIn(-1.0, 1.0)
                }
            }

            BgmPreset.HEBOH -> {
                // Fast energetic comedy chase groove
                val rng = Random(42)
                val melody = doubleArrayOf(
                    523.25, 587.33, 659.25, 783.99, 659.25, 783.99, 880.00, 783.99,
                    698.46, 783.99, 880.00, 1046.5, 880.00, 783.99, 659.25, 587.33,
                )
                val bass = doubleArrayOf(130.81, 130.81, 196.00, 196.00, 174.61, 174.61, 196.00, 164.81)
                val step = 0.1875 // 160 BPM eighths
                gen(durSec) { t, _ ->
                    val mIdx = (t / step).toInt() % melody.size
                    val lt = t % step
                    val mf = melody[mIdx]
                    val mEnv = exp(-10.0 * lt) * minOf(1.0, lt / 0.004)
                    val lead = (sin(TWO_PI * mf * lt) + 0.3 * sin(TWO_PI * mf * 2.0 * lt)) * mEnv * 0.22

                    val bStep = step * 2.0
                    val bIdx = (t / bStep).toInt() % bass.size
                    val blt = t % bStep
                    val bf = bass[bIdx]
                    val bEnv = exp(-8.0 * blt)
                    val low = sin(TWO_PI * bf * blt) * bEnv * 0.42

                    // Kick on every half-second beat
                    val klt = t % 0.375
                    val kick = if (klt < 0.12) sin(TWO_PI * (120.0 * exp(-25.0 * klt) + 48.0) * klt) * exp(-20.0 * klt) * 0.4 else 0.0
                    val hat = if (lt < 0.04) (rng.nextDouble() * 2.0 - 1.0) * exp(-70.0 * lt) * 0.09 else 0.0
                    (lead + low + kick + hat).coerceIn(-1.0, 1.0)
                }
            }

            BgmPreset.GALAU -> {
                // Soft emotional slow electric-piano pad (Am - F - C - G)
                val chords = arrayOf(
                    doubleArrayOf(220.00, 261.63, 329.63),
                    doubleArrayOf(174.61, 220.00, 261.63),
                    doubleArrayOf(130.81, 164.81, 196.00),
                    doubleArrayOf(196.00, 246.94, 293.66),
                )
                gen(durSec) { t, _ ->
                    val barIdx = ((t / 2.0).toInt()) % chords.size
                    val barLocal = t % 2.0
                    val env = minOf(1.0, barLocal / 0.08) * exp(-0.9 * barLocal)
                    val chord = chords[barIdx]
                    var s = 0.0
                    for (f in chord) {
                        s += (sin(TWO_PI * f * t) + 0.15 * sin(TWO_PI * f * 2.0 * t)) * env * 0.24
                    }
                    // Gentle high bell top note
                    val bellLocal = t % 1.0
                    val bellF = chord.last() * 2.0
                    s += sin(TWO_PI * bellF * bellLocal) * exp(-3.8 * bellLocal) * minOf(1.0, bellLocal / 0.01) * 0.14
                    s.coerceIn(-1.0, 1.0)
                }
            }

            BgmPreset.NONE, BgmPreset.CUSTOM -> ShortArray(0)
        }
    }

    private inline fun gen(durationSec: Float, block: (t: Double, dur: Double) -> Double): ShortArray {
        val total = (durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val out = ShortArray(total)
        val dur = durationSec.toDouble()
        for (i in 0 until total) {
            val t = i.toDouble() / SAMPLE_RATE
            val v = block(t, dur).coerceIn(-1.0, 1.0)
            out[i] = (v * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put('R'.code.toByte()); put('I'.code.toByte()); put('F'.code.toByte()); put('F'.code.toByte())
            putInt(36 + dataSize)
            put('W'.code.toByte()); put('A'.code.toByte()); put('V'.code.toByte()); put('E'.code.toByte())
            put('f'.code.toByte()); put('m'.code.toByte()); put('t'.code.toByte()); put(' '.code.toByte())
            putInt(16)
            putShort(1) // PCM
            putShort(1) // mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2) // block align
            putShort(16) // bits per sample
            put('d'.code.toByte()); put('a'.code.toByte()); put('t'.code.toByte()); put('a'.code.toByte())
            putInt(dataSize)
        }
        val body = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcm) body.putShort(s)
        FileOutputStream(file).use { out ->
            out.write(header.array())
            out.write(body.array())
        }
    }
}
