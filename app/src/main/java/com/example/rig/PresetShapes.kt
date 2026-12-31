package com.example.rig

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathEffect
import android.graphics.PathMeasure
import com.example.model.CharacterState
import com.example.model.Vec2
import java.util.concurrent.ConcurrentHashMap

/** Membuat dan menggambar Path untuk [CharacterPreset]. */
internal object PresetShapes {
    private const val HIP_Y = 440f
    private const val HEIGHT = 384f

    private val cache = ConcurrentHashMap<String, Path>()

    private fun parse(data: String): Path = cache.getOrPut(data) {
        Path().also { p ->
            SvgPath.parse(
                data,
                object : SvgPath.Sink {
                    override fun move(x: Float, y: Float) = p.moveTo(x, y)
                    override fun line(x: Float, y: Float) = p.lineTo(x, y)
                    override fun quad(x1: Float, y1: Float, x: Float, y: Float) = p.quadTo(x1, y1, x, y)
                    override fun cubic(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) =
                        p.cubicTo(x1, y1, x2, y2, x, y)
                    override fun close() = p.close()
                },
            )
        }
    }

    /** Condong dan squash: bagian atas paling banyak bergerak, pinggul diam. */
    private fun sway(lean: Float, squash: Float) = Matrix().apply {
        val kx = lean / HEIGHT
        val ky = squash / HEIGHT
        setValues(floatArrayOf(1f, -kx, kx * HIP_Y, 0f, 1f - ky, ky * HIP_Y, 0f, 0f, 1f))
    }

    /** Badan digabung dengan bagian tambahannya (telinga, rambut, dan sebagainya) jadi satu siluet. */
    fun silhouette(
        preset: CharacterPreset,
        char: CharacterState,
        lean: Float,
        squash: Float,
        mode34: Boolean,
    ): Path {
        val torso = if (mode34) preset.torso34 else preset.torsoFront
        val base = cache.getOrPut("+$torso") {
            val all = Path(parse(torso))
            (if (mode34) preset.extra34 else preset.extraFront).forEach { all.op(parse(it), Path.Op.UNION) }
            all
        }
        if (char.morph.isTorsoNeutral) return Path(base).apply { transform(sway(lean, squash)) }

        // Proporsi atau pahatan diubah: tiap kontur disampel lalu dibengkokkan
        val out = Path()
        val measure = PathMeasure(base, false)
        val pos = FloatArray(2)
        do {
            val length = measure.length
            if (length <= 1f) continue
            for (i in 0 until 160) {
                measure.getPosTan(length * i / 160, pos, null)
                val p: Vec2 = BodyMorphGeometry.warpPoint(pos[0], pos[1], char.morph, lean, squash, mode34)
                if (i == 0) out.moveTo(p.x, p.y) else out.lineTo(p.x, p.y)
            }
            out.close()
        } while (measure.nextContour())
        return out
    }

    fun drawAccents(
        canvas: Canvas,
        preset: CharacterPreset,
        lean: Float,
        squash: Float,
        mode34: Boolean,
        lineColor: Int,
        outlineWidth: Float,
        effect: PathEffect?,
    ) {
        val accents = if (mode34) preset.under34 + preset.accent34 else preset.underFront + preset.accentFront
        if (accents.isEmpty()) return
        val matrix = sway(lean, squash)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            pathEffect = effect
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (a in accents) {
            val path = Path(parse(a.path)).apply { transform(matrix) }
            if (a.fill != null) {
                paint.style = Paint.Style.FILL
                paint.color = a.fill
                canvas.drawPath(path, paint)
            }
            val ink = a.strokeColor != null || (a.outline && outlineWidth > 0f)
            if (!ink) continue
            paint.style = Paint.Style.STROKE
            // Garis gelap bawaan mengikuti warna garis tokoh
            paint.color = a.strokeColor?.takeIf { it != 0xFF161618.toInt() } ?: lineColor
            paint.strokeWidth = if (a.strokeWidth > 0f) a.strokeWidth else maxOf(4f, outlineWidth * 0.72f)
            canvas.drawPath(path, paint)
        }
    }
}
