package com.example.rig

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

/**
 * Mesh warp gaya Live2D: tokoh dirender ke bitmap lalu dibengkokkan lewat jaring
 * (napas, goyang lentur, tengok kepala). Hanya bergantung pada waktu, sehingga
 * pratinjau dan ekspor hasilnya sama.
 */
internal object MeshWarp {
    // Area tokoh dalam koordinat rig (kaki di 300,560)
    private const val LEFT = -100f
    private const val TOP = -140f
    private const val WIDTH = 800f
    private const val HEIGHT = 780f
    private const val COLS = 20
    private const val ROWS = 24
    private const val MAX_SIDE = 1280f

    // Beberapa bitmap bergiliran: canvas hardware baru membaca bitmap setelah
    // perintah gambar direkam, jadi bitmap yang sama tidak boleh langsung ditimpa.
    private class Ring {
        val bitmaps = arrayOfNulls<Bitmap>(3)
        var index = 0
    }

    private val rings = object : ThreadLocal<LinkedHashMap<String, Ring>>() {
        override fun initialValue() = LinkedHashMap<String, Ring>(8, 0.75f, true)
    }
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    fun draw(
        canvas: Canvas,
        key: String,
        drawScale: Float,
        timeSec: Float,
        content: (Canvas) -> Unit,
    ) {
        val res = (drawScale * 1.25f).coerceIn(0.1f, MAX_SIDE / max(WIDTH, HEIGHT))
        val bw = (WIDTH * res).toInt().coerceAtLeast(1)
        val bh = (HEIGHT * res).toInt().coerceAtLeast(1)

        val cache = rings.get()!!
        val ring = cache.getOrPut(key) { Ring() }
        while (cache.size > 6) cache.remove(cache.keys.first())
        ring.index = (ring.index + 1) % ring.bitmaps.size
        val bitmap = ring.bitmaps[ring.index]?.takeIf { it.width == bw && it.height == bh }
            ?: Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { ring.bitmaps[ring.index] = it }
        bitmap.eraseColor(Color.TRANSPARENT)

        val offscreen = Canvas(bitmap)
        offscreen.scale(bw / WIDTH, bh / HEIGHT)
        offscreen.translate(-LEFT, -TOP)
        content(offscreen)

        canvas.drawBitmapMesh(bitmap, COLS, ROWS, vertices(timeSec, (key.hashCode() and 0xFF) * 0.1f), 0, null, 0, paint)
    }

    private fun vertices(time: Float, phase: Float): FloatArray {
        val out = FloatArray((COLS + 1) * (ROWS + 1) * 2)
        val breath = sin(time * 2.4f + phase)
        val sway = sin(time * 1.6f + phase)
        val turn = sin(time * 0.7f + phase)
        var i = 0
        for (row in 0..ROWS) {
            val y = TOP + HEIGHT * row / ROWS
            // 0 di kaki (diam), makin ke atas makin lentur
            val t = ((560f - y) / 460f).coerceIn(0f, 1.2f)
            val chest = gauss((y - 330f) / 90f)
            val lift = ((420f - y) / 120f).coerceIn(0f, 1f)
            for (col in 0..COLS) {
                val x = LEFT + WIDTH * col / COLS
                val head = gauss((x - 300f) / 110f) * gauss((y - 170f) / 100f)
                out[i++] = x + sway * 9f * t * t + (x - 300f) * 0.035f * breath * chest + turn * 16f * head
                out[i++] = y - 4f * breath * lift
            }
        }
        return out
    }

    private fun gauss(v: Float) = exp(-v * v)
}
