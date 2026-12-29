package com.example.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.max
import kotlin.math.sin

/**
 * Pencahayaan 2D dramatis: satu lampu hangat dari kiri atas, sisi jauh menjadi
 * gelap kebiruan (Multiply), lalu pendar lembut di sumber cahaya (Screen).
 */
internal object Light2D {
    private val shade = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
    }
    private val glow = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
    }

    fun draw(canvas: Canvas, w: Float, h: Float, timeSec: Float) {
        if (w <= 0f || h <= 0f) return
        val x = w * 0.28f
        val y = h * 0.22f
        val flicker = 1f + 0.015f * sin(timeSec * 7f) + 0.01f * sin(timeSec * 13f)
        val radius = max(w, h) * 0.95f * flicker

        shade.shader = RadialGradient(
            x, y, radius,
            intArrayOf(Color.rgb(255, 244, 222), Color.rgb(170, 150, 165), Color.rgb(48, 56, 96)),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w, h, shade)

        glow.shader = RadialGradient(
            x, y, radius * 0.45f,
            Color.argb(110, 255, 196, 110), Color.TRANSPARENT,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w, h, glow)
    }
}
