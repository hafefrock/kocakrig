package com.example.rig

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.sin

/** Transisi Glitch dan Warp; adegan dirender sekali ke bitmap lalu diolah. */
internal object TransitionFx {
    private const val COLS = 24
    private const val ROWS = 24
    private const val BANDS = 18

    init {
        System.loadLibrary("meshwarp")
    }

    // Bergiliran karena canvas hardware membaca bitmap belakangan
    private val frames = arrayOfNulls<Bitmap>(3)
    private var index = 0
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val tint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }

    private fun capture(w: Float, h: Float, draw: (Canvas) -> Unit): Bitmap {
        val bw = w.toInt().coerceAtLeast(1)
        val bh = h.toInt().coerceAtLeast(1)
        index = (index + 1) % frames.size
        val bitmap = frames[index]?.takeIf { it.width == bw && it.height == bh }
            ?: Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { frames[index] = it }
        bitmap.eraseColor(Color.BLACK)
        draw(Canvas(bitmap))
        return bitmap
    }

    /** [p] 0..1; paruh pertama adegan lama, paruh kedua adegan baru. */
    @Synchronized
    fun glitch(canvas: Canvas, w: Float, h: Float, p: Float, draw: (Canvas) -> Unit) {
        val frame = capture(w, h, draw)
        val power = 1f - kotlin.math.abs(p * 2f - 1f)
        val step = (p * 14f).toInt()
        canvas.drawBitmap(frame, null, RectF(0f, 0f, w, h), paint)
        for (i in 0 until BANDS) {
            val r = sin((i * 37 + step * 91) * 12.9898f)
            if (kotlin.math.abs(r) < 0.35f) continue
            val top = frame.height * i / BANDS
            val bottom = frame.height * (i + 1) / BANDS
            val dx = r * power * w * 0.18f
            val y0 = h * i / BANDS
            val y1 = h * (i + 1) / BANDS
            canvas.drawBitmap(frame, Rect(0, top, frame.width, bottom), RectF(dx, y0, w + dx, y1), paint)
            tint.color = if (r > 0) Color.argb((90 * power).toInt(), 255, 0, 80)
            else Color.argb((90 * power).toInt(), 0, 220, 255)
            canvas.drawRect(0f, y0, w, y1, tint)
        }
    }

    @Synchronized
    fun warp(canvas: Canvas, w: Float, h: Float, p: Float, draw: (Canvas) -> Unit) {
        val frame = capture(w, h, draw)
        val amount = 1f - kotlin.math.abs(p * 2f - 1f)
        val vertices = FloatArray((COLS + 1) * (ROWS + 1) * 2)
        swirl(w, h, amount, COLS, ROWS, vertices)
        canvas.drawColor(Color.BLACK)
        canvas.drawBitmapMesh(frame, COLS, ROWS, vertices, 0, null, 0, paint)
    }

    private external fun swirl(width: Float, height: Float, amount: Float, cols: Int, rows: Int, out: FloatArray)
}
