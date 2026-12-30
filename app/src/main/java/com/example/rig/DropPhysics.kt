package com.example.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint

/** Balok dan bola jatuh memantul di depan panggung (src/main/cpp/drop.cpp). */
internal object DropPhysics {
    private const val COUNT = 14

    init {
        System.loadLibrary("meshwarp")
    }

    private val colors = intArrayOf(
        Color.rgb(239, 68, 68), Color.rgb(250, 204, 21), Color.rgb(56, 189, 248), Color.rgb(74, 222, 128),
    )
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = Color.rgb(26, 26, 26)
    }

    fun draw(canvas: Canvas, w: Float, h: Float, timeSec: Float) {
        if (w <= 0f || h <= 0f) return
        val data = FloatArray(COUNT * 3)
        simulate(timeSec, h / w * 1000f, data)
        canvas.save()
        canvas.scale(w / 1000f, w / 1000f)
        for (i in 0 until COUNT) {
            canvas.save()
            canvas.translate(data[i * 3], data[i * 3 + 1])
            canvas.rotate(Math.toDegrees(data[i * 3 + 2].toDouble()).toFloat())
            fill.color = colors[i % colors.size]
            if (i % 2 == 0) {
                canvas.drawCircle(0f, 0f, 35f, fill)
                canvas.drawCircle(0f, 0f, 35f, stroke)
                canvas.drawLine(0f, 0f, 35f, 0f, stroke)
            } else {
                canvas.drawRect(-34f, -34f, 34f, 34f, fill)
                canvas.drawRect(-34f, -34f, 34f, 34f, stroke)
            }
            canvas.restore()
        }
        canvas.restore()
    }

    private external fun simulate(time: Float, height: Float, out: FloatArray)
}
