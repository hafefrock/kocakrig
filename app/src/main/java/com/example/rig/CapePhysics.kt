package com.example.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.example.model.CharacterState

/** Jubah di belakang tokoh, ayunannya dihitung Box2D (src/main/cpp/cape.cpp). */
internal object CapePhysics {
    private const val STEPS = 45
    private const val STEP = 1f / 30f
    private const val POINTS = 6

    init {
        System.loadLibrary("meshwarp")
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(196, 43, 56)
    }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }

    /** Menggambar dalam koordinat rig; [speed] sama dengan pengali waktu animasi tokoh. */
    fun draw(canvas: Canvas, char: CharacterState, timeSec: Float, speed: Float) {
        val anchors = FloatArray(STEPS * 2)
        for (i in 0 until STEPS) {
            val t = timeSec - (STEPS - 1 - i) * STEP
            val pose = RigAnimator.evaluate(character = char, timeSec = t * speed).pose
            val x = 300f + pose.bodyX + pose.lean * 0.45f
            anchors[i * 2] = if (char.view.isFlipped) 600f - x else x
            anchors[i * 2 + 1] = 232f + pose.bodyY + pose.squash * 0.5f
        }
        val p = FloatArray(POINTS * 2)
        simulate(anchors, timeSec, p)

        val path = Path()
        path.moveTo(p[0] - half(0), p[1])
        for (i in 1 until POINTS) path.lineTo(p[i * 2] - half(i), p[i * 2 + 1])
        for (i in POINTS - 1 downTo 0) path.lineTo(p[i * 2] + half(i), p[i * 2 + 1])
        path.close()
        canvas.drawPath(path, fill)
        if (char.outlineEnabled) {
            stroke.color = char.lineColorHex.toInt()
            stroke.strokeWidth = char.outlineWidth
            canvas.drawPath(path, stroke)
        }
    }

    private fun half(i: Int) = 74f + i * 17f

    private external fun simulate(anchors: FloatArray, time: Float, out: FloatArray)
}
