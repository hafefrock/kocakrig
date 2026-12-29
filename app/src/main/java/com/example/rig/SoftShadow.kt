package com.example.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader

/** Bayangan kontak lembut (elips bergradasi) di bawah kaki tokoh. */
internal object SoftShadow {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            0f, 0f, 1f,
            intArrayOf(Color.argb(120, 0, 0, 0), Color.argb(70, 0, 0, 0), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    fun draw(canvas: Canvas, cx: Float, groundY: Float, radiusX: Float) {
        canvas.save()
        canvas.translate(cx, groundY)
        canvas.scale(radiusX, radiusX * 0.2f)
        canvas.drawCircle(0f, 0f, 1f, paint)
        canvas.restore()
    }
}
