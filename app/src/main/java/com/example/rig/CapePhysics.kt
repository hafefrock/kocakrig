package com.example.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.example.model.CharacterState
import com.example.model.RigPose
import kotlin.math.atan2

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
        val p = chain(char, timeSec, speed) { pose ->
            (300f + pose.bodyX + pose.lean * 0.45f) to (232f + pose.bodyY + pose.squash * 0.5f)
        }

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

    /** Posisi rantai Box2D yang digantung pada titik [anchor] dari pose tokoh. */
    private fun chain(
        char: CharacterState, timeSec: Float, speed: Float, anchor: (RigPose) -> Pair<Float, Float>,
    ): FloatArray {
        val anchors = FloatArray(STEPS * 2)
        for (i in 0 until STEPS) {
            val t = timeSec - (STEPS - 1 - i) * STEP
            val (x, y) = anchor(RigAnimator.evaluate(character = char, timeSec = t * speed).pose)
            anchors[i * 2] = if (char.view.isFlipped) 600f - x else x
            anchors[i * 2 + 1] = y
        }
        val out = FloatArray(POINTS * 2)
        simulate(anchors, timeSec, out)
        return out
    }

    /** Sudut (derajat, ruang rig sebelum dicerminkan) untuk topi dan rambut. */
    fun headSwing(char: CharacterState, timeSec: Float, speed: Float): Float {
        val p = chain(char, timeSec, speed) { pose ->
            (300f + pose.bodyX + pose.lean * 0.9f) to (140f + pose.bodyY + pose.squash * 0.85f)
        }
        val degrees = Math.toDegrees(atan2((p[4] - p[0]).toDouble(), (p[5] - p[1]).toDouble())).toFloat()
        return (if (char.view.isFlipped) -degrees else degrees).coerceIn(-18f, 18f)
    }

    /** Tali berbandul yang tergantung dari tangan kiri. */
    fun drawRope(canvas: Canvas, char: CharacterState, timeSec: Float, speed: Float) {
        val p = chain(char, timeSec, speed) { pose -> (pose.armL.x + pose.bodyX) to (pose.armL.y + pose.bodyY) }
        val path = Path()
        path.moveTo(p[0], p[1])
        for (i in 1 until POINTS) path.lineTo(p[i * 2], p[i * 2 + 1])
        stroke.color = Color.rgb(120, 82, 45)
        stroke.strokeWidth = 9f
        canvas.drawPath(path, stroke)
        val x = p[(POINTS - 1) * 2]
        val y = p[(POINTS - 1) * 2 + 1]
        canvas.drawCircle(x, y, 24f, fill)
        stroke.color = char.lineColorHex.toInt()
        stroke.strokeWidth = char.outlineWidth
        canvas.drawCircle(x, y, 24f, stroke)
    }

    private fun half(i: Int) = 74f + i * 17f

    private external fun simulate(anchors: FloatArray, time: Float, out: FloatArray)
}
