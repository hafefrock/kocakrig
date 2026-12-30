package com.example.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.model.ComicVfx
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val bwPaintCache by lazy {
    val cm = ColorMatrix().apply { setSaturation(0f) }
    Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(cm) }
}

private val sepiaPaintCache by lazy {
    val cm = ColorMatrix(
        floatArrayOf(
            0.393f, 0.769f, 0.189f, 0f, 0f,
            0.349f, 0.686f, 0.168f, 0f, 0f,
            0.272f, 0.534f, 0.131f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(cm) }
}

/**
 * Returns a ColorMatrix Paint when a full-frame grade filter (BW or SEPIA) is active.
 */
internal fun resolveFrameFilterPaint(activeVfx: List<ComicVfx>): Paint? = when {
    activeVfx.contains(ComicVfx.BW) -> bwPaintCache
    activeVfx.contains(ComicVfx.SEPIA) -> sepiaPaintCache
    else -> null
}

/**
 * Spinning yellow comic starburst rays drawn behind characters.
 */
internal fun drawFocusYellowRays(
    canvas: Canvas,
    w: Float,
    h: Float,
    cx: Float,
    cy: Float,
    timeSec: Float,
) {
    // Dasar kuning untuk area di luar lapisan GPU saat kamera menjauh
    canvas.drawRect(cx - w * 2f, cy - h * 2f, cx + w * 2f, cy + h * 2f, rendererPaints().resetFill(Color.rgb(255, 190, 30)))
    if (GpuFx.draw(canvas, cx - w, cy - h, w * 2f, h * 2f, listOf(ComicVfx.FOCUS_YELLOW), timeSec, 2f, 1280f)) return
    val maxR = hypot(w, h) * 0.95f
    val pc = rendererPaints()
    val bgPaint = pc.resetFill(Color.rgb(255, 224, 62))
    val rayPaint = pc.resetFillAlt(Color.rgb(255, 168, 22))
    canvas.drawRect(cx - maxR, cy - maxR, cx + maxR, cy + maxR, bgPaint)

    val count = 16
    val spin = timeSec * 0.45f
    val path = Path()
    for (i in 0 until count) {
        val a0 = (i.toFloat() / count) * 2f * PI.toFloat() + spin
        val a1 = a0 + (PI.toFloat() / count)
        path.reset()
        path.moveTo(cx, cy)
        path.lineTo(cx + cos(a0) * maxR, cy + sin(a0) * maxR)
        path.lineTo(cx + cos(a1) * maxR, cy + sin(a1) * maxR)
        path.close()
        canvas.drawPath(path, rayPaint)
    }
    // Bright center glow
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            cx,
            cy,
            max(w, h) * 0.42f,
            intArrayOf(Color.argb(200, 255, 255, 210), Color.argb(0, 255, 240, 120)),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawCircle(cx, cy, max(w, h) * 0.42f, glowPaint)
}

/**
 * Renders the 12 new screen-space VFX overlays (called from drawCinematicScreenFx).
 */
internal fun drawExtraScreenFx(
    canvas: Canvas,
    w: Float,
    h: Float,
    activeVfx: List<ComicVfx>,
    timeSec: Float,
) {
    if (activeVfx.contains(ComicVfx.FIRE)) {
        drawBottomFire(canvas, w, h, timeSec)
    }
    if (activeVfx.contains(ComicVfx.FOG)) {
        drawRollingFog(canvas, w, h, timeSec)
    }
    if (activeVfx.contains(ComicVfx.LEAVES)) {
        drawAutumnLeaves(canvas, w, h, timeSec)
    }
    if (activeVfx.contains(ComicVfx.HEARTS)) {
        drawFloatingHearts(canvas, w, h, timeSec)
    }
    if (activeVfx.contains(ComicVfx.BUBBLES)) {
        drawFloatingBubbles(canvas, w, h, timeSec)
    }
    if (activeVfx.contains(ComicVfx.LIGHTNING)) {
        drawComicLightning(canvas, w, h, timeSec)
    }
    if (activeVfx.contains(ComicVfx.FLASH)) {
        drawCameraFlash(canvas, w, h, timeSec)
    }
    if (activeVfx.contains(ComicVfx.PHYSICS_DROP)) DropPhysics.draw(canvas, w, h, timeSec)
    GpuParticles.draw(canvas, w, h, activeVfx, timeSec)
    if (activeVfx.contains(ComicVfx.LIGHT_2D)) {
        Light2D.draw(canvas, w, h, timeSec)
    }
    if (!GpuFx.draw(canvas, 0f, 0f, w, h, GpuFx.TOP.filter { it in activeVfx }, timeSec)) {
        if (activeVfx.contains(ComicVfx.SPOTLIGHT)) drawStageSpotlight(canvas, w, h, timeSec)
        if (activeVfx.contains(ComicVfx.VHS)) drawVhsOverlay(canvas, w, h, timeSec)
    }
}

private fun drawBottomFire(canvas: Canvas, w: Float, h: Float, timeSec: Float) {
    val pc = rendererPaints()
    val glowH = h * 0.36f
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f,
            h,
            0f,
            h - glowH,
            intArrayOf(Color.argb(185, 255, 78, 16), Color.argb(0, 255, 140, 0)),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, h - glowH, w, h, glowPaint)

    val tongues = 9
    val baseW = w / tongues
    val outerPath = Path()
    val innerPath = Path()
    for (i in 0 until tongues) {
        val cx = (i + 0.5f) * baseW
        val flicker = 0.72f + 0.32f * sin(timeSec * (8.5f + (i % 3) * 2.1f) + i * 1.4f)
        val flameH = h * (0.16f + (i % 3) * 0.045f) * flicker
        val sway = sin(timeSec * 6.5f + i * 1.9f) * baseW * 0.16f
        outerPath.reset()
        outerPath.moveTo(cx - baseW * 0.62f, h + 6f)
        outerPath.quadTo(cx - baseW * 0.35f + sway * 0.5f, h - flameH * 0.62f, cx + sway, h - flameH)
        outerPath.quadTo(cx + baseW * 0.35f + sway * 0.5f, h - flameH * 0.55f, cx + baseW * 0.62f, h + 6f)
        outerPath.close()
        canvas.drawPath(outerPath, pc.resetFill(Color.argb(215, 255, 92, 20)))

        val inH = flameH * 0.64f
        innerPath.reset()
        innerPath.moveTo(cx - baseW * 0.32f, h + 4f)
        innerPath.quadTo(cx - baseW * 0.14f + sway * 0.4f, h - inH * 0.55f, cx + sway * 0.6f, h - inH)
        innerPath.quadTo(cx + baseW * 0.14f + sway * 0.4f, h - inH * 0.55f, cx + baseW * 0.32f, h + 4f)
        innerPath.close()
        canvas.drawPath(innerPath, pc.resetFillAlt(Color.argb(235, 255, 224, 58)))
    }
}

private fun drawRollingFog(canvas: Canvas, w: Float, h: Float, timeSec: Float) {
    val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f,
            h,
            0f,
            h * 0.42f,
            intArrayOf(
                Color.argb(195, 218, 228, 238),
                Color.argb(115, 208, 220, 235),
                Color.argb(0, 208, 220, 235),
            ),
            floatArrayOf(0f, 0.46f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, h * 0.42f, w, h, gradPaint)

    val pc = rendererPaints()
    val cloudPaint = pc.resetFill(Color.argb(82, 232, 240, 248))
    val count = 7
    for (i in 0 until count) {
        val drift = ((i * 0.21f + timeSec * (0.045f + (i % 3) * 0.015f)) % 1.35f) - 0.18f
        val cx = drift * w
        val cy = h * (0.68f + (i % 3) * 0.09f)
        val rx = w * (0.24f + (i % 2) * 0.08f)
        val ry = h * (0.09f + (i % 3) * 0.025f)
        canvas.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), cloudPaint)
    }
}

private fun drawAutumnLeaves(canvas: Canvas, w: Float, h: Float, timeSec: Float) {
    val colors = intArrayOf(
        Color.rgb(245, 130, 32),
        Color.rgb(220, 68, 42),
        Color.rgb(248, 190, 48),
        Color.rgb(196, 94, 34),
    )
    val pc = rendererPaints()
    val base = max(7f, min(w, h) * 0.028f)
    val path = Path()
    for (i in 0 until 18) {
        val sx = ((i * 67 + 11) % 100) / 100f
        val sy = ((i * 39 + 5) % 100) / 100f
        val speed = 0.18f + (i % 4) * 0.045f
        val sway = sin(timeSec * (1.8f + (i % 3) * 0.4f) + i) * w * 0.055f
        val px = ((sx + timeSec * 0.06f) % 1.16f - 0.08f) * w + sway
        val py = ((sy + timeSec * speed) % 1.16f - 0.08f) * h
        val rot = (timeSec * (68f + (i % 4) * 28f) + i * 42f) % 360f
        val sz = base * (0.7f + (i % 3) * 0.25f)

        canvas.save()
        canvas.translate(px, py)
        canvas.rotate(rot)
        path.reset()
        path.moveTo(-sz, 0f)
        path.quadTo(0f, -sz * 0.65f, sz, 0f)
        path.quadTo(0f, sz * 0.65f, -sz, 0f)
        path.close()
        canvas.drawPath(path, pc.resetFill(colors[i % colors.size]))
        canvas.drawLine(-sz * 0.85f, 0f, sz * 0.8f, 0f, pc.resetStroke(Color.argb(120, 90, 36, 12), max(1f, sz * 0.09f)))
        canvas.restore()
    }
}

private fun drawFloatingHearts(canvas: Canvas, w: Float, h: Float, timeSec: Float) {
    val colors = intArrayOf(
        Color.argb(225, 255, 92, 138),
        Color.argb(215, 255, 138, 174),
        Color.argb(225, 255, 62, 108),
    )
    val pc = rendererPaints()
    val base = max(8f, min(w, h) * 0.032f)
    val path = Path()
    for (i in 0 until 16) {
        val sx = ((i * 59 + 13) % 92 + 4) / 100f
        val sy = ((i * 43 + 7) % 100) / 100f
        val speed = 0.22f + (i % 4) * 0.05f
        val sway = sin(timeSec * 1.9f + i * 1.1f) * w * 0.035f
        val py = (1.10f - ((sy + timeSec * speed) % 1.18f)) * h
        val px = sx * w + sway
        val sz = base * (0.65f + (i % 3) * 0.28f)
        val rot = sin(timeSec * 2.1f + i) * 14f

        canvas.save()
        canvas.translate(px, py)
        canvas.rotate(rot)
        path.reset()
        path.moveTo(0f, sz * 0.48f)
        path.cubicTo(-sz * 0.9f, -sz * 0.1f, -sz * 0.65f, -sz * 0.85f, 0f, -sz * 0.3f)
        path.cubicTo(sz * 0.65f, -sz * 0.85f, sz * 0.9f, -sz * 0.1f, 0f, sz * 0.48f)
        path.close()
        canvas.drawPath(path, pc.resetFill(colors[i % colors.size]))
        canvas.restore()
    }
}

private fun drawFloatingBubbles(canvas: Canvas, w: Float, h: Float, timeSec: Float) {
    val pc = rendererPaints()
    val baseR = max(6f, min(w, h) * 0.028f)
    val fill = pc.resetFill(Color.argb(62, 165, 228, 255))
    val rim = pc.resetStroke(Color.argb(185, 232, 248, 255), max(1.2f, baseR * 0.11f))
    val shine = pc.resetFillAlt(Color.argb(200, 255, 255, 255))

    for (i in 0 until 16) {
        val sx = ((i * 71 + 9) % 92 + 4) / 100f
        val sy = ((i * 31 + 3) % 100) / 100f
        val speed = 0.18f + (i % 4) * 0.045f
        val sway = sin(timeSec * (1.5f + (i % 3) * 0.35f) + i) * w * 0.03f
        val py = (1.12f - ((sy + timeSec * speed) % 1.24f)) * h
        val px = sx * w + sway
        val r = baseR * (0.52f + (i % 4) * 0.25f)
        canvas.drawCircle(px, py, r, fill)
        canvas.drawCircle(px, py, r, rim)
        canvas.drawCircle(px - r * 0.34f, py - r * 0.34f, r * 0.22f, shine)
    }
}

private fun drawComicLightning(canvas: Canvas, w: Float, h: Float, timeSec: Float) {
    val cycle = (timeSec * 2.2f) % 1f
    val flashAlpha = when {
        cycle < 0.12f -> 1f
        cycle in 0.18f..0.28f -> 0.85f
        else -> 0.22f
    }
    if (flashAlpha > 0.5f) {
        canvas.drawRect(0f, 0f, w, h, rendererPaints().resetFill(Color.argb((flashAlpha * 75).toInt(), 215, 240, 255)))
    }
    val strokeW = max(2.2f, min(w, h) * 0.014f)
    val glowPaint = rendererPaints().resetStroke(
        Color.argb((flashAlpha * 165).toInt(), 90, 205, 255),
        strokeW * 2.6f,
        Paint.Cap.ROUND,
    ).apply { strokeJoin = Paint.Join.ROUND }
    val corePaint = rendererPaints().resetStroke(
        Color.argb((flashAlpha * 255).toInt(), 255, 255, 225),
        strokeW,
        Paint.Cap.ROUND,
    ).apply { strokeJoin = Paint.Join.ROUND }

    val bolts = floatArrayOf(0.24f, 0.74f)
    val path = Path()
    bolts.forEachIndexed { idx, bx ->
        val x0 = w * bx
        val sway = if (idx == 0) 1f else -1f
        path.reset()
        path.moveTo(x0, -4f)
        path.lineTo(x0 - w * 0.05f * sway, h * 0.24f)
        path.lineTo(x0 + w * 0.04f * sway, h * 0.28f)
        path.lineTo(x0 - w * 0.07f * sway, h * 0.56f)
        path.lineTo(x0 + w * 0.02f * sway, h * 0.59f)
        path.lineTo(x0 - w * 0.04f * sway, h * 0.82f)
        canvas.drawPath(path, glowPaint)
        canvas.drawPath(path, corePaint)
    }
}

private fun drawCameraFlash(canvas: Canvas, w: Float, h: Float, timeSec: Float) {
    val pulse = ((timeSec * 1.8f) % 1f)
    val strength = if (pulse < 0.35f) 1f - (pulse / 0.35f) else 0.14f
    val r = hypot(w, h) * 0.65f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            w * 0.5f,
            h * 0.44f,
            r.coerceAtLeast(1f),
            intArrayOf(
                Color.argb((strength * 235).toInt().coerceIn(0, 255), 255, 255, 250),
                Color.argb((strength * 125).toInt().coerceIn(0, 255), 255, 248, 210),
                Color.argb((strength * 40).toInt().coerceIn(0, 255), 255, 255, 255),
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, w, h, paint)
}

private fun drawStageSpotlight(canvas: Canvas, w: Float, h: Float, timeSec: Float) {
    val swayX = w * 0.5f + sin(timeSec * 0.9f) * w * 0.04f
    val cy = h * 0.52f
    val rad = max(w, h) * 0.44f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            swayX,
            cy,
            rad.coerceAtLeast(1f),
            intArrayOf(
                Color.argb(30, 255, 246, 185),
                Color.argb(40, 255, 240, 170),
                Color.argb(205, 8, 10, 18),
            ),
            floatArrayOf(0f, 0.45f, 0.88f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, w, h, paint)
}

private fun drawVhsOverlay(canvas: Canvas, w: Float, h: Float, timeSec: Float) {
    val pc = rendererPaints()
    // Subtle retro scanlines
    val lineGap = max(4f, h / 32f)
    val scanPaint = pc.resetStroke(Color.argb(54, 0, 0, 0), max(1f, lineGap * 0.28f))
    var y = 0f
    while (y < h) {
        canvas.drawLine(0f, y, w, y, scanPaint)
        y += lineGap
    }
    // Scrolling glitch tracking bar
    val barY = ((timeSec * 0.52f) % 1.15f - 0.08f) * h
    canvas.drawRect(0f, barY, w, barY + h * 0.055f, pc.resetFill(Color.argb(58, 180, 245, 255)))
    canvas.drawRect(0f, barY + 3f, w, barY + 6f, pc.resetFillAlt(Color.argb(85, 255, 65, 110)))

    // Chromatic edge fringes
    val edgeW = max(3f, w * 0.022f)
    canvas.drawRect(0f, 0f, edgeW, h, pc.resetFill(Color.argb(48, 255, 48, 92)))
    canvas.drawRect(w - edgeW, 0f, w, h, pc.resetFillAlt(Color.argb(48, 48, 232, 255)))

    // Blinking REC dot & label (scales cleanly for mini previews!)
    val showRec = ((timeSec * 2f).toInt() % 2) == 0
    val pad = max(5f, min(w, h) * 0.055f)
    val dotR = max(2.5f, min(w, h) * 0.032f)
    if (showRec) {
        canvas.drawCircle(pad + dotR, pad + dotR, dotR, pc.resetFill(Color.rgb(255, 52, 68)))
    }
    val textSize = max(7f, min(w, h) * 0.08f)
    val labelPaint = pc.text.apply {
        this.textSize = textSize
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.LEFT
        style = Paint.Style.FILL
        color = Color.argb(230, 248, 250, 252)
        pathEffect = null
    }
    canvas.drawText("REC", pad + dotR * 2.6f, pad + dotR * 1.6f, labelPaint)
}

/**
 * Draws a crisp live miniature preview of any screen [ComicVfx] using the
 * exact same vector renderers used on the stage and MP4 export.
 */
fun drawVfxMiniPreviewInternal(
    canvas: Canvas,
    w: Float,
    h: Float,
    vfx: ComicVfx,
    timeSec: Float,
) {
    val pc = rendererPaints()
    val filterPaint = resolveFrameFilterPaint(listOf(vfx))
    val layerId = if (filterPaint != null) {
        canvas.saveLayer(0f, 0f, w, h, filterPaint)
    } else {
        canvas.save()
    }

    // Mini atmospheric stage backdrop
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f,
            0f,
            0f,
            h,
            intArrayOf(
                when (vfx) {
                    ComicVfx.SEPIA -> Color.rgb(122, 92, 64)
                    ComicVfx.BW -> Color.rgb(72, 76, 86)
                    ComicVfx.FIRE -> Color.rgb(52, 22, 22)
                    ComicVfx.HEARTS -> Color.rgb(66, 30, 52)
                    ComicVfx.SPARKLE_FX -> Color.rgb(42, 34, 72)
                    ComicVfx.SNOW, ComicVfx.RAIN, ComicVfx.LIGHTNING -> Color.rgb(26, 40, 62)
                    else -> Color.rgb(34, 42, 58)
                },
                Color.rgb(18, 22, 32),
            ),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, w, h, bgPaint)

    // Behind-character effects
    val shakeX = if (vfx == ComicVfx.SHAKE) sin(timeSec * 42f) * w * 0.055f else 0f
    val shakeY = if (vfx == ComicVfx.SHAKE) cos(timeSec * 52f) * h * 0.045f else 0f
    if (vfx == ComicVfx.SPEEDLINES) {
        drawSpeedlines(canvas, w, h, w * 0.5f, h * 0.52f, timeSec)
    }
    if (vfx == ComicVfx.FOCUS_YELLOW) {
        drawFocusYellowRays(canvas, w, h, w * 0.5f, h * 0.52f, timeSec)
    }

    if (vfx == ComicVfx.SOFT_SHADOW) {
        val ground = min(w, h)
        SoftShadow.draw(canvas, w * 0.5f, h * 0.56f + ground * 0.35f, ground * 0.32f)
    }

    // Cute miniature character silhouette so filters, shake, vignette, spotlights are obvious!
    canvas.save()
    canvas.translate(w * 0.5f + shakeX, h * 0.56f + shakeY)
    val s = min(w, h) * 0.24f
    val outline = pc.resetStroke(Color.rgb(20, 22, 30), max(1.5f, s * 0.14f))
    val bodyColor = if (vfx == ComicVfx.FOCUS_YELLOW || vfx == ComicVfx.FLASH) Color.rgb(56, 189, 248) else Color.rgb(255, 224, 92)
    // Torso
    canvas.drawRoundRect(
        RectF(-s * 0.62f, s * 0.22f, s * 0.62f, s * 1.45f),
        s * 0.35f,
        s * 0.35f,
        pc.resetFill(bodyColor),
    )
    canvas.drawRoundRect(
        RectF(-s * 0.62f, s * 0.22f, s * 0.62f, s * 1.45f),
        s * 0.35f,
        s * 0.35f,
        outline,
    )
    // Head
    canvas.drawCircle(0f, -s * 0.25f, s * 0.58f, pc.resetFill(Color.rgb(255, 232, 198)))
    canvas.drawCircle(0f, -s * 0.25f, s * 0.58f, outline)
    // Eyes
    val eyeR = max(1.2f, s * 0.09f)
    canvas.drawCircle(-s * 0.20f, -s * 0.28f, eyeR, pc.resetFillAlt(Color.rgb(24, 24, 28)))
    canvas.drawCircle(s * 0.20f, -s * 0.28f, eyeR, pc.resetFillAlt(Color.rgb(24, 24, 28)))
    canvas.restore()

    if (vfx == ComicVfx.GLOW) {
        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(
                w * 0.5f, h * 0.5f, min(w, h) * 0.5f,
                Color.argb(150, 255, 244, 190), Color.TRANSPARENT, Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w, h, halo)
    }

    // Foreground screen FX
    drawCinematicScreenFx(canvas, w, h, listOf(vfx), timeSec)
    if (vfx == ComicVfx.AWKWARD) {
        drawAwkwardBanner(canvas, w, h, timeSec, Typeface.DEFAULT_BOLD)
    }

    canvas.restoreToCount(layerId)
}
