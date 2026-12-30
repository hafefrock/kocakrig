package com.example.rig

import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.LruCache
import com.example.model.DrawStroke
import kotlin.math.ceil
import kotlin.math.floor

/** Kuas pensil libmypaint. Coretan tetap disimpan sebagai titik, lalu dilukis ke bitmap saat digambar. */
object NativePencil {
    private val loaded = runCatching { System.loadLibrary("pencil") }.isSuccess

    private class Stamp(val bitmap: Bitmap, val left: Float, val top: Float)

    private val cache = object : LruCache<String, Stamp>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Stamp) = value.bitmap.byteCount
    }

    private external fun render(points: FloatArray, radius: Float, color: Int, bitmap: Bitmap, marker: Boolean)

    /** false kalau library native tidak tersedia; pemanggil menggambar garis biasa. */
    fun draw(canvas: Canvas, stroke: DrawStroke, stageW: Float, stageH: Float): Boolean {
        if (!loaded) return false
        val key = "${stroke.brush}:${stroke.id}:${stroke.points.hashCode()}:${stroke.colorHex}:${stroke.width}:$stageW:$stageH"
        val stamp = cache.get(key) ?: build(stroke, stageW, stageH).also { cache.put(key, it) }
        canvas.drawBitmap(stamp.bitmap, stamp.left, stamp.top, null)
        return true
    }

    private fun build(stroke: DrawStroke, stageW: Float, stageH: Float): Stamp {
        val radius = stroke.width * minOf(stageW, stageH) / 2f
        val pad = radius * 2f + 4f
        val pts = stroke.points
        val left = floor(pts.minOf { it.x } * stageW - pad)
        val top = floor(pts.minOf { it.y } * stageH - pad)
        val w = ceil(pts.maxOf { it.x } * stageW + pad - left).toInt().coerceIn(1, 4096)
        val h = ceil(pts.maxOf { it.y } * stageH + pad - top).toInt().coerceIn(1, 4096)
        val xy = FloatArray(pts.size * 2)
        pts.forEachIndexed { i, p ->
            xy[2 * i] = p.x * stageW - left
            xy[2 * i + 1] = p.y * stageH - top
        }
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        render(xy, radius, stroke.colorHex.toInt(), bitmap, stroke.brush == "marker")
        return Stamp(bitmap, left, top)
    }
}
