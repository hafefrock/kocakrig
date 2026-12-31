package com.example.rig

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.util.LruCache
import com.example.model.DrawStroke
import kotlin.math.ceil
import kotlin.math.floor

/** Kuas pensil libmypaint. Coretan tetap disimpan sebagai titik, lalu dilukis ke bitmap saat digambar. */
object NativePencil {
    private val loaded = runCatching { System.loadLibrary("pencil") }.isSuccess

    internal class Stamp(val bitmap: Bitmap, val left: Float, val top: Float)

    private val cache = object : LruCache<String, Stamp>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Stamp) = value.bitmap.byteCount
    }

    private const val TILE = 256

    /** Coretan disimpan per petak; petak kosong dibuang supaya hemat RAM di kanvas besar. */
    private val tileCache = object : LruCache<String, List<Stamp>>(
        (Runtime.getRuntime().maxMemory() / 8).coerceIn(24L * 1024 * 1024, 96L * 1024 * 1024).toInt(),
    ) {
        override fun sizeOf(key: String, value: List<Stamp>) = value.sumOf { it.bitmap.byteCount }
    }

    private fun split(stamp: Stamp): List<Stamp> {
        val source = stamp.bitmap
        val pixels = IntArray(TILE * TILE)
        val tiles = ArrayList<Stamp>()
        var kept = false
        for (y in 0 until source.height step TILE) {
            for (x in 0 until source.width step TILE) {
                val w = minOf(TILE, source.width - x)
                val h = minOf(TILE, source.height - y)
                source.getPixels(pixels, 0, w, x, y, w, h)
                if ((0 until w * h).all { pixels[it] == 0 }) continue
                val tile = Bitmap.createBitmap(source, x, y, w, h)
                if (tile === source) kept = true
                tiles.add(Stamp(tile, stamp.left + x, stamp.top + y))
            }
        }
        if (!kept) source.recycle()
        return tiles
    }

    private external fun render(points: FloatArray, radius: Float, color: Int, bitmap: Bitmap, mode: Int)

    /** false kalau library native tidak tersedia; pemanggil menggambar garis biasa. */
    fun draw(canvas: Canvas, stroke: DrawStroke, stageW: Float, stageH: Float): Boolean {
        if (!loaded) return false
        val key = "${stroke.brush}:${stroke.id}:${stroke.points.hashCode()}:${stroke.colorHex}:${stroke.width}:$stageW:$stageH"
        val tiles = tileCache.get(key) ?: split(build(stroke, stageW, stageH)).also { tileCache.put(key, it) }
        tiles.forEach { canvas.drawBitmap(it.bitmap, it.left, it.top, null) }
        return true
    }

    /** Cat air dan smudge perlu membaca coretan di bawahnya, jadi semua dilukis ke satu layer. */
    fun needsLayer(strokes: List<DrawStroke>) = loaded && strokes.any { it.brush == "water" || it.brush == "smudge" }

    private val replace = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC) }

    fun drawLayer(canvas: Canvas, strokes: List<DrawStroke>, stageW: Float, stageH: Float) {
        fun key(n: Int) = "layer:$stageW:$stageH:${strokes.subList(0, n).hashCode()}"
        var done = strokes.size
        var layer: Stamp? = null
        while (done > 0) {
            layer = cache.get(key(done))
            if (layer != null) break
            done--
        }
        for (i in done until strokes.size) {
            layer = addToLayer(layer, strokes[i], stageW, stageH)
            // Simpan juga layer sebelum coretan terakhir, supaya coretan yang sedang digambar ringan
            if (i >= strokes.size - 2) cache.put(key(i + 1), layer)
        }
        layer?.let { canvas.drawBitmap(it.bitmap, it.left, it.top, null) }
    }

    private fun addToLayer(base: Stamp?, stroke: DrawStroke, stageW: Float, stageH: Float): Stamp {
        if (stroke.points.isEmpty()) return base ?: Stamp(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888), 0f, 0f)
        val radius = stroke.width * minOf(stageW, stageH) / 2f
        val pad = radius * 2f + 4f
        val pts = stroke.points
        val sl = floor(pts.minOf { it.x } * stageW - pad)
        val st = floor(pts.minOf { it.y } * stageH - pad)
        val sr = ceil(pts.maxOf { it.x } * stageW + pad)
        val sb = ceil(pts.maxOf { it.y } * stageH + pad)
        val left = if (base == null) sl else minOf(sl, base.left)
        val top = if (base == null) st else minOf(st, base.top)
        val right = if (base == null) sr else maxOf(sr, base.left + base.bitmap.width)
        val bottom = if (base == null) sb else maxOf(sb, base.top + base.bitmap.height)
        val bitmap = Bitmap.createBitmap(
            (right - left).toInt().coerceIn(1, 4096), (bottom - top).toInt().coerceIn(1, 4096), Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bitmap)
        base?.let { canvas.drawBitmap(it.bitmap, it.left - left, it.top - top, null) }
        if (stroke.brush == "water" || stroke.brush == "smudge") {
            val part = Bitmap.createBitmap(
                (sr - sl).toInt().coerceIn(1, 4096), (sb - st).toInt().coerceIn(1, 4096), Bitmap.Config.ARGB_8888,
            )
            Canvas(part).drawBitmap(bitmap, left - sl, top - st, null)
            val xy = FloatArray(pts.size * 2)
            pts.forEachIndexed { i, p ->
                xy[2 * i] = p.x * stageW - sl
                xy[2 * i + 1] = p.y * stageH - st
            }
            render(xy, radius, stroke.colorHex.toInt(), part, if (stroke.brush == "water") 2 else 3)
            canvas.drawBitmap(part, sl - left, st - top, replace)
            part.recycle()
        } else {
            canvas.translate(-left, -top)
            DrawingRenderer.drawStrokes(canvas, listOf(stroke), stageW, stageH)
        }
        return Stamp(bitmap, left, top)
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
        render(xy, radius, stroke.colorHex.toInt(), bitmap, if (stroke.brush == "marker") 1 else 0)
        return Stamp(bitmap, left, top)
    }
}
