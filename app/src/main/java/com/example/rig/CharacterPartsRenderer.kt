package com.example.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DiscretePathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.model.AccessoryType
import com.example.model.BrowMode
import com.example.model.HandPropType
import com.example.model.MouthShape
import kotlin.math.min

internal fun drawFace(
    canvas: Canvas,
    mode34: Boolean,
    eval: RigAnimator.EvaluatedFrame,
    lineColor: Int,
    boilEffect: DiscretePathEffect?,
    mouthDy: Float = 0f,
) {
    val pc = rendererPaints()
    val browPaint = pc.resetStroke(lineColor, 5.4f, Paint.Cap.ROUND, Paint.Join.MITER, boilEffect)
    val eyeWhite = pc.resetFill(Color.WHITE)
    val eyeStroke = pc.resetStrokeAlt(lineColor, 4.4f, Paint.Cap.BUTT, Paint.Join.ROUND, boilEffect)
    val pupilPaint = pc.resetFillAlt(lineColor)

    if (!mode34) {
        // Front eyebrows
        val browL = Path().apply { moveTo(253f, 95f); cubicTo(263f, 89f, 276f, 88f, 287f, 93f) }
        val browR = Path().apply { moveTo(313f, 94f); cubicTo(325f, 89f, 336f, 91f, 346f, 97f) }
        drawTransformedBrow(canvas, browL, 270f, 92f, eval.brow, isLeft = true, browPaint)
        drawTransformedBrow(canvas, browR, 330f, 93f, eval.brow, isLeft = false, browPaint)

        // Front eyes
        val eyeL = Path().apply {
            moveTo(254f, 123f); cubicTo(253f, 108f, 261f, 99f, 273f, 100f)
            cubicTo(284f, 101f, 291f, 111f, 290f, 126f); cubicTo(289f, 140f, 282f, 147f, 271f, 146f)
            cubicTo(259f, 145f, 255f, 137f, 254f, 123f); close()
        }
        val pupilL = Path().apply {
            moveTo(266f, 124f); cubicTo(265f, 118f, 270f, 115f, 275f, 116f)
            cubicTo(280f, 117f, 282f, 122f, 280f, 128f); cubicTo(278f, 132f, 272f, 133f, 268f, 130f)
            cubicTo(266f, 128f, 266f, 126f, 266f, 124f); close()
        }
        drawEyeWithPupil(canvas, eyeL, pupilL, 272f, 123f, eval.eyeScaleY, eval.pupilX, eval.pupilY, eval.pupilScale, eyeWhite, eyeStroke, pupilPaint)

        val eyeR = Path().apply {
            moveTo(311f, 126f); cubicTo(312f, 110f, 320f, 101f, 331f, 102f)
            cubicTo(342f, 103f, 349f, 113f, 347f, 127f); cubicTo(345f, 141f, 338f, 148f, 327f, 147f)
            cubicTo(316f, 146f, 310f, 138f, 311f, 126f); close()
        }
        val pupilR = Path().apply {
            moveTo(321f, 125f); cubicTo(320f, 119f, 325f, 116f, 330f, 117f)
            cubicTo(335f, 118f, 337f, 123f, 335f, 129f); cubicTo(333f, 133f, 327f, 134f, 323f, 131f)
            cubicTo(321f, 129f, 321f, 127f, 321f, 125f); close()
        }
        drawEyeWithPupil(canvas, eyeR, pupilR, 329f, 124f, eval.eyeScaleY, eval.pupilX, eval.pupilY, eval.pupilScale, eyeWhite, eyeStroke, pupilPaint)
    } else {
        // 3/4 eyebrows
        val browL = Path().apply { moveTo(318f, 96f); cubicTo(327f, 90f, 339f, 89f, 350f, 94f) }
        val browR = Path().apply { moveTo(365f, 95f); cubicTo(371f, 91f, 378f, 92f, 383f, 97f) }
        drawTransformedBrow(canvas, browL, 334f, 93f, eval.brow, isLeft = true, browPaint)
        drawTransformedBrow(canvas, browR, 374f, 94f, eval.brow, isLeft = false, browPaint)

        // 3/4 eyes
        val eyeL = Path().apply {
            moveTo(318f, 124f); cubicTo(317f, 109f, 324f, 100f, 336f, 101f)
            cubicTo(346f, 102f, 353f, 112f, 352f, 126f); cubicTo(351f, 140f, 344f, 147f, 333f, 146f)
            cubicTo(323f, 145f, 318f, 137f, 318f, 124f); close()
        }
        val pupilL = Path().apply {
            moveTo(334f, 125f); cubicTo(333f, 119f, 337f, 116f, 342f, 117f)
            cubicTo(346f, 118f, 348f, 123f, 346f, 128f); cubicTo(344f, 132f, 339f, 133f, 335f, 130f)
            cubicTo(334f, 128f, 334f, 126f, 334f, 125f); close()
        }
        drawEyeWithPupil(canvas, eyeL, pupilL, 335f, 123f, eval.eyeScaleY, eval.pupilX, eval.pupilY, eval.pupilScale, eyeWhite, eyeStroke, pupilPaint)

        val eyeR = Path().apply {
            moveTo(365f, 126f); cubicTo(365f, 111f, 369f, 102f, 375f, 103f)
            cubicTo(381f, 104f, 385f, 113f, 384f, 127f); cubicTo(383f, 140f, 379f, 146f, 374f, 145f)
            cubicTo(368f, 144f, 365f, 137f, 365f, 126f); close()
        }
        val pupilR = Path().apply {
            moveTo(374f, 126f); cubicTo(373f, 121f, 376f, 118f, 379f, 119f)
            cubicTo(382f, 120f, 383f, 124f, 381f, 129f); cubicTo(380f, 132f, 377f, 133f, 375f, 130f)
            cubicTo(374f, 129f, 374f, 127f, 374f, 126f); close()
        }
        drawEyeWithPupil(canvas, eyeR, pupilR, 375f, 124f, eval.eyeScaleY, eval.pupilX, eval.pupilY, eval.pupilScale, eyeWhite, eyeStroke, pupilPaint)
    }

    // Mouth
    canvas.save()
    if (mode34) {
        canvas.translate(362f, 168f)
        canvas.scale(0.82f, 1f)
        canvas.translate(-300f, -168f)
    }
    canvas.save()
    canvas.translate(0f, mouthDy)
    drawMouth(canvas, eval.mouth, lineColor, boilEffect)
    canvas.restore()
    canvas.restore()
}

private fun drawTransformedBrow(
    canvas: Canvas,
    path: Path,
    cx: Float,
    cy: Float,
    mode: BrowMode,
    isLeft: Boolean,
    paint: Paint,
) {
    val (dy, rot) = when (mode) {
        BrowMode.NORMAL -> 0f to 0f
        BrowMode.ANGRY -> 5f to (if (isLeft) 24f else -24f)
        BrowMode.SHOCK -> -11f to (if (isLeft) -7f else 7f)
        BrowMode.SAD -> -1f to (if (isLeft) -20f else 20f)
        BrowMode.SUSPECT -> if (isLeft) 4f to 12f else -7f to -8f
    }
    canvas.save()
    canvas.translate(0f, dy)
    canvas.rotate(rot, cx, cy)
    canvas.drawPath(path, paint)
    canvas.restore()
}

private fun drawEyeWithPupil(
    canvas: Canvas,
    eyePath: Path,
    pupilPath: Path,
    cx: Float,
    cy: Float,
    eyeScaleY: Float,
    px: Float,
    py: Float,
    pScale: Float,
    whitePaint: Paint,
    strokePaint: Paint,
    pupilPaint: Paint,
) {
    canvas.save()
    canvas.scale(1f, eyeScaleY.coerceAtLeast(0.05f), cx, cy)
    canvas.drawPath(eyePath, whitePaint)
    canvas.save()
    canvas.clipPath(eyePath)
    canvas.translate(px, py)
    canvas.scale(pScale, pScale, cx, cy)
    canvas.drawPath(pupilPath, pupilPaint)
    canvas.restore()
    canvas.drawPath(eyePath, strokePaint)
    canvas.restore()
}

private fun drawMouth(
    canvas: Canvas,
    shape: MouthShape,
    lineColor: Int,
    boilEffect: DiscretePathEffect?,
) {
    val pc = rendererPaints()
    val linePaint = pc.resetStroke(lineColor, 4.4f, Paint.Cap.ROUND, Paint.Join.ROUND, boilEffect)
    val cavityPaint = pc.resetFill(RendererPalette.MOUTH_CAVITY)
    val tonguePaint = pc.resetFillAlt(RendererPalette.TONGUE)
    val teethPaint = pc.plainFill.apply { color = Color.WHITE }

    when (shape) {
        MouthShape.IDLE -> {
            val p = Path().apply { moveTo(284f, 166f); cubicTo(294f, 173f, 307f, 172f, 317f, 165f) }
            canvas.drawPath(p, linePaint)
        }
        MouthShape.SAD -> {
            val p = Path().apply { moveTo(284f, 174f); cubicTo(294f, 164f, 307f, 164f, 317f, 173f) }
            canvas.drawPath(p, linePaint)
        }
        MouthShape.SMIRK -> {
            val p = Path().apply { moveTo(286f, 169f); cubicTo(298f, 172f, 309f, 169f, 319f, 161f) }
            canvas.drawPath(p, linePaint)
        }
        MouthShape.O -> {
            val p = Path().apply {
                moveTo(290f, 168f); cubicTo(290f, 160f, 296f, 156f, 301f, 157f)
                cubicTo(308f, 158f, 311f, 163f, 310f, 171f); cubicTo(309f, 177f, 304f, 180f, 297f, 179f)
                cubicTo(292f, 178f, 290f, 174f, 290f, 168f); close()
            }
            canvas.drawPath(p, cavityPaint)
            canvas.drawPath(p, linePaint)
        }
        MouthShape.A -> {
            val clip = Path().apply {
                moveTo(281f, 162f); cubicTo(294f, 158f, 309f, 159f, 319f, 163f)
                cubicTo(318f, 179f, 310f, 185f, 299f, 184f); cubicTo(287f, 183f, 282f, 175f, 281f, 162f); close()
            }
            val tongue = Path().apply { moveTo(287f, 183f); cubicTo(291f, 174f, 308f, 173f, 313f, 183f); close() }
            canvas.save()
            canvas.clipPath(clip)
            canvas.drawRect(275f, 154f, 327f, 190f, cavityPaint)
            canvas.drawPath(tongue, tonguePaint)
            canvas.restore()
            canvas.drawPath(clip, linePaint)
        }
        MouthShape.E -> {
            val clip = Path().apply {
                moveTo(277f, 163f); cubicTo(292f, 159f, 309f, 159f, 323f, 164f)
                cubicTo(322f, 176f, 312f, 180f, 299f, 179f); cubicTo(286f, 179f, 278f, 174f, 277f, 163f); close()
            }
            val teeth = Path().apply {
                moveTo(276f, 158f); lineTo(325f, 158f); lineTo(324f, 167f)
                cubicTo(308f, 166f, 292f, 167f, 276f, 168f); close()
            }
            canvas.save()
            canvas.clipPath(clip)
            canvas.drawRect(274f, 156f, 326f, 184f, cavityPaint)
            canvas.drawPath(teeth, teethPaint)
            canvas.restore()
            canvas.drawPath(clip, linePaint)
        }
        MouthShape.I -> {
            val p = Path().apply {
                moveTo(278f, 167f); cubicTo(292f, 163f, 309f, 163f, 323f, 167f)
                cubicTo(312f, 176f, 289f, 176f, 278f, 167f); close()
            }
            canvas.drawPath(p, teethPaint)
            canvas.drawPath(p, linePaint)
        }
        MouthShape.U -> {
            val p = Path().apply { addOval(294f, 163f, 308f, 176f, Path.Direction.CW) }
            canvas.drawPath(p, cavityPaint)
            canvas.drawPath(p, linePaint)
        }
        MouthShape.FV -> {
            val teeth = Path().apply {
                moveTo(286f, 164f); lineTo(316f, 164f); lineTo(313f, 172f); lineTo(289f, 172f); close()
            }
            val lip = Path().apply { moveTo(284f, 170f); cubicTo(293f, 178f, 309f, 178f, 318f, 170f) }
            canvas.drawPath(teeth, teethPaint)
            canvas.drawPath(teeth, linePaint)
            canvas.drawPath(lip, linePaint)
        }
        MouthShape.SCREAM -> {
            val clip = Path().apply {
                moveTo(278f, 160f); cubicTo(293f, 155f, 310f, 156f, 323f, 161f)
                cubicTo(324f, 184f, 311f, 190f, 298f, 189f); cubicTo(284f, 188f, 277f, 178f, 278f, 160f); close()
            }
            val teeth = Path().apply {
                moveTo(275f, 155f); lineTo(328f, 156f); lineTo(327f, 166f)
                cubicTo(310f, 165f, 291f, 166f, 275f, 167f); close()
            }
            val tongue = Path().apply { moveTo(284f, 189f); cubicTo(291f, 177f, 309f, 176f, 317f, 189f); close() }
            canvas.save()
            canvas.clipPath(clip)
            canvas.drawRect(272f, 152f, 330f, 196f, cavityPaint)
            canvas.drawPath(teeth, teethPaint)
            canvas.drawPath(tongue, tonguePaint)
            canvas.restore()
            canvas.drawPath(clip, linePaint)
        }
    }
}

internal fun drawAccessoryPreviewInternal(
    canvas: Canvas,
    accessory: AccessoryType,
    width: Float,
    height: Float,
    lineColor: Int = RendererPalette.PREVIEW_LINE_DEFAULT,
) {
    if (accessory == AccessoryType.NONE) {
        val stroke = rendererPaints().resetStroke(
            color = RendererPalette.PREVIEW_NONE_STROKE,
            width = width * 0.08f,
            cap = Paint.Cap.ROUND,
        )
        val r = min(width, height) * 0.28f
        val cx = width * 0.5f
        val cy = height * 0.5f
        canvas.drawCircle(cx, cy, r, stroke)
        canvas.drawLine(cx - r * 0.7f, cy + r * 0.7f, cx + r * 0.7f, cy - r * 0.7f, stroke)
        return
    }
    val (srcCx, srcCy, scaleFactor) = extraAccessoryPreviewSpec(accessory) ?: when (accessory) {
        AccessoryType.CAP -> Triple(312f, 54f, 0.56f)
        AccessoryType.PECI -> Triple(300f, 44f, 0.56f)
        AccessoryType.HAIR -> Triple(300f, 34f, 0.62f)
        AccessoryType.GLASSES -> Triple(301f, 124f, 0.70f)
        AccessoryType.MUSTACHE -> Triple(300f, 154f, 1.05f)
        else -> Triple(300f, 100f, 1f)
    }
    val drawLine = when (accessory) {
        AccessoryType.GLASSES -> lineColor
        else -> RendererPalette.INK
    }
    val s = (min(width, height) / 100f) * scaleFactor
    canvas.save()
    canvas.translate(width * 0.5f, height * 0.5f)
    canvas.scale(s, s)
    canvas.translate(-srcCx, -srcCy)
    drawAccessory(canvas, accessory, mode34 = false, lineColor = drawLine, boilEffect = null)
    canvas.restore()
}

internal fun drawHandPropPreviewInternal(
    canvas: Canvas,
    prop: HandPropType,
    width: Float,
    height: Float,
) {
    if (prop == HandPropType.NONE) {
        val stroke = rendererPaints().resetStroke(
            color = RendererPalette.PREVIEW_NONE_STROKE,
            width = width * 0.08f,
            cap = Paint.Cap.ROUND,
        )
        val r = min(width, height) * 0.28f
        val cx = width * 0.5f
        val cy = height * 0.5f
        canvas.drawCircle(cx, cy, r, stroke)
        canvas.drawLine(cx - r * 0.7f, cy + r * 0.7f, cx + r * 0.7f, cy - r * 0.7f, stroke)
        return
    }
    val (offsetX, offsetY, scaleFactor) = extraHandPropPreviewSpec(prop) ?: when (prop) {
        HandPropType.MIC -> Triple(-6f, 22f, 1.05f)
        HandPropType.PHONE -> Triple(5f, 20f, 1.08f)
        HandPropType.COFFEE -> Triple(-2f, 20f, 1.08f)
        else -> Triple(0f, 0f, 1f)
    }
    val s = (min(width, height) / 80f) * scaleFactor
    canvas.save()
    canvas.translate(width * 0.5f, height * 0.5f)
    canvas.scale(s, s)
    drawHandProp(canvas, prop, offsetX, offsetY, lineColor = RendererPalette.INK, boilEffect = null)
    canvas.restore()
}

internal fun drawAccessory(
    canvas: Canvas,
    accessory: AccessoryType,
    mode34: Boolean,
    lineColor: Int,
    boilEffect: DiscretePathEffect?,
) {
    val pc = rendererPaints()
    val fill = pc.resetFill(RendererPalette.HAIR, boilEffect)
    val stroke = pc.resetStroke(lineColor, 5f, Paint.Cap.ROUND, Paint.Join.ROUND, boilEffect)
    val cx = if (mode34) 316f else 300f
    when (accessory) {
        AccessoryType.NONE -> Unit
        AccessoryType.CAP -> {
            fill.color = RendererPalette.CAP_RED
            val dome = Path().apply {
                moveTo(cx - 72f, 76f)
                cubicTo(cx - 64f, 12f, cx + 66f, 12f, cx + 70f, 74f)
                close()
            }
            canvas.drawPath(dome, fill)
            canvas.drawPath(dome, stroke)
            fill.color = RendererPalette.CAP_BRIM
            val brim = Path().apply {
                moveTo(cx + 10f, 64f)
                lineTo(cx + 118f, 74f)
                quadTo(cx + 95f, 88f, cx + 4f, 82f)
                close()
            }
            canvas.drawPath(brim, fill)
            canvas.drawPath(brim, stroke)
        }
        AccessoryType.PECI -> {
            fill.color = RendererPalette.PECI
            val peci = Path().apply {
                moveTo(cx - 66f, 72f)
                lineTo(cx - 56f, 14f)
                quadTo(cx, 2f, cx + 58f, 16f)
                lineTo(cx + 68f, 72f)
                quadTo(cx, 82f, cx - 66f, 72f)
                close()
            }
            canvas.drawPath(peci, fill)
            canvas.drawPath(peci, stroke)
        }
        AccessoryType.HAIR -> {
            fill.color = RendererPalette.HAIR
            val hair = Path().apply {
                moveTo(cx - 48f, 62f)
                quadTo(cx - 65f, 18f, cx - 18f, 34f)
                quadTo(cx - 2f, -4f, cx + 22f, 30f)
                quadTo(cx + 64f, 8f, cx + 48f, 60f)
                quadTo(cx, 48f, cx - 48f, 62f)
                close()
            }
            canvas.drawPath(hair, fill)
            canvas.drawPath(hair, stroke)
        }
        AccessoryType.GLASSES -> {
            val frame = pc.resetStrokeAlt(lineColor, 6f, Paint.Cap.BUTT, Paint.Join.ROUND, boilEffect)
            val tint = pc.resetFillAlt(RendererPalette.GLASSES_TINT)
            val lx = if (mode34) 335f else 272f
            val rx = if (mode34) 376f else 330f
            val ly = 124f
            val lw = if (mode34) 24f else 26f
            val rw = if (mode34) 17f else 26f
            canvas.drawRoundRect(RectF(lx - lw, ly - 24f, lx + lw, ly + 24f), 10f, 10f, tint)
            canvas.drawRoundRect(RectF(lx - lw, ly - 24f, lx + lw, ly + 24f), 10f, 10f, frame)
            canvas.drawRoundRect(RectF(rx - rw, ly - 22f, rx + rw, ly + 24f), 10f, 10f, tint)
            canvas.drawRoundRect(RectF(rx - rw, ly - 22f, rx + rw, ly + 24f), 10f, 10f, frame)
            canvas.drawLine(lx + lw, ly - 4f, rx - rw, ly - 4f, frame)
        }
        AccessoryType.MUSTACHE -> {
            val mx = if (mode34) 360f else 300f
            val st = Path().apply {
                moveTo(mx - 30f, 158f)
                quadTo(mx - 12f, 144f, mx, 155f)
                quadTo(mx + 14f, 144f, mx + 30f, 158f)
                quadTo(mx + 12f, 165f, mx, 160f)
                quadTo(mx - 12f, 165f, mx - 30f, 158f)
                close()
            }
            fill.color = RendererPalette.HAIR
            canvas.drawPath(st, fill)
        }
        else -> drawExtraAccessory(canvas, accessory, mode34, lineColor, boilEffect)
    }
}

internal fun drawHandProp(
    canvas: Canvas,
    prop: HandPropType,
    hx: Float,
    hy: Float,
    lineColor: Int,
    boilEffect: DiscretePathEffect?,
) {
    val pc = rendererPaints()
    val fill = pc.resetFill(RendererPalette.HAIR, boilEffect)
    val stroke = pc.resetStroke(lineColor, 4.5f, Paint.Cap.BUTT, Paint.Join.ROUND, boilEffect)
    canvas.save()
    canvas.translate(hx, hy)
    when (prop) {
        HandPropType.NONE -> Unit
        HandPropType.MIC -> {
            canvas.rotate(-22f)
            fill.color = RendererPalette.HAIR
            canvas.drawRoundRect(RectF(-8f, -44f, 8f, 6f), 5f, 5f, fill)
            canvas.drawRoundRect(RectF(-8f, -44f, 8f, 6f), 5f, 5f, stroke)
            fill.color = RendererPalette.SLATE
            canvas.drawCircle(0f, -50f, 18f, fill)
            canvas.drawCircle(0f, -50f, 18f, stroke)
            canvas.drawLine(-16f, -50f, 16f, -50f, stroke)
        }
        HandPropType.PHONE -> {
            canvas.rotate(14f)
            fill.color = RendererPalette.PHONE_BODY
            canvas.drawRoundRect(RectF(-18f, -52f, 18f, 8f), 6f, 6f, fill)
            canvas.drawRoundRect(RectF(-18f, -52f, 18f, 8f), 6f, 6f, stroke)
            fill.color = RendererPalette.SKY
            canvas.drawRoundRect(RectF(-12f, -44f, 12f, -2f), 3f, 3f, fill)
        }
        HandPropType.COFFEE -> {
            fill.color = RendererPalette.COFFEE_CUP
            val cup = Path().apply {
                moveTo(-18f, -38f); lineTo(18f, -38f); lineTo(13f, 8f); lineTo(-13f, 8f); close()
            }
            canvas.drawPath(cup, fill)
            canvas.drawPath(cup, stroke)
            fill.color = RendererPalette.COFFEE_SLEEVE
            canvas.drawRect(-15f, -22f, 15f, -6f, fill)
            canvas.drawLine(-2f, -38f, 6f, -56f, stroke)
        }
        else -> drawExtraHandProp(canvas, prop, lineColor, boilEffect)
    }
    canvas.restore()
}
