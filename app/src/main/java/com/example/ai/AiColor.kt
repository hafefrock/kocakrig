package com.example.ai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import java.nio.FloatBuffer

/** Pewarnaan garis dengan model SketchColorization (MIT, rapidrabbit76). */
object AiColor {
    class Hint(val x: Float, val y: Float, val color: Int)

    private const val BIG = 512
    private const val SMALL = 128

    /** [lines] = garis gelap di atas putih. Hasil: gambar berwarna 512x512 (direntangkan ke kertas saat digambar). */
    fun colorize(context: Context, lines: Bitmap, hints: List<Hint>): Bitmap {
        val env = OrtEnvironment.getEnvironment()
        val big = gray(lines, BIG)
        val small = gray(lines, SMALL)
        // 4 saluran: R, G, B petunjuk dan penanda letaknya
        val hint = FloatArray(4 * SMALL * SMALL)
        val n = SMALL * SMALL
        hints.forEach {
            val cx = (it.x * SMALL).toInt()
            val cy = (it.y * SMALL).toInt()
            for (y in cy - 1..cy + 1) {
                for (x in cx - 1..cx + 1) {
                    if (x !in 0 until SMALL || y !in 0 until SMALL) continue
                    val i = y * SMALL + x
                    hint[i] = Color.red(it.color) / 127.5f - 1f
                    hint[n + i] = Color.green(it.color) / 127.5f - 1f
                    hint[2 * n + i] = Color.blue(it.color) / 127.5f - 1f
                    hint[3 * n + i] = 1f
                }
            }
        }

        env.createSession(ModelStore.file(context, ModelStore.color).absolutePath).use { session ->
            fun tensor(data: FloatArray, channels: Int, size: Int) = OnnxTensor.createTensor(
                env, FloatBuffer.wrap(data), longArrayOf(1, channels.toLong(), size.toLong(), size.toLong()),
            )
            tensor(big, 1, BIG).use { a ->
                tensor(small, 1, SMALL).use { b ->
                    tensor(hint, 4, SMALL).use { c ->
                        session.run(mapOf("line" to a, "line_draft" to b, "hint" to c)).use { result ->
                            val out = (result.get(0) as OnnxTensor).floatBuffer
                            val area = BIG * BIG
                            fun channel(i: Int) = ((out.get(i) * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                            val pixels = IntArray(area) { Color.rgb(channel(it), channel(area + it), channel(2 * area + it)) }
                            return Bitmap.createBitmap(pixels, BIG, BIG, Bitmap.Config.ARGB_8888)
                        }
                    }
                }
            }
        }
    }

    private fun gray(source: Bitmap, size: Int): FloatArray {
        val scaled = Bitmap.createScaledBitmap(source, size, size, true)
        val pixels = IntArray(size * size)
        scaled.getPixels(pixels, 0, size, 0, 0, size, size)
        if (scaled !== source) scaled.recycle()
        return FloatArray(size * size) { Color.red(pixels[it]) / 127.5f - 1f }
    }
}
