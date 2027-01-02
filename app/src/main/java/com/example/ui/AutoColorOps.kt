package com.example.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import com.example.model.DrawStroke
import com.example.model.Vec2
import com.example.rig.AutoColor
import com.example.rig.DrawingRenderer
import com.example.rig.FloodFill
import java.util.UUID

private const val RASTER = 720

/**
 * [lines] = garis pembatas, [hints] = satu coretan satu titik berwarna per area.
 * Hasil: coretan "fill" (warna dasar, lalu bayangannya). [lightX] 0 berarti tanpa bayangan.
 */
internal fun autoColor(lines: List<DrawStroke>, hints: List<DrawStroke>, ratio: Float, lightX: Int): List<DrawStroke> {
    val w = if (ratio >= 1f) RASTER else (RASTER * ratio).toInt()
    val h = if (ratio >= 1f) (RASTER / ratio).toInt() else RASTER
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    DrawingRenderer.drawStrokes(Canvas(bitmap), lines, w.toFloat(), h.toFloat())
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    bitmap.recycle()
    val wall = BooleanArray(w * h) { (pixels[it] ushr 24) > 60 }

    val inside = hints.filter { it.points.first().x in 0f..1f && it.points.first().y in 0f..1f }
    val seeds = inside.map {
        val p = it.points.first()
        (p.x * w).toInt().coerceIn(0, w - 1) to (p.y * h).toInt().coerceIn(0, h - 1)
    }
    val labels = AutoColor.label(wall, w, h, seeds)

    fun toStroke(source: DrawStroke, mask: BooleanArray, seed: Int, color: Long): DrawStroke? {
        val outside = BooleanArray(w * h) { !mask[it] }
        val rings = FloodFill.rings(outside, w, h, seed % w, seed / w, gap = 0)
        if (rings.isEmpty()) return null
        return source.copy(
            id = UUID.randomUUID().toString(),
            points = rings.flatMap { ring -> ring.map { Vec2(it.x / w.toFloat(), it.y / h.toFloat()) } },
            rings = rings.map { it.size },
            colorHex = color,
            brush = "fill",
            width = 0f,
            lock = false,
        )
    }

    val result = ArrayList<DrawStroke>()
    inside.forEachIndexed { k, hint ->
        val (x, y) = seeds[k]
        if (labels[y * w + x] != k) return@forEachIndexed // titik di atas garis atau menumpuk titik lain
        val base = BooleanArray(w * h) { labels[it] == k }
        toStroke(hint, base, y * w + x, hint.colorHex)?.let { result.add(it) }
        if (lightX == 0) return@forEachIndexed
        val shadow = AutoColor.shade(labels, w, h, k, lightX)
        val dark = darken(hint.colorHex)
        // Bayangan bisa terpecah; buat satu isian per potongan yang cukup besar
        val seen = BooleanArray(w * h)
        val stack = IntArray(w * h)
        for (start in shadow.indices) {
            if (!shadow[start] || seen[start]) continue
            var top = 0
            var size = 0
            stack[top++] = start
            seen[start] = true
            while (top > 0) {
                val i = stack[--top]
                size++
                val cx = i % w
                for (n in intArrayOf(if (cx > 0) i - 1 else -1, if (cx < w - 1) i + 1 else -1, i - w, i + w)) {
                    if (n in shadow.indices && shadow[n] && !seen[n]) {
                        seen[n] = true
                        stack[top++] = n
                    }
                }
            }
            if (size >= 30) toStroke(hint, shadow, start, dark)?.let { result.add(it) }
        }
    }
    return result
}

/** Warna bayangan: lebih gelap dan sedikit kebiruan. */
private fun darken(color: Long): Long {
    val r = ((color shr 16 and 255) * 0.68f).toLong()
    val g = ((color shr 8 and 255) * 0.68f).toLong()
    val b = ((color and 255) * 0.78f).toLong()
    return (color and 0xFF000000L) or (r shl 16) or (g shl 8) or b
}
