package com.example.rig

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.model.StickerType
import kotlin.math.cos
import kotlin.math.sin

internal fun drawStickerGraphicInternal(
    canvas: Canvas,
    type: StickerType,
    cx: Float,
    cy: Float,
    size: Float,
    timeSec: Float = 0f,
) {
    val pulse = 1f + sin(timeSec * 10f) * 0.05f
    val s = (size * 0.5f) * (if (timeSec != 0f) pulse else 1f)
    val ink = RendererPalette.INK
    val outlineStroke = (s * 0.14f).coerceAtLeast(1.8f)

    canvas.save()
    canvas.translate(cx, cy)

    val pc = rendererPaints()
    when (type) {
        StickerType.ANGER_VEIN -> {
            val redW = (s * 0.24f).coerceAtLeast(3f)
            val redStroke = pc.resetStroke(RendererPalette.RED, redW, Paint.Cap.ROUND)
            val darkBorder = pc.resetStrokeAlt(ink, redW + outlineStroke * 1.1f, Paint.Cap.ROUND)
            val p1 = Path().apply { moveTo(-s * 0.72f, -s * 0.22f); quadTo(-s * 0.22f, -s * 0.22f, -s * 0.22f, -s * 0.72f) }
            val p2 = Path().apply { moveTo(s * 0.22f, -s * 0.72f); quadTo(s * 0.22f, -s * 0.22f, s * 0.72f, -s * 0.22f) }
            val p3 = Path().apply { moveTo(s * 0.72f, s * 0.22f); quadTo(s * 0.22f, s * 0.22f, s * 0.22f, s * 0.72f) }
            val p4 = Path().apply { moveTo(-s * 0.22f, s * 0.72f); quadTo(-s * 0.22f, s * 0.22f, -s * 0.72f, s * 0.22f) }
            for (p in listOf(p1, p2, p3, p4)) canvas.drawPath(p, darkBorder)
            for (p in listOf(p1, p2, p3, p4)) canvas.drawPath(p, redStroke)
        }

        StickerType.SWEAT -> {
            val drop = Path().apply {
                moveTo(0f, -s * 0.85f)
                cubicTo(s * 0.72f, -s * 0.05f, s * 0.66f, s * 0.85f, 0f, s * 0.85f)
                cubicTo(-s * 0.66f, s * 0.85f, -s * 0.72f, -s * 0.05f, 0f, -s * 0.85f)
                close()
            }
            canvas.drawPath(drop, pc.resetFill(RendererPalette.SKY))
            canvas.drawCircle(-s * 0.18f, s * 0.22f, s * 0.14f, pc.resetFillAlt(RendererPalette.SKY_LIGHT))
            canvas.drawPath(drop, pc.resetStroke(ink, outlineStroke))
        }

        StickerType.EXCLAMATION, StickerType.QUESTION, StickerType.EXCL_QUEST -> {
            val (sym, fillColor, scaleTxt) = when (type) {
                StickerType.EXCLAMATION -> Triple("!", RendererPalette.RED, 1.85f)
                StickerType.QUESTION -> Triple("?", RendererPalette.AMBER, 1.75f)
                else -> Triple("!?", RendererPalette.ORANGE, 1.32f)
            }
            val txtPaint = pc.text.apply {
                textSize = s * scaleTxt
                typeface = RendererPalette.BOLD_TYPEFACE
                textAlign = Paint.Align.CENTER
                style = Paint.Style.STROKE
                strokeWidth = outlineStroke * 2.2f
                color = ink
                strokeJoin = Paint.Join.ROUND
                pathEffect = null
            }
            val baseline = -(txtPaint.descent() + txtPaint.ascent()) * 0.5f
            canvas.drawText(sym, 0f, baseline, txtPaint)
            txtPaint.style = Paint.Style.FILL
            txtPaint.color = fillColor
            canvas.drawText(sym, 0f, baseline, txtPaint)
        }

        StickerType.SPARKLE -> {
            val gold = pc.resetFill(RendererPalette.GOLD)
            val stroke = pc.resetStroke(ink, outlineStroke * 0.75f, join = Paint.Join.ROUND)
            fun drawStar(ox: Float, oy: Float, r: Float) {
                val p = Path().apply {
                    moveTo(ox, oy - r)
                    quadTo(ox + r * 0.2f, oy - r * 0.2f, ox + r, oy)
                    quadTo(ox + r * 0.2f, oy + r * 0.2f, ox, oy + r)
                    quadTo(ox - r * 0.2f, oy + r * 0.2f, ox - r, oy)
                    quadTo(ox - r * 0.2f, oy - r * 0.2f, ox, oy - r)
                    close()
                }
                canvas.drawPath(p, gold)
                canvas.drawPath(p, stroke)
            }
            drawStar(-s * 0.14f, s * 0.08f, s * 0.72f)
            drawStar(s * 0.56f, -s * 0.44f, s * 0.34f)
        }

        StickerType.HEART -> {
            val heart = Path().apply {
                moveTo(0f, s * 0.78f)
                cubicTo(-s * 0.98f, s * 0.14f, -s * 0.92f, -s * 0.78f, 0f, -s * 0.22f)
                cubicTo(s * 0.92f, -s * 0.78f, s * 0.98f, s * 0.14f, 0f, s * 0.78f)
                close()
            }
            canvas.drawPath(heart, pc.resetFill(RendererPalette.HEART))
            canvas.drawCircle(-s * 0.34f, -s * 0.18f, s * 0.13f, pc.resetFillAlt(RendererPalette.HEART_SHINE))
            canvas.drawPath(heart, pc.resetStroke(ink, outlineStroke, join = Paint.Join.ROUND))
        }

        StickerType.IDEA -> {
            val rayPaint = pc.resetStroke(RendererPalette.AMBER, (s * 0.15f).coerceAtLeast(2f), Paint.Cap.ROUND)
            for (ang in listOf(-140f, -90f, -40f, 180f, 0f)) {
                val r = Math.toRadians(ang.toDouble())
                canvas.drawLine(
                    (cos(r) * s * 0.62f).toFloat(),
                    (-s * 0.08f + sin(r) * s * 0.62f).toFloat(),
                    (cos(r) * s * 0.88f).toFloat(),
                    (-s * 0.08f + sin(r) * s * 0.88f).toFloat(),
                    rayPaint,
                )
            }
            val bulb = Path().apply {
                addCircle(0f, -s * 0.10f, s * 0.48f, Path.Direction.CW)
            }
            canvas.drawPath(bulb, pc.resetFill(RendererPalette.GOLD))
            canvas.drawPath(bulb, pc.resetStroke(ink, outlineStroke))
            val base = RectF(-s * 0.24f, s * 0.30f, s * 0.24f, s * 0.72f)
            canvas.drawRoundRect(base, s * 0.10f, s * 0.10f, pc.resetFill(RendererPalette.SLATE))
            canvas.drawRoundRect(base, s * 0.10f, s * 0.10f, pc.resetStroke(ink, outlineStroke * 0.85f))
        }

        StickerType.CUSTOM_IMAGE -> {
            // Fallback placeholder when drawn without a custom path (e.g., picker icon)
            val card = RectF(-s * 0.72f, -s * 0.72f, s * 0.72f, s * 0.72f)
            canvas.drawRoundRect(card, s * 0.18f, s * 0.18f, pc.resetFill(RendererPalette.SKY_LIGHT))
            canvas.drawRoundRect(card, s * 0.18f, s * 0.18f, pc.resetStroke(ink, outlineStroke))
            canvas.drawCircle(-s * 0.24f, -s * 0.22f, s * 0.16f, pc.resetFillAlt(RendererPalette.GOLD))
            val mountain = Path().apply {
                moveTo(-s * 0.56f, s * 0.52f)
                lineTo(-s * 0.12f, -s * 0.04f)
                lineTo(s * 0.18f, s * 0.28f)
                lineTo(s * 0.38f, s * 0.06f)
                lineTo(s * 0.58f, s * 0.52f)
                close()
            }
            canvas.drawPath(mountain, pc.resetFillAlt(RendererPalette.SKY))
        }
    }
    canvas.restore()
}

private val stickerBitmapCache = android.util.LruCache<String, android.graphics.Bitmap>(24)

internal fun drawCustomStickerImageInternal(
    canvas: Canvas,
    imagePath: String?,
    cx: Float,
    cy: Float,
    size: Float,
    timeSec: Float = 0f,
) {
    if (imagePath.isNullOrBlank()) {
        drawStickerGraphicInternal(canvas, StickerType.CUSTOM_IMAGE, cx, cy, size, timeSec)
        return
    }
    val bmp = stickerBitmapCache.get(imagePath) ?: run {
        val file = java.io.File(imagePath)
        if (!file.exists()) null
        else runCatching {
            val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(file.absolutePath, opts)
            val maxDim = maxOf(opts.outWidth, opts.outHeight)
            var sample = 1
            while (maxDim / sample > 640) sample *= 2
            android.graphics.BitmapFactory.decodeFile(
                file.absolutePath,
                android.graphics.BitmapFactory.Options().apply { inSampleSize = sample },
            )
        }.getOrNull()?.also { stickerBitmapCache.put(imagePath, it) }
    }
    if (bmp == null || bmp.isRecycled) {
        drawStickerGraphicInternal(canvas, StickerType.CUSTOM_IMAGE, cx, cy, size, timeSec)
        return
    }
    val bw = bmp.width.toFloat().coerceAtLeast(1f)
    val bh = bmp.height.toFloat().coerceAtLeast(1f)
    val scale = (size * 1.15f) / maxOf(bw, bh)
    val drawW = bw * scale
    val drawH = bh * scale
    val dest = RectF(cx - drawW * 0.5f, cy - drawH * 0.5f, cx + drawW * 0.5f, cy + drawH * 0.5f)
    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(bmp, null, dest, p)
}
