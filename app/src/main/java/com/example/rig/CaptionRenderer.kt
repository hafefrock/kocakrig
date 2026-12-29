package com.example.rig

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.CaptionAnim
import com.example.model.CaptionFont
import com.example.model.CaptionShape
import com.example.model.CaptionStyle
import com.example.model.SceneState
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

object CaptionTypefaceLoader {
    @Volatile
    private var cached: Map<CaptionFont, Typeface?>? = null

    fun loadAll(context: Context): Map<CaptionFont, Typeface?> {
        cached?.let { return it }
        val appCtx = context.applicationContext
        val map = mapOf(
            CaptionFont.SPACE to runCatching {
                ResourcesCompat.getFont(appCtx, R.font.space_grotesk)
            }.getOrNull()?.let { Typeface.create(it, Typeface.BOLD) },
            CaptionFont.JAKARTA to runCatching {
                ResourcesCompat.getFont(appCtx, R.font.plus_jakarta_sans)
            }.getOrNull()?.let { Typeface.create(it, Typeface.BOLD) },
            CaptionFont.MONO to runCatching {
                ResourcesCompat.getFont(appCtx, R.font.jetbrains_mono)
            }.getOrNull()?.let { Typeface.create(it, Typeface.BOLD) },
            CaptionFont.SERIF to Typeface.create(Typeface.SERIF, Typeface.BOLD),
        )
        cached = map
        return map
    }

    fun resolve(
        font: CaptionFont,
        captionFonts: Map<CaptionFont, Typeface?>,
        fallback: Typeface?,
    ): Typeface = captionFonts[font] ?: fallback ?: RendererPalette.BOLD_TYPEFACE
}

internal data class CaptionLayout(
    val rect: RectF,
    val lines: List<String>,
    val fontSize: Float,
    val lineHeight: Float,
    val centerX: Float,
    val centerY: Float,
    val padH: Float,
    val strokeW: Float,
    val cornerRadius: Float,
    val typeface: Typeface,
)

private fun isLightColor(colorInt: Int): Boolean {
    val lum = 0.299f * Color.red(colorInt) +
        0.587f * Color.green(colorInt) +
        0.114f * Color.blue(colorInt)
    return lum >= 150f
}

internal fun computeCaptionLayout(
    w: Float,
    h: Float,
    text: String,
    style: CaptionStyle,
    fallbackTypeface: Typeface?,
    captionFonts: Map<CaptionFont, Typeface?>,
): CaptionLayout {
    val pc = rendererPaints()
    val safeScale = style.scale.coerceIn(0.6f, 1.8f)
    val baseFont = (min(w, h) * 0.050f).coerceIn(15f, 44f) * safeScale
    val typeface = CaptionTypefaceLoader.resolve(style.font, captionFonts, fallbackTypeface)
    val textPaint = pc.text.apply {
        color = style.textColorHex.toInt()
        this.style = Paint.Style.FILL
        textSize = baseFont
        this.typeface = typeface
        textAlign = Paint.Align.CENTER
        pathEffect = null
    }

    val padH = when (style.shape) {
        CaptionShape.COMIC_BUBBLE -> w * 0.048f * safeScale
        CaptionShape.PILL -> w * 0.040f * safeScale
        CaptionShape.SUBTITLE -> w * 0.024f * safeScale
    }
    val maxTextW = (w * 0.88f - padH * 1.4f).coerceAtLeast(baseFont * 2.5f)
    val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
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
    val displayLines = lines.ifEmpty { listOf(text) }.take(3)
    val lineH = baseFont * 1.24f
    val maxMeasured = displayLines.maxOfOrNull { textPaint.measureText(it) } ?: baseFont * 3f

    val extraPadV = when (style.shape) {
        CaptionShape.COMIC_BUBBLE -> baseFont * 0.68f
        CaptionShape.PILL -> baseFont * 0.50f
        CaptionShape.SUBTITLE -> baseFont * 0.34f
    }
    val boxW = (maxMeasured + padH * 1.5f).coerceIn(baseFont * 2.4f, w * 0.94f)
    val boxH = displayLines.size * lineH + extraPadV

    val rawCx = style.posX.coerceIn(0.08f, 0.92f) * w
    val rawCy = style.posY.coerceIn(0.06f, 0.95f) * h
    val halfW = boxW * 0.5f
    val halfH = boxH * 0.5f
    val marginX = w * 0.03f
    val marginY = h * 0.025f
    val cx = rawCx.coerceIn(marginX + halfW, max(marginX + halfW, w - marginX - halfW))
    val cy = rawCy.coerceIn(marginY + halfH, max(marginY + halfH, h - marginY - halfH))

    val rect = RectF(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
    val strokeW = max(2.6f, baseFont * 0.13f)
    val cornerRadius = when (style.shape) {
        CaptionShape.COMIC_BUBBLE -> (baseFont * 0.62f).coerceIn(14f, 34f)
        CaptionShape.PILL -> boxH * 0.5f
        CaptionShape.SUBTITLE -> (baseFont * 0.32f).coerceIn(8f, 18f)
    }

    return CaptionLayout(
        rect = rect,
        lines = displayLines,
        fontSize = baseFont,
        lineHeight = lineH,
        centerX = cx,
        centerY = cy,
        padH = padH,
        strokeW = strokeW,
        cornerRadius = cornerRadius,
        typeface = typeface,
    )
}

fun getCaptionBoundsInStage(
    stageW: Float,
    stageH: Float,
    scene: SceneState,
    fallbackTypeface: Typeface? = null,
    captionFonts: Map<CaptionFont, Typeface?> = emptyMap(),
): RectF? {
    if (scene.caption.isBlank()) return null
    val layout = computeCaptionLayout(
        w = stageW,
        h = stageH,
        text = scene.caption,
        style = scene.captionStyle,
        fallbackTypeface = fallbackTypeface,
        captionFonts = captionFonts,
    )
    val pad = 8f
    return RectF(
        layout.rect.left - pad,
        layout.rect.top - pad,
        layout.rect.right + pad,
        layout.rect.bottom + pad,
    )
}

internal fun drawAnimatedCaption(
    canvas: Canvas,
    w: Float,
    h: Float,
    scene: SceneState,
    timeSec: Float,
    isExport: Boolean,
    isSelected: Boolean,
    isPreviewing: Boolean,
    fallbackTypeface: Typeface?,
    captionFonts: Map<CaptionFont, Typeface?>,
) {
    val fullText = scene.caption
    if (fullText.isBlank()) return
    val style = scene.captionStyle
    val shouldAnimate = isExport || isPreviewing || timeSec >= 0.02f

    // 1. Compute animation transform + typewriter visible text
    var animScale = 1f
    var animOffsetY = 0f
    var animAlpha = 1f
    var visibleText = fullText

    if (shouldAnimate) {
        when (style.anim) {
            CaptionAnim.STATIC -> Unit
            CaptionAnim.POP_IN -> {
                val dur = 0.28f
                val u = (timeSec / dur).coerceIn(0f, 1f)
                val c1 = 1.95f
                val c3 = c1 + 1f
                val back = 1f + c3 * (u - 1f).pow(3) + c1 * (u - 1f).pow(2)
                animScale = (0.18f + 0.82f * back).coerceAtLeast(0.18f)
                animAlpha = (timeSec / 0.09f).coerceIn(0f, 1f)
            }
            CaptionAnim.BOUNCE -> {
                val dur = 0.42f
                val u = (timeSec / dur).coerceIn(0f, 1f)
                val bounce = easeOutBounce(u)
                animScale = (0.35f + 0.65f * bounce).coerceAtLeast(0.35f)
                animOffsetY = -(1f - bounce) * min(w, h) * 0.07f +
                    sin(timeSec * 5.2f) * min(w, h) * 0.006f
                animAlpha = (timeSec / 0.08f).coerceIn(0f, 1f)
            }
            CaptionAnim.TYPEWRITER -> {
                val shotDur = (scene.durationMs.coerceAtLeast(1000L) / 1000f)
                val typeDur = min(shotDur * 0.68f, max(0.55f, fullText.length * 0.055f)).coerceAtMost(2.6f)
                val popU = (timeSec / 0.18f).coerceIn(0f, 1f)
                animScale = 0.90f + 0.10f * (1f - (1f - popU).pow(3))
                val progress = (timeSec / typeDur).coerceIn(0f, 1f)
                val count = (fullText.length * progress).toInt().coerceIn(0, fullText.length)
                if (count < fullText.length) {
                    val showCaret = ((timeSec * 6f).toInt() % 2) == 0
                    visibleText = fullText.take(count) + if (showCaret) "|" else ""
                } else {
                    visibleText = fullText
                }
            }
        }
    }

    // Use full text for stable bubble box size during TYPEWRITER so the box doesn't jitter horizontally
    val layout = computeCaptionLayout(
        w = w,
        h = h,
        text = fullText,
        style = style,
        fallbackTypeface = fallbackTypeface,
        captionFonts = captionFonts,
    )

    val rect = layout.rect
    val pc = rendererPaints()
    val textColor = style.textColorHex.toInt()
    val bgColor = style.bgColorHex.toInt()
    val borderColor = if (isLightColor(bgColor)) RendererPalette.INK else Color.argb(235, 255, 255, 255)
    val shadowColor = Color.argb(185, 16, 18, 24)

    val hasAlpha = animAlpha < 0.995f
    val layerCount = if (hasAlpha) {
        canvas.saveLayerAlpha(0f, 0f, w, h, (animAlpha * 255f).toInt().coerceIn(0, 255))
    } else {
        canvas.save()
    }

    canvas.translate(layout.centerX, layout.centerY + animOffsetY)
    canvas.scale(animScale, animScale)
    canvas.translate(-layout.centerX, -layout.centerY)

    // 2. Shape background + shadow + optional tail
    when (style.shape) {
        CaptionShape.COMIC_BUBBLE -> {
            val shadowOff = max(4f, layout.fontSize * 0.16f)
            val shadowRect = RectF(
                rect.left + shadowOff,
                rect.top + shadowOff,
                rect.right + shadowOff,
                rect.bottom + shadowOff,
            )
            val tailPath = if (style.showTail) buildBubbleTailPath(rect, scene, w, h, layout.fontSize) else null
            if (tailPath != null) {
                val shadowTail = Path(tailPath).apply { offset(shadowOff, shadowOff) }
                canvas.drawPath(shadowTail, pc.resetFill(shadowColor))
            }
            canvas.drawRoundRect(shadowRect, layout.cornerRadius, layout.cornerRadius, pc.resetFill(shadowColor))

            canvas.drawRoundRect(rect, layout.cornerRadius, layout.cornerRadius, pc.resetFillAlt(bgColor))
            if (tailPath != null) {
                canvas.drawPath(tailPath, pc.resetFillAlt(bgColor))
            }
            canvas.drawRoundRect(rect, layout.cornerRadius, layout.cornerRadius, pc.resetStroke(borderColor, layout.strokeW))
            if (tailPath != null) {
                // Stroke only the two outer sides of the tail so it blends cleanly into the bubble
                drawBubbleTailBorder(canvas, rect, scene, w, h, layout.fontSize, borderColor, layout.strokeW)
            }
        }
        CaptionShape.PILL -> {
            val shadowOff = max(3f, layout.fontSize * 0.11f)
            val shadowRect = RectF(
                rect.left,
                rect.top + shadowOff,
                rect.right,
                rect.bottom + shadowOff,
            )
            canvas.drawRoundRect(shadowRect, layout.cornerRadius, layout.cornerRadius, pc.resetFill(Color.argb(120, 0, 0, 0)))
            canvas.drawRoundRect(rect, layout.cornerRadius, layout.cornerRadius, pc.resetFillAlt(bgColor))
            canvas.drawRoundRect(
                rect,
                layout.cornerRadius,
                layout.cornerRadius,
                pc.resetStroke(borderColor, max(2f, layout.strokeW * 0.65f)),
            )
        }
        CaptionShape.SUBTITLE -> {
            // Pure floating outlined subtitle text (no background box!)
        }
    }

    // 3. Draw text lines (respecting typewriter partial reveal while keeping alignment anchored to full layout)
    val textPaint = pc.text.apply {
        color = textColor
        this.style = Paint.Style.FILL
        textSize = layout.fontSize
        typeface = layout.typeface
        textAlign = Paint.Align.CENTER
        pathEffect = null
    }
    val outlinePaint = if (style.shape == CaptionShape.SUBTITLE) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isLightColor(textColor)) Color.parseColor("#11131A") else Color.WHITE
            this.style = Paint.Style.STROKE
            strokeWidth = max(4.5f, layout.fontSize * 0.24f)
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            textSize = layout.fontSize
            typeface = layout.typeface
            textAlign = Paint.Align.CENTER
        }
    } else null

    val visibleLines = sliceLinesForTypewriter(layout.lines, visibleText, isTypewriter = (shouldAnimate && style.anim == CaptionAnim.TYPEWRITER && visibleText != fullText))
    val fm = textPaint.fontMetrics
    val totalTextH = (layout.lines.size - 1) * layout.lineHeight + (fm.descent - fm.ascent)
    var baseline = layout.centerY - totalTextH * 0.5f - fm.ascent

    for ((idx, fullLine) in layout.lines.withIndex()) {
        val ln = visibleLines.getOrNull(idx) ?: ""
        if (ln.isNotEmpty()) {
            val drawX = if (shouldAnimate && style.anim == CaptionAnim.TYPEWRITER) {
                // Keep left-aligned start position inside centered block so characters don't slide while typing
                textPaint.textAlign = Paint.Align.LEFT
                outlinePaint?.textAlign = Paint.Align.LEFT
                layout.centerX - textPaint.measureText(fullLine) * 0.5f
            } else {
                textPaint.textAlign = Paint.Align.CENTER
                outlinePaint?.textAlign = Paint.Align.CENTER
                layout.centerX
            }
            if (outlinePaint != null) {
                canvas.drawText(ln, drawX, baseline, outlinePaint)
            }
            canvas.drawText(ln, drawX, baseline, textPaint)
        }
        baseline += layout.lineHeight
    }

    canvas.restoreToCount(layerCount)

    // 4. Editor selection indicator (never shown in exported MP4!)
    if (!isExport && isSelected) {
        val selPad = 7f
        val selPaint = pc.resetStroke(
            color = RendererPalette.SKY,
            width = 3f,
            effect = DashPathEffect(floatArrayOf(12f, 8f), 0f),
        )
        canvas.drawRoundRect(
            rect.left - selPad,
            rect.top - selPad,
            rect.right + selPad,
            rect.bottom + selPad,
            (layout.cornerRadius + 6f),
            (layout.cornerRadius + 6f),
            selPaint,
        )
    }
}

private fun sliceLinesForTypewriter(
    fullLines: List<String>,
    visibleText: String,
    isTypewriter: Boolean,
): List<String> {
    if (!isTypewriter) return fullLines
    val hasCaret = visibleText.endsWith("|")
    val core = if (hasCaret) visibleText.dropLast(1) else visibleText
    var remaining = core.length
    val out = mutableListOf<String>()
    var caretPlaced = false
    for (ln in fullLines) {
        if (remaining <= 0) {
            if (hasCaret && !caretPlaced) {
                out.add("|")
                caretPlaced = true
            } else {
                out.add("")
            }
            continue
        }
        if (remaining < ln.length) {
            val slice = ln.take(remaining)
            out.add(if (hasCaret) "$slice|" else slice)
            caretPlaced = true
            remaining = 0
        } else {
            out.add(ln)
            remaining -= (ln.length + 1) // account for wrapped space
        }
    }
    return out
}

private fun computeTailAnchor(rect: RectF, scene: SceneState, w: Float, h: Float, fontSize: Float): Triple<Float, Float, Float> {
    val speaker = scene.characters.firstOrNull { it.lipSyncEnabled } ?: scene.characters.firstOrNull()
    val targetX = (speaker?.posX ?: 0.5f) * w
    val targetY = (speaker?.posY ?: 0.7f) * h - min(w, h) * 0.25f
    val isBelow = targetY > rect.centerY()
    val baseX = targetX.coerceIn(rect.left + fontSize * 1.1f, rect.right - fontSize * 1.1f)
    val tipX = (baseX + (targetX - baseX) * 0.35f).coerceIn(rect.left - fontSize * 0.4f, rect.right + fontSize * 0.4f)
    val tipY = if (isBelow) rect.bottom + fontSize * 0.65f else rect.top - fontSize * 0.65f
    return Triple(baseX, tipX, tipY)
}

private fun buildBubbleTailPath(rect: RectF, scene: SceneState, w: Float, h: Float, fontSize: Float): Path {
    val (baseX, tipX, tipY) = computeTailAnchor(rect, scene, w, h, fontSize)
    val halfBase = fontSize * 0.38f
    val isBelow = tipY > rect.centerY()
    val baseY = if (isBelow) rect.bottom - 2f else rect.top + 2f
    return Path().apply {
        moveTo(baseX - halfBase, baseY)
        lineTo(tipX, tipY)
        lineTo(baseX + halfBase, baseY)
        close()
    }
}

private fun drawBubbleTailBorder(
    canvas: Canvas,
    rect: RectF,
    scene: SceneState,
    w: Float,
    h: Float,
    fontSize: Float,
    borderColor: Int,
    strokeW: Float,
) {
    val (baseX, tipX, tipY) = computeTailAnchor(rect, scene, w, h, fontSize)
    val halfBase = fontSize * 0.38f
    val isBelow = tipY > rect.centerY()
    val baseY = if (isBelow) rect.bottom else rect.top
    val pc = rendererPaints()
    val p = Path().apply {
        moveTo(baseX - halfBase, baseY)
        lineTo(tipX, tipY)
        lineTo(baseX + halfBase, baseY)
    }
    canvas.drawPath(p, pc.resetStroke(borderColor, strokeW, cap = Paint.Cap.ROUND, join = Paint.Join.ROUND))
}

private fun easeOutBounce(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    val n1 = 7.5625f
    val d1 = 2.75f
    return when {
        t < 1f / d1 -> n1 * t * t
        t < 2f / d1 -> {
            val u = t - 1.5f / d1
            n1 * u * u + 0.75f
        }
        t < 2.5f / d1 -> {
            val u = t - 2.25f / d1
            n1 * u * u + 0.9375f
        }
        else -> {
            val u = t - 2.625f / d1
            n1 * u * u + 0.984375f
        }
    }
}
