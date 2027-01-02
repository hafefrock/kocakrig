package com.example.audio

import android.content.Context
import android.util.LruCache
import com.example.ai.ModelStore
import com.example.model.MouthShape
import java.io.File

/** Mencari bunyi F/V dan M dari rekaman (PocketSphinx). P dan B terlalu sering keliru, jadi tetap dari teks. */
object NativePhones {
    private val loaded = runCatching { System.loadLibrary("phones") }.isSuccess
    private val cache = LruCache<Int, IntArray>(16)
    private external fun find(modelDir: String, pcm: ShortArray): IntArray

    /** [frames] = potongan 50 ms berurutan pada laju [rate]; [shapes] = bentuk mulut per potongan. */
    @Synchronized
    fun mark(context: Context, frames: List<FloatArray>, rate: Int, shapes: Array<MouthShape?>) {
        if (!loaded || frames.isEmpty()) return
        runCatching {
            val total = frames.sumOf { it.size }
            val all = FloatArray(total)
            var at = 0
            frames.forEach {
                it.copyInto(all, at)
                at += it.size
            }
            // Model memakai 16 kHz
            val pcm = ShortArray((total.toLong() * 16000 / rate).toInt()) { i ->
                val pos = i.toDouble() * rate / 16000
                val a = pos.toInt().coerceAtMost(total - 1)
                val b = (a + 1).coerceAtMost(total - 1)
                val v = all[a] + (all[b] - all[a]) * (pos - a).toFloat()
                (v * 32767f).toInt().coerceIn(-32768, 32767).toShort()
            }
            if (pcm.size < 1600) return
            val key = pcm.contentHashCode()
            val found = cache.get(key) ?: find(modelDir(context), pcm).also { cache.put(key, it) }
            for (i in found.indices step 3) {
                val shape = if (found[i + 2] == 1) MouthShape.FV else MouthShape.IDLE
                // Fonem dihitung per 10 ms, bentuk mulut per 50 ms
                for (f in found[i] / 5..found[i + 1] / 5) {
                    if (f in shapes.indices) shapes[f] = shape
                }
            }
        }
    }

    private fun modelDir(context: Context): String {
        check(ModelStore.ensure(context, ModelStore.phones, askOnce = true)) { "Model lip-sync belum diunduh" }
        return File(context.filesDir, "phones-5.0.3").absolutePath
    }
}
