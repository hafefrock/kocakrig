package com.example.rig

import android.graphics.Canvas

/**
 * Motion blur temporal: beberapa sub-frame dalam rentang shutter dirata-ratakan.
 * Lapisan ke-i beralpha 1/(i+1) sehingga semua sampel berbobot sama.
 */
internal object MotionBlur {
    private const val SAMPLES = 4

    fun draw(canvas: Canvas, w: Float, h: Float, timeMs: Long, shutterMs: Long, render: (Long) -> Unit) {
        if (shutterMs <= 0L) {
            render(timeMs)
            return
        }
        for (i in 0 until SAMPLES) {
            val sampleMs = (timeMs - shutterMs * (SAMPLES - 1 - i) / SAMPLES).coerceAtLeast(0L)
            val layer = canvas.saveLayerAlpha(0f, 0f, w, h, 255 / (i + 1))
            render(sampleMs)
            canvas.restoreToCount(layer)
        }
    }
}
