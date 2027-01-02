package com.example.export

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import com.example.ai.ModelStore
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.example.rig.Cv
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.io.File
import java.nio.FloatBuffer

/** Memotong latar foto di HP (offline) dengan model U2Net-p. */
internal object AutoCutout {
    private const val SIZE = 320
    private const val MAX_SIDE = 1600

    /** PNG transparan baru di samping [input], atau null jika objek tidak ditemukan / gagal. */
    fun process(context: Context, input: File): File? = try {
        cut(context, input)
    } catch (_: Throwable) {
        null
    }

    private fun cut(context: Context, input: File): File? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(input.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val src = BitmapFactory.decodeFile(input.path, options) ?: return null
        var small: Bitmap? = null
        var full: Bitmap? = null
        var out: Bitmap? = null
        try {
            val w = src.width
            val h = src.height

            val mask = predict(context, src)
            var lo = Float.MAX_VALUE
            var hi = -Float.MAX_VALUE
            for (v in mask) {
                lo = minOf(lo, v)
                hi = maxOf(hi, v)
            }
            // Keluaran nyaris rata = tidak ada objek yang jelas
            if (hi - lo < 0.2f) return null

            val gray = IntArray(SIZE * SIZE) {
                val a = ((mask[it] - lo) / (hi - lo) * 255f).toInt().coerceIn(0, 255)
                Color.rgb(a, a, a)
            }
            if (Cv.ready) smoothMask(gray)
            small = Bitmap.createBitmap(gray, SIZE, SIZE, Bitmap.Config.ARGB_8888)
            full = Bitmap.createScaledBitmap(small, w, h, true)

            out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val row = IntArray(w)
            val alpha = IntArray(w)
            for (y in 0 until h) {
                src.getPixels(row, 0, w, 0, y, w, 1)
                full.getPixels(alpha, 0, w, 0, y, w, 1)
                for (x in 0 until w) {
                    // Rapikan tepi: kabut tipis dibuang, inti jadi pekat, peralihannya halus
                    val t = ((Color.red(alpha[x]) - 64) / 128f).coerceIn(0f, 1f)
                    val a = (Color.alpha(row[x]) * t * t * (3f - 2f * t)).toInt()
                    row[x] = (row[x] and 0x00FFFFFF) or (a shl 24)
                }
                out.setPixels(row, 0, w, 0, y, w, 1)
            }

            val file = File(input.parentFile, input.nameWithoutExtension + "_cut.png")
            val saved = file.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return if (saved) file else null
        } finally {
            out?.recycle()
            if (full != null && full !== small) full.recycle()
            small?.recycle()
            src.recycle()
        }
    }

    /** OpenCV: buang bintik lepas, lalu lembutkan tangga piksel sebelum diperbesar. */
    private fun smoothMask(gray: IntArray) {
        val mat = Cv.gray(ByteArray(gray.size) { Color.red(gray[it]).toByte() }, SIZE, SIZE)
        Imgproc.morphologyEx(mat, mat, Imgproc.MORPH_OPEN, Cv.ellipse(1))
        Imgproc.GaussianBlur(mat, mat, Size(3.0, 3.0), 0.0)
        val bytes = ByteArray(gray.size)
        mat.get(0, 0, bytes)
        for (i in gray.indices) {
            val v = bytes[i].toInt() and 255
            gray[i] = Color.rgb(v, v, v)
        }
    }

    private fun predict(context: Context, src: Bitmap): FloatArray {
        val scaled = Bitmap.createScaledBitmap(src, SIZE, SIZE, true)
        val px = IntArray(SIZE * SIZE)
        try {
            scaled.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE)
        } finally {
            if (scaled !== src) scaled.recycle()
        }
        var peak = 1
        for (c in px) peak = maxOf(peak, Color.red(c), Color.green(c), Color.blue(c))

        // NCHW, normalisasi ImageNet
        val data = FloatArray(3 * SIZE * SIZE)
        val n = SIZE * SIZE
        for (i in 0 until n) {
            data[i] = (Color.red(px[i]) / peak.toFloat() - 0.485f) / 0.229f
            data[n + i] = (Color.green(px[i]) / peak.toFloat() - 0.456f) / 0.224f
            data[2 * n + i] = (Color.blue(px[i]) / peak.toFloat() - 0.406f) / 0.225f
        }

        val env = OrtEnvironment.getEnvironment()
        check(ModelStore.ensure(context, ModelStore.cutout)) { "Model cutout belum diunduh" }
        val model = ModelStore.file(context, ModelStore.cutout).absolutePath
        val shape = longArrayOf(1, 3, SIZE.toLong(), SIZE.toLong())
        env.createSession(model).use { session ->
            OnnxTensor.createTensor(env, FloatBuffer.wrap(data), shape).use { tensor ->
                session.run(mapOf(session.inputNames.first() to tensor)).use { result ->
                    val buffer = (result.get(0) as OnnxTensor).floatBuffer
                    return FloatArray(n).also { buffer.get(it) }
                }
            }
        }
    }
}
