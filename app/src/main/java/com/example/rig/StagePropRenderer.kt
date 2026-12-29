package com.example.rig

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.LruCache
import com.example.model.SceneState
import com.example.model.StagePropItem
import com.example.model.StagePropType
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders comic-outlined vector stage props and cached custom gallery prop images.
 * Shared identically by StageViewport preview, PropsTab mini previews, and VideoExporter.
 */
object StagePropRenderer {
    private val INK = Color.parseColor("#1A1A1A")
    private val rect = RectF()
    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val bitmapCache = object : LruCache<String, Bitmap>(24) {}

    fun getPropBaseSize(stageW: Float, stageH: Float): Float = min(stageW, stageH) * 0.28f

    fun getPropHandleInStage(
        stageW: Float,
        stageH: Float,
        prop: StagePropItem,
        scene: SceneState,
    ): com.example.model.Vec2 {
        val half = getPropBaseSize(stageW, stageH) * prop.scale * 0.56f
        val rad = Math.toRadians(prop.rotation.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val localX = half
        val localY = half
        val worldX = prop.posX * stageW + localX * cosA - localY * sinA
        val worldY = prop.posY * stageH + localX * sinA + localY * cosA
        return CharacterCanvasRenderer.worldToStagePoint(worldX, worldY, stageW, stageH, scene)
    }

    fun renderPropsPass(
        canvas: Canvas,
        stageW: Float,
        stageH: Float,
        props: List<StagePropItem>,
        behindCharacters: Boolean,
        selectedPropId: String?,
        isExport: Boolean,
        safeZoom: Float,
    ) {
        val baseSize = getPropBaseSize(stageW, stageH)
        for (prop in props) {
            if (prop.behindCharacters != behindCharacters) continue
            val px = prop.posX * stageW
            val py = prop.posY * stageH
            val drawSize = baseSize * prop.scale
            val alphaInt = (prop.opacity.coerceIn(0.1f, 1f) * 255f).toInt()

            canvas.save()
            canvas.translate(px, py)
            canvas.rotate(prop.rotation)
            val flipScaleX = if (prop.flipX) -1f else 1f
            canvas.scale(flipScaleX, 1f)

            val layer = if (alphaInt < 255) {
                val half = drawSize * 0.72f
                canvas.saveLayerAlpha(-half, -half, half, half, alphaInt)
            } else {
                -1
            }

            if (prop.type == StagePropType.CUSTOM_IMAGE) {
                drawCustomPropImage(canvas, prop.customImagePath, drawSize)
            } else {
                drawVectorProp(canvas, prop.type, drawSize)
            }

            if (layer != -1) canvas.restoreToCount(layer)
            canvas.restore()

            // Selection border + corner scale/rotate handle (unflipped so handle aligns with hit test!)
            if (!isExport && prop.id == selectedPropId) {
                canvas.save()
                canvas.translate(px, py)
                canvas.rotate(prop.rotation)
                val half = drawSize * 0.56f
                strokePaint.color = RendererPalette.YELLOW
                strokePaint.strokeWidth = (2.4f / safeZoom).coerceAtLeast(1.2f)
                strokePaint.pathEffect = DashPathEffect(floatArrayOf(10f / safeZoom, 6f / safeZoom), 0f)
                canvas.drawRoundRect(-half, -half, half, half, half * 0.14f, half * 0.14f, strokePaint)
                strokePaint.pathEffect = null

                val hRad = (9f / safeZoom).coerceAtLeast(5f)
                paint.style = Paint.Style.FILL
                paint.color = RendererPalette.YELLOW
                canvas.drawCircle(half, half, hRad, paint)
                strokePaint.color = INK
                strokePaint.strokeWidth = (2.0f / safeZoom).coerceAtLeast(1.1f)
                canvas.drawCircle(half, half, hRad, strokePaint)
                canvas.restore()
            }
        }
    }

    fun drawPropMiniPreview(
        canvas: Canvas,
        w: Float,
        h: Float,
        type: StagePropType,
        customPath: String? = null,
    ) {
        val size = min(w, h) * 0.86f
        canvas.save()
        canvas.translate(w * 0.5f, h * 0.52f)
        if (type == StagePropType.CUSTOM_IMAGE) {
            drawCustomPropImage(canvas, customPath, size)
        } else {
            drawVectorProp(canvas, type, size)
        }
        canvas.restore()
    }

    private fun loadBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        bitmapCache.get(path)?.let { if (!it.isRecycled) return it }
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        var sample = 1
        while (opts.outWidth / sample > 768 || opts.outHeight / sample > 768) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = runCatching { BitmapFactory.decodeFile(path, decodeOpts) }.getOrNull() ?: return null
        bitmapCache.put(path, bmp)
        return bmp
    }

    private fun drawCustomPropImage(canvas: Canvas, imagePath: String?, size: Float) {
        val bmp = loadBitmap(imagePath)
        if (bmp == null) {
            val h = size * 0.36f
            rect.set(-h, -h, h, h)
            fillAndStrokeRound(canvas, rect, size * 0.08f, Color.parseColor("#3A3F4B"), size * 0.03f)
            return
        }
        val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
        val drawW: Float
        val drawH: Float
        if (aspect >= 1f) {
            drawW = size * 0.96f
            drawH = drawW / aspect
        } else {
            drawH = size * 0.96f
            drawW = drawH * aspect
        }
        rect.set(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f)
        paint.reset()
        paint.isFilterBitmap = true
        paint.isAntiAlias = true
        canvas.drawBitmap(bmp, null, rect, paint)
    }

    private fun fillRound(canvas: Canvas, r: RectF, rad: Float, color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawRoundRect(r, rad, rad, paint)
    }

    private fun fillAndStrokeRound(canvas: Canvas, r: RectF, rad: Float, fillColor: Int, sw: Float) {
        fillRound(canvas, r, rad, fillColor)
        strokePaint.color = INK
        strokePaint.strokeWidth = sw
        canvas.drawRoundRect(r, rad, rad, strokePaint)
    }

    private fun fillAndStrokeCircle(canvas: Canvas, cx: Float, cy: Float, rad: Float, fillColor: Int, sw: Float) {
        paint.style = Paint.Style.FILL
        paint.color = fillColor
        canvas.drawCircle(cx, cy, rad, paint)
        strokePaint.color = INK
        strokePaint.strokeWidth = sw
        canvas.drawCircle(cx, cy, rad, strokePaint)
    }

    private fun fillAndStrokePath(canvas: Canvas, p: Path, fillColor: Int, sw: Float) {
        paint.style = Paint.Style.FILL
        paint.color = fillColor
        canvas.drawPath(p, paint)
        strokePaint.color = INK
        strokePaint.strokeWidth = sw
        canvas.drawPath(p, strokePaint)
    }

    private fun drawVectorProp(canvas: Canvas, type: StagePropType, s: Float) {
        val u = s / 100f
        val sw = (2.6f * u).coerceAtLeast(1.4f)

        when (type) {
            StagePropType.TABLE -> {
                // Legs
                rect.set(-38 * u, -2 * u, -28 * u, 38 * u)
                fillAndStrokeRound(canvas, rect, 2 * u, Color.parseColor("#6D4C41"), sw)
                rect.set(28 * u, -2 * u, 38 * u, 38 * u)
                fillAndStrokeRound(canvas, rect, 2 * u, Color.parseColor("#6D4C41"), sw)
                // Cross beam
                rect.set(-30 * u, 16 * u, 30 * u, 24 * u)
                fillAndStrokeRound(canvas, rect, 2 * u, Color.parseColor("#5D4037"), sw)
                // Apron
                rect.set(-38 * u, -10 * u, 38 * u, 2 * u)
                fillAndStrokeRound(canvas, rect, 2 * u, Color.parseColor("#8D6E63"), sw)
                // Tabletop
                rect.set(-46 * u, -22 * u, 46 * u, -6 * u)
                fillAndStrokeRound(canvas, rect, 4 * u, Color.parseColor("#B88456"), sw)
                // Shine strip
                rect.set(-40 * u, -19 * u, 32 * u, -15 * u)
                fillRound(canvas, rect, 2 * u, Color.parseColor("#D9A875"))
            }

            StagePropType.CHAIR -> {
                // Backrest
                rect.set(-24 * u, -42 * u, -15 * u, 10 * u)
                fillAndStrokeRound(canvas, rect, 2.5f * u, Color.parseColor("#795548"), sw)
                rect.set(15 * u, -42 * u, 24 * u, 10 * u)
                fillAndStrokeRound(canvas, rect, 2.5f * u, Color.parseColor("#795548"), sw)
                rect.set(-23 * u, -38 * u, 23 * u, -24 * u)
                fillAndStrokeRound(canvas, rect, 3 * u, Color.parseColor("#A17049"), sw)
                rect.set(-23 * u, -18 * u, 23 * u, -8 * u)
                fillAndStrokeRound(canvas, rect, 2.5f * u, Color.parseColor("#A17049"), sw)
                // Legs
                rect.set(-24 * u, 12 * u, -15 * u, 42 * u)
                fillAndStrokeRound(canvas, rect, 2 * u, Color.parseColor("#5D4037"), sw)
                rect.set(15 * u, 12 * u, 24 * u, 42 * u)
                fillAndStrokeRound(canvas, rect, 2 * u, Color.parseColor("#5D4037"), sw)
                // Seat
                rect.set(-28 * u, 4 * u, 28 * u, 16 * u)
                fillAndStrokeRound(canvas, rect, 4 * u, Color.parseColor("#BC8657"), sw)
            }

            StagePropType.PLASTIC_CHAIR -> {
                // Iconic Indonesian red warung plastic stool (bangku bakso)
                path.reset()
                path.moveTo(-24 * u, -12 * u)
                path.lineTo(-32 * u, 38 * u)
                path.lineTo(-20 * u, 38 * u)
                path.lineTo(-14 * u, 8 * u)
                path.lineTo(14 * u, 8 * u)
                path.lineTo(20 * u, 38 * u)
                path.lineTo(32 * u, 38 * u)
                path.lineTo(24 * u, -12 * u)
                path.close()
                fillAndStrokePath(canvas, path, Color.parseColor("#D63838"), sw)
                rect.set(-30 * u, -18 * u, 30 * u, -2 * u)
                fillAndStrokeRound(canvas, rect, 5 * u, Color.parseColor("#F04E4E"), sw)
                // Center carry hole
                rect.set(-8 * u, -13 * u, 8 * u, -8 * u)
                fillAndStrokeRound(canvas, rect, 2.5f * u, Color.parseColor("#7A1616"), sw * 0.7f)
            }

            StagePropType.BED -> {
                // Headboard
                rect.set(-44 * u, -34 * u, -32 * u, 36 * u)
                fillAndStrokeRound(canvas, rect, 4 * u, Color.parseColor("#6D4C41"), sw)
                // Footboard
                rect.set(34 * u, -4 * u, 44 * u, 36 * u)
                fillAndStrokeRound(canvas, rect, 4 * u, Color.parseColor("#6D4C41"), sw)
                // Mattress frame
                rect.set(-34 * u, 6 * u, 36 * u, 28 * u)
                fillAndStrokeRound(canvas, rect, 3 * u, Color.parseColor("#8D6E63"), sw)
                // Mattress sheet
                rect.set(-32 * u, -8 * u, 34 * u, 14 * u)
                fillAndStrokeRound(canvas, rect, 5 * u, Color.parseColor("#F4F4F0"), sw)
                // Pillow
                rect.set(-29 * u, -18 * u, -6 * u, -4 * u)
                fillAndStrokeRound(canvas, rect, 6 * u, Color.parseColor("#FFF8DC"), sw)
                // Blanket
                rect.set(-6 * u, -10 * u, 34 * u, 18 * u)
                fillAndStrokeRound(canvas, rect, 6 * u, Color.parseColor("#4DA6FF"), sw)
                rect.set(-4 * u, -10 * u, 8 * u, 18 * u)
                fillRound(canvas, rect, 3 * u, Color.parseColor("#80C4FF"))
            }

            StagePropType.DOOR -> {
                // Frame
                rect.set(-28 * u, -44 * u, 28 * u, 44 * u)
                fillAndStrokeRound(canvas, rect, 3 * u, Color.parseColor("#5D4037"), sw)
                // Panel
                rect.set(-22 * u, -38 * u, 22 * u, 42 * u)
                fillAndStrokeRound(canvas, rect, 2 * u, Color.parseColor("#B57B4C"), sw)
                // Recessed boxes
                rect.set(-15 * u, -30 * u, 15 * u, -2 * u)
                fillAndStrokeRound(canvas, rect, 2 * u, Color.parseColor("#9C663C"), sw * 0.75f)
                rect.set(-15 * u, 6 * u, 15 * u, 34 * u)
                fillAndStrokeRound(canvas, rect, 2 * u, Color.parseColor("#9C663C"), sw * 0.75f)
                // Knob
                fillAndStrokeCircle(canvas, 14 * u, 2 * u, 4.2f * u, Color.parseColor("#FFD54F"), sw * 0.8f)
            }

            StagePropType.TV -> {
                // Antenna
                strokePaint.color = INK
                strokePaint.strokeWidth = sw
                canvas.drawLine(-6 * u, -26 * u, -22 * u, -44 * u, strokePaint)
                canvas.drawLine(6 * u, -26 * u, 22 * u, -44 * u, strokePaint)
                fillAndStrokeCircle(canvas, -22 * u, -44 * u, 3 * u, Color.parseColor("#FFD54F"), sw * 0.6f)
                fillAndStrokeCircle(canvas, 22 * u, -44 * u, 3 * u, Color.parseColor("#FFD54F"), sw * 0.6f)
                // Feet
                rect.set(-30 * u, 26 * u, -18 * u, 36 * u)
                fillAndStrokeRound(canvas, rect, 2 * u, Color.parseColor("#3E2723"), sw)
                rect.set(18 * u, 26 * u, 30 * u, 36 * u)
                fillAndStrokeRound(canvas, rect, 2 * u, Color.parseColor("#3E2723"), sw)
                // Box cabinet
                rect.set(-38 * u, -26 * u, 38 * u, 28 * u)
                fillAndStrokeRound(canvas, rect, 8 * u, Color.parseColor("#6D4C41"), sw)
                // CRT screen
                rect.set(-30 * u, -18 * u, 16 * u, 20 * u)
                fillAndStrokeRound(canvas, rect, 8 * u, Color.parseColor("#6BCBFF"), sw)
                // Reflection
                path.reset()
                path.moveTo(-22 * u, -10 * u)
                path.lineTo(-8 * u, -10 * u)
                path.lineTo(-18 * u, 12 * u)
                path.lineTo(-24 * u, 12 * u)
                path.close()
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(120, 255, 255, 255)
                canvas.drawPath(path, paint)
                // Dials
                fillAndStrokeCircle(canvas, 26 * u, -8 * u, 5 * u, Color.parseColor("#D7CCC8"), sw * 0.7f)
                fillAndStrokeCircle(canvas, 26 * u, 6 * u, 5 * u, Color.parseColor("#D7CCC8"), sw * 0.7f)
            }

            StagePropType.BAKSO_BOWL -> {
                // Steam lines
                strokePaint.color = Color.argb(190, 255, 255, 255)
                strokePaint.strokeWidth = 3 * u
                for (dx in listOf(-14f, 0f, 14f)) {
                    path.reset()
                    path.moveTo(dx * u, -16 * u)
                    path.quadTo((dx - 6) * u, -28 * u, (dx + 3) * u, -40 * u)
                    canvas.drawPath(path, strokePaint)
                }
                // Classic chicken bowl base
                rect.set(-18 * u, 22 * u, 18 * u, 30 * u)
                fillAndStrokeRound(canvas, rect, 3 * u, Color.parseColor("#E0E0E0"), sw)
                // Bowl body
                path.reset()
                path.moveTo(-36 * u, -4 * u)
                path.quadTo(-34 * u, 26 * u, 0f, 26 * u)
                path.quadTo(34 * u, 26 * u, 36 * u, -4 * u)
                path.close()
                fillAndStrokePath(canvas, path, Color.WHITE, sw)
                // Red rooster stripe
                rect.set(-22 * u, 6 * u, 22 * u, 12 * u)
                fillRound(canvas, rect, 3 * u, Color.parseColor("#E53935"))
                // Soup top
                rect.set(-34 * u, -11 * u, 34 * u, 2 * u)
                fillAndStrokeRound(canvas, rect, 8 * u, Color.parseColor("#E8B96A"), sw)
                // Meatballs (bakso)
                fillAndStrokeCircle(canvas, -12 * u, -6 * u, 9 * u, Color.parseColor("#A1887F"), sw * 0.8f)
                fillAndStrokeCircle(canvas, 10 * u, -5 * u, 9 * u, Color.parseColor("#8D6E63"), sw * 0.8f)
                fillAndStrokeCircle(canvas, 0f, -12 * u, 7.5f * u, Color.parseColor("#A1887F"), sw * 0.8f)
                // Green scallions
                fillRound(canvas, RectF(-18 * u, -2 * u, -10 * u, 1 * u), 2 * u, Color.parseColor("#43A047"))
                fillRound(canvas, RectF(12 * u, -14 * u, 20 * u, -10 * u), 2 * u, Color.parseColor("#43A047"))
            }

            StagePropType.COFFEE_CUP -> {
                // Saucer
                rect.set(-34 * u, 20 * u, 34 * u, 32 * u)
                fillAndStrokeRound(canvas, rect, 6 * u, Color.parseColor("#EFEFEF"), sw)
                // Handle
                rect.set(16 * u, -10 * u, 34 * u, 12 * u)
                strokePaint.color = INK
                strokePaint.strokeWidth = 8 * u
                canvas.drawRoundRect(rect, 9 * u, 9 * u, strokePaint)
                strokePaint.color = Color.WHITE
                strokePaint.strokeWidth = 4 * u
                canvas.drawRoundRect(rect, 9 * u, 9 * u, strokePaint)
                // Cup body
                path.reset()
                path.moveTo(-22 * u, -18 * u)
                path.lineTo(22 * u, -18 * u)
                path.lineTo(18 * u, 22 * u)
                path.lineTo(-18 * u, 22 * u)
                path.close()
                fillAndStrokePath(canvas, path, Color.WHITE, sw)
                // Coffee surface
                rect.set(-20 * u, -22 * u, 20 * u, -12 * u)
                fillAndStrokeRound(canvas, rect, 5 * u, Color.parseColor("#4E342E"), sw * 0.9f)
                // Steam
                strokePaint.color = Color.argb(195, 255, 255, 255)
                strokePaint.strokeWidth = 2.8f * u
                for (dx in listOf(-7f, 6f)) {
                    path.reset()
                    path.moveTo(dx * u, -26 * u)
                    path.quadTo((dx - 5) * u, -34 * u, (dx + 4) * u, -42 * u)
                    canvas.drawPath(path, strokePaint)
                }
            }

            StagePropType.GALLON -> {
                // Cap
                rect.set(-9 * u, -42 * u, 9 * u, -30 * u)
                fillAndStrokeRound(canvas, rect, 2 * u, Color.parseColor("#1E88E5"), sw)
                // Neck
                rect.set(-12 * u, -30 * u, 12 * u, -18 * u)
                fillAndStrokeRound(canvas, rect, 3 * u, Color.parseColor("#64B5F6"), sw)
                // Main bottle
                rect.set(-24 * u, -20 * u, 24 * u, 38 * u)
                fillAndStrokeRound(canvas, rect, 10 * u, Color.parseColor("#42A5F5"), sw)
                // Ribs
                strokePaint.color = Color.parseColor("#1976D2")
                strokePaint.strokeWidth = 2.4f * u
                for (ry in listOf(-2f, 12f, 26f)) {
                    canvas.drawLine(-20 * u, ry * u, 20 * u, ry * u, strokePaint)
                }
                // Highlight
                rect.set(-16 * u, -14 * u, -8 * u, 30 * u)
                fillRound(canvas, rect, 4 * u, Color.argb(120, 255, 255, 255))
            }

            StagePropType.BUCKET -> {
                // Handle arc
                rect.set(-26 * u, -36 * u, 26 * u, 4 * u)
                strokePaint.color = INK
                strokePaint.strokeWidth = 3 * u
                canvas.drawArc(rect, 180f, 180f, false, strokePaint)
                // Body
                path.reset()
                path.moveTo(-28 * u, -16 * u)
                path.lineTo(28 * u, -16 * u)
                path.lineTo(20 * u, 34 * u)
                path.lineTo(-20 * u, 34 * u)
                path.close()
                fillAndStrokePath(canvas, path, Color.parseColor("#26A69A"), sw)
                // Rim
                rect.set(-31 * u, -21 * u, 31 * u, -10 * u)
                fillAndStrokeRound(canvas, rect, 5 * u, Color.parseColor("#4DB6AC"), sw)
                // Water peek
                rect.set(-24 * u, -18 * u, 24 * u, -13 * u)
                fillRound(canvas, rect, 3 * u, Color.parseColor("#81D4FA"))
            }

            StagePropType.TRASH_BIN -> {
                // Body
                path.reset()
                path.moveTo(-24 * u, -18 * u)
                path.lineTo(24 * u, -18 * u)
                path.lineTo(20 * u, 38 * u)
                path.lineTo(-20 * u, 38 * u)
                path.close()
                fillAndStrokePath(canvas, path, Color.parseColor("#78909C"), sw)
                // Vertical ribs
                strokePaint.color = Color.parseColor("#455A64")
                strokePaint.strokeWidth = 2.4f * u
                for (rx in listOf(-10f, 0f, 10f)) {
                    canvas.drawLine(rx * u, -10 * u, (rx * 0.85f) * u, 32 * u, strokePaint)
                }
                // Lid handle
                rect.set(-9 * u, -34 * u, 9 * u, -25 * u)
                fillAndStrokeRound(canvas, rect, 3 * u, Color.parseColor("#546E7A"), sw)
                // Lid
                rect.set(-28 * u, -26 * u, 28 * u, -15 * u)
                fillAndStrokeRound(canvas, rect, 5 * u, Color.parseColor("#90A4AE"), sw)
            }

            StagePropType.BOX -> {
                // Back flaps
                rect.set(-32 * u, -28 * u, 32 * u, 30 * u)
                fillAndStrokeRound(canvas, rect, 3 * u, Color.parseColor("#D4A36A"), sw)
                // Side shade
                rect.set(14 * u, -28 * u, 32 * u, 30 * u)
                fillRound(canvas, rect, 2 * u, Color.parseColor("#B8874F"))
                strokePaint.color = INK
                strokePaint.strokeWidth = sw
                canvas.drawLine(14 * u, -28 * u, 14 * u, 30 * u, strokePaint)
                // Tape strip
                rect.set(-14 * u, -28 * u, 0f, 2 * u)
                fillAndStrokeRound(canvas, rect, 1.5f * u, Color.parseColor("#F5E1B8"), sw * 0.7f)
                // Label
                rect.set(-24 * u, 8 * u, 6 * u, 22 * u)
                fillAndStrokeRound(canvas, rect, 2 * u, Color.WHITE, sw * 0.6f)
            }

            StagePropType.SCOOTER -> {
                // Rear & front wheels
                fillAndStrokeCircle(canvas, -28 * u, 22 * u, 14 * u, Color.parseColor("#2B2B2B"), sw)
                fillAndStrokeCircle(canvas, -28 * u, 22 * u, 6 * u, Color.parseColor("#B0BEC5"), sw * 0.7f)
                fillAndStrokeCircle(canvas, 28 * u, 22 * u, 14 * u, Color.parseColor("#2B2B2B"), sw)
                fillAndStrokeCircle(canvas, 28 * u, 22 * u, 6 * u, Color.parseColor("#B0BEC5"), sw * 0.7f)
                // Main body (classic Indonesian red matic)
                path.reset()
                path.moveTo(-40 * u, 12 * u)
                path.lineTo(-34 * u, -6 * u)
                path.lineTo(-4 * u, -6 * u)
                path.lineTo(4 * u, 16 * u)
                path.lineTo(18 * u, -16 * u)
                path.lineTo(30 * u, -16 * u)
                path.lineTo(34 * u, 14 * u)
                path.lineTo(10 * u, 24 * u)
                path.lineTo(-32 * u, 24 * u)
                path.close()
                fillAndStrokePath(canvas, path, Color.parseColor("#E53935"), sw)
                // Seat
                rect.set(-34 * u, -14 * u, -4 * u, -4 * u)
                fillAndStrokeRound(canvas, rect, 5 * u, Color.parseColor("#263238"), sw)
                // Handlebar & mirror
                strokePaint.color = INK
                strokePaint.strokeWidth = 4 * u
                canvas.drawLine(24 * u, -16 * u, 20 * u, -30 * u, strokePaint)
                canvas.drawLine(14 * u, -30 * u, 28 * u, -30 * u, strokePaint)
                // Headlight
                fillAndStrokeCircle(canvas, 30 * u, -24 * u, 5.5f * u, Color.parseColor("#FFEE58"), sw * 0.75f)
            }

            StagePropType.BIKE -> {
                // Wheels
                strokePaint.color = INK
                strokePaint.strokeWidth = 4.5f * u
                canvas.drawCircle(-28 * u, 18 * u, 15 * u, strokePaint)
                canvas.drawCircle(28 * u, 18 * u, 15 * u, strokePaint)
                fillAndStrokeCircle(canvas, -28 * u, 18 * u, 4 * u, Color.parseColor("#CFD8DC"), sw * 0.6f)
                fillAndStrokeCircle(canvas, 28 * u, 18 * u, 4 * u, Color.parseColor("#CFD8DC"), sw * 0.6f)
                // Frame
                strokePaint.color = Color.parseColor("#00ACC1")
                strokePaint.strokeWidth = 5 * u
                canvas.drawLine(-28 * u, 18 * u, -4 * u, 18 * u, strokePaint)
                canvas.drawLine(-28 * u, 18 * u, -12 * u, -8 * u, strokePaint)
                canvas.drawLine(-4 * u, 18 * u, -12 * u, -8 * u, strokePaint)
                canvas.drawLine(-4 * u, 18 * u, 16 * u, -8 * u, strokePaint)
                canvas.drawLine(-12 * u, -8 * u, 16 * u, -8 * u, strokePaint)
                canvas.drawLine(28 * u, 18 * u, 14 * u, -22 * u, strokePaint)
                // Seat & handlebar
                strokePaint.color = INK
                strokePaint.strokeWidth = 4 * u
                canvas.drawLine(-20 * u, -10 * u, -6 * u, -10 * u, strokePaint)
                canvas.drawLine(8 * u, -22 * u, 22 * u, -22 * u, strokePaint)
            }

            StagePropType.TREE -> {
                // Trunk
                rect.set(-9 * u, 4 * u, 9 * u, 42 * u)
                fillAndStrokeRound(canvas, rect, 3 * u, Color.parseColor("#795548"), sw)
                // Fluffy canopy
                fillAndStrokeCircle(canvas, -16 * u, -4 * u, 20 * u, Color.parseColor("#43A047"), sw)
                fillAndStrokeCircle(canvas, 16 * u, -4 * u, 20 * u, Color.parseColor("#388E3C"), sw)
                fillAndStrokeCircle(canvas, 0f, -20 * u, 24 * u, Color.parseColor("#66BB6A"), sw)
                // Remove inner ink clutter with soft highlight puff
                paint.style = Paint.Style.FILL
                paint.color = Color.parseColor("#66BB6A")
                canvas.drawCircle(-10 * u, -10 * u, 14 * u, paint)
                paint.color = Color.parseColor("#81C784")
                canvas.drawCircle(-6 * u, -26 * u, 10 * u, paint)
            }

            StagePropType.LAMP_POST -> {
                // Base
                rect.set(-14 * u, 34 * u, 14 * u, 44 * u)
                fillAndStrokeRound(canvas, rect, 3 * u, Color.parseColor("#37474F"), sw)
                // Pole
                rect.set(-4 * u, -30 * u, 4 * u, 36 * u)
                fillAndStrokeRound(canvas, rect, 2 * u, Color.parseColor("#455A64"), sw)
                // Top arm
                rect.set(-4 * u, -36 * u, 24 * u, -28 * u)
                fillAndStrokeRound(canvas, rect, 2 * u, Color.parseColor("#455A64"), sw)
                // Glow halo
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(72, 255, 238, 88)
                canvas.drawCircle(20 * u, -18 * u, 18 * u, paint)
                // Lamp head
                rect.set(10 * u, -28 * u, 30 * u, -16 * u)
                fillAndStrokeRound(canvas, rect, 5 * u, Color.parseColor("#FFF59D"), sw)
            }

            StagePropType.CUSTOM_IMAGE -> Unit
        }
    }
}
