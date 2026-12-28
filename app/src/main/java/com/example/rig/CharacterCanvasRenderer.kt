package com.example.rig

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.DiscretePathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.example.model.AccessoryType
import com.example.model.BackgroundPreset
import com.example.model.BrowMode
import com.example.model.CameraPreset
import com.example.model.CharacterState
import com.example.model.ComicVfx
import com.example.model.HandPropType
import com.example.model.MouthShape
import com.example.model.SceneState
import com.example.model.StickerOverlay
import com.example.model.StickerType
import com.example.model.Vec2
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Shared native Canvas renderer used identically by BOTH:
 * 1) Live Jetpack Compose Stage Viewport preview
 * 2) Offscreen MediaCodec H.264 MP4 Video Exporter
 */
object CharacterCanvasRenderer {

    private data class ArmCurve(val sx: Float, val sy: Float, val cx: Float, val cy: Float, val hx: Float, val hy: Float)
    private data class QuadEval(val x: Float, val y: Float, val tx: Float, val ty: Float, val nx: Float, val ny: Float)

    const val RIG_VIEW_W = 600f
    const val RIG_VIEW_H = 660f
    const val RIG_OFFSET_Y = -50f

    fun renderScene(
        canvas: Canvas,
        stageW: Float,
        stageH: Float,
        scene: SceneState,
        timeSec: Float,
        bgBitmap: Bitmap?,
        audioMouth: MouthShape?,
        audioNodY: Float,
        selectedCharId: String?,
        showHandles: Boolean,
        boilSeed: Int,
        isExport: Boolean = false,
        titleTypeface: Typeface? = null,
        selectedStickerId: String? = null,
    ) {
        canvas.save()

        // 1. Base background fill outside camera (keeps solid/checker clean when zooming out or tilting)
        val isPhotoBg = bgBitmap != null && (
            scene.background == BackgroundPreset.KAMAR ||
                scene.background == BackgroundPreset.WARUNG ||
                scene.background == BackgroundPreset.JALAN ||
                scene.background == BackgroundPreset.GALLERY
            )
        if (isPhotoBg) {
            canvas.drawColor(Color.parseColor("#141722"))
        } else {
            drawBackground(canvas, stageW, stageH, scene.background, bgBitmap, isExport)
        }

        // 2. Camera transform (smooth zoom + pan + tilt + punchline shake)
        val hasShake = scene.activeVfx.contains(ComicVfx.SHAKE)
        val shakeX = if (hasShake) sin(timeSec * 62f) * stageW * 0.014f else 0f
        val shakeY = if (hasShake) cos(timeSec * 77f) * stageH * 0.012f else 0f

        val focusChar = scene.characters.firstOrNull { it.lipSyncEnabled } ?: scene.characters.firstOrNull()
        val focusX = stageW * (0.5f + scene.camX)
        val focusY = stageH * (0.5f + scene.camY)
        val safeZoom = scene.camZoom.coerceIn(0.4f, 4.0f)

        canvas.save()
        canvas.translate(stageW * 0.5f + shakeX, stageH * 0.5f + shakeY)
        canvas.rotate(scene.camTilt)
        canvas.scale(safeZoom, safeZoom)
        canvas.translate(-focusX, -focusY)

        // Photo backgrounds move naturally with camera zoom/pan/tilt with seamless anti-border overscan!
        if (isPhotoBg) {
            val rad = scene.camTilt * (PI.toFloat() / 180f)
            val absCos = abs(cos(rad))
            val absSin = abs(sin(rad))
            val halfW = stageW * 0.5f
            val halfH = stageH * 0.5f
            val visHalfW = (halfW * absCos + halfH * absSin) / safeZoom + abs(shakeX) / safeZoom
            val visHalfH = (halfW * absSin + halfH * absCos) / safeZoom + abs(shakeY) / safeZoom
            val needHalfW = max(halfW, max(abs(focusX + visHalfW - halfW), abs(focusX - visHalfW - halfW)))
            val needHalfH = max(halfH, max(abs(focusY + visHalfH - halfH), abs(focusY - visHalfH - halfH)))
            val bgOverscan = max(1f, max(needHalfW / halfW.coerceAtLeast(1f), needHalfH / halfH.coerceAtLeast(1f))) * 1.02f
            canvas.save()
            canvas.translate(halfW, halfH)
            canvas.scale(bgOverscan, bgOverscan)
            canvas.translate(-halfW, -halfH)
            drawBackground(canvas, stageW, stageH, scene.background, bgBitmap, isExport)
            canvas.restore()
        }

        // 3. Speedlines behind characters
        if (scene.activeVfx.contains(ComicVfx.SPEEDLINES)) {
            drawSpeedlines(canvas, stageW, stageH, focusX, focusY, timeSec)
        }

        // 4. Characters
        val baseRigHeight = min(stageW * 0.92f, stageH * 0.72f)
        for (char in scene.characters) {
            val isBlinking = ((timeSec + char.id.hashCode() * 0.13f) % 3.3f) > 3.18f
            val eval = RigAnimator.evaluate(
                character = char,
                timeSec = timeSec * scene.animSpeed * char.animSpeed,
                audioMouth = audioMouth,
                audioNodY = if (scene.headNodOnTalk) audioNodY else 0f,
                isBlinking = isBlinking,
            )

            val drawScale = (baseRigHeight / RIG_VIEW_H) * char.scale
            val anchorX = char.posX * stageW
            val anchorY = char.posY * stageH

            // Map rig local (300, 560) to (anchorX, anchorY)
            canvas.save()
            canvas.translate(anchorX - 300f * drawScale, anchorY - 560f * drawScale)
            canvas.scale(drawScale, drawScale)

            val anyCharHasHeadVfx = scene.characters.any { it.headVfx.isNotEmpty() }
            val resolvedHeadVfx = if (char.headVfx.isNotEmpty()) {
                char.headVfx
            } else if (!anyCharHasHeadVfx && (char.id == (selectedCharId ?: focusChar?.id) || scene.characters.size == 1)) {
                scene.activeVfx.filter { it.isHeadVfx }
            } else {
                emptyList()
            }

            drawCharacter(
                canvas = canvas,
                char = char,
                eval = eval,
                timeSec = timeSec,
                boilSeed = boilSeed,
                showHandles = !isExport && showHandles && char.id == selectedCharId && selectedStickerId == null,
                showSelectionRing = !isExport && scene.characters.size > 1 && char.id == selectedCharId && showHandles && selectedStickerId == null,
                activeVfx = resolvedHeadVfx,
            )
            canvas.restore()
        }

        // 4b. Free-floating movable/scalable/rotatable Stickers (also rendered in MP4 export!)
        val stickerBaseSize = getStickerBaseSize(stageW, stageH)
        for (sticker in scene.stickers) {
            val sx = sticker.posX * stageW
            val sy = sticker.posY * stageH
            val drawSize = stickerBaseSize * sticker.scale
            canvas.save()
            canvas.translate(sx, sy)
            canvas.rotate(sticker.rotation)
            drawStickerGraphic(
                canvas = canvas,
                type = sticker.type,
                cx = 0f,
                cy = 0f,
                size = drawSize,
                timeSec = timeSec,
            )
            if (!isExport && sticker.id == selectedStickerId) {
                val half = drawSize * 0.62f
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#38BDF8")
                    style = Paint.Style.STROKE
                    strokeWidth = (2.5f / safeZoom).coerceAtLeast(1.2f)
                    pathEffect = DashPathEffect(floatArrayOf(10f / safeZoom, 6f / safeZoom), 0f)
                }
                canvas.drawRoundRect(-half, -half, half, half, half * 0.2f, half * 0.2f, ringPaint)

                // Bottom-right 1-finger scale + rotate handle dot
                val hRad = (9f / safeZoom).coerceAtLeast(5f)
                val hFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#38BDF8")
                    style = Paint.Style.FILL
                }
                val hBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    style = Paint.Style.STROKE
                    strokeWidth = (2.2f / safeZoom).coerceAtLeast(1.2f)
                }
                canvas.drawCircle(half, half, hRad, hFill)
                canvas.drawCircle(half, half, hRad, hBorder)
            }
            canvas.restore()
        }

        canvas.restore() // end camera transform

        // 5. Screen-space Awkward Dots VFX (top corner)
        if (scene.activeVfx.contains(ComicVfx.AWKWARD)) {
            drawAwkwardBanner(canvas, stageW, stageH, timeSec, titleTypeface)
        }

        // 6. Tekotok-style Caption / Subtitle Bubble
        if (scene.caption.isNotBlank()) {
            drawCaptionBubble(canvas, stageW, stageH, scene.caption, titleTypeface)
        }

        canvas.restore()
    }

    fun getStickerBaseSize(stageW: Float, stageH: Float): Float =
        (min(stageW, stageH) * 0.20f).coerceAtLeast(44f)

    fun getStickerHandleInStage(
        stageW: Float,
        stageH: Float,
        sticker: StickerOverlay,
        scene: SceneState,
    ): Vec2 {
        val half = getStickerBaseSize(stageW, stageH) * sticker.scale * 0.62f
        val rad = Math.toRadians(sticker.rotation.toDouble())
        val dx = (half * cos(rad) - half * sin(rad)).toFloat()
        val dy = (half * sin(rad) + half * cos(rad)).toFloat()
        val wx = sticker.posX * stageW + dx
        val wy = sticker.posY * stageH + dy
        return worldToStagePoint(wx, wy, stageW, stageH, scene)
    }

    /**
     * Reusable crisp comic sticker renderer shared by BOTH:
     * - StageViewport & VideoExporter (live + MP4)
     * - Mini preview thumbnails inside the Stiker tab
     */
    fun drawStickerGraphic(
        canvas: Canvas,
        type: StickerType,
        cx: Float,
        cy: Float,
        size: Float,
        timeSec: Float = 0f,
    ) {
        val pulse = 1f + sin(timeSec * 10f) * 0.05f
        val s = (size * 0.5f) * (if (timeSec != 0f) pulse else 1f)
        val ink = Color.parseColor("#1A1A1A")
        val outlineStroke = (s * 0.14f).coerceAtLeast(1.8f)

        canvas.save()
        canvas.translate(cx, cy)

        when (type) {
            StickerType.ANGER_VEIN -> {
                val redStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#EF4444")
                    style = Paint.Style.STROKE
                    strokeWidth = (s * 0.24f).coerceAtLeast(3f)
                    strokeCap = Paint.Cap.ROUND
                }
                val darkBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink
                    style = Paint.Style.STROKE
                    strokeWidth = redStroke.strokeWidth + outlineStroke * 1.1f
                    strokeCap = Paint.Cap.ROUND
                }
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
                canvas.drawPath(drop, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8") })
                canvas.drawCircle(-s * 0.18f, s * 0.22f, s * 0.14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0F2FE") })
                canvas.drawPath(drop, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink; style = Paint.Style.STROKE; strokeWidth = outlineStroke
                })
            }

            StickerType.EXCLAMATION, StickerType.QUESTION, StickerType.EXCL_QUEST -> {
                val (sym, fillColor, scaleTxt) = when (type) {
                    StickerType.EXCLAMATION -> Triple("!", Color.parseColor("#EF4444"), 1.85f)
                    StickerType.QUESTION -> Triple("?", Color.parseColor("#FACC15"), 1.75f)
                    else -> Triple("!?", Color.parseColor("#FB923C"), 1.32f)
                }
                val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = s * scaleTxt
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    style = Paint.Style.STROKE
                    strokeWidth = outlineStroke * 2.2f
                    color = ink
                    strokeJoin = Paint.Join.ROUND
                }
                val baseline = -(txtPaint.descent() + txtPaint.ascent()) * 0.5f
                canvas.drawText(sym, 0f, baseline, txtPaint)
                txtPaint.style = Paint.Style.FILL
                txtPaint.color = fillColor
                canvas.drawText(sym, 0f, baseline, txtPaint)
            }

            StickerType.SPARKLE -> {
                val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFE433") }
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink; style = Paint.Style.STROKE; strokeWidth = outlineStroke * 0.75f; strokeJoin = Paint.Join.ROUND
                }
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
                canvas.drawPath(heart, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF5C72") })
                canvas.drawCircle(-s * 0.34f, -s * 0.18f, s * 0.13f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFD1D9") })
                canvas.drawPath(heart, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink; style = Paint.Style.STROKE; strokeWidth = outlineStroke; strokeJoin = Paint.Join.ROUND
                })
            }

            StickerType.IDEA -> {
                val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#FACC15")
                    style = Paint.Style.STROKE
                    strokeWidth = (s * 0.15f).coerceAtLeast(2f)
                    strokeCap = Paint.Cap.ROUND
                }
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
                canvas.drawPath(bulb, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFE433") })
                canvas.drawPath(bulb, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink; style = Paint.Style.STROKE; strokeWidth = outlineStroke
                })
                val base = RectF(-s * 0.24f, s * 0.30f, s * 0.24f, s * 0.72f)
                canvas.drawRoundRect(base, s * 0.10f, s * 0.10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#94A3B8") })
                canvas.drawRoundRect(base, s * 0.10f, s * 0.10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink; style = Paint.Style.STROKE; strokeWidth = outlineStroke * 0.85f
                })
            }
        }
        canvas.restore()
    }

    /** Transforms a world-space point through the current scene camera into screen stage space. */
    fun worldToStagePoint(
        wx: Float,
        wy: Float,
        stageW: Float,
        stageH: Float,
        scene: SceneState,
    ): Vec2 {
        val focusX = stageW * (0.5f + scene.camX)
        val focusY = stageH * (0.5f + scene.camY)
        val zoom = scene.camZoom.coerceIn(0.4f, 4.0f)
        val dx = (wx - focusX) * zoom
        val dy = (wy - focusY) * zoom
        val rad = scene.camTilt * (PI.toFloat() / 180f)
        val cosA = cos(rad)
        val sinA = sin(rad)
        return Vec2(
            x = stageW * 0.5f + dx * cosA - dy * sinA,
            y = stageH * 0.5f + dx * sinA + dy * cosA,
        )
    }

    /** Inverse transforms a screen-space touch point into unzoomed world stage coordinates. */
    fun stageToWorldPoint(
        sx: Float,
        sy: Float,
        stageW: Float,
        stageH: Float,
        scene: SceneState,
    ): Vec2 {
        val focusX = stageW * (0.5f + scene.camX)
        val focusY = stageH * (0.5f + scene.camY)
        val zoom = scene.camZoom.coerceIn(0.4f, 4.0f)
        val dx = sx - stageW * 0.5f
        val dy = sy - stageH * 0.5f
        val rad = -scene.camTilt * (PI.toFloat() / 180f)
        val cosA = cos(rad)
        val sinA = sin(rad)
        val rx = (dx * cosA - dy * sinA) / zoom
        val ry = (dx * sinA + dy * cosA) / zoom
        return Vec2(x = rx + focusX, y = ry + focusY)
    }

    /** Returns stage-space coordinates of the 5 draggable handles for hit testing. */
    fun getHandlePositionsInStage(
        stageW: Float,
        stageH: Float,
        char: CharacterState,
        eval: RigAnimator.EvaluatedFrame,
        scene: SceneState? = null,
    ): Map<String, Vec2> {
        val baseRigHeight = min(stageW * 0.92f, stageH * 0.72f)
        val drawScale = (baseRigHeight / RIG_VIEW_H) * char.scale
        val anchorX = char.posX * stageW
        val anchorY = char.posY * stageH
        val mode34 = char.view.is34
        val flip = char.view.isFlipped
        val pose = eval.pose

        fun toStage(rx: Float, ry: Float): Vec2 {
            val localX = if (flip) 600f - (rx + pose.bodyX) else (rx + pose.bodyX)
            val localY = ry + pose.bodyY
            val wx = anchorX - 300f * drawScale + localX * drawScale
            val wy = anchorY - 560f * drawScale + localY * drawScale
            return if (scene != null) worldToStagePoint(wx, wy, stageW, stageH, scene) else Vec2(wx, wy)
        }

        return mapOf(
            "head" to toStage((if (mode34) 316f else 300f) + pose.lean, 58f + pose.squash),
            "armL" to toStage(pose.armL.x, pose.armL.y),
            "armR" to toStage(pose.armR.x, pose.armR.y),
            "legL" to toStage(pose.legL.x, pose.legL.y),
            "legR" to toStage(pose.legR.x, pose.legR.y),
        )
    }

    fun stagePointToRigLocal(
        sx: Float,
        sy: Float,
        stageW: Float,
        stageH: Float,
        char: CharacterState,
        scene: SceneState? = null,
    ): Vec2 {
        val world = if (scene != null) stageToWorldPoint(sx, sy, stageW, stageH, scene) else Vec2(sx, sy)
        val baseRigHeight = min(stageW * 0.92f, stageH * 0.72f)
        val drawScale = ((baseRigHeight / RIG_VIEW_H) * char.scale).coerceAtLeast(0.05f)
        val anchorX = char.posX * stageW
        val anchorY = char.posY * stageH
        val rawX = (world.x - (anchorX - 300f * drawScale)) / drawScale
        val rawY = (world.y - (anchorY - 560f * drawScale)) / drawScale
        return Vec2(if (char.view.isFlipped) 600f - rawX else rawX, rawY)
    }

    fun getRigScale(stageW: Float, stageH: Float, char: CharacterState): Float {
        val baseRigHeight = min(stageW * 0.92f, stageH * 0.72f)
        return (baseRigHeight / RIG_VIEW_H) * char.scale
    }

    private fun drawBackground(
        canvas: Canvas,
        w: Float,
        h: Float,
        preset: BackgroundPreset,
        bgBitmap: Bitmap?,
        isExport: Boolean,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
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
                canvas.drawBitmap(bgBitmap, src, RectF(0f, 0f, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            preset == BackgroundPreset.PINK -> {
                paint.color = Color.parseColor("#FF79B9")
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            preset == BackgroundPreset.WHITE -> {
                paint.color = Color.parseColor("#F8FAFC")
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            else -> {
                if (isExport) {
                    paint.color = Color.parseColor("#00FF00") // Green screen fallback for transparent export
                    canvas.drawRect(0f, 0f, w, h, paint)
                } else {
                    val cell = (min(w, h) / 14f).coerceAtLeast(18f)
                    val pDark = Paint().apply { color = Color.parseColor("#232734") }
                    val pLight = Paint().apply { color = Color.parseColor("#2E3344") }
                    canvas.drawRect(0f, 0f, w, h, pDark)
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

    private fun drawSpeedlines(
        canvas: Canvas,
        w: Float,
        h: Float,
        cx: Float,
        cy: Float,
        timeSec: Float,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 255, 255, 255)
            style = Paint.Style.FILL
        }
        val blackLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(140, 26, 26, 26)
            style = Paint.Style.FILL
        }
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

    private fun drawCharacter(
        canvas: Canvas,
        char: CharacterState,
        eval: RigAnimator.EvaluatedFrame,
        timeSec: Float,
        boilSeed: Int,
        showHandles: Boolean,
        showSelectionRing: Boolean,
        activeVfx: List<ComicVfx>,
    ) {
        val mode34 = char.view.is34
        val flipped = char.view.isFlipped
        val pose = eval.pose
        val bodyColor = char.bodyColorHex.toInt()
        val lineColor = char.lineColorHex.toInt()
        val penW = char.outlineWidth
        val hasOutline = char.outlineEnabled

        // Hand-drawn line boil effect (subtle sketchy wobble matching SVG feTurbulence!)
        val boilEffect = if (char.roughness > 0.1f) {
            val segLen = 18f - (boilSeed % 3) * 1.8f
            val dev = char.roughness * 0.48f
            DiscretePathEffect(segLen, dev)
        } else null

        // Ground shadow (unflipped)
        if (char.showShadow) {
            val s = max(0.5f, 1f - abs(pose.bodyY) / 140f)
            val baseCx = if (mode34) 318f else 300f
            val cx = if (flipped) 600f - (baseCx + pose.bodyX) else (baseCx + pose.bodyX)
            val rx = (if (mode34) 94f else 115f) * s
            val ry = 18f * s
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(60, 0, 0, 0)
            }
            canvas.drawOval(RectF(cx - rx, 562f - ry, cx + rx, 562f + ry), shadowPaint)
        }

        if (showSelectionRing) {
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FFFE22")
                style = Paint.Style.STROKE
                strokeWidth = 5f
                pathEffect = DashPathEffect(floatArrayOf(16f, 12f), 0f)
            }
            val cx = if (flipped) 600f - (318f + pose.bodyX) else (if (mode34) 318f else 300f) + pose.bodyX
            canvas.drawOval(RectF(cx - 125f, 540f, cx + 125f, 592f), ringPaint)
        }

        canvas.save()
        if (flipped) {
            canvas.translate(600f, 0f)
            canvas.scale(-1f, 1f)
        }

        canvas.save()
        canvas.translate(pose.bodyX, pose.bodyY)

        // Compute body & limb paths
        val sLx = (if (mode34) 264f else 228f) + pose.lean * 0.48f
        val sLy = (if (mode34) 224f else 216f) + pose.squash * 0.5f
        val sRx = (if (mode34) 366f else 372f) + pose.lean * 0.48f
        val sRy = (if (mode34) 218f else 216f) + pose.squash * 0.5f

        val pTorso = if (mode34) torsoPath34(pose.lean, pose.squash) else torsoPathFront(pose.lean, pose.squash)
        val aL = armCurvePoints(sLx, sLy, pose.armL.x, pose.armL.y, -1f, if (mode34) 140f else 188f)
        val aR = armCurvePoints(sRx, sRy, pose.armR.x, pose.armR.y, 1f, if (mode34) 136f else 188f)

        val pArmL = Path().apply {
            moveTo(aL.sx, aL.sy)
            quadTo(aL.cx, aL.cy, aL.hx, aL.hy)
        }
        val pArmR = Path().apply {
            moveTo(aR.sx, aR.sy)
            quadTo(aR.cx, aR.cy, aR.hx, aR.hy)
        }
        val pLegL = if (mode34) legPath(274f, 412f, pose.legL.x, pose.legL.y, 1f, 138f, char.withFeet, true)
        else legPath(246f, 412f, pose.legL.x, pose.legL.y, -1f, 136f, char.withFeet, false)
        val pLegR = if (mode34) legPath(340f, 412f, pose.legR.x, pose.legR.y, 1f, 120f, char.withFeet, true)
        else legPath(354f, 412f, pose.legR.x, pose.legR.y, 1f, 136f, char.withFeet, false)

        // PASS 1: Outline pass
        if (hasOutline) {
            val outStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = lineColor
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                pathEffect = boilEffect
            }
            val outFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = lineColor
                style = Paint.Style.FILL_AND_STROKE
                strokeWidth = penW * 2f
                strokeJoin = Paint.Join.ROUND
                pathEffect = boilEffect
            }
            outStroke.strokeWidth = 56f + penW * 2f
            canvas.drawPath(pLegR, outStroke)
            outStroke.strokeWidth = 54f + penW * 2f
            canvas.drawPath(pArmR, outStroke)
            outStroke.strokeWidth = 58f + penW * 2f
            canvas.drawPath(pLegL, outStroke)
            canvas.drawPath(pTorso, outFill)
            outStroke.strokeWidth = 56f + penW * 2f
            canvas.drawPath(pArmL, outStroke)
        }

        // PASS 2: Fill pass
        val fillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bodyColor
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            pathEffect = boilEffect
        }
        val fillSolid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bodyColor
            style = Paint.Style.FILL
            pathEffect = boilEffect
        }
        fillStroke.strokeWidth = 56f
        canvas.drawPath(pLegR, fillStroke)
        fillStroke.strokeWidth = 54f
        canvas.drawPath(pArmR, fillStroke)
        fillStroke.strokeWidth = 58f
        canvas.drawPath(pLegL, fillStroke)
        canvas.drawPath(pTorso, fillSolid)
        fillStroke.strokeWidth = 56f
        canvas.drawPath(pArmL, fillStroke)

        // PASS 3: Tapered Arm Overlap clipped to torso
        val showOverL = hasOutline && (if (mode34) pose.armL.x > 224f && pose.armL.y > 210f else pose.armL.x > 190f && pose.armL.y > 210f)
        val showOverR = hasOutline && !mode34 && pose.armR.x < 410f && pose.armR.y > 210f
        if (showOverL || showOverR) {
            canvas.save()
            canvas.clipPath(pTorso)
            val inkFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = lineColor
                style = Paint.Style.FILL
                pathEffect = boilEffect
            }
            if (showOverL) {
                fillStroke.strokeWidth = 56f
                canvas.drawPath(pArmL, fillStroke)
                canvas.drawPath(buildTaperedArmInk(aL, 28f, penW, 0.34f, 0.22f), inkFill)
            }
            if (showOverR) {
                fillStroke.strokeWidth = 56f
                canvas.drawPath(pArmR, fillStroke)
                canvas.drawPath(buildTaperedArmInk(aR, 28f, penW, 0.22f, 0.34f), inkFill)
            }
            canvas.restore()
        }

        // PASS 4: Face group (with lean, squash, head nod)
        val fPivotX = if (mode34) 344f else 300f
        canvas.save()
        canvas.translate(pose.lean * 0.9f, pose.squash * 0.85f + eval.headNodY)
        canvas.rotate(pose.lean * 0.16f, fPivotX, 140f)

        drawFace(canvas, mode34, eval, lineColor, boilEffect)
        drawAccessory(canvas, char.accessory, mode34, lineColor, boilEffect)

        canvas.restore() // end face group

        // PASS 5: Hand prop attached to armR
        if (char.handProp != HandPropType.NONE) {
            drawHandProp(canvas, char.handProp, pose.armR.x, pose.armR.y, lineColor, boilEffect)
        }

        // PASS 6: Character-attached Comic VFX (anger vein, sweat drop, !, ?)
        drawCharacterVfx(canvas, activeVfx, mode34, pose.lean, pose.squash, timeSec, flipped)

        canvas.restore() // end rigMove

        // PASS 7: Blue IK drag handles (only in editor mode for selected character)
        if (showHandles) {
            val hOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(130, 14, 16, 22)
                style = Paint.Style.STROKE
                strokeWidth = 7f
            }
            val hFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(180, 56, 189, 248) }
            val hStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }
            val dots = listOf(
                Vec2((if (mode34) 316f else 300f) + pose.lean + pose.bodyX, 58f + pose.squash + pose.bodyY),
                Vec2(pose.armL.x + pose.bodyX, pose.armL.y + pose.bodyY),
                Vec2(pose.armR.x + pose.bodyX, pose.armR.y + pose.bodyY),
                Vec2(pose.legL.x + pose.bodyX, pose.legL.y + pose.bodyY),
                Vec2(pose.legR.x + pose.bodyX, pose.legR.y + pose.bodyY),
            )
            for (d in dots) {
                canvas.drawCircle(d.x, d.y, 17f, hOuter)
                canvas.drawCircle(d.x, d.y, 16f, hFill)
                canvas.drawCircle(d.x, d.y, 16f, hStroke)
            }
        }

        canvas.restore() // end flip
    }

    private fun drawFace(
        canvas: Canvas,
        mode34: Boolean,
        eval: RigAnimator.EvaluatedFrame,
        lineColor: Int,
        boilEffect: DiscretePathEffect?,
    ) {
        val browPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineColor
            style = Paint.Style.STROKE
            strokeWidth = 5.4f
            strokeCap = Paint.Cap.ROUND
            pathEffect = boilEffect
        }
        val eyeWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val eyeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineColor
            style = Paint.Style.STROKE
            strokeWidth = 4.4f
            strokeJoin = Paint.Join.ROUND
            pathEffect = boilEffect
        }
        val pupilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineColor
            style = Paint.Style.FILL
        }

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
        drawMouth(canvas, eval.mouth, lineColor, boilEffect)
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
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineColor
            style = Paint.Style.STROKE
            strokeWidth = 4.4f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            pathEffect = boilEffect
        }
        val cavityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#3B1D1B") }
        val tonguePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF6B81") }
        val teethPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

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

    private fun drawAccessory(
        canvas: Canvas,
        accessory: AccessoryType,
        mode34: Boolean,
        lineColor: Int,
        boilEffect: DiscretePathEffect?,
    ) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; pathEffect = boilEffect }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineColor
            style = Paint.Style.STROKE
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            pathEffect = boilEffect
        }
        val cx = if (mode34) 316f else 300f
        when (accessory) {
            AccessoryType.NONE -> Unit
            AccessoryType.CAP -> {
                fill.color = Color.parseColor("#EF4444")
                val dome = Path().apply {
                    moveTo(cx - 72f, 76f)
                    cubicTo(cx - 64f, 12f, cx + 66f, 12f, cx + 70f, 74f)
                    close()
                }
                canvas.drawPath(dome, fill)
                canvas.drawPath(dome, stroke)
                fill.color = Color.parseColor("#B91C1C")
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
                fill.color = Color.parseColor("#18181B")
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
                fill.color = Color.parseColor("#27272A")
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
                val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = lineColor
                    style = Paint.Style.STROKE
                    strokeWidth = 6f
                    strokeJoin = Paint.Join.ROUND
                    pathEffect = boilEffect
                }
                val tint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(65, 56, 189, 248) }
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
                fill.color = Color.parseColor("#27272A")
                canvas.drawPath(st, fill)
            }
        }
    }

    private fun drawHandProp(
        canvas: Canvas,
        prop: HandPropType,
        hx: Float,
        hy: Float,
        lineColor: Int,
        boilEffect: DiscretePathEffect?,
    ) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; pathEffect = boilEffect }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineColor
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
            strokeJoin = Paint.Join.ROUND
            pathEffect = boilEffect
        }
        canvas.save()
        canvas.translate(hx, hy)
        when (prop) {
            HandPropType.NONE -> Unit
            HandPropType.MIC -> {
                canvas.rotate(-22f)
                fill.color = Color.parseColor("#27272A")
                canvas.drawRoundRect(RectF(-8f, -44f, 8f, 6f), 5f, 5f, fill)
                canvas.drawRoundRect(RectF(-8f, -44f, 8f, 6f), 5f, 5f, stroke)
                fill.color = Color.parseColor("#94A3B8")
                canvas.drawCircle(0f, -50f, 18f, fill)
                canvas.drawCircle(0f, -50f, 18f, stroke)
                canvas.drawLine(-16f, -50f, 16f, -50f, stroke)
            }
            HandPropType.PHONE -> {
                canvas.rotate(14f)
                fill.color = Color.parseColor("#1E293B")
                canvas.drawRoundRect(RectF(-18f, -52f, 18f, 8f), 6f, 6f, fill)
                canvas.drawRoundRect(RectF(-18f, -52f, 18f, 8f), 6f, 6f, stroke)
                fill.color = Color.parseColor("#38BDF8")
                canvas.drawRoundRect(RectF(-12f, -44f, 12f, -2f), 3f, 3f, fill)
            }
            HandPropType.COFFEE -> {
                fill.color = Color.parseColor("#FDE68A")
                val cup = Path().apply {
                    moveTo(-18f, -38f); lineTo(18f, -38f); lineTo(13f, 8f); lineTo(-13f, 8f); close()
                }
                canvas.drawPath(cup, fill)
                canvas.drawPath(cup, stroke)
                fill.color = Color.parseColor("#78350F")
                canvas.drawRect(-15f, -22f, 15f, -6f, fill)
                canvas.drawLine(-2f, -38f, 6f, -56f, stroke)
            }
        }
        canvas.restore()
    }

    private fun drawCharacterVfx(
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
            val redStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#EF4444")
                style = Paint.Style.STROKE
                strokeWidth = 7f
                strokeCap = Paint.Cap.ROUND
            }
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
            canvas.drawPath(drop, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8") })
            canvas.drawPath(drop, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1A1A1A"); style = Paint.Style.STROKE; strokeWidth = 3.5f
            })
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
                hasExcl && hasQuest -> Color.parseColor("#FB923C")
                hasExcl -> Color.parseColor("#EF4444")
                else -> Color.parseColor("#FACC15")
            }
            canvas.save()
            val tx = headX + (if (mode34) 98f else 108f)
            val ty = headY - 12f
            canvas.translate(tx, ty)
            if (flipped) canvas.scale(-1f, 1f)
            canvas.scale(pulse, pulse)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = if (sym.length > 1) 76f else 96f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                style = Paint.Style.STROKE
                strokeWidth = 12f
                color = Color.parseColor("#1A1A1A")
                strokeJoin = Paint.Join.ROUND
            }
            canvas.drawText(sym, 0f, 0f, textPaint)
            textPaint.style = Paint.Style.FILL
            textPaint.color = col
            canvas.drawText(sym, 0f, 0f, textPaint)
            canvas.restore()
        }
    }

    private fun drawAwkwardBanner(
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
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = min(w, h) * 0.11f
            this.typeface = typeface ?: Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.RIGHT
            color = Color.parseColor("#1A1A1A")
            style = Paint.Style.STROKE
            strokeWidth = 10f
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawText(dots, w * 0.90f, h * 0.14f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        canvas.drawText(dots, w * 0.90f, h * 0.14f, paint)
    }

    private fun drawCaptionBubble(
        canvas: Canvas,
        w: Float,
        h: Float,
        text: String,
        typeface: Typeface?,
    ) {
        val padH = w * 0.055f
        val fontSize = (min(w, h) * 0.052f).coerceIn(16f, 44f)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A1A1A")
            textSize = fontSize
            this.typeface = typeface ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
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
        canvas.drawRoundRect(shadowRect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1A1A1A") })
        canvas.drawRoundRect(rect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawRoundRect(rect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A1A1A")
            style = Paint.Style.STROKE
            strokeWidth = max(3f, fontSize * 0.14f)
        })

        var baseline = top + fontSize * 1.18f
        for (ln in displayLines) {
            canvas.drawText(ln, w * 0.5f, baseline, textPaint)
            baseline += lineH
        }
    }

    // ---- EXACT PORT OF HTML SVG BEZIER PATHS ----

    private fun torsoPathFront(lean: Float, squash: Float): Path {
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

    private fun torsoPath34(lean: Float, squash: Float): Path {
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

    private fun armCurvePoints(sx: Float, sy: Float, hx: Float, hy: Float, bendDir: Float, restLen: Float): ArmCurve {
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

    private fun evalQuad(p: ArmCurve, t: Float): QuadEval {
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

    private fun buildTaperedArmInk(p: ArmCurve, radius: Float, penW: Float, tStartA: Float, tStartB: Float): Path {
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

    private fun legPath(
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

    fun getBackgroundResId(preset: BackgroundPreset): Int? = when (preset) {
        BackgroundPreset.KAMAR -> com.example.R.drawable.img_bg_kamar_1798470520605
        BackgroundPreset.WARUNG -> com.example.R.drawable.img_bg_warung_1798470521105
        BackgroundPreset.JALAN -> com.example.R.drawable.img_bg_jalan_1798470520690
        else -> null
    }
}
