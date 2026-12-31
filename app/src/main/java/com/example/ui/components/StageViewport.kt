package com.example.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import com.example.model.DrawStroke
import com.example.model.StudioTab
import com.example.model.Vec2
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.CameraPreset
import com.example.rig.CaptionTypefaceLoader
import com.example.rig.CharacterCanvasRenderer
import com.example.rig.RigAnimator
import com.example.rig.StagePropRenderer
import com.example.rig.getCaptionBoundsInStage
import com.example.ui.pushStrokes
import com.example.ui.StudioUiState
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.ScrimHeavy
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.TextPrimary
import kotlin.math.atan2
import kotlin.math.hypot

@Composable
fun StageViewport(
    uiState: StudioUiState,
    onSelectCharacter: (String) -> Unit,
    onMoveCharacter: (String, Float, Float) -> Unit,
    onDragHandle: (String, Float, Float) -> Unit,
    onSelectSticker: (String?) -> Unit,
    onMoveSticker: (String, Float, Float) -> Unit,
    onTransformSticker: (String, Float, Float) -> Unit,
    onSelectProp: (String?) -> Unit = {},
    onMoveProp: (String, Float, Float) -> Unit = { _, _, _ -> },
    onTransformProp: (String, Float, Float) -> Unit = { _, _, _ -> },
    onSelectCaption: (Boolean) -> Unit = {},
    onMoveCaption: (Float, Float) -> Unit = { _, _ -> },
    onTransformCamera: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onExitCameraMode: () -> Unit = {},
    onTapEmpty: () -> Unit = {},
    onDrawStroke: (DrawStroke) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val handleHitRadiusPx = with(density) { 40.dp.toPx() }
    val titleTypeface: Typeface? = remember {
        runCatching { ResourcesCompat.getFont(context, R.font.space_grotesk) }.getOrNull()
    }
    val captionFonts = remember { CaptionTypefaceLoader.loadAll(context) }

    // Keep latest state inside gesture lambdas WITHOUT restarting pointerInput every frame!
    val latestUiState by rememberUpdatedState(uiState)
    val latestOnSelect by rememberUpdatedState(onSelectCharacter)
    val latestOnMove by rememberUpdatedState(onMoveCharacter)
    val latestOnDragHandle by rememberUpdatedState(onDragHandle)
    val latestOnSelectSticker by rememberUpdatedState(onSelectSticker)
    val latestOnMoveSticker by rememberUpdatedState(onMoveSticker)
    val latestOnTransformSticker by rememberUpdatedState(onTransformSticker)
    val latestOnSelectProp by rememberUpdatedState(onSelectProp)
    val latestOnMoveProp by rememberUpdatedState(onMoveProp)
    val latestOnTransformProp by rememberUpdatedState(onTransformProp)
    val latestOnSelectCaption by rememberUpdatedState(onSelectCaption)
    val latestOnMoveCaption by rememberUpdatedState(onMoveCaption)
    val latestOnTransformCamera by rememberUpdatedState(onTransformCamera)
    val latestOnTapEmpty by rememberUpdatedState(onTapEmpty)
    val latestOnDrawStroke by rememberUpdatedState(onDrawStroke)

    val isDrawMode = uiState.activeTab == StudioTab.DRAW && uiState.isToolDrawerOpen && !uiState.isPlaying
    var liveStroke by remember(isDrawMode) { mutableStateOf<DrawStroke?>(null) }
    var pushPreview by remember(isDrawMode) { mutableStateOf<List<DrawStroke>?>(null) }

    val scene = uiState.effectiveSceneForStage
    val aspect = uiState.project.aspectMode
    val selectedChar = scene.characters.firstOrNull { it.id == uiState.selectedCharId } ?: scene.characters.firstOrNull()
    val selectedProp = scene.props.firstOrNull { it.id == uiState.selectedPropId }

    var activeHandle by remember { mutableStateOf<String?>(null) }
    var draggingBodyCharId by remember { mutableStateOf<String?>(null) }
    var draggingStickerId by remember { mutableStateOf<String?>(null) }
    var transformingStickerId by remember { mutableStateOf<String?>(null) }
    var draggingPropId by remember { mutableStateOf<String?>(null) }
    var transformingPropId by remember { mutableStateOf<String?>(null) }
    var draggingCaption by remember { mutableStateOf(false) }

    val stageCd = stringResource(R.string.cd_stage_canvas)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBg),
        contentAlignment = Alignment.Center,
    ) {
        // Tapping empty outer margin around the stage card returns to the collapsed default view
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { latestOnTapEmpty() }
                }
                .testTag("stage_outer_empty_area"),
        )

        val availW = (maxWidth - 16.dp).coerceAtLeast(1.dp)
        val availH = (maxHeight - 12.dp).coerceAtLeast(1.dp)
        val ratio = aspect.widthRatio / aspect.heightRatio
        val fitByWidth = (availW / availH) < ratio

        val isCameraInteractive = uiState.isCameraMode && !uiState.isPlaying

        val stageBoxModifier = Modifier
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .then(
                if (fitByWidth) {
                    Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = false)
                } else {
                    Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = true)
                },
            )
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = if (isCameraInteractive) 2.dp else 1.5.dp,
                color = if (isCameraInteractive) HandleSky else StudioOutline,
                shape = RoundedCornerShape(14.dp),
            )
            .testTag("stage_canvas")
            .semantics { contentDescription = stageCd }

        val ink = remember { InkController() }
        val canvasGestureModifier = if (isCameraInteractive) {
            Modifier
                .fillMaxSize()
                .pointerInput("camera_mode") {
                    detectTransformGestures { _, pan, zoom, rotation ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        latestOnTransformCamera(pan.x / w, pan.y / h, zoom, rotation)
                    }
                }
        } else if (isDrawMode) {
            Modifier
                .fillMaxSize()
                .pointerInput("draw_mode") {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val brush = latestUiState.brush
                        val currentScene = latestUiState.effectiveSceneForStage
                        fun toPoint(x: Float, y: Float): Vec2 {
                            val world = CharacterCanvasRenderer.stageToWorldPoint(x, y, w, h, currentScene)
                            return Vec2(world.x / w, world.y / h)
                        }
                        val useInk = latestUiState.brush.let { it.frontBuffer && it.brush in listOf("line", "pencil", "marker") && !it.eraser && !it.fill && !it.push }
                        val bucket = brush.fill && !brush.eraser
                        val pushing = brush.push && !brush.eraser
                        val o = CharacterCanvasRenderer.stageToWorldPoint(0f, 0f, w, h, currentScene)
                        val p = CharacterCanvasRenderer.stageToWorldPoint(100f, 0f, w, h, currentScene)
                        val zoom = 100f / hypot(p.x - o.x, p.y - o.y).coerceAtLeast(0.001f)
                        val inkRadius = brush.width * minOf(w, h) * zoom / 2f
                        val argb = brush.colorHex.toInt()
                        var inkX = down.position.x
                        var inkY = down.position.y
                        fun inkTo(x: Float, y: Float) {
                            if (!useInk) return
                            ink.draw(
                                floatArrayOf(
                                    inkX, inkY, x, y, inkRadius,
                                    (argb shr 16 and 255) / 255f, (argb shr 8 and 255) / 255f, (argb and 255) / 255f,
                                    when (brush.brush) { "pencil" -> 1f; "marker" -> 2f; else -> 0f },
                                ),
                            )
                            inkX = x
                            inkY = y
                        }
                        inkTo(inkX, inkY)
                        val points = mutableListOf(toPoint(down.position.x, down.position.y))
                        var last = down.position
                        var finger = down.position
                        val stabilizer = com.example.rig.StrokeStabilizer(
                            down.position.x, down.position.y, if (brush.eraser) 0f else brush.stabilizer,
                        )
                        var stroke = DrawStroke(
                            points = points.toList(),
                            colorHex = brush.colorHex,
                            width = brush.width,
                            brush = if (bucket) "fill" else if (pushing) "push" else brush.brush,
                            layer = currentScene.activeLayer(brush.layer).id,
                            lock = !bucket && !pushing && brush.alphaLock && brush.brush != "water" && brush.brush != "smudge",
                        )
                        if (!brush.eraser && !bucket && !pushing) liveStroke = stroke
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            finger = change.position
                            if (hypot(finger.x - last.x, finger.y - last.y) < 3f) continue
                            last = finger
                            stabilizer.move(finger.x, finger.y)
                            inkTo(stabilizer.x, stabilizer.y)
                            points.add(toPoint(stabilizer.x, stabilizer.y))
                            stroke = stroke.copy(points = points.toList())
                            if (!brush.eraser && !bucket && !pushing) liveStroke = stroke
                            val layer = currentScene.activeLayer(brush.layer)
                            if (pushing && !layer.hidden) {
                                // Cukup geseran terakhir, di atas hasil sebelumnya
                                pushPreview = pushStrokes(
                                    pushPreview ?: currentScene.strokes,
                                    layer.id,
                                    stroke.copy(points = points.takeLast(2)),
                                    w / h,
                                    brush.width,
                                )
                            }
                        }
                        val tail = stabilizer.finish(finger.x, finger.y)
                        if (tail.isNotEmpty()) {
                            points.addAll(tail.map { toPoint(it.first, it.second) })
                            stroke = stroke.copy(points = points.toList())
                        }
                        latestOnDrawStroke(if (bucket) stroke.copy(points = stroke.points.take(1)) else stroke)
                        if (useInk) ink.clear()
                        liveStroke = null
                        pushPreview = null
                    }
                }
        } else {
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { tap ->
                    val currentScene = latestUiState.effectiveSceneForStage
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    // 0) Check screen-space animated caption/bubble first!
                    if (!latestUiState.isPlaying && currentScene.caption.isNotBlank()) {
                        val capBounds = getCaptionBoundsInStage(w, h, currentScene, titleTypeface, captionFonts)
                        if (capBounds != null && capBounds.contains(tap.x, tap.y)) {
                            latestOnSelectCaption(true)
                            return@detectTapGestures
                        }
                    }
                    val worldTap = CharacterCanvasRenderer.stageToWorldPoint(tap.x, tap.y, w, h, currentScene)
                    val baseSize = CharacterCanvasRenderer.getStickerBaseSize(w, h)
                    // Check stickers next (top-most first)
                    val hitSticker = currentScene.stickers.asReversed().firstOrNull { stk ->
                        val hitR = (baseSize * stk.scale * 0.68f).coerceAtLeast(28f)
                        hypot(worldTap.x - stk.posX * w, worldTap.y - stk.posY * h) <= hitR
                    }
                    if (hitSticker != null) {
                        latestOnSelectProp(null)
                        latestOnSelectSticker(hitSticker.id)
                        return@detectTapGestures
                    }
                    latestOnSelectSticker(null)
                    latestOnSelectCaption(false)

                    val propBaseSize = StagePropRenderer.getPropBaseSize(w, h)
                    // Check front-of-character props next
                    val hitFrontProp = currentScene.props.asReversed().firstOrNull { pr ->
                        !pr.behindCharacters &&
                            hypot(worldTap.x - pr.posX * w, worldTap.y - pr.posY * h) <= (propBaseSize * pr.scale * 0.54f).coerceAtLeast(28f)
                    }
                    if (hitFrontProp != null) {
                        latestOnSelectProp(hitFrontProp.id)
                        return@detectTapGestures
                    }

                    val baseRigH = minOf(w * 0.92f, h * 0.72f)
                    val hit = currentScene.characters.asReversed().firstOrNull { ch ->
                        val drawScale = (baseRigH / CharacterCanvasRenderer.RIG_VIEW_H) * ch.scale
                        val cx = ch.posX * w
                        val cy = ch.posY * h - 275f * drawScale
                        val rx = 185f * drawScale
                        val ry = 310f * drawScale
                        kotlin.math.abs(worldTap.x - cx) <= rx && kotlin.math.abs(worldTap.y - cy) <= ry
                    }
                    if (hit != null) {
                        latestOnSelectProp(null)
                        latestOnSelect(hit.id)
                        return@detectTapGestures
                    }

                    // Check behind-character props last
                    val hitBehindProp = currentScene.props.asReversed().firstOrNull { pr ->
                        pr.behindCharacters &&
                            hypot(worldTap.x - pr.posX * w, worldTap.y - pr.posY * h) <= (propBaseSize * pr.scale * 0.54f).coerceAtLeast(28f)
                    }
                    if (hitBehindProp != null) {
                        latestOnSelectProp(hitBehindProp.id)
                    } else {
                        latestOnSelectProp(null)
                        latestOnTapEmpty()
                    }
                }
            }
            .pointerInput(handleHitRadiusPx) {
                detectDragGestures(
                    onDragStart = { start ->
                        val st = latestUiState
                        val currentScene = st.effectiveSceneForStage
                        val currentSelected = currentScene.characters.firstOrNull { it.id == st.selectedCharId }
                            ?: currentScene.characters.firstOrNull()
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val worldStart = CharacterCanvasRenderer.stageToWorldPoint(start.x, start.y, w, h, currentScene)
                        val baseSize = CharacterCanvasRenderer.getStickerBaseSize(w, h)

                        activeHandle = null
                        draggingBodyCharId = null
                        draggingStickerId = null
                        transformingStickerId = null
                        draggingPropId = null
                        transformingPropId = null
                        draggingCaption = false

                        // 0) Check screen-space animated caption/bubble first!
                        if (!st.isPlaying && currentScene.caption.isNotBlank()) {
                            val capBounds = getCaptionBoundsInStage(w, h, currentScene, titleTypeface, captionFonts)
                            if (capBounds != null && capBounds.contains(start.x, start.y)) {
                                latestOnSelectCaption(true)
                                draggingCaption = true
                                return@detectDragGestures
                            }
                        }

                        // 1) Check selected prop's corner scale+rotate handle!
                        val selProp = if (!st.isPlaying) {
                            st.selectedPropId?.let { id ->
                                currentScene.props.firstOrNull { it.id == id }
                            }
                        } else null
                        if (selProp != null) {
                            val hPos = StagePropRenderer.getPropHandleInStage(w, h, selProp, currentScene)
                            if (hypot(start.x - hPos.x, start.y - hPos.y) <= handleHitRadiusPx) {
                                transformingPropId = selProp.id
                                return@detectDragGestures
                            }
                        }

                        // 1b) Check selected sticker's corner scale+rotate handle first!
                        val selSticker = if (!st.isPlaying) {
                            st.selectedStickerId?.let { id ->
                                currentScene.stickers.firstOrNull { it.id == id }
                            }
                        } else null
                        if (selSticker != null) {
                            val hPos = CharacterCanvasRenderer.getStickerHandleInStage(w, h, selSticker, currentScene)
                            if (hypot(start.x - hPos.x, start.y - hPos.y) <= handleHitRadiusPx) {
                                transformingStickerId = selSticker.id
                                return@detectDragGestures
                            }
                        }

                        // 2) Check sticker body (top-most first)
                        val hitSticker = if (!st.isPlaying) {
                            currentScene.stickers.asReversed().firstOrNull { stk ->
                                val hitR = (baseSize * stk.scale * 0.68f).coerceAtLeast(28f)
                                hypot(worldStart.x - stk.posX * w, worldStart.y - stk.posY * h) <= hitR
                            }
                        } else null
                        if (hitSticker != null) {
                            latestOnSelectProp(null)
                            latestOnSelectSticker(hitSticker.id)
                            draggingStickerId = hitSticker.id
                            return@detectDragGestures
                        }

                        val propBaseSize = StagePropRenderer.getPropBaseSize(w, h)
                        // 2b) Check front props (above characters)
                        val hitFrontProp = if (!st.isPlaying) {
                            currentScene.props.asReversed().firstOrNull { pr ->
                                !pr.behindCharacters &&
                                    hypot(worldStart.x - pr.posX * w, worldStart.y - pr.posY * h) <= (propBaseSize * pr.scale * 0.54f).coerceAtLeast(28f)
                            }
                        } else null
                        if (hitFrontProp != null) {
                            latestOnSelectProp(hitFrontProp.id)
                            draggingPropId = hitFrontProp.id
                            return@detectDragGestures
                        }

                        // 3) Check character IK handles
                        if (currentSelected != null && st.showHandles && !st.isPlaying && st.selectedStickerId == null && st.selectedPropId == null) {
                            val eval = RigAnimator.evaluate(
                                currentSelected,
                                st.animTimeSec * currentScene.animSpeed * currentSelected.animSpeed,
                            )
                            val handles = CharacterCanvasRenderer.getHandlePositionsInStage(
                                w,
                                h,
                                currentSelected,
                                eval,
                                currentScene,
                            )
                            val hitHandle = handles.entries.minByOrNull { (_, pt) ->
                                hypot(start.x - pt.x, start.y - pt.y)
                            }
                            if (hitHandle != null && hypot(start.x - hitHandle.value.x, start.y - hitHandle.value.y) <= handleHitRadiusPx) {
                                activeHandle = hitHandle.key
                                return@detectDragGestures
                            }
                        }

                        // 4) Move character body (bounding-box hit-test so empty drag won't grab distant characters)
                        val baseRigH = minOf(w * 0.92f, h * 0.72f)
                        val hitChar = currentScene.characters.asReversed().firstOrNull { ch ->
                            val drawScale = (baseRigH / CharacterCanvasRenderer.RIG_VIEW_H) * ch.scale
                            val cx = ch.posX * w
                            val cy = ch.posY * h - 275f * drawScale
                            val rx = 185f * drawScale
                            val ry = 310f * drawScale
                            kotlin.math.abs(worldStart.x - cx) <= rx && kotlin.math.abs(worldStart.y - cy) <= ry
                        }
                        if (hitChar != null) {
                            latestOnSelectSticker(null)
                            latestOnSelectProp(null)
                            latestOnSelect(hitChar.id)
                            draggingBodyCharId = hitChar.id
                        } else if (!st.isPlaying) {
                            // 5) Check behind-character props last (so props behind a char can still be dragged easily!)
                            val hitBehindProp = currentScene.props.asReversed().firstOrNull { pr ->
                                pr.behindCharacters &&
                                    hypot(worldStart.x - pr.posX * w, worldStart.y - pr.posY * h) <= (propBaseSize * pr.scale * 0.54f).coerceAtLeast(28f)
                            }
                            if (hitBehindProp != null) {
                                latestOnSelectProp(hitBehindProp.id)
                                draggingPropId = hitBehindProp.id
                            }
                        }
                    },
                    onDragEnd = {
                        activeHandle = null
                        draggingBodyCharId = null
                        draggingStickerId = null
                        transformingStickerId = null
                        draggingPropId = null
                        transformingPropId = null
                        draggingCaption = false
                    },
                    onDragCancel = {
                        activeHandle = null
                        draggingBodyCharId = null
                        draggingStickerId = null
                        transformingStickerId = null
                        draggingPropId = null
                        transformingPropId = null
                        draggingCaption = false
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val st = latestUiState
                        val currentScene = st.effectiveSceneForStage
                        val currentSelected = currentScene.characters.firstOrNull { it.id == st.selectedCharId }
                            ?: currentScene.characters.firstOrNull()
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()

                        if (draggingCaption) {
                            val style = currentScene.captionStyle
                            latestOnMoveCaption(
                                (style.posX + dragAmount.x / w).coerceIn(0.08f, 0.92f),
                                (style.posY + dragAmount.y / h).coerceIn(0.06f, 0.95f),
                            )
                            return@detectDragGestures
                        }

                        val trPropId = transformingPropId
                        if (trPropId != null) {
                            val pr = currentScene.props.firstOrNull { it.id == trPropId } ?: return@detectDragGestures
                            val curWorld = CharacterCanvasRenderer.stageToWorldPoint(change.position.x, change.position.y, w, h, currentScene)
                            val cx = pr.posX * w
                            val cy = pr.posY * h
                            val dist = hypot(curWorld.x - cx, curWorld.y - cy)
                            val baseHalf = StagePropRenderer.getPropBaseSize(w, h) * 0.56f * 1.4142f
                            val newScale = (dist / baseHalf.coerceAtLeast(24f)).coerceIn(0.35f, 3.0f)
                            val angleDeg = Math.toDegrees(atan2((curWorld.y - cy).toDouble(), (curWorld.x - cx).toDouble())).toFloat() - 45f
                            latestOnTransformProp(trPropId, newScale, angleDeg)
                            return@detectDragGestures
                        }

                        val mvPropId = draggingPropId
                        if (mvPropId != null) {
                            val pr = currentScene.props.firstOrNull { it.id == mvPropId } ?: return@detectDragGestures
                            val prevWorld = CharacterCanvasRenderer.stageToWorldPoint(change.position.x - dragAmount.x, change.position.y - dragAmount.y, w, h, currentScene)
                            val curWorld = CharacterCanvasRenderer.stageToWorldPoint(change.position.x, change.position.y, w, h, currentScene)
                            latestOnMoveProp(
                                mvPropId,
                                pr.posX + (curWorld.x - prevWorld.x) / w,
                                pr.posY + (curWorld.y - prevWorld.y) / h,
                            )
                            return@detectDragGestures
                        }

                        val trId = transformingStickerId
                        if (trId != null) {
                            val stk = currentScene.stickers.firstOrNull { it.id == trId } ?: return@detectDragGestures
                            val curWorld = CharacterCanvasRenderer.stageToWorldPoint(change.position.x, change.position.y, w, h, currentScene)
                            val cx = stk.posX * w
                            val cy = stk.posY * h
                            val dist = hypot(curWorld.x - cx, curWorld.y - cy)
                            val baseHalf = CharacterCanvasRenderer.getStickerBaseSize(w, h) * 0.62f * 1.4142f
                            val newScale = (dist / baseHalf.coerceAtLeast(24f)).coerceIn(0.4f, 2.8f)
                            val angleDeg = Math.toDegrees(atan2((curWorld.y - cy).toDouble(), (curWorld.x - cx).toDouble())).toFloat() - 45f
                            latestOnTransformSticker(trId, newScale, angleDeg)
                            return@detectDragGestures
                        }

                        val mvStkId = draggingStickerId
                        if (mvStkId != null) {
                            val stk = currentScene.stickers.firstOrNull { it.id == mvStkId } ?: return@detectDragGestures
                            val prevWorld = CharacterCanvasRenderer.stageToWorldPoint(change.position.x - dragAmount.x, change.position.y - dragAmount.y, w, h, currentScene)
                            val curWorld = CharacterCanvasRenderer.stageToWorldPoint(change.position.x, change.position.y, w, h, currentScene)
                            latestOnMoveSticker(
                                mvStkId,
                                stk.posX + (curWorld.x - prevWorld.x) / w,
                                stk.posY + (curWorld.y - prevWorld.y) / h,
                            )
                            return@detectDragGestures
                        }

                        val hId = activeHandle
                        if (hId != null && currentSelected != null) {
                            val local = CharacterCanvasRenderer.stagePointToRigLocal(
                                change.position.x,
                                change.position.y,
                                w,
                                h,
                                currentSelected,
                                currentScene,
                            )
                            latestOnDragHandle(hId, local.x, local.y)
                        } else {
                            val cId = draggingBodyCharId ?: currentSelected?.id ?: return@detectDragGestures
                            val ch = currentScene.characters.firstOrNull { it.id == cId } ?: return@detectDragGestures
                            val prevWorld = CharacterCanvasRenderer.stageToWorldPoint(
                                change.position.x - dragAmount.x,
                                change.position.y - dragAmount.y,
                                w,
                                h,
                                currentScene,
                            )
                            val curWorld = CharacterCanvasRenderer.stageToWorldPoint(
                                change.position.x,
                                change.position.y,
                                w,
                                h,
                                currentScene,
                            )
                            latestOnMove(
                                cId,
                                ch.posX + (curWorld.x - prevWorld.x) / w,
                                ch.posY + (curWorld.y - prevWorld.y) / h,
                            )
                        }
                    },
                )
            }
        }

        val fastInk = isDrawMode && uiState.brush.frontBuffer && uiState.brush.brush in listOf("line", "pencil", "marker") &&
            !uiState.brush.eraser && !uiState.brush.fill && !uiState.brush.push && android.os.Build.VERSION.SDK_INT >= 29

        Box(modifier = stageBoxModifier) {
            // Diletakkan sebelum Canvas supaya sentuhan tetap diterima Canvas; tampilannya tetap di atas
            if (fastInk) FrontInkOverlay(ink, Modifier.matchParentSize())
            Canvas(modifier = canvasGestureModifier) {
                drawIntoCanvas { canvas ->
                    CharacterCanvasRenderer.renderSceneWithTransition(
                        canvas = canvas.nativeCanvas,
                        stageW = size.width,
                        stageH = size.height,
                        scene = pushPreview?.let { scene.copy(strokes = it) }
                            ?: liveStroke?.let { scene.copy(strokes = scene.strokes + it) } ?: scene,
                        timeSec = uiState.animTimeSec,
                        bgBitmap = uiState.bgBitmap,
                        audioMouth = uiState.liveMouth,
                        audioNodY = uiState.liveNodY,
                        selectedCharId = selectedChar?.id,
                        showHandles = uiState.showHandles && !uiState.isPlaying,
                        boilSeed = uiState.boilSeed,
                        isExport = false,
                        titleTypeface = titleTypeface,
                        selectedStickerId = if (uiState.isPlaying) null else uiState.selectedStickerId,
                        transition = uiState.activeTransitionType,
                        transitionProgress = uiState.activeTransitionProgress,
                        prevScene = uiState.prevSceneEndSnapshot,
                        prevBgBitmap = uiState.prevBgBitmap,
                        prevTimeSec = uiState.prevSceneEndTimeSec,
                        captionFonts = captionFonts,
                        selectedCaption = !uiState.isPlaying && uiState.selectedCaption,
                        captionTimeSec = uiState.captionPreviewTimeSec ?: uiState.animTimeSec,
                        isPreviewingCaption = uiState.isPlaying || uiState.captionPreviewTimeSec != null,
                        selectedPropId = if (uiState.isPlaying) null else uiState.selectedPropId,
                    )
                }
            }

            // Cinema viewfinder overlay while in Camera Mode
            if (isCameraInteractive) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val gridColor = Color.White.copy(alpha = 0.22f)
                    drawLine(gridColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), strokeWidth = 1.dp.toPx())
                    drawLine(gridColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), strokeWidth = 1.dp.toPx())
                    drawLine(gridColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), strokeWidth = 1.dp.toPx())
                    drawLine(gridColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), strokeWidth = 1.dp.toPx())

                    val bLen = minOf(size.width, size.height) * 0.08f
                    val pad = 10.dp.toPx()
                    val stroke = 2.5.dp.toPx()
                    // Top-left
                    drawLine(HandleSky, Offset(pad, pad), Offset(pad + bLen, pad), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(HandleSky, Offset(pad, pad), Offset(pad, pad + bLen), strokeWidth = stroke, cap = StrokeCap.Round)
                    // Top-right
                    drawLine(HandleSky, Offset(size.width - pad, pad), Offset(size.width - pad - bLen, pad), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(HandleSky, Offset(size.width - pad, pad), Offset(size.width - pad, pad + bLen), strokeWidth = stroke, cap = StrokeCap.Round)
                    // Bottom-left
                    drawLine(HandleSky, Offset(pad, size.height - pad), Offset(pad + bLen, size.height - pad), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(HandleSky, Offset(pad, size.height - pad), Offset(pad, size.height - pad - bLen), strokeWidth = stroke, cap = StrokeCap.Round)
                    // Bottom-right
                    drawLine(HandleSky, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - bLen, size.height - pad), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(HandleSky, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - bLen), strokeWidth = stroke, cap = StrokeCap.Round)
                }
            }

            // Compact floating HUD badge top-left (auto-hides during playback or when nothing is selected)
            if (isCameraInteractive) {
                Surface(
                    color = ScrimHeavy,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clickable(onClick = onExitCameraMode)
                        .testTag("camera_mode_hud_badge"),
                ) {
                    Text(
                        text = "Mode Kamera · Geser & Cubit · Selesai",
                        style = MaterialTheme.typography.labelMedium,
                        color = HandleSky,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            } else if (uiState.selectedCaption && !uiState.isPlaying && scene.caption.isNotBlank()) {
                Surface(
                    color = ScrimHeavy,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = "Subtitle · Geser bebas",
                        style = MaterialTheme.typography.labelMedium,
                        color = SketchYellow,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            } else if (selectedProp != null && !uiState.isPlaying) {
                Surface(
                    color = ScrimHeavy,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = "${selectedProp.label} · ${if (selectedProp.behindCharacters) "Belakang" else "Depan"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SketchYellow,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            } else if (selectedChar != null && uiState.showHandles && !uiState.isPlaying && !uiState.isToolDrawerOpen && uiState.selectedStickerId == null) {
                Surface(
                    color = ScrimHeavy.copy(alpha = 0.76f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color(selectedChar.bodyColorHex)),
                        )
                        Text(
                            text = "${selectedChar.name} · ${selectedChar.anim.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Recording / Camera badge top-right
            if (uiState.isRecording || !scene.isCameraDefault) {
                Surface(
                    color = if (uiState.isRecording) ElectricCoral else SketchYellow,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (uiState.isRecording) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }
                        Text(
                            text = if (uiState.isRecording) "REC" else "CAM %.1fx".format(scene.camZoom),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (uiState.isRecording) Color.White else OnSketchYellow,
                        )
                    }
                }
            }
        }
    }
}
