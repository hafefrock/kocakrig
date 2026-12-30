package com.example.rig

import android.graphics.Path
import com.example.model.Vec2
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// ---- EXACT PORT OF HTML SVG BEZIER PATHS ----

internal fun torsoPathFront(lean: Float, squash: Float): Path {
    fun hx(x: Float, w: Float) = x + lean * w
    fun hy(y: Float, w: Float) = y + squash * w
    val bw = squash * 0.45f
    return Path().apply {
        moveTo(hx(300f, 1f), hy(58f, 1f))
        cubicTo(hx(282f, 1f), hy(58f, 1f), hx(270f, 1f), hy(60f, 1f), hx(264f, 1f), hy(56f, 1f))
        cubicTo(hx(256f, 1f), hy(50f, 1f), hx(258f, 1f), hy(30f, 1f), hx(240f, 1f), hy(27f, 1f))
        cubicTo(hx(224f, 1f), hy(25f, 1f), hx(214f, 1f), hy(40f, 1f), hx(222f, 1f), hy(52f, 1f))
        cubicTo(hx(228f, 1f), hy(60f, 1f), hx(240f, 1f), hy(64f, 1f), hx(244f, 1f), hy(69f, 1f))
        cubicTo(hx(225f, 0.92f), hy(78f, 0.92f), hx(220f, 0.8f), hy(108f, 0.8f), hx(218f, 0.72f), hy(136f, 0.72f))
        cubicTo(hx(216f, 0.6f), hy(168f, 0.6f), hx(208f, 0.52f), hy(202f, 0.52f), hx(206f, 0.42f), hy(234f, 0.42f))
        cubicTo(hx(192f - bw, 0.28f), hy(276f, 0.28f), hx(174f - bw, 0.16f), hy(316f, 0.16f), hx(175f - bw, 0.12f), hy(344f, 0.12f))
        cubicTo(hx(176f - bw, 0.06f), hy(382f, 0.06f), hx(192f, 0.02f), hy(418f, 0.02f), hx(226f, 0f), hy(438f, 0f))
        cubicTo(hx(256f, 0f), hy(452f, 0f), hx(280f, 0f), hy(446f, 0f), hx(300f, 0f), hy(446f, 0f))
        cubicTo(hx(320f, 0f), hy(446f, 0f), hx(344f, 0f), hy(452f, 0f), hx(374f, 0f), hy(438f, 0f))
        cubicTo(hx(408f, 0.02f), hy(418f, 0.02f), hx(424f + bw, 0.06f), hy(382f, 0.06f), hx(425f + bw, 0.12f), hy(344f, 0.12f))
        cubicTo(hx(426f + bw, 0.16f), hy(316f, 0.16f), hx(408f + bw, 0.28f), hy(276f, 0.28f), hx(394f, 0.42f), hy(234f, 0.42f))
        cubicTo(hx(392f, 0.52f), hy(202f, 0.52f), hx(384f, 0.6f), hy(168f, 0.6f), hx(382f, 0.72f), hy(136f, 0.72f))
        cubicTo(hx(380f, 0.8f), hy(108f, 0.8f), hx(375f, 0.92f), hy(78f, 0.92f), hx(356f, 1f), hy(69f, 1f))
        cubicTo(hx(360f, 1f), hy(64f, 1f), hx(372f, 1f), hy(60f, 1f), hx(378f, 1f), hy(52f, 1f))
        cubicTo(hx(386f, 1f), hy(40f, 1f), hx(376f, 1f), hy(25f, 1f), hx(360f, 1f), hy(27f, 1f))
        cubicTo(hx(342f, 1f), hy(30f, 1f), hx(344f, 1f), hy(50f, 1f), hx(336f, 1f), hy(56f, 1f))
        cubicTo(hx(330f, 1f), hy(60f, 1f), hx(318f, 1f), hy(58f, 1f), hx(300f, 1f), hy(58f, 1f))
        close()
    }
}

internal fun torsoPath34(lean: Float, squash: Float): Path {
    fun hx(x: Float, w: Float) = x + lean * w
    fun hy(y: Float, w: Float) = y + squash * w
    val bw = squash * 0.45f
    return Path().apply {
        moveTo(hx(316f, 1f), hy(56f, 1f))
        cubicTo(hx(298f, 1f), hy(56f, 1f), hx(286f, 1f), hy(59f, 1f), hx(280f, 1f), hy(55f, 1f))
        cubicTo(hx(272f, 1f), hy(49f, 1f), hx(272f, 1f), hy(30f, 1f), hx(254f, 1f), hy(28f, 1f))
        cubicTo(hx(238f, 1f), hy(26f, 1f), hx(228f, 1f), hy(40f, 1f), hx(236f, 1f), hy(52f, 1f))
        cubicTo(hx(242f, 1f), hy(60f, 1f), hx(250f, 1f), hy(63f, 1f), hx(254f, 1f), hy(69f, 1f))
        cubicTo(hx(236f, 0.92f), hy(80f, 0.92f), hx(228f, 0.8f), hy(108f, 0.8f), hx(226f, 0.72f), hy(136f, 0.72f))
        cubicTo(hx(224f, 0.6f), hy(168f, 0.6f), hx(222f, 0.52f), hy(202f, 0.52f), hx(220f, 0.42f), hy(234f, 0.42f))
        cubicTo(hx(216f - bw * 0.3f, 0.28f), hy(276f, 0.28f), hx(213f - bw * 0.4f, 0.16f), hy(316f, 0.16f), hx(218f - bw * 0.4f, 0.12f), hy(344f, 0.12f))
        cubicTo(hx(222f - bw * 0.3f, 0.06f), hy(382f, 0.06f), hx(232f, 0.02f), hy(416f, 0.02f), hx(252f, 0f), hy(438f, 0f))
        cubicTo(hx(274f, 0f), hy(452f, 0f), hx(292f, 0f), hy(444f, 0f), hx(306f, 0f), hy(444f, 0f))
        cubicTo(hx(324f, 0f), hy(444f, 0f), hx(346f, 0f), hy(450f, 0f), hx(370f, 0f), hy(436f, 0f))
        cubicTo(hx(408f, 0.02f), hy(412f, 0.02f), hx(430f + bw, 0.06f), hy(380f, 0.06f), hx(434f + bw, 0.12f), hy(340f, 0.12f))
        cubicTo(hx(437f + bw, 0.16f), hy(306f, 0.16f), hx(422f + bw, 0.28f), hy(270f, 0.28f), hx(398f, 0.42f), hy(224f, 0.42f))
        cubicTo(hx(392f, 0.52f), hy(196f, 0.52f), hx(388f, 0.6f), hy(168f, 0.6f), hx(386f, 0.72f), hy(132f, 0.72f))
        cubicTo(hx(384f, 0.8f), hy(104f, 0.8f), hx(376f, 0.92f), hy(80f, 0.92f), hx(354f, 1f), hy(68f, 1f))
        cubicTo(hx(359f, 1f), hy(63f, 1f), hx(365f, 1f), hy(59f, 1f), hx(366f, 1f), hy(50f, 1f))
        cubicTo(hx(367f, 1f), hy(39f, 1f), hx(358f, 1f), hy(31f, 1f), hx(348f, 1f), hy(34f, 1f))
        cubicTo(hx(338f, 1f), hy(37f, 1f), hx(341f, 1f), hy(52f, 1f), hx(335f, 1f), hy(56f, 1f))
        cubicTo(hx(330f, 1f), hy(58f, 1f), hx(324f, 1f), hy(56f, 1f), hx(316f, 1f), hy(56f, 1f))
        close()
    }
}

internal fun armCurvePoints(sx: Float, sy: Float, hx: Float, hy: Float, bendDir: Float, restLen: Float): ArmCurve {
    val dx = hx - sx
    val dy = hy - sy
    val dist = hypot(dx, dy).takeIf { it > 0.001f } ?: 1f
    val flex = max(0f, restLen - dist) * 0.65f
    val nx = (-dy / dist) * bendDir
    val ny = (dx / dist) * bendDir
    val cx = (sx + hx) * 0.5f + nx * flex
    val cy = (sy + hy) * 0.5f + ny * flex + 8f
    return ArmCurve(sx, sy, cx, cy, hx, hy)
}

internal fun evalQuad(p: ArmCurve, t: Float): QuadEval {
    val mt = 1f - t
    val x = mt * mt * p.sx + 2f * mt * t * p.cx + t * t * p.hx
    val y = mt * mt * p.sy + 2f * mt * t * p.cy + t * t * p.hy
    val dx = 2f * mt * (p.cx - p.sx) + 2f * t * (p.hx - p.cx)
    val dy = 2f * mt * (p.cy - p.sy) + 2f * t * (p.hy - p.cy)
    val len = hypot(dx, dy).takeIf { it > 0.001f } ?: 1f
    val tx = dx / len
    val ty = dy / len
    return QuadEval(x, y, tx, ty, -ty, tx)
}

internal fun buildTaperedArmInk(p: ArmCurve, radius: Float, penW: Float, tStartA: Float, tStartB: Float): Path {
    val steps = 10
    val arcSteps = 8
    val outerA = ArrayList<Vec2>(steps + 1)
    val innerA = ArrayList<Vec2>(steps + 1)
    val outerB = ArrayList<Vec2>(steps + 1)
    val innerB = ArrayList<Vec2>(steps + 1)

    for (i in 0..steps) {
        val u = i.toFloat() / steps
        val taper = min(1f, u / 0.55f).pow(1.15f)
        val ro = radius + penW * taper
        val ri = radius - 0.6f

        val qA = evalQuad(p, tStartA + (1f - tStartA) * u)
        outerA.add(Vec2(qA.x + qA.nx * ro, qA.y + qA.ny * ro))
        innerA.add(Vec2(qA.x + qA.nx * ri, qA.y + qA.ny * ri))

        val qB = evalQuad(p, tStartB + (1f - tStartB) * u)
        outerB.add(Vec2(qB.x - qB.nx * ro, qB.y - qB.ny * ro))
        innerB.add(Vec2(qB.x - qB.nx * ri, qB.y - qB.ny * ri))
    }

    val end = evalQuad(p, 1f)
    val tipOuter = ArrayList<Vec2>(arcSteps)
    val tipInner = ArrayList<Vec2>(arcSteps)
    for (i in 1 until arcSteps) {
        val th = (PI * i / arcSteps).toFloat()
        val dx = cos(th) * end.nx + sin(th) * end.tx
        val dy = cos(th) * end.ny + sin(th) * end.ty
        tipOuter.add(Vec2(end.x + dx * (radius + penW), end.y + dy * (radius + penW)))
        tipInner.add(Vec2(end.x + dx * (radius - 0.6f), end.y + dy * (radius - 0.6f)))
    }

    val pts = mutableListOf<Vec2>()
    pts.addAll(outerA)
    pts.addAll(tipOuter)
    pts.addAll(outerB.asReversed())
    pts.addAll(innerB)
    pts.addAll(tipInner.asReversed())
    pts.addAll(innerA.asReversed())

    return Path().apply {
        if (pts.isNotEmpty()) {
            moveTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) {
                lineTo(pts[i].x, pts[i].y)
            }
            close()
        }
    }
}

internal fun legPath(
    hipX: Float,
    hipY: Float,
    footX: Float,
    footY: Float,
    footDir: Float,
    restLen: Float,
    withFeet: Boolean,
    is34: Boolean,
): Path {
    val dx = footX - hipX
    val dy = footY - hipY
    val dist = hypot(dx, dy).takeIf { it > 0.001f } ?: 1f
    val flex = max(0f, restLen - dist) * 0.7f
    val kx = (hipX + footX) * 0.5f + footDir * flex
    val ky = (hipY + footY) * 0.5f
    return Path().apply {
        moveTo(hipX, hipY)
        quadTo(kx, ky, footX, footY)
        if (withFeet) {
            val toeDir = if (is34) 1f else footDir
            lineTo(footX + toeDir * 26f, footY)
        }
    }
}
