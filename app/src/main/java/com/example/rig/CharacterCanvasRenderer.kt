package com.example.rig

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.DiscretePathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import com.example.model.AccessoryType
import com.example.model.BackgroundPreset
import com.example.model.BodyStyle
import com.example.model.CaptionFont
import com.example.model.CharacterState
import com.example.model.ComicVfx
import com.example.model.HandPropType
import com.example.model.MouthShape
import com.example.model.SceneState
import com.example.model.SceneTransition
import com.example.model.StickerOverlay
import com.example.model.StickerType
import com.example.model.Vec2
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Shared native Canvas renderer used identically by BOTH:
 * 1) Live Jetpack Compose Stage Viewport preview
 * 2) Offscreen MediaCodec H.264 MP4 Video Exporter
 *
 * Drawing details are modularized across RendererPaintSupport.kt, RigGeometry.kt,
 * StickerRenderer.kt, CharacterPartsRenderer.kt, and SceneOverlaysRenderer.kt.
 */
object CharacterCanvasRenderer {

    const val RIG_VIEW_W = 600f
    const val RIG_VIEW_H = 660f
    const val RIG_OFFSET_Y = -50f

    private const val BLOOM_LONG_SIDE = 384f
    private val bloomPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
    }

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
        captionFonts: Map<CaptionFont, Typeface?> = emptyMap(),
        selectedCaption: Boolean = false,
        captionTimeSec: Float = timeSec,
        isPreviewingCaption: Boolean = false,
        selectedPropId: String? = null,
    ) {
        val filterPaint = resolveFrameFilterPaint(scene.activeVfx)
        val rootLayer = if (filterPaint != null) {
            canvas.saveLayer(0f, 0f, stageW, stageH, filterPaint)
        } else {
            canvas.save()
        }

        // 1. Base background fill outside camera (keeps solid/checker clean when zooming out or tilting)
        val isPhotoBg = bgBitmap != null && (
            scene.background == BackgroundPreset.KAMAR ||
                scene.background == BackgroundPreset.WARUNG ||
                scene.background == BackgroundPreset.JALAN ||
                scene.background == BackgroundPreset.GALLERY
            )
        if (isPhotoBg) {
            canvas.drawColor(RendererPalette.PHOTO_FALLBACK_BG)
        } else {
            drawSceneBackground(canvas, stageW, stageH, scene, bgBitmap, isExport)
        }

        // 2. Camera transform (smooth zoom + pan + tilt + punchline shake)
        val hasShake = scene.activeVfx.contains(ComicVfx.SHAKE)
        // Efek kamera dimatikan saat titik edit tampil agar posisi sentuh tetap pas
        val cameraFx = isExport || !showHandles
        val handheld = cameraFx && scene.camShake
        val shakeX = (if (hasShake) sin(timeSec * 62f) * stageW * 0.014f else 0f) +
            (if (handheld) (sin(timeSec * 1.7f) * 0.6f + sin(timeSec * 3.1f + 1f) * 0.4f) * stageW * 0.010f else 0f)
        val shakeY = (if (hasShake) cos(timeSec * 77f) * stageH * 0.012f else 0f) +
            (if (handheld) (sin(timeSec * 2.3f + 2f) * 0.6f + sin(timeSec * 3.7f) * 0.4f) * stageH * 0.006f else 0f)

        val focusChar = scene.characters.firstOrNull { it.lipSyncEnabled } ?: scene.characters.firstOrNull()
        var focusX = stageW * (0.5f + scene.camX)
        var focusY = stageH * (0.5f + scene.camY)
        var safeZoom = scene.camZoom.coerceIn(0.4f, 4.0f)
        val followed = if (cameraFx) scene.characters.firstOrNull { it.id == scene.camFollowId } else null
        if (followed != null) {
            safeZoom = max(safeZoom, 1.35f)
            val pose = RigAnimator.evaluate(followed, timeSec * scene.animSpeed * followed.animSpeed).pose
            val scale = min(stageW * 0.92f, stageH * 0.72f) / RIG_VIEW_H * followed.scale
            val bodyX = if (followed.view.isFlipped) -pose.bodyX else pose.bodyX
            val halfW = stageW * 0.5f / safeZoom
            val halfH = stageH * 0.5f / safeZoom
            focusX = (followed.posX * stageW + bodyX * scale).coerceIn(halfW, max(halfW, stageW - halfW))
            focusY = (followed.posY * stageH - 300f * scale).coerceIn(halfH, max(halfH, stageH - halfH))
        }
        // Zoom hentak di awal shot: membesar cepat lalu memantul
        if (cameraFx && scene.camPunch && timeSec >= 0f) {
            safeZoom *= 1f + 0.3f * exp(-4f * timeSec) * sin(11f * timeSec)
        }

        canvas.save()
        canvas.translate(stageW * 0.5f + shakeX, stageH * 0.5f + shakeY)
        canvas.rotate(scene.camTilt + if (handheld) sin(timeSec * 1.3f) * 0.6f else 0f)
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
            drawSceneBackground(canvas, stageW, stageH, scene, bgBitmap, isExport)
            canvas.restore()
        }

        // 3. Speedlines & comic starburst behind characters
        if (scene.activeVfx.contains(ComicVfx.FOCUS_YELLOW)) {
            drawFocusYellowRays(canvas, stageW, stageH, focusX, focusY, timeSec)
        }
        if (scene.activeVfx.contains(ComicVfx.SPEEDLINES)) {
            drawSpeedlines(canvas, stageW, stageH, focusX, focusY, timeSec)
        }

        // 3b. Stage props placed BEHIND characters (chair, bed, door, tree, lamp, etc.)
        StagePropRenderer.renderPropsPass(
            canvas = canvas,
            stageW = stageW,
            stageH = stageH,
            props = scene.props,
            behindCharacters = true,
            selectedPropId = selectedPropId,
            isExport = isExport,
            safeZoom = safeZoom,
        )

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

            if (scene.activeVfx.contains(ComicVfx.SOFT_SHADOW)) {
                SoftShadow.draw(canvas, anchorX, anchorY, 170f * drawScale)
            }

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

            val paintCharacter: (Canvas) -> Unit = { target ->
                if (scene.activeVfx.contains(ComicVfx.CAPE)) {
                    CapePhysics.draw(target, char, timeSec, scene.animSpeed * char.animSpeed)
                }
                drawCharacter(
                    canvas = target,
                    char = char,
                    eval = eval,
                    timeSec = timeSec,
                    boilSeed = boilSeed,
                    showHandles = !isExport && showHandles && char.id == selectedCharId && selectedStickerId == null && selectedPropId == null,
                    showSelectionRing = !isExport && scene.characters.size > 1 && char.id == selectedCharId && showHandles && selectedStickerId == null && selectedPropId == null,
                    activeVfx = resolvedHeadVfx,
                    headSwing = if (scene.activeVfx.contains(ComicVfx.HEAD_PHYSICS)) {
                        CapePhysics.headSwing(char, timeSec, scene.animSpeed * char.animSpeed)
                    } else 0f,
                )
                if (scene.activeVfx.contains(ComicVfx.ROPE)) {
                    CapePhysics.drawRope(target, char, timeSec, scene.animSpeed * char.animSpeed)
                }
            }
            val editing = !isExport && showHandles && char.id == selectedCharId
            if (scene.activeVfx.contains(ComicVfx.MESH_WARP) && !editing) {
                MeshWarp.draw(canvas, char.id, drawScale, timeSec, char.meshStrength, eval.pupilX, paintCharacter)
            } else {
                paintCharacter(canvas)
            }
            canvas.restore()
        }

        // 4a. Stage props placed IN FRONT OF characters (table, scooter, bakso bowl, etc.)
        StagePropRenderer.renderPropsPass(
            canvas = canvas,
            stageW = stageW,
            stageH = stageH,
            props = scene.props,
            behindCharacters = false,
            selectedPropId = selectedPropId,
            isExport = isExport,
            safeZoom = safeZoom,
        )

        // 4b. Free-floating movable/scalable/rotatable Stickers (also rendered in MP4 export!)
        val stickerBaseSize = getStickerBaseSize(stageW, stageH)
        for (sticker in scene.stickers) {
            val sx = sticker.posX * stageW
            val sy = sticker.posY * stageH
            val drawSize = stickerBaseSize * sticker.scale
            canvas.save()
            canvas.translate(sx, sy)
            canvas.rotate(sticker.rotation)
            if (sticker.type == StickerType.CUSTOM_IMAGE) {
                drawCustomStickerImageInternal(
                    canvas = canvas,
                    imagePath = sticker.customImagePath,
                    cx = 0f,
                    cy = 0f,
                    size = drawSize,
                    timeSec = timeSec,
                )
            } else {
                drawStickerGraphic(
                    canvas = canvas,
                    type = sticker.type,
                    cx = 0f,
                    cy = 0f,
                    size = drawSize,
                    timeSec = timeSec,
                )
            }
            if (!isExport && sticker.id == selectedStickerId) {
                val p = rendererPaints()
                val half = drawSize * 0.62f
                val ringPaint = p.resetStroke(
                    color = RendererPalette.SKY,
                    width = (2.5f / safeZoom).coerceAtLeast(1.2f),
                    effect = DashPathEffect(floatArrayOf(10f / safeZoom, 6f / safeZoom), 0f),
                )
                canvas.drawRoundRect(-half, -half, half, half, half * 0.2f, half * 0.2f, ringPaint)

                // Bottom-right 1-finger scale + rotate handle dot
                val hRad = (9f / safeZoom).coerceAtLeast(5f)
                val hFill = p.resetFill(RendererPalette.SKY)
                val hBorder = p.resetStroke(Color.WHITE, (2.2f / safeZoom).coerceAtLeast(1.2f))
                canvas.drawCircle(half, half, hRad, hFill)
                canvas.drawCircle(half, half, hRad, hBorder)
            }
            canvas.restore()
        }

        // Coretan bebas ikut kamera, di atas tokoh, properti, dan stiker
        DrawingRenderer.draw(canvas, scene.strokes, stageW, stageH)

        canvas.restore() // end camera transform

        // 5. Screen-space Cinematic FX (Rain, Snow, Sparkles, Confetti, Vignette)
        drawCinematicScreenFx(canvas, stageW, stageH, scene.activeVfx, timeSec)

        // 5b. Bloom GPU: scene dirender ulang berukuran kecil, lalu ditumpuk dengan mode Screen
        if (scene.activeVfx.contains(ComicVfx.GLOW)) {
            val ratio = BLOOM_LONG_SIDE / max(stageW, stageH).coerceAtLeast(1f)
            val bw = (stageW * ratio).toInt().coerceAtLeast(1)
            val bh = (stageH * ratio).toInt().coerceAtLeast(1)
            val source = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            renderScene(
                canvas = Canvas(source),
                stageW = bw.toFloat(),
                stageH = bh.toFloat(),
                scene = scene.copy(activeVfx = scene.activeVfx - ComicVfx.GLOW, caption = ""),
                timeSec = timeSec,
                bgBitmap = bgBitmap,
                audioMouth = audioMouth,
                audioNodY = audioNodY,
                selectedCharId = null,
                showHandles = false,
                boilSeed = boilSeed,
                isExport = true,
                titleTypeface = titleTypeface,
            )
            GpuBloom.process(source)?.let { bloom ->
                canvas.drawBitmap(bloom, null, RectF(0f, 0f, stageW, stageH), bloomPaint)
            }
            source.recycle()
        }

        // 6. Screen-space Awkward Dots VFX (top corner)
        if (scene.activeVfx.contains(ComicVfx.AWKWARD)) {
            drawAwkwardBanner(canvas, stageW, stageH, timeSec, titleTypeface)
        }

        // 7. Animated Subtitle / Speech Bubble
        if (scene.caption.isNotBlank()) {
            drawAnimatedCaption(
                canvas = canvas,
                w = stageW,
                h = stageH,
                scene = scene,
                timeSec = captionTimeSec,
                isExport = isExport,
                isSelected = selectedCaption,
                isPreviewing = isPreviewingCaption,
                fallbackTypeface = titleTypeface,
                captionFonts = captionFonts,
            )
        }

        canvas.restoreToCount(rootLayer)
    }

    /** Latar biasa, atau diburamkan dengan GPU bila Blur Latar aktif. */
    private fun drawSceneBackground(
        canvas: Canvas, w: Float, h: Float, scene: SceneState, bgBitmap: Bitmap?, isExport: Boolean,
    ) {
        if (scene.camBlur && w >= 1f && h >= 1f) {
            val ratio = BLOOM_LONG_SIDE / max(w, h)
            val bw = (w * ratio).toInt().coerceAtLeast(1)
            val bh = (h * ratio).toInt().coerceAtLeast(1)
            val source = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            drawBackground(Canvas(source), bw.toFloat(), bh.toFloat(), scene.background, bgBitmap, isExport)
            val blurred = GpuBloom.process(source, brightOnly = false)
            source.recycle()
            if (blurred != null) {
                canvas.drawBitmap(blurred, null, RectF(0f, 0f, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
                return
            }
        }
        drawBackground(canvas, w, h, scene.background, bgBitmap, isExport)
    }

    fun drawVfxMiniPreview(
        canvas: Canvas,
        w: Float,
        h: Float,
        vfx: ComicVfx,
        timeSec: Float,
    ) {
        drawVfxMiniPreviewInternal(canvas, w, h, vfx, timeSec)
    }

    /**
     * Renders a scene with an optional incoming Scene-to-Scene transition.
     * Shared identically by StageViewport preview and VideoExporter MP4 rendering.
     */
    fun renderSceneWithTransition(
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
        transition: SceneTransition = SceneTransition.NONE,
        transitionProgress: Float = 1f,
        prevScene: SceneState? = null,
        prevBgBitmap: Bitmap? = null,
        prevTimeSec: Float = 0f,
        captionFonts: Map<CaptionFont, Typeface?> = emptyMap(),
        selectedCaption: Boolean = false,
        captionTimeSec: Float = timeSec,
        isPreviewingCaption: Boolean = false,
        selectedPropId: String? = null,
    ) {
        val activeTransition = transition != SceneTransition.NONE && transitionProgress in 0f..0.998f
        if (!activeTransition) {
            renderScene(
                canvas, stageW, stageH, scene, timeSec, bgBitmap, audioMouth, audioNodY,
                selectedCharId, showHandles, boilSeed, isExport, titleTypeface, selectedStickerId,
                captionFonts, selectedCaption, captionTimeSec, isPreviewingCaption, selectedPropId,
            )
            return
        }

        val p = transitionProgress.coerceIn(0f, 1f)
        // Smooth ease-in-out cubic for polished cartoon feel
        val t = if (p < 0.5f) 4f * p * p * p else 1f - ((-2f * p + 2f) * (-2f * p + 2f) * (-2f * p + 2f)) / 2f
        val pc = rendererPaints()

        fun drawCurrent() {
            renderScene(
                canvas, stageW, stageH, scene, timeSec, bgBitmap, audioMouth, audioNodY,
                selectedCharId, showHandles, boilSeed, isExport, titleTypeface, selectedStickerId,
                captionFonts, selectedCaption, captionTimeSec, isPreviewingCaption, selectedPropId,
            )
        }

        fun drawPrevious() {
            if (prevScene != null) {
                renderScene(
                    canvas, stageW, stageH, prevScene, prevTimeSec, prevBgBitmap, null, 0f,
                    null, false, 1, isExport, titleTypeface, null,
                    captionFonts, false, prevTimeSec, isPreviewingCaption = true, selectedPropId = null,
                )
            } else {
                canvas.drawColor(Color.BLACK)
            }
        }

        when (transition) {
            SceneTransition.NONE -> drawCurrent()
            SceneTransition.GLITCH -> {
                val old = p < 0.5f
                TransitionFx.glitch(canvas, stageW, stageH, p) { target ->
                    renderScene(
                        target, stageW, stageH, if (old) prevScene ?: scene else scene,
                        if (old) prevTimeSec else timeSec, if (old) prevBgBitmap else bgBitmap,
                        null, 0f, null, false, 1, isExport, titleTypeface, null,
                        captionFonts, false, if (old) prevTimeSec else captionTimeSec,
                        isPreviewingCaption = old, selectedPropId = null,
                    )
                }
            }
            SceneTransition.WARP -> {
                val old = p < 0.5f
                TransitionFx.warp(canvas, stageW, stageH, p) { target ->
                    renderScene(
                        target, stageW, stageH, if (old) prevScene ?: scene else scene,
                        if (old) prevTimeSec else timeSec, if (old) prevBgBitmap else bgBitmap,
                        null, 0f, null, false, 1, isExport, titleTypeface, null,
                        captionFonts, false, if (old) prevTimeSec else captionTimeSec,
                        isPreviewingCaption = old, selectedPropId = null,
                    )
                }
            }
            SceneTransition.FADE -> {
                if (prevScene != null) {
                    drawPrevious()
                    val alpha = (t * 255f).toInt().coerceIn(0, 255)
                    val layer = canvas.saveLayerAlpha(0f, 0f, stageW, stageH, alpha)
                    drawCurrent()
                    canvas.restoreToCount(layer)
                } else {
                    drawCurrent()
                    val overlayAlpha = ((1f - t) * 255f).toInt().coerceIn(0, 255)
                    canvas.drawRect(0f, 0f, stageW, stageH, pc.resetFill(Color.argb(overlayAlpha, 0, 0, 0)))
                }
            }
            SceneTransition.FLASH -> {
                drawCurrent()
                val inv = 1f - p
                val flashAlpha = (inv * inv * 255f).toInt().coerceIn(0, 255)
                canvas.drawRect(0f, 0f, stageW, stageH, pc.resetFill(Color.argb(flashAlpha, 255, 255, 255)))
            }
            SceneTransition.SLIDE_LEFT -> {
                canvas.save()
                canvas.translate(-stageW * t, 0f)
                drawPrevious()
                canvas.restore()

                canvas.save()
                canvas.translate(stageW * (1f - t), 0f)
                drawCurrent()
                canvas.restore()
            }
            SceneTransition.WIPE -> {
                drawPrevious()
                val splitX = stageW * t
                canvas.save()
                canvas.clipRect(0f, 0f, splitX, stageH)
                drawCurrent()
                canvas.restore()
                // Crisp cartoon divider bar along wipe edge
                val barW = max(3f, stageW * 0.014f)
                canvas.drawRect(splitX - barW * 0.5f, 0f, splitX + barW * 0.5f, stageH, pc.resetFill(RendererPalette.YELLOW))
            }
            SceneTransition.IRIS -> {
                drawPrevious()
                val maxR = hypot(stageW, stageH) * 0.56f
                val r = (maxR * t).coerceAtLeast(1f)
                val cx = stageW * 0.5f
                val cy = stageH * 0.5f
                val circle = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(circle)
                drawCurrent()
                canvas.restore()
                canvas.drawCircle(cx, cy, r, pc.resetStroke(RendererPalette.INK, max(4f, min(stageW, stageH) * 0.012f)))
            }
        }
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
    ) = drawStickerGraphicInternal(canvas, type, cx, cy, size, timeSec)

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

        val morph = char.morph
        val anchors = if (!morph.isNeutral) BodyMorphGeometry.computeAnchors(char, mode34) else null
        val headX = (anchors?.headTopX ?: if (mode34) 316f else 300f) + pose.lean
        val headY = (anchors?.headTopY ?: 58f) + pose.squash

        val sLx = (anchors?.shoulderLX ?: (if (char.bodyStyle == BodyStyle.ALIEN) (if (mode34) 244f else 212f) else (if (mode34) 264f else 228f))) + pose.lean * 0.45f
        val sLy = (anchors?.shoulderLY ?: (if (char.bodyStyle == BodyStyle.ALIEN) (if (mode34) 256f else 252f) else (if (mode34) 224f else 216f))) + pose.squash * 0.48f
        val sRx = (anchors?.shoulderRX ?: (if (char.bodyStyle == BodyStyle.ALIEN) 388f else (if (mode34) 366f else 372f))) + pose.lean * 0.45f
        val sRy = (anchors?.shoulderRY ?: (if (char.bodyStyle == BodyStyle.ALIEN) (if (mode34) 254f else 252f) else (if (mode34) 218f else 216f))) + pose.squash * 0.48f
        val hLx = anchors?.hipLX ?: (if (char.bodyStyle == BodyStyle.ALIEN) (if (mode34) 276f else 262f) else (if (mode34) 274f else 246f))
        val hRx = anchors?.hipRX ?: (if (char.bodyStyle == BodyStyle.ALIEN) (if (mode34) 348f else 338f) else (if (mode34) 340f else 354f))
        val hLy = anchors?.hipLY ?: (if (char.bodyStyle == BodyStyle.ALIEN) 382f else 412f)
        val hRy = anchors?.hipRY ?: (if (char.bodyStyle == BodyStyle.ALIEN) 382f else 412f)

        val endArmL = if (morph.isProportionDefault) pose.armL else BodyMorphGeometry.scaleLimbEnd(sLx, sLy, pose.armL.x, pose.armL.y, morph.armLength)
        val endArmR = if (morph.isProportionDefault) pose.armR else BodyMorphGeometry.scaleLimbEnd(sRx, sRy, pose.armR.x, pose.armR.y, morph.armLength)
        val endLegL = if (morph.isProportionDefault) pose.legL else BodyMorphGeometry.scaleLimbEnd(hLx, hLy, pose.legL.x, pose.legL.y, morph.legLength)
        val endLegR = if (morph.isProportionDefault) pose.legR else BodyMorphGeometry.scaleLimbEnd(hRx, hRy, pose.legR.x, pose.legR.y, morph.legLength)

        return mapOf(
            "head" to toStage(headX, headY),
            "armL" to toStage(endArmL.x, endArmL.y),
            "armR" to toStage(endArmR.x, endArmR.y),
            "legL" to toStage(endLegL.x, endLegL.y),
            "legR" to toStage(endLegR.x, endLegR.y),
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

    fun drawAccessoryPreview(
        canvas: Canvas,
        accessory: AccessoryType,
        width: Float,
        height: Float,
        lineColor: Int = RendererPalette.PREVIEW_LINE_DEFAULT,
    ) = drawAccessoryPreviewInternal(canvas, accessory, width, height, lineColor)

    fun drawHandPropPreview(
        canvas: Canvas,
        prop: HandPropType,
        width: Float,
        height: Float,
    ) = drawHandPropPreviewInternal(canvas, prop, width, height)

    /**
     * Renders a clean, centered mini preview of a character (no handles, no boil, no VFX)
     * for visual selection cards in CharacterTab (body style, facing direction, etc.).
     */
    fun drawCharacterPreview(
        canvas: Canvas,
        char: CharacterState,
        width: Float,
        height: Float,
    ) {
        val previewChar = char.copy(
            anim = com.example.model.AnimPreset.NONE,
            pose = RigAnimator.restPose(char.view, char.bodyStyle),
            lineBoil = false,
            showShadow = true,
            headVfx = emptyList(),
        )
        val eval = RigAnimator.evaluate(
            character = previewChar,
            timeSec = 0f,
            audioMouth = null,
            audioNodY = 0f,
            isBlinking = false,
        )
        // Frame bounds cover Classic + Alien (including antennae/hats) with clean margin
        val drawScale = min(width / 460f, height / 620f) * 0.94f
        val offsetX = width * 0.5f - 300f * drawScale
        val offsetY = height * 0.5f - 295f * drawScale
        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(drawScale, drawScale)
        drawCharacter(
            canvas = canvas,
            char = previewChar,
            eval = eval,
            timeSec = 0f,
            boilSeed = 1,
            showHandles = false,
            showSelectionRing = false,
            activeVfx = emptyList(),
        )
        canvas.restore()
    }

    /**
     * Computes exact draw transform for the freeform body editor so sculpt handles
     * sit pixel-accurately on top of the live silhouette.
     */
    fun getEditorPreviewTransform(width: Float, height: Float): Triple<Float, Float, Float> {
        val drawScale = min(width / 500f, height / 620f) * 0.88f
        val offsetX = width * 0.5f - 300f * drawScale
        val offsetY = height * 0.5f - 290f * drawScale
        return Triple(drawScale, offsetX, offsetY)
    }

    /** Draws a character inside the freeform body editor with optional subtle breathing animation. */
    fun drawCharacterInEditor(
        canvas: Canvas,
        char: CharacterState,
        width: Float,
        height: Float,
        timeSec: Float = 0f,
        animateIdle: Boolean = false,
    ) {
        val previewChar = char.copy(
            anim = if (animateIdle) com.example.model.AnimPreset.IDLE else com.example.model.AnimPreset.NONE,
            pose = RigAnimator.restPose(char.view, char.bodyStyle),
            lineBoil = false,
            showShadow = true,
            headVfx = emptyList(),
        )
        val eval = RigAnimator.evaluate(
            character = previewChar,
            timeSec = timeSec,
            audioMouth = null,
            audioNodY = 0f,
            isBlinking = false,
        )
        val (drawScale, offsetX, offsetY) = getEditorPreviewTransform(width, height)
        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(drawScale, drawScale)
        drawCharacter(
            canvas = canvas,
            char = previewChar,
            eval = eval,
            timeSec = timeSec,
            boilSeed = 1,
            showHandles = false,
            showSelectionRing = false,
            activeVfx = emptyList(),
        )
        canvas.restore()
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
        headSwing: Float = 0f,
    ) {
        val mode34 = char.view.is34
        val flipped = char.view.isFlipped
        val pose = eval.pose
        val bodyColor = char.bodyColorHex.toInt()
        val lineColor = char.lineColorHex.toInt()
        val penW = char.outlineWidth
        val hasOutline = char.outlineEnabled

        // Hand-drawn line boil effect (subtle sketchy wobble matching SVG feTurbulence!)
        // When lineBoil is off, keep the static hand-drawn roughness using a fixed seed.
        val boilEffect = if (char.roughness > 0.1f) {
            val effectiveBoilSeed = if (char.lineBoil) boilSeed else 1
            val segLen = 18f - (effectiveBoilSeed % 3) * 1.8f
            val dev = char.roughness * 0.48f
            DiscretePathEffect(segLen, dev)
        } else null

        val pc = rendererPaints()
        // Ground shadow (unflipped)
        if (char.showShadow) {
            val s = max(0.5f, 1f - abs(pose.bodyY) / 140f)
            val baseCx = if (mode34) 318f else 300f
            val cx = if (flipped) 600f - (baseCx + pose.bodyX) else (baseCx + pose.bodyX)
            val rx = (if (mode34) 94f else 115f) * s
            val ry = 18f * s
            canvas.drawOval(RectF(cx - rx, 562f - ry, cx + rx, 562f + ry), pc.resetFill(RendererPalette.SHADOW))
        }

        if (showSelectionRing) {
            val ringPaint = pc.resetStroke(
                color = RendererPalette.YELLOW,
                width = 5f,
                effect = DashPathEffect(floatArrayOf(16f, 12f), 0f),
            )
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

        val isAlien = char.bodyStyle == BodyStyle.ALIEN
        val morph = char.morph
        val useMorph = !morph.isNeutral
        val anchors = if (useMorph) BodyMorphGeometry.computeAnchors(char, mode34) else null
        val earPaths = if (useMorph) BodyMorphGeometry.buildEarPaths(char, pose.lean, pose.squash, mode34) else emptyList()
        val armMul = morph.armThickness.coerceIn(0.55f, 1.65f)
        val legMul = morph.legThickness.coerceIn(0.55f, 1.65f)

        // Compute body & limb paths
        val pTorso: Path
        val pArmL: Path
        val pArmR: Path
        val pLegL: Path
        val pLegR: Path
        val resolvedArmL: Vec2
        val resolvedArmR: Vec2
        val resolvedLegL: Vec2
        val resolvedLegR: Vec2

        if (isAlien) {
            val sLx = (anchors?.shoulderLX ?: (if (mode34) 244f else 212f)) + pose.lean * 0.42f
            val sLy = (anchors?.shoulderLY ?: (if (mode34) 256f else 252f)) + pose.squash * 0.45f
            val sRx = (anchors?.shoulderRX ?: 388f) + pose.lean * 0.42f
            val sRy = (anchors?.shoulderRY ?: (if (mode34) 254f else 252f)) + pose.squash * 0.45f
            val hLx = anchors?.hipLX ?: (if (mode34) 276f else 262f)
            val hLy = anchors?.hipLY ?: (if (mode34) 382f else 384f)
            val hRx = anchors?.hipRX ?: (if (mode34) 348f else 338f)
            val hRy = anchors?.hipRY ?: (if (mode34) 380f else 384f)

            resolvedArmL = if (useMorph) BodyMorphGeometry.scaleLimbEnd(sLx, sLy, pose.armL.x, pose.armL.y, morph.armLength) else pose.armL
            resolvedArmR = if (useMorph) BodyMorphGeometry.scaleLimbEnd(sRx, sRy, pose.armR.x, pose.armR.y, morph.armLength) else pose.armR
            resolvedLegL = if (useMorph) BodyMorphGeometry.scaleLimbEnd(hLx, hLy, pose.legL.x, pose.legL.y, morph.legLength) else pose.legL
            resolvedLegR = if (useMorph) BodyMorphGeometry.scaleLimbEnd(hRx, hRy, pose.legR.x, pose.legR.y, morph.legLength) else pose.legR

            val armGeomL = alienArmGeom(sLx, sLy, resolvedArmL.x, resolvedArmL.y, isLeft = true, is34 = mode34)
            val armGeomR = alienArmGeom(sRx, sRy, resolvedArmR.x, resolvedArmR.y, isLeft = false, is34 = mode34)

            pTorso = if (!morph.isTorsoNeutral) {
                BodyMorphGeometry.buildMorphedTorsoPath(char, pose.lean, pose.squash, mode34)
            } else {
                if (mode34) alienTorsoPath34(pose.lean, pose.squash) else alienTorsoPathFront(pose.lean, pose.squash)
            }
            pArmL = buildAlienArmPath(armGeomL, armMul)
            pArmR = buildAlienArmPath(armGeomR, armMul)
            pLegL = buildAlienLegPath(hLx, hLy, resolvedLegL.x, resolvedLegL.y, -1f, char.withFeet, mode34, legMul)
            pLegR = buildAlienLegPath(hRx, hRy, resolvedLegR.x, resolvedLegR.y, 1f, char.withFeet, mode34, legMul)

            // PASS 1: Merged silhouette outline (fuses antennae, dome, belly, arms, and legs cleanly at rest)
            if (hasOutline) {
                val outFill = pc.fillAndStroke.apply {
                    color = lineColor
                    style = Paint.Style.FILL_AND_STROKE
                    strokeWidth = penW * 2.2f
                    strokeJoin = Paint.Join.ROUND
                    pathEffect = boilEffect
                }
                canvas.drawPath(pLegR, outFill)
                canvas.drawPath(pArmR, outFill)
                canvas.drawPath(pLegL, outFill)
                earPaths.forEach { canvas.drawPath(it, outFill) }
                canvas.drawPath(pTorso, outFill)
                canvas.drawPath(pArmL, outFill)
            }

            // PASS 2: Flat body fill
            val fillSolid = pc.resetFill(bodyColor, boilEffect)
            canvas.drawPath(pLegR, fillSolid)
            canvas.drawPath(pArmR, fillSolid)
            canvas.drawPath(pLegL, fillSolid)
            earPaths.forEach { canvas.drawPath(it, fillSolid) }
            canvas.drawPath(pTorso, fillSolid)
            canvas.drawPath(pArmL, fillSolid)

            // PASS 3: Smoothly visible arms with calligraphic tapered painted ink (meruncing)
            // when dragged anywhere across the torso, hips, or legs — zero popping or disappearing!
            val leftEdge = if (mode34) 186f else 152f
            val rightEdge = if (mode34) 448f else 446f
            val overlapL = ((resolvedArmL.x - leftEdge) / 48f).coerceIn(0f, 1f)
            val overlapR = ((rightEdge - resolvedArmR.x) / 48f).coerceIn(0f, 1f)
            if (overlapL > 0.01f || overlapR > 0.01f) {
                val inkFill = pc.resetFillAlt(lineColor, boilEffect)
                if (overlapR > 0.01f) {
                    canvas.drawPath(pArmR, fillSolid)
                    if (hasOutline) {
                        val inkR = buildTaperedAlienArmInk(armGeomR, penW * (0.35f + 0.65f * overlapR), 0.14f, 0.24f, armMul)
                        canvas.drawPath(inkR, inkFill)
                    }
                }
                if (overlapL > 0.01f) {
                    canvas.drawPath(pArmL, fillSolid)
                    if (hasOutline) {
                        val inkL = buildTaperedAlienArmInk(armGeomL, penW * (0.35f + 0.65f * overlapL), 0.24f, 0.14f, armMul)
                        canvas.drawPath(inkL, inkFill)
                    }
                }
            }
        } else {
            val sLx = (anchors?.shoulderLX ?: (if (mode34) 264f else 228f)) + pose.lean * 0.48f
            val sLy = (anchors?.shoulderLY ?: (if (mode34) 224f else 216f)) + pose.squash * 0.5f
            val sRx = (anchors?.shoulderRX ?: (if (mode34) 366f else 372f)) + pose.lean * 0.48f
            val sRy = (anchors?.shoulderRY ?: (if (mode34) 218f else 216f)) + pose.squash * 0.5f
            val hLx = anchors?.hipLX ?: (if (mode34) 274f else 246f)
            val hLy = anchors?.hipLY ?: 412f
            val hRx = anchors?.hipRX ?: (if (mode34) 340f else 354f)
            val hRy = anchors?.hipRY ?: 412f

            resolvedArmL = if (useMorph) BodyMorphGeometry.scaleLimbEnd(sLx, sLy, pose.armL.x, pose.armL.y, morph.armLength) else pose.armL
            resolvedArmR = if (useMorph) BodyMorphGeometry.scaleLimbEnd(sRx, sRy, pose.armR.x, pose.armR.y, morph.armLength) else pose.armR
            resolvedLegL = if (useMorph) BodyMorphGeometry.scaleLimbEnd(hLx, hLy, pose.legL.x, pose.legL.y, morph.legLength) else pose.legL
            resolvedLegR = if (useMorph) BodyMorphGeometry.scaleLimbEnd(hRx, hRy, pose.legR.x, pose.legR.y, morph.legLength) else pose.legR

            pTorso = if (!morph.isTorsoNeutral) {
                BodyMorphGeometry.buildMorphedTorsoPath(char, pose.lean, pose.squash, mode34)
            } else {
                if (mode34) torsoPath34(pose.lean, pose.squash) else torsoPathFront(pose.lean, pose.squash)
            }
            val curveL = armCurvePoints(sLx, sLy, resolvedArmL.x, resolvedArmL.y, -1f, (if (mode34) 140f else 188f) * morph.armLength)
            val curveR = armCurvePoints(sRx, sRy, resolvedArmR.x, resolvedArmR.y, 1f, (if (mode34) 136f else 188f) * morph.armLength)

            pArmL = Path().apply {
                moveTo(curveL.sx, curveL.sy)
                quadTo(curveL.cx, curveL.cy, curveL.hx, curveL.hy)
            }
            pArmR = Path().apply {
                moveTo(curveR.sx, curveR.sy)
                quadTo(curveR.cx, curveR.cy, curveR.hx, curveR.hy)
            }
            pLegL = legPath(hLx, hLy, resolvedLegL.x, resolvedLegL.y, if (mode34) 1f else -1f, (if (mode34) 138f else 136f) * morph.legLength, char.withFeet, mode34)
            pLegR = legPath(hRx, hRy, resolvedLegR.x, resolvedLegR.y, 1f, (if (mode34) 120f else 136f) * morph.legLength, char.withFeet, mode34)

            val wArmL = 56f * armMul
            val wArmR = 54f * armMul
            val wLegL = 58f * legMul
            val wLegR = 56f * legMul

            // PASS 1: Outline pass
            if (hasOutline) {
                val outStroke = pc.resetStroke(
                    color = lineColor,
                    width = wLegR + penW * 2f,
                    cap = Paint.Cap.ROUND,
                    join = Paint.Join.ROUND,
                    effect = boilEffect,
                )
                val outFill = pc.fillAndStroke.apply {
                    color = lineColor
                    style = Paint.Style.FILL_AND_STROKE
                    strokeWidth = penW * 2f
                    strokeJoin = Paint.Join.ROUND
                    pathEffect = boilEffect
                }
                canvas.drawPath(pLegR, outStroke)
                outStroke.strokeWidth = wArmR + penW * 2f
                canvas.drawPath(pArmR, outStroke)
                outStroke.strokeWidth = wLegL + penW * 2f
                canvas.drawPath(pLegL, outStroke)
                earPaths.forEach { canvas.drawPath(it, outFill) }
                canvas.drawPath(pTorso, outFill)
                outStroke.strokeWidth = wArmL + penW * 2f
                canvas.drawPath(pArmL, outStroke)
            }

            // PASS 2: Fill pass
            val fillStroke = pc.resetStroke(
                color = bodyColor,
                width = wLegR,
                cap = Paint.Cap.ROUND,
                join = Paint.Join.ROUND,
                effect = boilEffect,
            )
            val fillSolid = pc.resetFill(bodyColor, boilEffect)
            canvas.drawPath(pLegR, fillStroke)
            fillStroke.strokeWidth = wArmR
            canvas.drawPath(pArmR, fillStroke)
            fillStroke.strokeWidth = wLegL
            canvas.drawPath(pLegL, fillStroke)
            earPaths.forEach { canvas.drawPath(it, fillSolid) }
            canvas.drawPath(pTorso, fillSolid)
            fillStroke.strokeWidth = wArmL
            canvas.drawPath(pArmL, fillStroke)

            // PASS 3: Tapered Arm Overlap clipped to torso
            val showOverL = hasOutline && (if (mode34) resolvedArmL.x > 224f && resolvedArmL.y > 210f else resolvedArmL.x > 190f && resolvedArmL.y > 210f)
            val showOverR = hasOutline && !mode34 && resolvedArmR.x < 410f && resolvedArmR.y > 210f
            if (showOverL || showOverR) {
                canvas.save()
                canvas.clipPath(pTorso)
                val inkFill = pc.resetFill(lineColor, boilEffect)
                if (showOverL) {
                    fillStroke.strokeWidth = wArmL
                    canvas.drawPath(pArmL, fillStroke)
                    canvas.drawPath(buildTaperedArmInk(curveL, wArmL * 0.5f, penW, 0.34f, 0.22f), inkFill)
                }
                if (showOverR) {
                    fillStroke.strokeWidth = wArmR
                    canvas.drawPath(pArmR, fillStroke)
                    canvas.drawPath(buildTaperedArmInk(curveR, wArmR * 0.5f, penW, 0.22f, 0.34f), inkFill)
                }
                canvas.restore()
            }
        }

        // PASS 4: Face group (with lean, squash, head nod, and morph tracking)
        val fPivotX = if (mode34) 344f else 300f
        val fPivotY = if (isAlien) 154f else 140f
        canvas.save()
        canvas.translate(
            pose.lean * 0.9f + (anchors?.faceShiftX ?: 0f),
            pose.squash * 0.85f + eval.headNodY + (if (isAlien) 14f else 0f) + (anchors?.faceShiftY ?: 0f),
        )
        canvas.rotate(pose.lean * 0.16f, fPivotX, fPivotY)
        if (anchors != null && anchors.faceScale != 1f) {
            canvas.scale(anchors.faceScale, anchors.faceScale, fPivotX, fPivotY)
        }

        drawFace(canvas, mode34, eval, lineColor, boilEffect)
        // Draw stacked Aksesoris in clean back-to-front order (head -> mustache -> glasses)
        val orderedAcc = char.activeAccessories.sortedBy {
            when (it) {
                AccessoryType.NONE -> -1
                AccessoryType.BLUSH, AccessoryType.BANDAGE -> 0
                AccessoryType.MUSTACHE -> 1
                AccessoryType.MASK -> 2
                AccessoryType.EYEPATCH -> 3
                AccessoryType.GLASSES, AccessoryType.SUNGLASSES -> 4
                else -> 5 // head accessories (hat, helmet, crown, headband, headphones, etc.)
            }
        }
        orderedAcc.forEach { acc ->
            canvas.save()
            // Topi dan rambut tertinggal mengikuti gerak kepala
            if (acc.isHeadSlot) canvas.rotate(headSwing, fPivotX, fPivotY - 40f)
            drawAccessory(canvas, acc, mode34, lineColor, boilEffect)
            canvas.restore()
        }

        canvas.restore() // end face group

        // PASS 5: Hand prop attached to right (default) or left arm
        if (char.handProp != HandPropType.NONE) {
            val anchor = if (char.propOnLeftHand) resolvedArmL else resolvedArmR
            drawHandProp(canvas, char.handProp, anchor.x, anchor.y, lineColor, boilEffect)
        }

        // PASS 6: Character-attached Comic VFX (anger vein, sweat drop, !, ?)
        drawCharacterVfx(canvas, activeVfx, mode34, pose.lean, pose.squash, timeSec, flipped)

        canvas.restore() // end rigMove

        // PASS 7: Blue IK drag handles (only in editor mode for selected character)
        if (showHandles) {
            val hOuter = pc.resetStroke(RendererPalette.HANDLE_OUTER, 7f)
            val hFill = pc.resetFill(RendererPalette.HANDLE_FILL)
            val hStroke = pc.resetStrokeAlt(Color.WHITE, 4f)
            val headDotX = (anchors?.headTopX ?: if (mode34) 316f else 300f) + pose.lean + pose.bodyX
            val headDotY = (anchors?.headTopY ?: 58f) + pose.squash + pose.bodyY
            val dots = listOf(
                Vec2(headDotX, headDotY),
                Vec2(resolvedArmL.x + pose.bodyX, resolvedArmL.y + pose.bodyY),
                Vec2(resolvedArmR.x + pose.bodyX, resolvedArmR.y + pose.bodyY),
                Vec2(resolvedLegL.x + pose.bodyX, resolvedLegL.y + pose.bodyY),
                Vec2(resolvedLegR.x + pose.bodyX, resolvedLegR.y + pose.bodyY),
            )
            for (d in dots) {
                canvas.drawCircle(d.x, d.y, 17f, hOuter)
                canvas.drawCircle(d.x, d.y, 16f, hFill)
                canvas.drawCircle(d.x, d.y, 16f, hStroke)
            }
        }

        canvas.restore() // end flip
    }

    fun getBackgroundResId(preset: BackgroundPreset): Int? = when (preset) {
        BackgroundPreset.KAMAR -> com.example.R.drawable.img_bg_kamar_1798470520605
        BackgroundPreset.WARUNG -> com.example.R.drawable.img_bg_warung_1798470521105
        BackgroundPreset.JALAN -> com.example.R.drawable.img_bg_jalan_1798470520690
        else -> null
    }
}
