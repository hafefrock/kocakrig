"""Patch sekali jalan: lip-sync dari bunyi suara. Menghapus dirinya sendiri."""
from pathlib import Path

J = "app/src/main/java/com/example/"


def sub(path, old, new):
    p = Path(path)
    s = p.read_text()
    assert s.count(old) == 1, f"{path}: jangkar tidak cocok: {old!r}"
    p.write_text(s.replace(old, new))


Path(J + "audio/VowelDetector.kt").write_text('''package com.example.audio

import com.example.model.MouthShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

/** Menebak vokal dari bunyi: dua resonansi mulut (formant) dicari dengan LPC. */
object VowelDetector {
    private const val ORDER = 16

    // Perkiraan F1, F2 (Hz) dan bentuk mulutnya
    private val targets = listOf(
        Triple(750f, 1300f, MouthShape.A),
        Triple(850f, 1550f, MouthShape.A),
        Triple(300f, 2300f, MouthShape.E), // i
        Triple(500f, 1900f, MouthShape.E),
        Triple(350f, 800f, MouthShape.O), // u
        Triple(500f, 950f, MouthShape.O),
    )

    /** Null jika [frame] tidak punya bunyi vokal yang jelas (diam atau desis). */
    fun shapeOf(frame: FloatArray, rate: Int): MouthShape? {
        if (frame.size <= ORDER * 2) return null
        val n = frame.size
        // Penekanan nada tinggi dan jendela Hamming
        val x = DoubleArray(n) { i ->
            val v = frame[i] - 0.97f * (if (i > 0) frame[i - 1] else 0f)
            v * (0.54 - 0.46 * cos(2 * PI * i / (n - 1)))
        }
        val r = DoubleArray(ORDER + 1) { lag ->
            var s = 0.0
            for (i in lag until n) s += x[i] * x[i - lag]
            s
        }
        if (r[0] <= 1e-9) return null

        // Levinson-Durbin
        val a = DoubleArray(ORDER + 1)
        a[0] = 1.0
        var error = r[0]
        for (i in 1..ORDER) {
            var acc = r[i]
            for (j in 1 until i) acc += a[j] * r[i - j]
            val k = -acc / error
            val prev = a.copyOf()
            for (j in 1 until i) a[j] = prev[j] + k * prev[i - j]
            a[i] = k
            error *= 1 - k * k
            if (error <= 0) return null
        }

        // Puncak spektrum LPC = lembah |A(f)|, 200..3200 Hz tiap 20 Hz
        val level = DoubleArray(151) { step ->
            val w = 2 * PI * (200 + step * 20) / rate
            var re = 0.0
            var im = 0.0
            for (j in 0..ORDER) {
                re += a[j] * cos(w * j)
                im -= a[j] * sin(w * j)
            }
            1.0 / (re * re + im * im)
        }
        val peaks = (1 until level.lastIndex)
            .filter { level[it] > level[it - 1] && level[it] >= level[it + 1] }
            .map { 200f + it * 20f }
        val f1 = peaks.firstOrNull { it <= 1100f } ?: return null
        val f2 = peaks.firstOrNull { it > f1 + 200f } ?: return null

        return targets.minByOrNull { (t1, t2, _) ->
            val d1 = ln(f1 / t1)
            val d2 = ln(f2 / t2)
            d1 * d1 + d2 * d2
        }?.third
    }
}
''')

eng = J + "audio/AudioEngine.kt"
sub(eng, "    val waveformBars: List<Float>, // ~48 bars for compact UI waveform\n",
    """    val waveformBars: List<Float>, // ~48 bars for compact UI waveform
    val vowels: Array<com.example.model.MouthShape?>? = null, // bentuk mulut dari bunyi, per 50 ms
""")
sub(eng, "        var maxRms = 0.03f\n        for (f in 0 until frames) {\n            val startSample = f * hop\n",
    """        // Tebak vokal hanya untuk rekaman sampai 16 kHz (cukup untuk LPC orde 16)
        val vowels = if (sampleRate <= 16000) arrayOfNulls<com.example.model.MouthShape>(frames) else null
        var maxRms = 0.03f
        for (f in 0 until frames) {
            val startSample = f * hop
""")
sub(eng, "            val n = max(1, endSample - startSample)\n            val r = sqrt(sumSq / n).toFloat()\n",
    """            val n = max(1, endSample - startSample)
            if (vowels != null) {
                val frame = FloatArray(n) {
                    val at = (startSample + it) * 2 * channels
                    if (at + 1 < bytes.size - pcmStart) bb.getShort(at) / 32768f else 0f
                }
                vowels[f] = VowelDetector.shapeOf(frame, sampleRate)
            }
            val r = sqrt(sumSq / n).toFloat()
""")
sub(eng, "        return AudioEnvelope(rms, zcr, durationMs, downsampleBars(rms, 48))\n    }\n\n    private fun decodeWithMediaCodec",
    "        return AudioEnvelope(rms, zcr, durationMs, downsampleBars(rms, 48), vowels)\n    }\n\n    private fun decodeWithMediaCodec")

lip = J + "rig/TextLipSync.kt"
sub(lip, "        sensitivity: Float,\n    ): MouthShape {\n",
    """        sensitivity: Float,
        vowels: Array<MouthShape?>? = null,
    ): MouthShape {
""")
sub(lip, "        if (shapes.isEmpty()) return base\n",
    """        // Tanpa teks: pakai vokal yang terdengar di rekaman
        if (shapes.isEmpty()) return vowels?.getOrNull(index) ?: base
""")

for name, env in (("ui/StudioViewModel.kt", "env"), ("export/VideoExporter.kt", "env"), ("export/GifExporter.kt", "envelope")):
    sub(J + name, f"scene.caption, {env}.rms, idx, scene.lipSensitivity,",
        f"scene.caption, {env}.rms, idx, scene.lipSensitivity, {env}.vowels,")

sub("ROADMAP.md", "dari rekaman dubbing, bukan sekadar volume suara.\n",
    "dari rekaman dubbing, bukan sekadar volume suara.\n  - Sisa: bentuk mulut I, U, F/V dan M/B/P dari bunyi, serta audio MP3 impor (vokal A/E/O dari rekaman sudah ada).\n")
with open("PENGUJIAN.md", "a") as f:
    f.write("- [ ] Lip-Sync suara: kosongkan teks dialog, rekam 'a i u e o' pelan-pelan; mulut A, E, O, E, O berurutan. Cek MP4.\n")

Path(__file__).unlink()
