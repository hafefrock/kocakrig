package com.example.rig

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.os.Build
import com.example.model.DrawLayer
import com.example.model.DrawStroke

/** Menggambar coretan bebas; dipakai panggung, ekspor MP4, thumbnail, dan simpan properti. */
object DrawingRenderer {
    private val atop = mode(PorterDuff.Mode.SRC_ATOP)
    private val maskIn = mode(PorterDuff.Mode.DST_IN)
    private val screen = mode(PorterDuff.Mode.SCREEN)
    private val overlay = mode(PorterDuff.Mode.OVERLAY)
    private val multiply = Paint().apply {
        // PorterDuff.MULTIPLY menghapus yang di bawah pada area kosong, jadi tidak dipakai
        if (Build.VERSION.SDK_INT >= 29) {
            blendMode = BlendMode.MULTIPLY
        } else {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DARKEN)
        }
    }

    private fun mode(m: PorterDuff.Mode) = Paint().apply { xfermode = PorterDuffXfermode(m) }

    private fun blendPaint(blend: String): Paint? = when (blend) {
        "multiply" -> multiply
        "screen" -> screen
        "overlay" -> overlay
        else -> null
    }

    fun draw(
        canvas: Canvas,
        strokes: List<DrawStroke>,
        stageW: Float,
        stageH: Float,
        layers: List<DrawLayer> = emptyList(),
    ) {
        if (strokes.isEmpty()) return
        val plain = layers.size <= 1 &&
            layers.all { it.blend == "normal" && !it.hidden } &&
            strokes.none { it.lock }
        if (plain) {
            drawStrokes(canvas, strokes, stageW, stageH)
            return
        }
        val stack = layers.ifEmpty { listOf(DrawLayer()) }
        val ids = stack.map { it.id }.toSet()
        val byLayer = strokes.groupBy { if (it.layer in ids) it.layer else stack.first().id }

        fun content(layer: DrawLayer) = drawStrokes(canvas, byLayer[layer.id].orEmpty(), stageW, stageH)

        var i = 0
        while (i < stack.size) {
            val bottom = stack[i]
            var end = i + 1
            while (end < stack.size && stack[end].clip) end++
            // Lapisan dasar tersembunyi ikut menyembunyikan lapisan klipnya
            val isolated = end > i + 1 || bottom.blend != "normal" || byLayer[bottom.id].orEmpty().any { it.lock }
            if (!bottom.hidden && !isolated) {
                // Lapisan biasa digambar langsung, jadi puluhan lapisan tetap ringan
                content(bottom)
            } else if (!bottom.hidden && !byLayer[bottom.id].isNullOrEmpty()) {
                val group = canvas.saveLayer(null, blendPaint(bottom.blend))
                content(bottom)
                for (top in stack.subList(i + 1, end)) {
                    if (top.hidden || byLayer[top.id].isNullOrEmpty()) continue
                    val clipped = canvas.saveLayer(null, blendPaint(top.blend))
                    content(top)
                    val mask = canvas.saveLayer(null, maskIn)
                    content(bottom)
                    canvas.restoreToCount(mask)
                    canvas.restoreToCount(clipped)
                }
                canvas.restoreToCount(group)
            }
            i = end
        }
    }

    private fun fillPath(stroke: DrawStroke, stageW: Float, stageH: Float): Path {
        val path = Path().apply { fillType = Path.FillType.EVEN_ODD }
        var start = 0
        for (size in stroke.rings) {
            val end = (start + size).coerceAtMost(stroke.points.size)
            for (i in start until end) {
                val p = stroke.points[i]
                if (i == start) path.moveTo(p.x * stageW, p.y * stageH) else path.lineTo(p.x * stageW, p.y * stageH)
            }
            path.close()
            start = end
        }
        return path
    }

    /** Coretan satu lapisan. Kanvasnya harus lapisan tersendiri kalau ada coretan alpha lock. */
    private val images = android.util.LruCache<String, android.graphics.Bitmap>(6)

    internal fun drawStrokes(canvas: Canvas, strokes: List<DrawStroke>, stageW: Float, stageH: Float) {
        if (strokes.isEmpty()) return
        if (NativePencil.needsLayer(strokes)) {
            NativePencil.drawLayer(canvas, strokes, stageW, stageH)
            return
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val side = minOf(stageW, stageH)
        val path = Path()
        for (stroke in strokes) {
            val pts = stroke.points
            if (pts.isEmpty()) continue
            val locked = if (stroke.lock) canvas.saveLayer(null, atop) else -1
            if (stroke.brush == "image") {
                val picture = images.get(stroke.image)
                    ?: android.graphics.BitmapFactory.decodeFile(stroke.image)?.also { images.put(stroke.image, it) }
                picture?.let {
                    canvas.drawBitmap(it, null, android.graphics.RectF(0f, 0f, stageW, stageH), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
                }
            } else if (stroke.brush == "fill") {
                paint.color = stroke.colorHex.toInt()
                paint.style = Paint.Style.FILL
                canvas.drawPath(fillPath(stroke, stageW, stageH), paint)
            } else if (stroke.brush == "line" || !NativePencil.draw(canvas, stroke, stageW, stageH)) {
                paint.color = stroke.colorHex.toInt()
                paint.strokeWidth = stroke.width * side
                if (pts.size == 1) {
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(pts[0].x * stageW, pts[0].y * stageH, stroke.width * side / 2f, paint)
                } else {
                    paint.style = Paint.Style.STROKE
                    path.reset()
                    path.moveTo(pts[0].x * stageW, pts[0].y * stageH)
                    for (i in 1 until pts.size) {
                        val a = pts[i - 1]
                        val b = pts[i]
                        path.quadTo(a.x * stageW, a.y * stageH, (a.x + b.x) / 2f * stageW, (a.y + b.y) / 2f * stageH)
                    }
                    path.lineTo(pts.last().x * stageW, pts.last().y * stageH)
                    canvas.drawPath(path, paint)
                }
            }
            if (locked >= 0) canvas.restoreToCount(locked)
        }
    }
}
