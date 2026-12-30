package com.example.rig

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.example.model.DrawStroke

/** Menggambar coretan bebas; dipakai panggung, ekspor MP4, thumbnail, dan simpan properti. */
object DrawingRenderer {
    fun draw(canvas: Canvas, strokes: List<DrawStroke>, stageW: Float, stageH: Float) {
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
            if (stroke.brush != "line" && NativePencil.draw(canvas, stroke, stageW, stageH)) continue
            paint.color = stroke.colorHex.toInt()
            paint.strokeWidth = stroke.width * side
            if (pts.size == 1) {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(pts[0].x * stageW, pts[0].y * stageH, stroke.width * side / 2f, paint)
                continue
            }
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
}
