package com.example.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DiscretePathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.model.AccessoryType
import com.example.model.HandPropType

/**
 * Extended vector catalog for head accessories, face accessories, and hand props.
 * Drawn in the exact same rig coordinate space and hand-drawn boil style as CharacterPartsRenderer.
 */
internal fun drawExtraAccessory(
    canvas: Canvas,
    accessory: AccessoryType,
    mode34: Boolean,
    lineColor: Int,
    boilEffect: DiscretePathEffect?,
) {
    val pc = rendererPaints()
    val fill = pc.resetFill(Color.WHITE, boilEffect)
    val stroke = pc.resetStroke(lineColor, 5f, Paint.Cap.ROUND, Paint.Join.ROUND, boilEffect)
    val cx = if (mode34) 316f else 300f

    when (accessory) {
        AccessoryType.BEANIE -> {
            // Cozy knit beanie with cuff fold and top pom-pom
            fill.color = Color.parseColor("#8B5CF6")
            val dome = Path().apply {
                moveTo(cx - 70f, 72f)
                cubicTo(cx - 68f, 10f, cx + 68f, 10f, cx + 70f, 72f)
                close()
            }
            canvas.drawPath(dome, fill)
            canvas.drawPath(dome, stroke)

            // Cuff band
            fill.color = Color.parseColor("#6D28D9")
            val cuff = RectF(cx - 74f, 60f, cx + 74f, 84f)
            canvas.drawRoundRect(cuff, 11f, 11f, fill)
            canvas.drawRoundRect(cuff, 11f, 11f, stroke)

            // Vertical knit rib lines
            val rib = pc.resetStrokeAlt(Color.parseColor("#4C1D95"), 3f, Paint.Cap.ROUND, Paint.Join.ROUND, boilEffect)
            for (dx in listOf(-46f, -22f, 2f, 26f, 48f)) {
                canvas.drawLine(cx + dx, 63f, cx + dx, 81f, rib)
            }

            // Pom-pom
            fill.color = Color.parseColor("#F5F3FF")
            canvas.drawCircle(cx, 12f, 16f, fill)
            canvas.drawCircle(cx, 12f, 16f, stroke)
        }

        AccessoryType.HEADBAND -> {
            // Dramatic red comic headband with fluttering ribbon tails
            fill.color = Color.parseColor("#EF4444")
            val band = Path().apply {
                moveTo(cx - 72f, 68f)
                quadTo(cx, 56f, cx + 72f, 68f)
                lineTo(cx + 72f, 88f)
                quadTo(cx, 76f, cx - 72f, 88f)
                close()
            }
            canvas.drawPath(band, fill)
            canvas.drawPath(band, stroke)

            // Knot + trailing tails on the left/back side
            val tx = cx - 72f
            val tail1 = Path().apply {
                moveTo(tx, 74f)
                quadTo(tx - 32f, 66f, tx - 56f, 88f)
                lineTo(tx - 44f, 98f)
                quadTo(tx - 24f, 80f, tx + 2f, 84f)
                close()
            }
            val tail2 = Path().apply {
                moveTo(tx, 80f)
                quadTo(tx - 28f, 92f, tx - 46f, 118f)
                lineTo(tx - 31f, 122f)
                quadTo(tx - 16f, 100f, tx + 2f, 86f)
                close()
            }
            canvas.drawPath(tail1, fill)
            canvas.drawPath(tail1, stroke)
            canvas.drawPath(tail2, fill)
            canvas.drawPath(tail2, stroke)
            canvas.drawCircle(tx, 78f, 10f, fill)
            canvas.drawCircle(tx, 78f, 10f, stroke)
        }

        AccessoryType.CROWN -> {
            // Bright golden sultan/king crown with gems
            fill.color = Color.parseColor("#FACC15")
            val crown = Path().apply {
                moveTo(cx - 58f, 70f)
                lineTo(cx - 66f, 22f)
                lineTo(cx - 28f, 44f)
                lineTo(cx, 8f)
                lineTo(cx + 28f, 44f)
                lineTo(cx + 66f, 22f)
                lineTo(cx + 58f, 70f)
                quadTo(cx, 78f, cx - 58f, 70f)
                close()
            }
            canvas.drawPath(crown, fill)
            canvas.drawPath(crown, stroke)

            // Crown base stripe
            fill.color = Color.parseColor("#EAB308")
            canvas.drawRect(cx - 56f, 58f, cx + 56f, 69f, fill)

            // Gems
            fill.color = Color.parseColor("#EF4444")
            canvas.drawCircle(cx, 52f, 8f, fill)
            canvas.drawCircle(cx, 52f, 8f, stroke)
            fill.color = Color.parseColor("#38BDF8")
            canvas.drawCircle(cx - 32f, 55f, 5.5f, fill)
            canvas.drawCircle(cx + 32f, 55f, 5.5f, fill)

            // Tip pearls
            fill.color = Color.parseColor("#FEF08A")
            canvas.drawCircle(cx - 66f, 20f, 5.5f, fill)
            canvas.drawCircle(cx, 6f, 6.5f, fill)
            canvas.drawCircle(cx + 66f, 20f, 5.5f, fill)
        }

        AccessoryType.HELMET -> {
            // Iconic green Indonesian ojol-style comic helmet with glossy visor
            fill.color = Color.parseColor("#16A34A")
            val shell = Path().apply {
                moveTo(cx - 78f, 92f)
                cubicTo(cx - 82f, 4f, cx + 82f, 4f, cx + 78f, 92f)
                quadTo(cx, 102f, cx - 78f, 92f)
                close()
            }
            canvas.drawPath(shell, fill)
            canvas.drawPath(shell, stroke)

            // White racing stripe
            fill.color = Color.WHITE
            val stripe = Path().apply {
                moveTo(cx - 12f, 26f)
                lineTo(cx + 12f, 26f)
                lineTo(cx + 16f, 66f)
                lineTo(cx - 16f, 66f)
                close()
            }
            canvas.drawPath(stripe, fill)

            // Glossy dark visor facing slightly right in 3/4
            val vL = if (mode34) cx - 42f else cx - 64f
            val vR = if (mode34) cx + 82f else cx + 64f
            val visor = RectF(vL, 62f, vR, 94f)
            fill.color = Color.parseColor("#1E293B")
            canvas.drawRoundRect(visor, 14f, 14f, fill)
            canvas.drawRoundRect(visor, 14f, 14f, stroke)

            // Diagonal visor shine
            val shine = pc.resetStrokeAlt(Color.argb(170, 224, 242, 254), 5f, Paint.Cap.ROUND)
            canvas.drawLine(vL + 18f, 70f, vL + 36f, 86f, shine)
            canvas.drawLine(vL + 32f, 69f, vL + 44f, 80f, shine)
        }

        AccessoryType.BUCKET_HAT -> {
            // Relaxed street bucket hat
            fill.color = Color.parseColor("#0EA5E9")
            val top = Path().apply {
                moveTo(cx - 56f, 64f)
                lineTo(cx - 46f, 24f)
                quadTo(cx, 14f, cx + 46f, 24f)
                lineTo(cx + 56f, 64f)
                close()
            }
            canvas.drawPath(top, fill)
            canvas.drawPath(top, stroke)

            // Hat band
            fill.color = Color.parseColor("#0369A1")
            canvas.drawRect(cx - 53f, 52f, cx + 53f, 64f, fill)

            // Sloped wide brim
            fill.color = Color.parseColor("#38BDF8")
            val brim = Path().apply {
                moveTo(cx - 56f, 60f)
                lineTo(cx - 94f, 86f)
                quadTo(cx, 98f, cx + 94f, 86f)
                lineTo(cx + 56f, 60f)
                quadTo(cx, 70f, cx - 56f, 60f)
                close()
            }
            canvas.drawPath(brim, fill)
            canvas.drawPath(brim, stroke)
        }

        AccessoryType.COWBOY -> {
            // Classic brown cowboy hat with pinched crown and curved brim
            fill.color = Color.parseColor("#92400E")
            val brim = Path().apply {
                moveTo(cx - 106f, 64f)
                quadTo(cx - 60f, 92f, cx, 84f)
                quadTo(cx + 60f, 92f, cx + 106f, 64f)
                quadTo(cx + 68f, 68f, cx, 70f)
                quadTo(cx - 68f, 68f, cx - 106f, 64f)
                close()
            }
            val crown = Path().apply {
                moveTo(cx - 56f, 70f)
                lineTo(cx - 44f, 16f)
                quadTo(cx - 18f, 4f, cx, 22f)
                quadTo(cx + 18f, 4f, cx + 44f, 16f)
                lineTo(cx + 56f, 70f)
                close()
            }
            canvas.drawPath(crown, fill)
            canvas.drawPath(crown, stroke)

            // Leather strap band
            fill.color = Color.parseColor("#451A03")
            canvas.drawRect(cx - 54f, 56f, cx + 54f, 69f, fill)
            // Gold buckle
            fill.color = Color.parseColor("#FACC15")
            canvas.drawRoundRect(RectF(cx - 10f, 55f, cx + 10f, 70f), 3f, 3f, fill)

            fill.color = Color.parseColor("#B45309")
            canvas.drawPath(brim, fill)
            canvas.drawPath(brim, stroke)
        }

        AccessoryType.HEADPHONES -> {
            // Sleek gaming/podcast headphones arcing over the head
            val arch = pc.resetStrokeAlt(Color.parseColor("#1E293B"), 14f, Paint.Cap.ROUND, Paint.Join.ROUND, boilEffect)
            val archOuter = pc.resetStroke(lineColor, 20f, Paint.Cap.ROUND, Paint.Join.ROUND, boilEffect)
            val bandPath = Path().apply {
                moveTo(cx - 76f, 118f)
                cubicTo(cx - 82f, 2f, cx + 82f, 2f, cx + 76f, 118f)
            }
            canvas.drawPath(bandPath, archOuter)
            canvas.drawPath(bandPath, arch)

            // Accent top cushion
            val padPath = Path().apply {
                moveTo(cx - 32f, 24f)
                quadTo(cx, 16f, cx + 32f, 24f)
            }
            canvas.drawPath(padPath, pc.resetStrokeAlt(Color.parseColor("#38BDF8"), 7f, Paint.Cap.ROUND))

            // Earcups
            val earL = RectF(cx - 94f, 96f, cx - 64f, 146f)
            val earR = RectF(cx + 64f, 96f, cx + 94f, 146f)
            fill.color = Color.parseColor("#1E293B")
            canvas.drawRoundRect(earL, 14f, 14f, fill)
            canvas.drawRoundRect(earL, 14f, 14f, stroke)
            if (!mode34) {
                canvas.drawRoundRect(earR, 14f, 14f, fill)
                canvas.drawRoundRect(earR, 14f, 14f, stroke)
            }
            fill.color = Color.parseColor("#38BDF8")
            canvas.drawRoundRect(RectF(cx - 86f, 108f, cx - 76f, 134f), 6f, 6f, fill)
            if (!mode34) {
                canvas.drawRoundRect(RectF(cx + 76f, 108f, cx + 86f, 134f), 6f, 6f, fill)
            }
        }

        AccessoryType.SUNGLASSES -> {
            // Cool dark shades with crisp white diagonal glint!
            val lx = if (mode34) 335f else 272f
            val rx = if (mode34) 376f else 330f
            val ly = 124f
            val lw = if (mode34) 26f else 28f
            val rw = if (mode34) 19f else 28f
            fill.color = Color.parseColor("#111827")
            val frame = pc.resetStrokeAlt(lineColor, 5f, Paint.Cap.ROUND, Paint.Join.ROUND, boilEffect)
            val leftLens = Path().apply {
                moveTo(lx - lw, ly - 16f)
                lineTo(lx + lw, ly - 16f)
                lineTo(lx + lw - 4f, ly + 18f)
                quadTo(lx, ly + 24f, lx - lw + 4f, ly + 18f)
                close()
            }
            val rightLens = Path().apply {
                moveTo(rx - rw, ly - 16f)
                lineTo(rx + rw, ly - 16f)
                lineTo(rx + rw - 3f, ly + 18f)
                quadTo(rx, ly + 24f, rx - rw + 3f, ly + 18f)
                close()
            }
            canvas.drawPath(leftLens, fill)
            canvas.drawPath(leftLens, frame)
            canvas.drawPath(rightLens, fill)
            canvas.drawPath(rightLens, frame)
            canvas.drawLine(lx + lw, ly - 8f, rx - rw, ly - 8f, frame)

            // Diagonal reflection glint
            val glint = pc.resetStrokeAlt(Color.argb(190, 255, 255, 255), 4.5f, Paint.Cap.ROUND)
            canvas.drawLine(lx - lw * 0.45f, ly - 9f, lx - lw * 0.05f, ly + 11f, glint)
            canvas.drawLine(rx - rw * 0.35f, ly - 9f, rx + rw * 0.05f, ly + 10f, glint)
        }

        AccessoryType.EYEPATCH -> {
            // Pirate / dramatic chuuni eyepatch over left eye
            val ex = if (mode34) 334f else 272f
            val ey = 124f
            val strap = pc.resetStrokeAlt(lineColor, 5.5f, Paint.Cap.ROUND, Paint.Join.ROUND, boilEffect)
            canvas.drawLine(cx - 72f, 92f, ex, ey - 4f, strap)
            canvas.drawLine(ex, ey - 4f, cx + 68f, 84f, strap)
            fill.color = Color.parseColor("#18181B")
            val patch = Path().apply {
                moveTo(ex - 25f, ey - 16f)
                lineTo(ex + 25f, ey - 16f)
                cubicTo(ex + 26f, ey + 26f, ex - 26f, ey + 26f, ex - 25f, ey - 16f)
                close()
            }
            canvas.drawPath(patch, fill)
            canvas.drawPath(patch, stroke)
        }

        AccessoryType.MASK -> {
            // Bright blue surgical/street mask over lower face
            val mx = if (mode34) 356f else 300f
            val strap = pc.resetStrokeAlt(Color.WHITE, 4.5f, Paint.Cap.ROUND)
            canvas.drawLine(mx - 44f, 152f, cx - 72f, 134f, strap)
            if (!mode34) {
                canvas.drawLine(mx + 44f, 152f, cx + 72f, 134f, strap)
            }
            fill.color = Color.parseColor("#7DD3FC")
            val mask = Path().apply {
                moveTo(mx - 46f, 148f)
                quadTo(mx, 140f, mx + 46f, 148f)
                lineTo(mx + 40f, 192f)
                quadTo(mx, 206f, mx - 40f, 192f)
                close()
            }
            canvas.drawPath(mask, fill)
            canvas.drawPath(mask, stroke)
            val fold = pc.resetStrokeAlt(Color.parseColor("#0284C7"), 2.8f, Paint.Cap.ROUND)
            canvas.drawLine(mx - 36f, 164f, mx + 36f, 164f, fold)
            canvas.drawLine(mx - 34f, 178f, mx + 34f, 178f, fold)
        }

        AccessoryType.BLUSH -> {
            // Cute comic rosy cheeks with tiny anime hash lines
            val lx = if (mode34) 318f else 252f
            val rx = if (mode34) 388f else 348f
            val by = 152f
            fill.color = Color.argb(175, 255, 107, 138)
            canvas.drawOval(RectF(lx - 20f, by - 9f, lx + 20f, by + 9f), fill)
            canvas.drawOval(RectF(rx - (if (mode34) 13f else 20f), by - 9f, rx + (if (mode34) 13f else 20f), by + 9f), fill)
            val hash = pc.resetStrokeAlt(Color.argb(200, 225, 29, 72), 3f, Paint.Cap.ROUND)
            canvas.drawLine(lx - 8f, by + 4f, lx - 3f, by - 4f, hash)
            canvas.drawLine(lx + 2f, by + 4f, lx + 7f, by - 4f, hash)
            if (!mode34) {
                canvas.drawLine(rx - 8f, by + 4f, rx - 3f, by - 4f, hash)
                canvas.drawLine(rx + 2f, by + 4f, rx + 7f, by - 4f, hash)
            }
        }

        AccessoryType.BANDAGE -> {
            // Comedy cheek plaster / bandage strip
            val bx = if (mode34) 312f else 254f
            val by = 150f
            canvas.save()
            canvas.translate(bx, by)
            canvas.rotate(-18f)
            fill.color = Color.parseColor("#FDE68A")
            val rect = RectF(-22f, -9f, 22f, 9f)
            canvas.drawRoundRect(rect, 8f, 8f, fill)
            canvas.drawRoundRect(rect, 8f, 8f, stroke)
            fill.color = Color.parseColor("#FEF3C7")
            canvas.drawRect(-7f, -6f, 7f, 6f, fill)
            canvas.restore()
        }

        else -> Unit
    }
}

internal fun drawExtraHandProp(
    canvas: Canvas,
    prop: HandPropType,
    lineColor: Int,
    boilEffect: DiscretePathEffect?,
) {
    val pc = rendererPaints()
    val fill = pc.resetFill(Color.WHITE, boilEffect)
    val stroke = pc.resetStroke(lineColor, 4.5f, Paint.Cap.ROUND, Paint.Join.ROUND, boilEffect)

    when (prop) {
        HandPropType.MONEY -> {
            // Fat stack of green rupiah bills with band
            canvas.rotate(-12f)
            fill.color = Color.parseColor("#22C55E")
            val r = RectF(-34f, -34f, 34f, 4f)
            canvas.drawRoundRect(r, 5f, 5f, fill)
            canvas.drawRoundRect(r, 5f, 5f, stroke)
            fill.color = Color.parseColor("#16A34A")
            canvas.drawRoundRect(RectF(-28f, -28f, 28f, -2f), 3f, 3f, fill)
            // Center paper band
            fill.color = Color.parseColor("#FEF08A")
            canvas.drawRect(-10f, -34f, 10f, 4f, fill)
            canvas.drawRect(-10f, -34f, 10f, 4f, stroke)
            val txt = pc.text.apply {
                color = Color.parseColor("#14532D")
                style = Paint.Style.FILL
                textSize = 14f
                typeface = RendererPalette.BOLD_TYPEFACE
                textAlign = Paint.Align.CENTER
                pathEffect = null
            }
            canvas.drawText("Rp", 0f, -10f, txt)
        }

        HandPropType.FAN -> {
            // Pleated comedy folding fan
            fill.color = Color.parseColor("#FCA5A5")
            val fan = Path().apply {
                moveTo(0f, 4f)
                lineTo(-42f, -36f)
                quadTo(0f, -68f, 42f, -36f)
                close()
            }
            canvas.drawPath(fan, fill)
            canvas.drawPath(fan, stroke)
            val rib = pc.resetStrokeAlt(Color.parseColor("#991B1B"), 2.8f, Paint.Cap.ROUND)
            for (rx in listOf(-24f, -12f, 0f, 12f, 24f)) {
                canvas.drawLine(0f, 2f, rx, -44f + kotlin.math.abs(rx) * 0.25f, rib)
            }
            fill.color = Color.parseColor("#FDE68A")
            canvas.drawCircle(0f, 2f, 6f, fill)
            canvas.drawCircle(0f, 2f, 6f, stroke)
        }

        HandPropType.PAN -> {
            // Classic slapstick cast-iron frying pan!
            canvas.rotate(-16f)
            fill.color = Color.parseColor("#334155")
            canvas.drawRoundRect(RectF(-7f, -40f, 7f, 8f), 4f, 4f, fill)
            canvas.drawRoundRect(RectF(-7f, -40f, 7f, 8f), 4f, 4f, stroke)
            fill.color = Color.parseColor("#1E293B")
            canvas.drawCircle(0f, -62f, 30f, fill)
            canvas.drawCircle(0f, -62f, 30f, stroke)
            fill.color = Color.parseColor("#475569")
            canvas.drawCircle(0f, -62f, 20f, fill)
            val shine = pc.resetStrokeAlt(Color.argb(140, 255, 255, 255), 3.5f, Paint.Cap.ROUND)
            canvas.drawArc(RectF(-16f, -78f, 16f, -46f), 205f, 65f, false, shine)
        }

        HandPropType.SANDAL -> {
            // Legendary Indonesian flip-flop sandal prop!
            canvas.rotate(-18f)
            fill.color = Color.WHITE
            val sole = Path().apply {
                moveTo(-16f, 6f)
                cubicTo(-22f, -24f, -20f, -64f, 0f, -66f)
                cubicTo(20f, -64f, 22f, -24f, 16f, 6f)
                quadTo(0f, 14f, -16f, 6f)
                close()
            }
            canvas.drawPath(sole, fill)
            canvas.drawPath(sole, stroke)
            // Classic blue rubber sole trim + Y strap
            fill.color = Color.parseColor("#0284C7")
            val inner = Path().apply {
                moveTo(-12f, 2f)
                cubicTo(-16f, -22f, -14f, -54f, 0f, -56f)
                cubicTo(14f, -54f, 16f, -22f, 12f, 2f)
                quadTo(0f, 8f, -12f, 2f)
                close()
            }
            canvas.drawPath(inner, fill)
            val strap = pc.resetStrokeAlt(Color.parseColor("#38BDF8"), 7f, Paint.Cap.ROUND, Paint.Join.ROUND)
            canvas.drawLine(-13f, -16f, 0f, -44f, strap)
            canvas.drawLine(13f, -16f, 0f, -44f, strap)
            canvas.drawCircle(0f, -44f, 5f, fill)
        }

        HandPropType.HEART_BALLOON -> {
            // Glossy floating heart balloon on curved string
            val stringPath = Path().apply {
                moveTo(0f, 6f)
                quadTo(-10f, -20f, 0f, -46f)
            }
            canvas.drawPath(stringPath, stroke)
            fill.color = Color.parseColor("#FF5C72")
            val heart = Path().apply {
                moveTo(0f, -44f)
                cubicTo(-34f, -64f, -34f, -100f, 0f, -80f)
                cubicTo(34f, -100f, 34f, -64f, 0f, -44f)
                close()
            }
            canvas.drawPath(heart, fill)
            canvas.drawPath(heart, stroke)
            fill.color = Color.parseColor("#FFD1D9")
            canvas.drawCircle(-11f, -77f, 5.5f, fill)
        }

        HandPropType.LOLLIPOP -> {
            // Giant colorful swirl lollipop
            canvas.rotate(10f)
            fill.color = Color.WHITE
            canvas.drawRoundRect(RectF(-4f, -44f, 4f, 8f), 3f, 3f, fill)
            canvas.drawRoundRect(RectF(-4f, -44f, 4f, 8f), 3f, 3f, stroke)
            fill.color = Color.parseColor("#FF79B9")
            canvas.drawCircle(0f, -62f, 24f, fill)
            canvas.drawCircle(0f, -62f, 24f, stroke)
            val swirl = pc.resetStrokeAlt(Color.WHITE, 4.2f, Paint.Cap.ROUND)
            canvas.drawArc(RectF(-16f, -78f, 16f, -46f), 0f, 250f, false, swirl)
            canvas.drawArc(RectF(-8f, -70f, 8f, -54f), 90f, 210f, false, swirl)
        }

        HandPropType.BOOK -> {
            // Chunky comic notebook
            canvas.rotate(-10f)
            fill.color = Color.parseColor("#F59E0B")
            val cover = RectF(-24f, -56f, 24f, 6f)
            canvas.drawRoundRect(cover, 5f, 5f, fill)
            canvas.drawRoundRect(cover, 5f, 5f, stroke)
            fill.color = Color.parseColor("#FEF3C7")
            canvas.drawRect(-14f, -44f, 16f, -26f, fill)
            fill.color = Color.parseColor("#B45309")
            canvas.drawRect(-24f, -56f, -15f, 6f, fill)
            val ln = pc.resetStrokeAlt(Color.parseColor("#78350F"), 2.8f, Paint.Cap.ROUND)
            canvas.drawLine(-9f, -38f, 11f, -38f, ln)
            canvas.drawLine(-9f, -32f, 7f, -32f, ln)
        }

        else -> Unit
    }
}

internal fun extraAccessoryPreviewSpec(accessory: AccessoryType): Triple<Float, Float, Float>? = when (accessory) {
    AccessoryType.BEANIE -> Triple(300f, 44f, 0.56f)
    AccessoryType.HEADBAND -> Triple(282f, 84f, 0.52f)
    AccessoryType.CROWN -> Triple(300f, 42f, 0.56f)
    AccessoryType.HELMET -> Triple(300f, 54f, 0.52f)
    AccessoryType.BUCKET_HAT -> Triple(300f, 56f, 0.46f)
    AccessoryType.COWBOY -> Triple(300f, 50f, 0.43f)
    AccessoryType.HEADPHONES -> Triple(300f, 78f, 0.44f)
    AccessoryType.SUNGLASSES -> Triple(301f, 124f, 0.70f)
    AccessoryType.EYEPATCH -> Triple(292f, 114f, 0.56f)
    AccessoryType.MASK -> Triple(300f, 166f, 0.64f)
    AccessoryType.BLUSH -> Triple(300f, 152f, 0.64f)
    AccessoryType.BANDAGE -> Triple(254f, 150f, 1.15f)
    else -> null
}

internal fun extraHandPropPreviewSpec(prop: HandPropType): Triple<Float, Float, Float>? = when (prop) {
    HandPropType.MONEY -> Triple(2f, 14f, 0.88f)
    HandPropType.FAN -> Triple(0f, 22f, 0.76f)
    HandPropType.PAN -> Triple(-6f, 28f, 0.74f)
    HandPropType.SANDAL -> Triple(-4f, 26f, 0.88f)
    HandPropType.HEART_BALLOON -> Triple(0f, 38f, 0.68f)
    HandPropType.LOLLIPOP -> Triple(6f, 32f, 0.74f)
    HandPropType.BOOK -> Triple(2f, 24f, 0.90f)
    else -> null
}
