package com.example.rig

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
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
