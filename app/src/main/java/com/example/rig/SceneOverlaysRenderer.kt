package com.example.rig

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.model.BackgroundPreset
import com.example.model.ComicVfx
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal fun drawBackground(
    canvas: Canvas,
    w: Float,
    h: Float,
    preset: BackgroundPreset,
    bgBitmap: Bitmap?,
    isExport: Boolean,
) {
    val pc = rendererPaints()
    when {
        bgBitmap != null && (preset == BackgroundPreset.KAMAR || preset == BackgroundPreset.WARUNG || preset == BackgroundPreset.JALAN || preset == BackgroundPreset.GALLERY) -> {
            // Center-crop fill
            val bw = bgBitmap.width.toFloat()
            val bh = bgBitmap.height.toFloat()
            val scale = max(w / bw, h / bh)
            val sw = w / scale
            val sh = h / scale
            val left = ((bw - sw) * 0.5f).toInt().coerceAtLeast(0)
            val top = ((bh - sh) * 0.5f).toInt().coerceAtLeast(0)
            val src = Rect(left, top, (left + sw).toInt().coerceAtMost(bgBitmap.width), (top + sh).toInt().coerceAtMost(bgBitmap.height))
            canvas.drawBitmap(bgBitmap, src, RectF(0f, 0f, w, h), pc.bitmap)
        }
        preset == BackgroundPreset.PINK -> {
            canvas.drawRect(0f, 0f, w, h, pc.resetFill(RendererPalette.PINK_BG))
        }
        preset == BackgroundPreset.WHITE -> {
            canvas.drawRect(0f, 0f, w, h, pc.resetFill(RendererPalette.WHITE_BG))
        }
        else -> {
            if (isExport) {
                canvas.drawRect(0f, 0f, w, h, pc.resetFill(Color.GREEN)) // Green screen fallback for transparent export
            } else {
                val cell = (min(w, h) / 14f).coerceAtLeast(18f)
                val pDark = pc.plainFill.apply { color = RendererPalette.CHECKER_DARK }
                canvas.drawRect(0f, 0f, w, h, pDark)
                val pLight = pc.resetFill(RendererPalette.CHECKER_LIGHT)
                var y = 0f
                var row = 0
                while (y < h) {
                    var x = if (row % 2 == 0) 0f else cell
                    while (x < w) {
                        canvas.drawRect(x, y, x + cell, y + cell, pLight)
                        x += cell * 2f
                    }
                    y += cell
                    row++
                }
            }
        }
    }
}

internal fun drawSpeedlines(
    canvas: Canvas,
    w: Float,
    h: Float,
    cx: Float,
    cy: Float,
    timeSec: Float,
) {
    val pc = rendererPaints()
    val paint = pc.resetFill(RendererPalette.SPEED_WHITE)
    val blackLine = pc.resetFillAlt(RendererPalette.SPEED_DARK)
    val maxR = hypot(w, h)
    val innerR = min(w, h) * 0.34f
    val count = 28
    val wobble = ((timeSec * 12f).toInt() % 3) * 0.04f
    for (i in 0 until count) {
        val angle = (i.toFloat() / count) * 2f * PI.toFloat() + wobble
        val spread = 0.022f + (i % 3) * 0.012f
        val r0 = innerR + ((i * 37) % 50) * (maxR / 400f)
        val path = Path().apply {
            moveTo(cx + cos(angle) * r0, cy + sin(angle) * r0)
            lineTo(cx + cos(angle - spread) * maxR, cy + sin(angle - spread) * maxR)
            lineTo(cx + cos(angle + spread) * maxR, cy + sin(angle + spread) * maxR)
            close()
        }
        canvas.drawPath(path, if (i % 3 == 0) blackLine else paint)
    }
}

internal fun drawCharacterVfx(
    canvas: Canvas,
    vfxList: List<ComicVfx>,
    mode34: Boolean,
    lean: Float,
    squash: Float,
    timeSec: Float,
    flipped: Boolean,
) {
    val pulse = 1f + sin(timeSec * 14f) * 0.12f
    val headX = (if (mode34) 316f else 300f) + lean
    val headY = 58f + squash

    if (vfxList.contains(ComicVfx.ANGER_VEIN)) {
        val vx = headX + (if (mode34) -56f else 68f)
        val vy = headY + 14f
        canvas.save()
        canvas.translate(vx, vy)
        canvas.scale(pulse, pulse)
        val redStroke = rendererPaints().resetStroke(RendererPalette.RED, 7f, Paint.Cap.ROUND)
        val q1 = Path().apply { moveTo(-20f, -6f); quadTo(-6f, -6f, -6f, -20f) }
        val q2 = Path().apply { moveTo(6f, -20f); quadTo(6f, -6f, 20f, -6f) }
        val q3 = Path().apply { moveTo(20f, 6f); quadTo(6f, 6f, 6f, 20f) }
        val q4 = Path().apply { moveTo(-6f, 20f); quadTo(-6f, 6f, -20f, 6f) }
        canvas.drawPath(q1, redStroke)
        canvas.drawPath(q2, redStroke)
        canvas.drawPath(q3, redStroke)
        canvas.drawPath(q4, redStroke)
        canvas.restore()
    }

    if (vfxList.contains(ComicVfx.SWEAT)) {
        val dropOffset = ((timeSec * 36f) % 28f)
        val sx = headX + (if (mode34) -78f else 82f)
        val sy = headY + 26f + dropOffset
        val drop = Path().apply {
            moveTo(sx, sy - 18f)
            cubicTo(sx + 16f, sy + 2f, sx + 14f, sy + 20f, sx, sy + 20f)
            cubicTo(sx - 14f, sy + 20f, sx - 16f, sy + 2f, sx, sy - 18f)
            close()
        }
        val pc = rendererPaints()
        canvas.drawPath(drop, pc.resetFill(RendererPalette.SKY))
        canvas.drawPath(drop, pc.resetStroke(RendererPalette.INK, 3.5f))
    }

    val hasExcl = vfxList.contains(ComicVfx.EXCLAMATION)
    val hasQuest = vfxList.contains(ComicVfx.QUESTION)
    if (hasExcl || hasQuest) {
        val sym = when {
            hasExcl && hasQuest -> "!?"
            hasExcl -> "!"
            else -> "?"
        }
        val col = when {
            hasExcl && hasQuest -> RendererPalette.ORANGE
            hasExcl -> RendererPalette.RED
            else -> RendererPalette.AMBER
        }
        canvas.save()
        val tx = headX + (if (mode34) 98f else 108f)
        val ty = headY - 12f
        canvas.translate(tx, ty)
        if (flipped) canvas.scale(-1f, 1f)
        canvas.scale(pulse, pulse)
        val textPaint = rendererPaints().text.apply {
            textSize = if (sym.length > 1) 76f else 96f
            typeface = RendererPalette.BOLD_TYPEFACE
            textAlign = Paint.Align.CENTER
            style = Paint.Style.STROKE
            strokeWidth = 12f
            color = RendererPalette.INK
            strokeJoin = Paint.Join.ROUND
            pathEffect = null
        }
        canvas.drawText(sym, 0f, 0f, textPaint)
        textPaint.style = Paint.Style.FILL
        textPaint.color = col
        canvas.drawText(sym, 0f, 0f, textPaint)
        canvas.restore()
    }
}

internal fun drawAwkwardBanner(
    canvas: Canvas,
    w: Float,
    h: Float,
    timeSec: Float,
    typeface: Typeface?,
) {
    val dots = when ((timeSec * 2.5f).toInt() % 3) {
        0 -> "."
        1 -> ". ."
        else -> ". . ."
    }
    val paint = rendererPaints().text.apply {
        textSize = min(w, h) * 0.11f
        this.typeface = typeface ?: Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.RIGHT
        color = RendererPalette.INK
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeJoin = Paint.Join.ROUND
        pathEffect = null
    }
    canvas.drawText(dots, w * 0.90f, h * 0.14f, paint)
    paint.style = Paint.Style.FILL
    paint.color = Color.WHITE
    canvas.drawText(dots, w * 0.90f, h * 0.14f, paint)
}

internal fun drawCaptionBubble(
    canvas: Canvas,
    w: Float,
    h: Float,
    text: String,
    typeface: Typeface?,
) {
    val pc = rendererPaints()
    val padH = w * 0.055f
    val fontSize = (min(w, h) * 0.052f).coerceIn(16f, 44f)
    val textPaint = pc.text.apply {
        color = RendererPalette.INK
        style = Paint.Style.FILL
        textSize = fontSize
        this.typeface = typeface ?: RendererPalette.BOLD_TYPEFACE
        textAlign = Paint.Align.CENTER
        pathEffect = null
    }
    // Simple 2-line wrap
    val maxTextW = w - padH * 2.8f
    val words = text.trim().split(Regex("\\s+"))
    val lines = mutableListOf<String>()
    var current = ""
    for (word in words) {
        val test = if (current.isEmpty()) word else "$current $word"
        if (textPaint.measureText(test) <= maxTextW) {
            current = test
        } else {
            if (current.isNotEmpty()) lines.add(current)
            current = word
        }
    }
    if (current.isNotEmpty()) lines.add(current)
    val displayLines = lines.take(2)
    val lineH = fontSize * 1.28f
    val boxW = (displayLines.maxOfOrNull { textPaint.measureText(it) } ?: 100f) + padH * 1.2f
    val boxH = displayLines.size * lineH + fontSize * 0.72f
    val left = (w - boxW) * 0.5f
    val bottom = h - h * 0.055f
    val top = bottom - boxH
    val rect = RectF(left, top, left + boxW, bottom)

    // Offset comic shadow
    val shadowRect = RectF(rect.left + 5f, rect.top + 5f, rect.right + 5f, rect.bottom + 5f)
    canvas.drawRoundRect(shadowRect, 20f, 20f, pc.resetFill(RendererPalette.INK))
    canvas.drawRoundRect(rect, 20f, 20f, pc.resetFillAlt(Color.WHITE))
    canvas.drawRoundRect(rect, 20f, 20f, pc.resetStroke(RendererPalette.INK, max(3f, fontSize * 0.14f)))

    var baseline = top + fontSize * 1.18f
    for (ln in displayLines) {
        canvas.drawText(ln, w * 0.5f, baseline, textPaint)
        baseline += lineH
    }
}

private val CONFETTI_COLORS = intArrayOf(
    Color.parseColor("#FFFE22"),
    Color.parseColor("#FF5C72"),
    Color.parseColor("#38BDF8"),
    Color.parseColor("#34D399"),
    Color.parseColor("#FF79B9"),
    Color.WHITE,
)

internal fun drawCinematicScreenFx(
    canvas: Canvas,
    w: Float,
    h: Float,
    activeVfx: List<ComicVfx>,
    timeSec: Float,
) {
    if (activeVfx.isEmpty()) return

    if (activeVfx.contains(ComicVfx.RAIN)) {
        val pc = rendererPaints()
        val dropPaint = pc.resetStroke(
            color = Color.argb(135, 196, 232, 255),
            width = max(1.6f, min(w, h) * 0.0038f),
            cap = Paint.Cap.ROUND,
        )
        val len = max(w, h) * 0.068f
        val slantX = -len * 0.24f
        val count = 48
        for (i in 0 until count) {
            val seedX = ((i * 73) % 100) / 100f
            val seedY = ((i * 41) % 100) / 100f
            val speed = 1.15f + (i % 4) * 0.18f
            val py = ((seedY + timeSec * speed) % 1.16f - 0.08f) * h
            val px = ((seedX - timeSec * speed * 0.16f) % 1.16f + 1.16f) % 1.16f * w - 0.08f * w
            canvas.drawLine(px, py, px + slantX, py + len, dropPaint)
        }
    }

    if (activeVfx.contains(ComicVfx.SNOW)) {
        val pc = rendererPaints()
        val snowPaint = pc.resetFill(Color.argb(215, 255, 255, 255))
        val baseR = max(2.4f, min(w, h) * 0.0075f)
        val count = 42
        for (i in 0 until count) {
            val seedX = ((i * 61) % 100) / 100f
            val seedY = ((i * 29) % 100) / 100f
            val speed = 0.16f + (i % 5) * 0.045f
            val sway = sin(timeSec * (1.2f + (i % 3) * 0.4f) + i * 0.8f) * w * 0.025f
            val py = ((seedY + timeSec * speed) % 1.08f - 0.04f) * h
            val px = seedX * w + sway
            val r = baseR * (0.55f + (i % 4) * 0.25f)
            snowPaint.alpha = 150 + (i % 4) * 26
            canvas.drawCircle(px, py, r, snowPaint)
        }
    }

    if (activeVfx.contains(ComicVfx.SPARKLE_FX)) {
        val pc = rendererPaints()
        val goldPaint = pc.resetFill(Color.argb(235, 255, 238, 120))
        val whitePaint = pc.resetFillAlt(Color.WHITE)
        val baseSize = max(7f, min(w, h) * 0.024f)
        val count = 18
        for (i in 0 until count) {
            val phase = (timeSec * (1.6f + (i % 3) * 0.55f) + i * 1.13f)
            val pulse = max(0f, sin(phase))
            if (pulse < 0.08f) continue
            val cx = (((i * 83 + 17) % 92) + 4) / 100f * w
            val cy = (((i * 53 + 11) % 86) + 5) / 100f * h
            val s = baseSize * (0.45f + (i % 3) * 0.22f) * pulse
            val p = Path().apply {
                moveTo(cx, cy - s)
                quadTo(cx, cy, cx + s * 0.85f, cy)
                quadTo(cx, cy, cx, cy + s)
                quadTo(cx, cy, cx - s * 0.85f, cy)
                quadTo(cx, cy, cx, cy - s)
                close()
            }
            goldPaint.alpha = (235 * pulse).toInt().coerceIn(0, 255)
            whitePaint.alpha = (255 * pulse).toInt().coerceIn(0, 255)
            canvas.drawPath(p, goldPaint)
            canvas.drawCircle(cx, cy, s * 0.22f, whitePaint)
        }
    }

    if (activeVfx.contains(ComicVfx.CONFETTI)) {
        val pc = rendererPaints()
        val confPaint = pc.resetFill(Color.WHITE)
        val cw = max(5f, min(w, h) * 0.017f)
        val ch = cw * 0.55f
        val count = 36
        for (i in 0 until count) {
            val seedX = ((i * 67 + 9) % 100) / 100f
            val seedY = ((i * 37) % 100) / 100f
            val speed = 0.28f + (i % 5) * 0.06f
            val sway = sin(timeSec * 2.2f + i * 0.7f) * w * 0.03f
            val py = ((seedY + timeSec * speed) % 1.12f - 0.06f) * h
            val px = seedX * w + sway
            val rot = (timeSec * (110f + (i % 4) * 45f) + i * 33f) % 360f
            val flipY = cos(timeSec * 4.5f + i).let { if (kotlin.math.abs(it) < 0.2f) 0.2f else it }
            confPaint.color = CONFETTI_COLORS[i % CONFETTI_COLORS.size]
            canvas.save()
            canvas.translate(px, py)
            canvas.rotate(rot)
            canvas.scale(1f, kotlin.math.abs(flipY))
            canvas.drawRect(-cw * 0.5f, -ch * 0.5f, cw * 0.5f, ch * 0.5f, confPaint)
            canvas.restore()
        }
    }

    if (activeVfx.contains(ComicVfx.VIGNETTE)) {
        val radius = hypot(w, h) * 0.56f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f,
                h * 0.5f,
                radius.coerceAtLeast(1f),
                intArrayOf(
                    Color.argb(0, 0, 0, 0),
                    Color.argb(38, 0, 0, 0),
                    Color.argb(175, 0, 0, 0),
                ),
                floatArrayOf(0.42f, 0.72f, 1.0f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w, h, paint)
    }
}

