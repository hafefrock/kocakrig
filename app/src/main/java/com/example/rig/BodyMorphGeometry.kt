package com.example.rig

import android.graphics.Path
import android.graphics.PathMeasure
import com.example.model.BodyMorph
import com.example.model.BodyStyle
import com.example.model.CharacterState
import com.example.model.EarStyle
import com.example.model.SculptHandle
import com.example.model.Vec2
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Shared geometry engine for freeform character reshaping:
 * 1) Parametric proportion morphing (head, shoulders, belly, height, limbs)
 * 2) Direct 10-point RBF clay-like sculpting
 * 3) Freehand closed-silhouette smoothing & normalization (Chaikin)
 * 4) Custom ear/horn/antenna geometry seamlessly fused with the torso outline
 */
internal object BodyMorphGeometry {

    private const val GROUND_HIP_Y = 442f
    private const val HEAD_CENTER_Y = 148f
    private const val SCULPT_SIGMA_SQ = 76f * 76f
    private const val SAMPLE_COUNT = 52

    data class RigAnchors(
        val faceShiftX: Float,
        val faceShiftY: Float,
        val faceScale: Float,
        val shoulderLX: Float,
        val shoulderLY: Float,
        val shoulderRX: Float,
        val shoulderRY: Float,
        val hipLX: Float,
        val hipLY: Float,
        val hipRX: Float,
        val hipRY: Float,
        val headTopX: Float,
        val headTopY: Float,
    )

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun gauss(value: Float, center: Float, sigma: Float): Float {
        val d = value - center
        return exp(-(d * d) / (2f * sigma * sigma))
    }

    private fun sampleClosedPath(path: Path, count: Int = SAMPLE_COUNT): List<Vec2> {
        val pm = PathMeasure(path, true)
        val total = pm.length
        if (total <= 1f) return emptyList()
        val out = ArrayList<Vec2>(count)
        val pos = FloatArray(2)
        for (i in 0 until count) {
            pm.getPosTan(total * i / count, pos, null)
            out.add(Vec2(pos[0], pos[1]))
        }
        return out
    }

    /** Clean earless rounded silhouette matching Classic/Alien proportions for custom ears. */
    private fun earlessTorsoBase(isAlien: Boolean, mode34: Boolean): List<Vec2> {
        val cx = if (mode34) 316f else 300f
        val path = Path().apply {
            if (isAlien) {
                moveTo(cx, 66f)
                cubicTo(cx + 68f, 66f, cx + 100f, 118f, cx + 88f, 184f)
                cubicTo(cx + 80f, 224f, cx + 128f, 266f, cx + 132f, 340f)
                cubicTo(cx + 134f, 404f, cx + 92f, 424f, cx + 48f, 404f)
                cubicTo(cx + 22f, 392f, cx - 22f, 392f, cx - 48f, 404f)
                cubicTo(cx - 92f, 424f, cx - 134f, 404f, cx - 132f, 340f)
                cubicTo(cx - 128f, 266f, cx - 80f, 224f, cx - 88f, 184f)
                cubicTo(cx - 100f, 118f, cx - 68f, 66f, cx, 66f)
                close()
            } else {
                moveTo(cx, 58f)
                cubicTo(cx + 62f, 58f, cx + 86f, 88f, cx + 82f, 138f)
                cubicTo(cx + 80f, 178f, cx + 90f, 212f, cx + 98f, 242f)
                cubicTo(cx + 114f, 286f, cx + 126f, 326f, cx + 124f, 358f)
                cubicTo(cx + 122f, 406f, cx + 94f, 444f, cx + 48f, 446f)
                cubicTo(cx + 20f, 447f, cx - 20f, 447f, cx - 48f, 446f)
                cubicTo(cx - 94f, 444f, cx - 122f, 406f, cx - 124f, 358f)
                cubicTo(cx - 126f, 326f, cx - 114f, 286f, cx - 98f, 242f)
                cubicTo(cx - 90f, 212f, cx - 80f, 178f, cx - 82f, 138f)
                cubicTo(cx - 86f, 88f, cx - 62f, 58f, cx, 58f)
                close()
            }
        }
        return sampleClosedPath(path)
    }

    /**
     * Converts raw finger-drawn points into a clean, smooth, closed silhouette loop
     * centered in the rig torso frame (x ≈ 300, y ≈ 64..440) so face, arms, and legs
     * attach naturally and animation still bends/squashes cleanly!
     */
    fun smoothAndNormalizeDrawnOutline(rawPoints: List<Vec2>): List<Vec2> {
        if (rawPoints.size < 4) return emptyList()
        // Drop overly close duplicate samples
        val filtered = mutableListOf(rawPoints.first())
        for (i in 1 until rawPoints.size) {
            val prev = filtered.last()
            val cur = rawPoints[i]
            if (hypot(cur.x - prev.x, cur.y - prev.y) >= 4f) {
                filtered.add(cur)
            }
        }
        if (filtered.size < 4) return emptyList()

        // Bounds check
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        filtered.forEach { p ->
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
        }
        val rawW = (maxX - minX).coerceAtLeast(1f)
        val rawH = (maxY - minY).coerceAtLeast(1f)
        if (rawW < 18f || rawH < 18f) return emptyList()

        // Fit inside torso box while preserving user's drawn aspect ratio nicely
        val targetMaxW = 264f
        val targetMaxH = 376f
        val scale = min(targetMaxW / rawW, targetMaxH / rawH)
        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f
        val dstCy = 252f

        var pts: List<Vec2> = filtered.map { p ->
            Vec2(300f + (p.x - cx) * scale, dstCy + (p.y - cy) * scale)
        }

        // Resample roughly evenly before smoothing
        pts = resampleClosed(pts, 36)
        // Two passes of Chaikin closed-loop smoothing for sleek cartoon curves
        repeat(2) {
            pts = chaikinClosed(pts)
        }
        return resampleClosed(pts, 48)
    }

    private fun chaikinClosed(pts: List<Vec2>): List<Vec2> {
        val n = pts.size
        if (n < 3) return pts
        val out = ArrayList<Vec2>(n * 2)
        for (i in 0 until n) {
            val a = pts[i]
            val b = pts[(i + 1) % n]
            out.add(Vec2(a.x * 0.75f + b.x * 0.25f, a.y * 0.75f + b.y * 0.25f))
            out.add(Vec2(a.x * 0.25f + b.x * 0.75f, a.y * 0.25f + b.y * 0.75f))
        }
        return out
    }

    private fun resampleClosed(pts: List<Vec2>, targetCount: Int): List<Vec2> {
        val path = buildSmoothClosedPath(pts)
        return sampleClosedPath(path, targetCount)
    }

    /**
     * Builds a smooth quadratic midpoint closed Path from a polygon loop.
     */
    fun buildSmoothClosedPath(pts: List<Vec2>): Path {
        val path = Path()
        if (pts.size < 3) return path
        val last = pts.last()
        val first = pts.first()
        path.moveTo((last.x + first.x) * 0.5f, (last.y + first.y) * 0.5f)
        for (i in pts.indices) {
            val cur = pts[i]
            val next = pts[(i + 1) % pts.size]
            path.quadTo(cur.x, cur.y, (cur.x + next.x) * 0.5f, (cur.y + next.y) * 0.5f)
        }
        path.close()
        return path
    }

    /**
     * Applies proportion scaling, 10-point RBF sculpt offsets, and lean/squash animation
     * to any rig-space point.
     */
    fun warpPoint(
        x: Float,
        y: Float,
        morph: BodyMorph,
        lean: Float,
        squash: Float,
        mode34: Boolean,
        applyAnim: Boolean = true,
    ): Vec2 {
        val cx = if (mode34) 316f else 300f
        var wx = x
        var wy = y

        // 1. Direct 10-point clay sculpt (RBF Gaussian influence)
        if (!morph.sculpt.isZero) {
            var sumDx = 0f
            var sumDy = 0f
            for (h in SculptHandle.entries) {
                val delta = morph.sculpt.get(h)
                if (delta.x == 0f && delta.y == 0f) continue
                val hx = if (mode34) h.baseX + 12f else h.baseX
                val hy = h.baseY
                val dx = x - hx
                val dy = y - hy
                val w = exp(-(dx * dx + dy * dy) / (2f * SCULPT_SIGMA_SQ))
                sumDx += delta.x * w
                sumDy += delta.y * w
            }
            wx += sumDx
            wy += sumDy
        }

        // 2. Parametric proportions (head, shoulders, belly, height)
        val wHead = smoothstep(238f, 102f, y)
        val wShoulder = gauss(y, 218f, 68f)
        val wBelly = gauss(y, 352f, 92f)
        val relX = wx - cx
        val mulX = 1f +
            (morph.headScaleX - 1f) * wHead +
            (morph.shoulderWidth - 1f) * wShoulder +
            (morph.bellyWidth - 1f) * wBelly
        wx = cx + relX * mulX.coerceIn(0.45f, 1.95f)

        // Vertical head scale around face center + grounded torso height around hip
        val headDy = (wy - HEAD_CENTER_Y) * (morph.headScaleY - 1f) * wHead
        wy += headDy
        wy = GROUND_HIP_Y + (wy - GROUND_HIP_Y) * morph.torsoHeight

        // 3. Animation lean/squash matching original Bezier weighting
        if (applyAnim) {
            val animW = ((GROUND_HIP_Y - y) / 384f).coerceIn(0f, 1.1f)
            wx += lean * animW
            wy += squash * animW
        }
        return Vec2(wx, wy)
    }

    /**
     * Builds the morphed torso Path (handles drawn silhouette, sculpted torso,
     * proportioned torso, and earless base when custom ears are active).
     */
    fun buildMorphedTorsoPath(
        char: CharacterState,
        lean: Float,
        squash: Float,
        mode34: Boolean,
    ): Path {
        val isAlien = char.bodyStyle == BodyStyle.ALIEN
        val morph = char.morph
        val basePts: List<Vec2> = when {
            morph.hasCustomOutline -> {
                if (mode34) {
                    morph.customOutline.map { Vec2(it.x + 14f, it.y) }
                } else {
                    morph.customOutline
                }
            }
            morph.earStyle != EarStyle.DEFAULT -> earlessTorsoBase(isAlien, mode34)
            isAlien -> {
                val base = if (mode34) alienTorsoPath34(0f, 0f) else alienTorsoPathFront(0f, 0f)
                sampleClosedPath(base)
            }
            else -> {
                val base = if (mode34) torsoPath34(0f, 0f) else torsoPathFront(0f, 0f)
                sampleClosedPath(base)
            }
        }
        if (basePts.size < 3) return if (isAlien) alienTorsoPathFront(lean, squash) else torsoPathFront(lean, squash)
        val warped = basePts.map { p -> warpPoint(p.x, p.y, morph, lean, squash, mode34, applyAnim = true) }
        return buildSmoothClosedPath(warped)
    }

    /**
     * Builds optional custom ear / horn / antenna paths anchored seamlessly to the morphed crown.
     */
    fun buildEarPaths(
        char: CharacterState,
        lean: Float,
        squash: Float,
        mode34: Boolean,
    ): List<Path> {
        val style = char.morph.earStyle
        if (style == EarStyle.DEFAULT || style == EarStyle.NONE) return emptyList()
        val cx = if (mode34) 316f else 300f
        val leftX = cx - 54f
        val rightX = cx + 54f
        val baseY = if (char.bodyStyle == BodyStyle.ALIEN) 88f else 78f

        fun warpPath(raw: List<Vec2>): Path = buildSmoothClosedPath(
            raw.map { p -> warpPoint(p.x, p.y, char.morph, lean, squash, mode34, applyAnim = true) },
        )

        return when (style) {
            EarStyle.DEFAULT, EarStyle.NONE -> emptyList()
            EarStyle.ROUND -> listOf(
                circleLoop(leftX, baseY - 12f, 24f),
                circleLoop(rightX, baseY - 12f, 24f),
            ).map(::warpPath)
            EarStyle.LONG -> listOf(
                listOf(
                    Vec2(leftX - 18f, baseY + 8f),
                    Vec2(leftX - 30f, baseY - 68f),
                    Vec2(leftX - 8f, baseY - 102f),
                    Vec2(leftX + 14f, baseY - 70f),
                    Vec2(leftX + 12f, baseY + 8f),
                ),
                listOf(
                    Vec2(rightX - 12f, baseY + 8f),
                    Vec2(rightX - 14f, baseY - 70f),
                    Vec2(rightX + 8f, baseY - 102f),
                    Vec2(rightX + 30f, baseY - 68f),
                    Vec2(rightX + 18f, baseY + 8f),
                ),
            ).map(::warpPath)
            EarStyle.POINTY -> listOf(
                listOf(
                    Vec2(leftX - 24f, baseY + 14f),
                    Vec2(leftX - 42f, baseY - 56f),
                    Vec2(leftX + 14f, baseY - 6f),
                ),
                listOf(
                    Vec2(rightX - 14f, baseY - 6f),
                    Vec2(rightX + 42f, baseY - 56f),
                    Vec2(rightX + 24f, baseY + 14f),
                ),
            ).map(::warpPath)
            EarStyle.HORNS -> listOf(
                listOf(
                    Vec2(leftX - 10f, baseY + 14f),
                    Vec2(leftX - 32f, baseY - 22f),
                    Vec2(leftX - 54f, baseY - 64f),
                    Vec2(leftX - 22f, baseY - 38f),
                    Vec2(leftX + 12f, baseY + 6f),
                ),
                listOf(
                    Vec2(rightX - 12f, baseY + 6f),
                    Vec2(rightX + 22f, baseY - 38f),
                    Vec2(rightX + 54f, baseY - 64f),
                    Vec2(rightX + 32f, baseY - 22f),
                    Vec2(rightX + 10f, baseY + 14f),
                ),
            ).map(::warpPath)
            EarStyle.ANTENNA -> listOf(
                listOf(
                    Vec2(leftX - 2f, baseY + 10f),
                    Vec2(leftX - 22f, baseY - 52f),
                    Vec2(leftX - 38f, baseY - 72f),
                    Vec2(leftX - 16f, baseY - 92f),
                    Vec2(leftX - 2f, baseY - 64f),
                    Vec2(leftX + 8f, baseY + 8f),
                ),
                listOf(
                    Vec2(rightX - 8f, baseY + 8f),
                    Vec2(rightX + 2f, baseY - 64f),
                    Vec2(rightX + 16f, baseY - 92f),
                    Vec2(rightX + 38f, baseY - 72f),
                    Vec2(rightX + 22f, baseY - 52f),
                    Vec2(rightX + 2f, baseY + 10f),
                ),
            ).map(::warpPath)
        }
    }

    private fun circleLoop(cx: Float, cy: Float, r: Float, steps: Int = 14): List<Vec2> =
        List(steps) { i ->
            val a = (2.0 * PI * i / steps).toFloat()
            Vec2(cx + cos(a) * r, cy + sin(a) * r)
        }

    /**
     * Computes morphed face, shoulder, hip, and head-top anchor points so eyes/mouth/hats/arms
     * automatically track any custom silhouette, sculpt, or proportion change.
     */
    fun computeAnchors(char: CharacterState, mode34: Boolean): RigAnchors {
        val morph = char.morph
        val isAlien = char.bodyStyle == BodyStyle.ALIEN
        val cx = if (mode34) 316f else 300f

        val baseFaceX = if (mode34) 344f else 300f
        val baseFaceY = if (isAlien) 154f else 140f
        val morphedFace = warpPoint(baseFaceX, baseFaceY, morph, 0f, 0f, mode34, applyAnim = false)

        val baseSLx = if (isAlien) (if (mode34) 244f else 212f) else (if (mode34) 264f else 228f)
        val baseSLy = if (isAlien) (if (mode34) 256f else 252f) else (if (mode34) 224f else 216f)
        val baseSRx = if (isAlien) 388f else (if (mode34) 366f else 372f)
        val baseSRy = if (isAlien) (if (mode34) 254f else 252f) else (if (mode34) 218f else 216f)

        val morphedSL = warpPoint(baseSLx, baseSLy, morph, 0f, 0f, mode34, applyAnim = false)
        val morphedSR = warpPoint(baseSRx, baseSRy, morph, 0f, 0f, mode34, applyAnim = false)

        val baseHLx = if (isAlien) (if (mode34) 276f else 262f) else (if (mode34) 274f else 246f)
        val baseHRx = if (isAlien) (if (mode34) 348f else 338f) else (if (mode34) 340f else 354f)
        val baseHy = if (isAlien) 382f else 412f

        val morphedHL = warpPoint(baseHLx, baseHy, morph, 0f, 0f, mode34, applyAnim = false)
        val morphedHR = warpPoint(baseHRx, baseHy, morph, 0f, 0f, mode34, applyAnim = false)
        val headTop = warpPoint(cx, 58f, morph, 0f, 0f, mode34, applyAnim = false)

        // Subtle face scale tracks head size while staying clearly readable
        val fScale = ((morph.headScaleX + morph.headScaleY) * 0.5f).coerceIn(0.76f, 1.32f)

        return RigAnchors(
            faceShiftX = morphedFace.x - baseFaceX,
            faceShiftY = morphedFace.y - baseFaceY,
            faceScale = fScale,
            shoulderLX = morphedSL.x,
            shoulderLY = morphedSL.y,
            shoulderRX = morphedSR.x,
            shoulderRY = morphedSR.y,
            hipLX = morphedHL.x,
            hipLY = morphedHL.y,
            hipRX = morphedHR.x,
            hipRY = morphedHR.y,
            headTopX = headTop.x,
            headTopY = headTop.y,
        )
    }

    /** Scales a limb endpoint relative to its shoulder/hip anchor so arm/leg length stays proportional. */
    fun scaleLimbEnd(anchorX: Float, anchorY: Float, endX: Float, endY: Float, lengthMul: Float): Vec2 {
        val m = lengthMul.coerceIn(0.6f, 1.45f)
        return Vec2(
            x = anchorX + (endX - anchorX) * m,
            y = anchorY + (endY - anchorY) * m,
        )
    }

    /** Returns the current morphed rig-space positions of all 10 interactive sculpt handles. */
    fun getSculptHandlePositions(char: CharacterState, mode34: Boolean = char.view.is34): Map<SculptHandle, Vec2> {
        return SculptHandle.entries.associateWith { h ->
            val bx = if (mode34) h.baseX + 12f else h.baseX
            val by = h.baseY
            warpPoint(bx, by, char.morph, 0f, 0f, mode34, applyAnim = false)
        }
    }

    /** Converts a screen drag delta in rig-local units back to the handle's clamped offset. */
    fun handleDeltaFromRigPos(handle: SculptHandle, rigX: Float, rigY: Float, mode34: Boolean): Vec2 {
        val bx = if (mode34) handle.baseX + 12f else handle.baseX
        val by = handle.baseY
        return Vec2(
            x = (rigX - bx).coerceIn(-95f, 95f),
            y = (rigY - by).coerceIn(-85f, 85f),
        )
    }
}
