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

// ---- ALIEN / TENTACLE CHARACTER (front + 3/4 view matching user artwork) ----

internal fun alienTorsoPathFront(lean: Float, squash: Float): Path {
    fun hx(x: Float, w: Float) = x + lean * w
    fun hy(y: Float, w: Float) = y + squash * w
    val bw = squash * 0.50f
    return Path().apply {
        // Crown between the two antennae
        moveTo(hx(276f, 1f), hy(68f, 1f))
        // Right antenna (sweeping up-right with rounded club knob)
        cubicTo(hx(292f, 1f), hy(65f, 1f), hx(312f, 1f), hy(66f, 1f), hx(328f, 1f), hy(72f, 1f))
        cubicTo(hx(344f, 1f), hy(77f, 1f), hx(354f, 1f), hy(52f, 1f), hx(350f, 1f), hy(34f, 1f))
        cubicTo(hx(346f, 1f), hy(16f, 1f), hx(364f, 1f), hy(4f, 1f), hx(382f, 1f), hy(12f, 1f))
        cubicTo(hx(402f, 1f), hy(22f, 1f), hx(408f, 1f), hy(42f, 1f), hx(394f, 1f), hy(54f, 1f))
        cubicTo(hx(382f, 1f), hy(64f, 1f), hx(368f, 1f), hy(52f, 1f), hx(360f, 1f), hy(60f, 1f))
        cubicTo(hx(352f, 1f), hy(68f, 1f), hx(354f, 0.96f), hy(82f, 0.96f), hx(364f, 0.92f), hy(92f, 0.92f))
        // Right dome cheek -> pinched neck -> wide flared pear belly
        cubicTo(hx(394f, 0.80f), hy(118f, 0.80f), hx(402f, 0.68f), hy(154f, 0.68f), hx(390f, 0.56f), hy(186f, 0.56f))
        cubicTo(hx(382f, 0.46f), hy(206f, 0.46f), hx(394f, 0.36f), hy(228f, 0.36f), hx(416f + bw * 0.4f, 0.24f), hy(258f, 0.24f))
        cubicTo(hx(442f + bw, 0.14f), hy(294f, 0.14f), hx(446f + bw, 0.08f), hy(346f, 0.08f), hx(426f + bw * 0.6f, 0.02f), hy(382f, 0.02f))
        cubicTo(hx(408f, 0f), hy(412f, 0f), hx(376f, 0f), hy(416f, 0f), hx(356f, 0f), hy(402f, 0f))
        // Soft arch between club legs
        cubicTo(hx(338f, 0f), hy(390f, 0f), hx(322f, 0f), hy(384f, 0f), hx(300f, 0f), hy(384f, 0f))
        cubicTo(hx(278f, 0f), hy(384f, 0f), hx(262f, 0f), hy(392f, 0f), hx(246f, 0f), hy(406f, 0f))
        // Left plump rounded hip lobe -> wide bell -> pinched neck -> dome cheek
        cubicTo(hx(222f, 0f), hy(424f, 0f), hx(184f, 0f), hy(416f, 0f), hx(170f - bw * 0.6f, 0.02f), hy(384f, 0.02f))
        cubicTo(hx(152f - bw, 0.08f), hy(346f, 0.08f), hx(162f - bw, 0.16f), hy(292f, 0.16f), hx(186f - bw * 0.4f, 0.24f), hy(258f, 0.24f))
        cubicTo(hx(208f, 0.36f), hy(228f, 0.36f), hx(220f, 0.46f), hy(206f, 0.46f), hx(212f, 0.56f), hy(186f, 0.56f))
        cubicTo(hx(198f, 0.68f), hy(154f, 0.68f), hx(206f, 0.80f), hy(118f, 0.80f), hx(236f, 0.92f), hy(92f, 0.92f))
        // Left antenna (sweeping up-left with rounded club knob)
        cubicTo(hx(246f, 0.96f), hy(82f, 0.96f), hx(248f, 1f), hy(68f, 1f), hx(240f, 1f), hy(60f, 1f))
        cubicTo(hx(232f, 1f), hy(52f, 1f), hx(218f, 1f), hy(64f, 1f), hx(206f, 1f), hy(54f, 1f))
        cubicTo(hx(192f, 1f), hy(42f, 1f), hx(196f, 1f), hy(22f, 1f), hx(216f, 1f), hy(12f, 1f))
        cubicTo(hx(236f, 1f), hy(4f, 1f), hx(254f, 1f), hy(18f, 1f), hx(250f, 1f), hy(36f, 1f))
        cubicTo(hx(246f, 1f), hy(54f, 1f), hx(258f, 1f), hy(72f, 1f), hx(276f, 1f), hy(68f, 1f))
        close()
    }
}

internal fun alienTorsoPath34(lean: Float, squash: Float): Path {
    fun hx(x: Float, w: Float) = x + lean * w
    fun hy(y: Float, w: Float) = y + squash * w
    val bw = squash * 0.50f
    return Path().apply {
        // Crown shifted forward for 3/4 view matching face offset
        moveTo(hx(300f, 1f), hy(67f, 1f))
        // Far/right antenna (slightly shorter & tucked forward for perspective depth)
        cubicTo(hx(316f, 1f), hy(64f, 1f), hx(332f, 1f), hy(67f, 1f), hx(344f, 1f), hy(72f, 1f))
        cubicTo(hx(356f, 1f), hy(77f, 1f), hx(366f, 1f), hy(56f, 1f), hx(364f, 1f), hy(42f, 1f))
        cubicTo(hx(362f, 1f), hy(26f, 1f), hx(378f, 1f), hy(18f, 1f), hx(392f, 1f), hy(26f, 1f))
        cubicTo(hx(408f, 1f), hy(34f, 1f), hx(410f, 1f), hy(52f, 1f), hx(398f, 1f), hy(62f, 1f))
        cubicTo(hx(388f, 1f), hy(70f, 1f), hx(378f, 1f), hy(58f, 1f), hx(372f, 1f), hy(66f, 1f))
        cubicTo(hx(366f, 1f), hy(74f, 1f), hx(366f, 0.96f), hy(84f, 0.96f), hx(374f, 0.92f), hy(92f, 0.92f))
        // Front cheek -> narrower front neck -> fuller projecting 3/4 belly
        cubicTo(hx(398f, 0.80f), hy(116f, 0.80f), hx(406f, 0.68f), hy(150f, 0.68f), hx(396f, 0.56f), hy(184f, 0.56f))
        cubicTo(hx(388f, 0.46f), hy(206f, 0.46f), hx(402f, 0.36f), hy(228f, 0.36f), hx(422f + bw * 0.5f, 0.24f), hy(260f, 0.24f))
        cubicTo(hx(448f + bw, 0.14f), hy(298f, 0.14f), hx(450f + bw, 0.08f), hy(346f, 0.08f), hx(430f + bw * 0.6f, 0.02f), hy(382f, 0.02f))
        cubicTo(hx(412f, 0f), hy(408f, 0f), hx(382f, 0f), hy(412f, 0f), hx(362f, 0f), hy(398f, 0f))
        // Arch between legs shifted slightly forward
        cubicTo(hx(346f, 0f), hy(386f, 0f), hx(330f, 0f), hy(382f, 0f), hx(312f, 0f), hy(384f, 0f))
        cubicTo(hx(294f, 0f), hy(386f, 0f), hx(280f, 0f), hy(394f, 0f), hx(266f, 0f), hy(406f, 0f))
        // Back hip lobe -> softer rear slope -> back cheek
        cubicTo(hx(244f, 0f), hy(420f, 0f), hx(208f, 0f), hy(410f, 0f), hx(196f - bw * 0.4f, 0.02f), hy(378f, 0.02f))
        cubicTo(hx(182f - bw * 0.7f, 0.08f), hy(340f, 0.08f), hx(192f - bw * 0.7f, 0.16f), hy(290f, 0.16f), hx(212f - bw * 0.3f, 0.24f), hy(254f, 0.24f))
        cubicTo(hx(232f, 0.36f), hy(224f, 0.36f), hx(240f, 0.46f), hy(202f, 0.46f), hx(232f, 0.56f), hy(182f, 0.56f))
        cubicTo(hx(218f, 0.68f), hy(148f, 0.68f), hx(226f, 0.80f), hy(114f, 0.80f), hx(254f, 0.92f), hy(90f, 0.92f))
        // Near/back antenna (sweeps proudly up-left with larger club knob for depth)
        cubicTo(hx(262f, 0.96f), hy(80f, 0.96f), hx(264f, 1f), hy(66f, 1f), hx(256f, 1f), hy(56f, 1f))
        cubicTo(hx(248f, 1f), hy(48f, 1f), hx(232f, 1f), hy(60f, 1f), hx(218f, 1f), hy(48f, 1f))
        cubicTo(hx(202f, 1f), hy(34f, 1f), hx(208f, 1f), hy(14f, 1f), hx(228f, 1f), hy(6f, 1f))
        cubicTo(hx(248f, 1f), hy(-2f, 1f), hx(268f, 1f), hy(12f, 1f), hx(266f, 1f), hy(32f, 1f))
        cubicTo(hx(264f, 1f), hy(52f, 1f), hx(278f, 1f), hy(72f, 1f), hx(300f, 1f), hy(67f, 1f))
        close()
    }
}

internal data class AlienArmGeom(
    val curve: ArmCurve,
    val dist: Float,
    val isLeft: Boolean,
    val is34: Boolean,
)

/**
 * Shared curve helper so Alien arm outline, flat fill, and overlap tapered ink
 * always follow the exact same smooth path without flipping or collapsing when dragged.
 */
internal fun alienArmGeom(
    sx: Float,
    sy: Float,
    hx: Float,
    hy: Float,
    isLeft: Boolean,
    is34: Boolean,
): AlienArmGeom {
    val rawDx = hx - sx
    val rawDy = hy - sy
    val rawDist = hypot(rawDx, rawDy)
    // Guarantee a minimal visible reach so the arm never collapses into nothing when dragged onto the shoulder
    val dist = max(rawDist, 28f)
    val dirX = if (rawDist > 0.5f) rawDx / rawDist else if (isLeft) -0.55f else 0.55f
    val dirY = if (rawDist > 0.5f) rawDy / rawDist else 0.83f
    val ex = if (rawDist < 28f) sx + dirX * 28f else hx
    val ey = if (rawDist < 28f) sy + dirY * 28f else hy

    val sign = if (isLeft) 1f else -1f
    val flexT = ((dist - 24f) / 150f).coerceIn(0f, 1f)
    val nx = (-dirY) * sign
    val ny = dirX * sign
    // Smooth outward arch when hanging; shrinks gently near the shoulder to avoid self-intersection knots
    val bow = 42f * flexT * if (is34 && isLeft) 0.78f else 1f
    val cx = (sx + ex) * 0.5f + nx * bow
    val cy = (sy + ey) * 0.5f + ny * bow - 14f * flexT

    return AlienArmGeom(
        curve = ArmCurve(sx, sy, cx, cy, ex, ey),
        dist = dist,
        isLeft = isLeft,
        is34 = is34,
    )
}

/**
 * Hand-painted width profile matching the uploaded Alien artwork:
 * moderate at the shoulder, gentle organic swell in the mid-forearm,
 * tapering gracefully down toward a sleek painted flipper tip (never a fat round ball).
 */
private fun alienArmHalfWidth(u: Float, isLeft: Boolean, dist: Float, thicknessMul: Float = 1f): Float {
    val dScale = 0.62f + 0.38f * ((dist - 20f) / 85f).coerceIn(0f, 1f)
    val swell = 3.2f * sin(u * PI.toFloat()).coerceAtLeast(0f).pow(0.9f)
    val organicWave = if (isLeft) 2.4f * sin(u * PI.toFloat() * 2.1f) * (1f - u * 0.55f) else 0f
    // Taper smoothly from ~21f down to ~7.5f at the painted tip
    val base = 21.5f * (1f - 0.65f * u.coerceAtLeast(0f).pow(1.45f))
    return (base + swell + organicWave).coerceAtLeast(6.5f) * dScale * thicknessMul
}

/** Subtle outward brush-flick curl near the tip of the Alien arm. */
private fun evalAlienArmCenter(geom: AlienArmGeom, u: Float): QuadEval {
    val q = evalQuad(geom.curve, u)
    val flickRamp = ((u - 0.68f) / 0.32f).coerceIn(0f, 1f)
    val flexT = ((geom.dist - 24f) / 150f).coerceIn(0f, 1f)
    val flickSign = if (geom.isLeft) 1f else -1f
    val flick = flickRamp * flickRamp * 12f * flexT * flickSign
    return QuadEval(
        x = q.x + q.nx * flick,
        y = q.y + q.ny * flick,
        tx = q.tx,
        ty = q.ty,
        nx = q.nx,
        ny = q.ny,
    )
}

private fun appendSmoothClosedPoly(path: Path, pts: List<Vec2>) {
    if (pts.size < 3) return
    val last = pts.last()
    val first = pts.first()
    path.moveTo((last.x + first.x) * 0.5f, (last.y + first.y) * 0.5f)
    for (i in pts.indices) {
        val curr = pts[i]
        val next = pts[(i + 1) % pts.size]
        path.quadTo(curr.x, curr.y, (curr.x + next.x) * 0.5f, (curr.y + next.y) * 0.5f)
    }
    path.close()
}

/**
 * Builds a sleek, tapered, hand-painted tentacle arm path with smooth quadratic contours.
 */
internal fun buildAlienArmPath(geom: AlienArmGeom, thicknessMul: Float = 1f): Path {
    val steps = 18
    val tipSteps = 10
    val sideA = ArrayList<Vec2>(steps + 1)
    val sideB = ArrayList<Vec2>(steps + 1)
    var endR = 7.5f * thicknessMul

    for (i in 0..steps) {
        val u = i.toFloat() / steps
        val q = evalAlienArmCenter(geom, u)
        val r = alienArmHalfWidth(u, geom.isLeft, geom.dist, thicknessMul)
        endR = r
        sideA.add(Vec2(q.x + q.nx * r, q.y + q.ny * r))
        sideB.add(Vec2(q.x - q.nx * (r * 0.94f), q.y - q.ny * (r * 0.94f)))
    }

    // Tapered painted brush tip (slightly elongated curved point, not a blunt circle)
    val end = evalAlienArmCenter(geom, 1f)
    val tipStretch = 1.65f
    val tipPts = ArrayList<Vec2>(tipSteps)
    val rStart = endR
    val rEnd = endR * 0.94f
    for (i in 1 until tipSteps) {
        val frac = i.toFloat() / tipSteps
        val th = (PI * frac).toFloat()
        val rSide = rStart + (rEnd - rStart) * frac
        val along = sin(th).coerceAtLeast(0f).pow(0.75f) * endR * tipStretch
        val across = cos(th) * rSide
        tipPts.add(
            Vec2(
                end.x + end.nx * across + end.tx * along,
                end.y + end.ny * across + end.ty * along,
            ),
        )
    }

    // Tuck root smoothly into torso so outline fuses seamlessly without gaps
    val start = evalAlienArmCenter(geom, 0f)
    val rootR = alienArmHalfWidth(0f, geom.isLeft, geom.dist, thicknessMul) * 0.85f
    val pts = ArrayList<Vec2>(steps * 2 + tipSteps + 4)
    pts.addAll(sideA)
    pts.addAll(tipPts)
    pts.addAll(sideB.asReversed())
    pts.add(Vec2(start.x - start.nx * rootR - start.tx * 18f, start.y - start.ny * rootR - start.ty * 18f))
    pts.add(Vec2(start.x + start.nx * rootR - start.tx * 18f, start.y + start.ny * rootR - start.ty * 18f))

    return Path().apply { appendSmoothClosedPoly(this, pts) }
}

/**
 * Builds a calligraphic tapered ink contour (meruncing kayak dilukis) around the Alien arm
 * when it crosses over the torso, hips, or legs — tapering sharply to 0 at the shoulder
 * and thickening cleanly down to the painted tip so the arm never disappears or looks blunt.
 */
internal fun buildTaperedAlienArmInk(
    geom: AlienArmGeom,
    penW: Float,
    tStartA: Float,
    tStartB: Float,
    thicknessMul: Float = 1f,
): Path {
    val steps = 16
    val tipSteps = 10
    val outerA = ArrayList<Vec2>(steps + 1)
    val innerA = ArrayList<Vec2>(steps + 1)
    val outerB = ArrayList<Vec2>(steps + 1)
    val innerB = ArrayList<Vec2>(steps + 1)
    val maxInk = penW * 1.15f
    var endR = 7.5f * thicknessMul

    for (i in 0..steps) {
        val v = i.toFloat() / steps
        // Smooth brush taper: razor sharp (0f) at shoulder -> full ink stroke by mid-arm
        val taper = min(1f, v / 0.48f).coerceAtLeast(0f).pow(1.25f)
        val inkOut = maxInk * taper
        val inkIn = 0.8f

        val uA = tStartA + (1f - tStartA) * v
        val qA = evalAlienArmCenter(geom, uA)
        val rA = alienArmHalfWidth(uA, geom.isLeft, geom.dist, thicknessMul)
        outerA.add(Vec2(qA.x + qA.nx * (rA + inkOut), qA.y + qA.ny * (rA + inkOut)))
        innerA.add(Vec2(qA.x + qA.nx * (rA - inkIn).coerceAtLeast(1f), qA.y + qA.ny * (rA - inkIn).coerceAtLeast(1f)))

        val uB = tStartB + (1f - tStartB) * v
        val qB = evalAlienArmCenter(geom, uB)
        val rB = alienArmHalfWidth(uB, geom.isLeft, geom.dist, thicknessMul) * 0.94f
        outerB.add(Vec2(qB.x - qB.nx * (rB + inkOut), qB.y - qB.ny * (rB + inkOut)))
        innerB.add(Vec2(qB.x - qB.nx * (rB - inkIn).coerceAtLeast(1f), qB.y - qB.ny * (rB - inkIn).coerceAtLeast(1f)))
        if (i == steps) endR = alienArmHalfWidth(1f, geom.isLeft, geom.dist, thicknessMul)
    }

    val end = evalAlienArmCenter(geom, 1f)
    val tipStretch = 1.65f
    val tipOuter = ArrayList<Vec2>(tipSteps)
    val tipInner = ArrayList<Vec2>(tipSteps)
    val rStart = endR
    val rEnd = endR * 0.94f
    for (i in 1 until tipSteps) {
        val frac = i.toFloat() / tipSteps
        val th = (PI * frac).toFloat()
        val rSide = rStart + (rEnd - rStart) * frac
        val alongBase = sin(th).coerceAtLeast(0f).pow(0.75f)
        val acrossUnit = cos(th)
        // Slight crisp tip taper on the outer stroke matching the brush point
        val tipInk = maxInk * (0.95f + 0.12f * alongBase)
        val oAlong = alongBase * (endR * tipStretch + tipInk)
        val oAcross = acrossUnit * (rSide + tipInk)
        val iAlong = alongBase * (endR * tipStretch - 0.8f).coerceAtLeast(1f)
        val iAcross = acrossUnit * (rSide - 0.8f).coerceAtLeast(1f)
        tipOuter.add(Vec2(end.x + end.nx * oAcross + end.tx * oAlong, end.y + end.ny * oAcross + end.ty * oAlong))
        tipInner.add(Vec2(end.x + end.nx * iAcross + end.tx * iAlong, end.y + end.ny * iAcross + end.ty * iAlong))
    }

    val pts = ArrayList<Vec2>(steps * 4 + tipSteps * 2 + 4)
    pts.addAll(outerA)
    pts.addAll(tipOuter)
    pts.addAll(outerB.asReversed())
    pts.addAll(innerB)
    pts.addAll(tipInner.asReversed())
    pts.addAll(innerA.asReversed())

    return Path().apply { appendSmoothClosedPoly(this, pts) }
}

/**
 * Builds a teardrop/club-shaped stubby leg (narrower near hip join, plump rounded bulb at bottom).
 */
internal fun buildAlienLegPath(
    hipX: Float,
    hipY: Float,
    footX: Float,
    footY: Float,
    footDir: Float,
    withFeet: Boolean,
    is34: Boolean,
    thicknessMul: Float = 1f,
): Path {
    val dx = footX - hipX
    val dy = footY - hipY
    val dist = hypot(dx, dy).takeIf { it > 0.001f } ?: 1f
    val flex = max(0f, 138f - dist) * 0.55f
    val kx = (hipX + footX) * 0.5f + footDir * flex
    val ky = (hipY + footY) * 0.5f
    val curve = ArmCurve(hipX, hipY, kx, ky, footX, footY)

    val steps = 12
    val arcSteps = 10
    val sideA = ArrayList<Vec2>(steps + 1)
    val sideB = ArrayList<Vec2>(steps + 1)

    for (i in 0..steps) {
        val u = i.toFloat() / steps
        val q = evalQuad(curve, u)
        // Iconic teardrop flare: slender neck (16f) -> bulbous rounded club (34f)
        val r = (16f + 19f * u.pow(1.45f)) * thicknessMul
        sideA.add(Vec2(q.x + q.nx * r, q.y + q.ny * r))
        sideB.add(Vec2(q.x - q.nx * r, q.y - q.ny * r))
    }

    val end = evalQuad(curve, 1f)
    val tipR = 35f * thicknessMul
    val toeShift = if (withFeet) (if (is34) 1f else footDir) * 14f else 0f
    val tipPts = ArrayList<Vec2>(arcSteps)
    for (i in 1 until arcSteps) {
        val th = (PI * i / arcSteps).toFloat()
        val ox = cos(th) * end.nx + sin(th) * end.tx
        val oy = cos(th) * end.ny + sin(th) * end.ty
        val extraToe = if (withFeet) (sin(th) * toeShift * 0.4f) else 0f
        tipPts.add(Vec2(end.x + ox * tipR + extraToe, end.y + oy * tipR))
    }

    return Path().apply {
        moveTo(sideA[0].x, sideA[0].y)
        for (i in 1 until sideA.size) lineTo(sideA[i].x, sideA[i].y)
        for (p in tipPts) lineTo(p.x, p.y)
        for (i in sideB.lastIndex downTo 0) lineTo(sideB[i].x, sideB[i].y)
        close()
    }
}
