package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PanToolAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BodyMorph
import com.example.model.BodySculpt
import com.example.model.BodyShapePreset
import com.example.model.BodyStyle
import com.example.model.CharacterState
import com.example.model.EarStyle
import com.example.model.SculptHandle
import com.example.model.Vec2
import com.example.model.randomBodyMorph
import com.example.rig.BodyMorphGeometry
import com.example.rig.CharacterCanvasRenderer
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.ScrimHeavy
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.hypot

private enum class SculptCanvasMode(val label: String) {
    POINTS("Titik"),
    DRAW("Gambar"),
    PREVIEW("Lihat"),
}

/**
 * Full-screen mobile-first interactive character shape editor combining:
 * 1) 10-point clay sculpt handles directly on the live character silhouette (with optional symmetry)
 * 2) Freehand closed-silhouette drawing (auto-closed & Chaikin-smoothed into an animatable body)
 * 3) Proportion sliders (head, shoulders, belly, torso height, limb thickness & length)
 * 4) Custom ear/horn/antenna styles, presets, and randomize button
 */
@Composable
fun FreeformBodyEditorDialog(
    character: CharacterState,
    onApply: (CharacterState) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(character.id) { mutableStateOf(character) }
    var canvasMode by remember { mutableStateOf(SculptCanvasMode.POINTS) }
    var panelTab by remember { mutableIntStateOf(0) }
    var symmetry by remember { mutableStateOf(true) }
    var activeHandle by remember { mutableStateOf<SculptHandle?>(null) }
    var previewTimeSec by remember { mutableFloatStateOf(0f) }

    // Raw finger stroke while drawing a freehand body silhouette
    val liveDrawPts = remember { mutableStateListOf<Vec2>() }

    // Gentle idle animation loop only when viewing clean animated preview
    LaunchedEffect(canvasMode) {
        if (canvasMode != SculptCanvasMode.PREVIEW) {
            previewTimeSec = 0f
            return@LaunchedEffect
        }
        val startNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                previewTimeSec = (now - startNanos) / 1_000_000_000f
            }
        }
    }

    val latestDraft by rememberUpdatedState(draft)
    val latestSymmetry by rememberUpdatedState(symmetry)
    val density = LocalDensity.current
    val hitRadiusPx = with(density) { 28.dp.toPx() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = StudioBg,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Compact Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioSurface)
                        .border(width = 1.dp, color = StudioOutline.copy(alpha = 0.45f))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("body_editor_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup",
                            tint = TextSecondary,
                        )
                    }
                    Text(
                        text = "Bentuk Bebas",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            draft = draft.copy(
                                morph = randomBodyMorph(),
                            )
                        },
                        modifier = Modifier.testTag("body_editor_random"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Acak bentuk",
                            tint = HandleSky,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            liveDrawPts.clear()
                            draft = draft.copy(morph = BodyMorph())
                        },
                        modifier = Modifier.testTag("body_editor_reset"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reset bentuk",
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Button(
                        onClick = { onApply(draft) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SketchYellow,
                            contentColor = OnSketchYellow,
                        ),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .heightIn(min = 38.dp)
                            .testTag("body_editor_save"),
                    ) {
                        Text(
                            text = "Simpan",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }

                // Interactive Preview Canvas (owns ~48% of screen height for comfortable thumb sculpting/drawing)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(StudioSurfaceHighest)
                        .border(width = 1.dp, color = StudioOutline.copy(alpha = 0.4f)),
                ) {
                    val isFlipped = draft.view.isFlipped
                    val mode34 = draft.view.is34

                    val canvasModifier = when (canvasMode) {
                        SculptCanvasMode.POINTS -> Modifier
                            .fillMaxSize()
                            .pointerInput("sculpt_points") {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    val (scale, offX, offY) = CharacterCanvasRenderer.getEditorPreviewTransform(w, h)
                                    val curChar = latestDraft
                                    val flipped = curChar.view.isFlipped
                                    val is34 = curChar.view.is34
                                    val positions = BodyMorphGeometry.getSculptHandlePositions(curChar, is34)

                                    fun toScreen(rx: Float, ry: Float): Offset {
                                        val lx = if (flipped) 600f - rx else rx
                                        return Offset(offX + lx * scale, offY + ry * scale)
                                    }

                                    fun toRig(pos: Offset): Vec2 {
                                        val rawX = (pos.x - offX) / scale
                                        val rawY = (pos.y - offY) / scale
                                        return Vec2(if (flipped) 600f - rawX else rawX, rawY)
                                    }

                                    val hit = SculptHandle.entries.minByOrNull { handle ->
                                        val p = positions[handle] ?: Vec2(handle.baseX, handle.baseY)
                                        val sp = toScreen(p.x, p.y)
                                        hypot(down.position.x - sp.x, down.position.y - sp.y)
                                    }
                                    val hitDist = hit?.let { handle ->
                                        val p = positions[handle] ?: Vec2(handle.baseX, handle.baseY)
                                        val sp = toScreen(p.x, p.y)
                                        hypot(down.position.x - sp.x, down.position.y - sp.y)
                                    } ?: Float.MAX_VALUE

                                    if (hit == null || hitDist > hitRadiusPx) return@awaitEachGesture
                                    down.consume()
                                    activeHandle = hit
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) break
                                        change.consume()
                                        val rigPt = toRig(change.position)
                                        val delta = BodyMorphGeometry.handleDeltaFromRigPos(hit, rigPt.x, rigPt.y, is34)
                                        val prev = latestDraft
                                        draft = prev.copy(
                                            morph = prev.morph.copy(
                                                sculpt = prev.morph.sculpt.with(hit, delta, latestSymmetry),
                                            ),
                                        )
                                    }
                                    activeHandle = null
                                }
                            }
                            .testTag("sculpt_canvas")
                        SculptCanvasMode.DRAW -> Modifier
                            .fillMaxSize()
                            .pointerInput("draw_silhouette") {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    down.consume()
                                    liveDrawPts.clear()
                                    liveDrawPts.add(Vec2(down.position.x, down.position.y))
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) break
                                        change.consume()
                                        val last = liveDrawPts.lastOrNull()
                                        if (last == null || hypot(change.position.x - last.x, change.position.y - last.y) >= 4f) {
                                            liveDrawPts.add(Vec2(change.position.x, change.position.y))
                                        }
                                    }
                                    val normalized = BodyMorphGeometry.smoothAndNormalizeDrawnOutline(liveDrawPts.toList())
                                    if (normalized.size >= 6) {
                                        val prev = latestDraft
                                        draft = prev.copy(
                                            morph = prev.morph.copy(
                                                customOutline = normalized,
                                                sculpt = BodySculpt(),
                                            ),
                                        )
                                    }
                                    liveDrawPts.clear()
                                }
                            }
                            .testTag("draw_silhouette_canvas")
                        SculptCanvasMode.PREVIEW -> Modifier.fillMaxSize()
                    }

                    Canvas(modifier = canvasModifier) {
                        val (scale, offX, offY) = CharacterCanvasRenderer.getEditorPreviewTransform(size.width, size.height)
                        // Soft subtle studio grid
                        val gridStep = 28.dp.toPx()
                        val gridColor = StudioOutline.copy(alpha = 0.22f)
                        var gx = gridStep
                        while (gx < size.width) {
                            drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                            gx += gridStep
                        }
                        var gy = gridStep
                        while (gy < size.height) {
                            drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                            gy += gridStep
                        }

                        // Symmetry axis guide when sculpting symmetrically
                        if (canvasMode == SculptCanvasMode.POINTS && symmetry) {
                            val centerRigX = if (mode34) 316f else 300f
                            val lx = if (isFlipped) 600f - centerRigX else centerRigX
                            val ax = offX + lx * scale
                            drawLine(
                                color = SketchYellow.copy(alpha = 0.35f),
                                start = Offset(ax, 12.dp.toPx()),
                                end = Offset(ax, size.height - 12.dp.toPx()),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
                            )
                        }

                        // Render live morphed character
                        drawIntoCanvas { canvas ->
                            CharacterCanvasRenderer.drawCharacterInEditor(
                                canvas = canvas.nativeCanvas,
                                char = draft,
                                width = size.width,
                                height = size.height,
                                timeSec = previewTimeSec,
                                animateIdle = canvasMode == SculptCanvasMode.PREVIEW,
                            )
                        }

                        // Sculpt handles overlay
                        if (canvasMode == SculptCanvasMode.POINTS) {
                            val positions = BodyMorphGeometry.getSculptHandlePositions(draft, mode34)
                            fun toScreen(rx: Float, ry: Float): Offset {
                                val lx = if (isFlipped) 600f - rx else rx
                                return Offset(offX + lx * scale, offY + ry * scale)
                            }
                            val loopOrder = listOf(
                                SculptHandle.TOP,
                                SculptHandle.CHEEK_R,
                                SculptHandle.SHOULDER_R,
                                SculptHandle.BELLY_R,
                                SculptHandle.HIP_R,
                                SculptHandle.BOTTOM,
                                SculptHandle.HIP_L,
                                SculptHandle.BELLY_L,
                                SculptHandle.SHOULDER_L,
                                SculptHandle.CHEEK_L,
                            )
                            val contour = Path().apply {
                                val first = positions[loopOrder.first()] ?: return@apply
                                val s0 = toScreen(first.x, first.y)
                                moveTo(s0.x, s0.y)
                                for (i in 1 until loopOrder.size) {
                                    val pt = positions[loopOrder[i]] ?: continue
                                    val s = toScreen(pt.x, pt.y)
                                    lineTo(s.x, s.y)
                                }
                                close()
                            }
                            drawPath(
                                path = contour,
                                color = HandleSky.copy(alpha = 0.55f),
                                style = Stroke(
                                    width = 1.5.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                                ),
                            )
                            for (handle in SculptHandle.entries) {
                                val p = positions[handle] ?: continue
                                val sp = toScreen(p.x, p.y)
                                val isActive = handle == activeHandle
                                val isPartner = activeHandle != null && symmetry && activeHandle?.mirrorHandle() == handle
                                val r = if (isActive) 10.dp.toPx() else 7.5.dp.toPx()
                                val fill = when {
                                    isActive -> SketchYellow
                                    isPartner -> SketchYellow.copy(alpha = 0.8f)
                                    else -> HandleSky
                                }
                                drawCircle(Color.Black.copy(alpha = 0.45f), radius = r + 2.dp.toPx(), center = sp)
                                drawCircle(fill, radius = r, center = sp)
                                drawCircle(Color.White, radius = r, center = sp, style = Stroke(width = 1.8.dp.toPx()))
                            }
                        }

                        // Freehand draw guide & live stroke overlay
                        if (canvasMode == SculptCanvasMode.DRAW && liveDrawPts.size >= 2) {
                            val drawPath = Path().apply {
                                moveTo(liveDrawPts[0].x, liveDrawPts[0].y)
                                for (i in 1 until liveDrawPts.size) {
                                    lineTo(liveDrawPts[i].x, liveDrawPts[i].y)
                                }
                            }
                            drawPath(
                                path = drawPath,
                                color = SketchYellow.copy(alpha = 0.88f),
                                style = Stroke(
                                    width = 4.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                            // Dashed closing preview line from finger back to start point
                            val startPt = liveDrawPts.first()
                            val endPt = liveDrawPts.last()
                            drawLine(
                                color = HandleSky.copy(alpha = 0.7f),
                                start = Offset(endPt.x, endPt.y),
                                end = Offset(startPt.x, startPt.y),
                                strokeWidth = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
                            )
                        }
                    }

                    // Top-left compact Canvas Mode pills (Titik / Gambar / Lihat)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ScrimHeavy)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        SculptCanvasMode.entries.forEach { mode ->
                            val selected = canvasMode == mode
                            val icon = when (mode) {
                                SculptCanvasMode.POINTS -> Icons.Rounded.PanToolAlt
                                SculptCanvasMode.DRAW -> Icons.Rounded.Brush
                                SculptCanvasMode.PREVIEW -> Icons.Rounded.Visibility
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (selected) SketchYellow else Color.Transparent)
                                    .clickable { canvasMode = mode }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                    .testTag("body_mode_${mode.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = mode.label,
                                    tint = if (selected) OnSketchYellow else TextSecondary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) OnSketchYellow else TextPrimary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    // Top-right contextual pill (Simetri in Titik mode, or Hapus Siluet in Gambar mode)
                    if (canvasMode == SculptCanvasMode.POINTS) {
                        Surface(
                            color = if (symmetry) HandleSky else ScrimHeavy,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, if (symmetry) HandleSky else StudioOutline),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clickable { symmetry = !symmetry }
                                .testTag("body_editor_symmetry"),
                        ) {
                            Text(
                                text = if (symmetry) "Simetri ON" else "Simetri OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (symmetry) StudioBg else TextSecondary,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        }
                    } else if (canvasMode == SculptCanvasMode.DRAW && draft.morph.hasCustomOutline) {
                        Surface(
                            color = ScrimHeavy,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, ElectricCoral.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clickable {
                                    draft = draft.copy(morph = draft.morph.copy(customOutline = emptyList()))
                                }
                                .testTag("body_editor_clear_outline"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus siluet gambar",
                                    tint = ElectricCoral,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Hapus",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCoral,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    // Bottom tiny helper hint inside canvas
                    val hint = when (canvasMode) {
                        SculptCanvasMode.POINTS -> "Seret titik biru untuk membentuk badan"
                        SculptCanvasMode.DRAW -> "Coret satu garis tertutup untuk badan baru"
                        SculptCanvasMode.PREVIEW -> "Pratinjau animasi napas aktif"
                    }
                    Surface(
                        color = ScrimHeavy.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp),
                    ) {
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                // Bottom Controls Panel (compact & scrollable on small phones)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 264.dp)
                        .background(StudioSurface)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SubToggleBar(
                        options = listOf("Bentuk", "Proporsi", "Telinga"),
                        selectedIndex = panelTab,
                        onSelect = { panelTab = it },
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        when (panelTab) {
                            0 -> BentukPresetsPanel(
                                draft = draft,
                                onSelectBodyStyle = { style ->
                                    draft = draft.copy(
                                        bodyStyle = style,
                                        morph = draft.morph.copy(customOutline = emptyList()),
                                    )
                                },
                                onApplyPreset = { preset ->
                                    draft = draft.copy(morph = preset.toMorph(keepEars = draft.morph.earStyle))
                                },
                                onClearDrawn = {
                                    draft = draft.copy(morph = draft.morph.copy(customOutline = emptyList()))
                                },
                            )
                            1 -> ProporsiSlidersPanel(
                                morph = draft.morph,
                                onChange = { updated -> draft = draft.copy(morph = updated) },
                            )
                            else -> TelingaStylePanel(
                                draft = draft,
                                onSelectEar = { ear ->
                                    draft = draft.copy(morph = draft.morph.copy(earStyle = ear))
                                },
                                onToggleOutline = { draft = draft.copy(outlineEnabled = !draft.outlineEnabled) },
                                onToggleFeet = { draft = draft.copy(withFeet = !draft.withFeet) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BentukPresetsPanel(
    draft: CharacterState,
    onSelectBodyStyle: (BodyStyle) -> Unit,
    onApplyPreset: (BodyShapePreset) -> Unit,
    onClearDrawn: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Dasar",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.width(42.dp),
            )
            BodyStyle.selectable.forEach { style ->
                StudioChip(
                    label = style.label,
                    selected = !draft.morph.hasCustomOutline && draft.bodyStyle == style,
                    onClick = { onSelectBodyStyle(style) },
                    modifier = Modifier.weight(1f),
                    accent = HandleSky,
                    onAccent = StudioBg,
                )
            }
        }

        SectionLabel("Preset Cepat")
        val rows = BodyShapePreset.entries.chunked(4)
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                rowItems.forEach { preset ->
                    StudioChip(
                        label = preset.label,
                        selected = false,
                        onClick = { onApplyPreset(preset) },
                        modifier = Modifier.weight(1f),
                        tag = "body_preset_${preset.name.lowercase()}",
                    )
                }
            }
        }

        if (draft.morph.hasCustomOutline) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioSurfaceElevated)
                    .border(1.dp, SketchYellow.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Siluet gambar sendiri aktif",
                    style = MaterialTheme.typography.labelSmall,
                    color = SketchYellow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Kembali",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCoral,
                    modifier = Modifier
                        .clickable(onClick = onClearDrawn)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ProporsiSlidersPanel(
    morph: BodyMorph,
    onChange: (BodyMorph) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        CompactSliderRow(
            label = "Kpl X",
            value = morph.headScaleX,
            range = 0.65f..1.45f,
            valueLabel = "${(morph.headScaleX * 100).toInt()}%",
            onValueChange = { onChange(morph.copy(headScaleX = it)) },
        )
        CompactSliderRow(
            label = "Kpl Y",
            value = morph.headScaleY,
            range = 0.65f..1.45f,
            valueLabel = "${(morph.headScaleY * 100).toInt()}%",
            onValueChange = { onChange(morph.copy(headScaleY = it)) },
        )
        CompactSliderRow(
            label = "Bahu",
            value = morph.shoulderWidth,
            range = 0.65f..1.50f,
            valueLabel = "${(morph.shoulderWidth * 100).toInt()}%",
            onValueChange = { onChange(morph.copy(shoulderWidth = it)) },
        )
        CompactSliderRow(
            label = "Perut",
            value = morph.bellyWidth,
            range = 0.65f..1.65f,
            valueLabel = "${(morph.bellyWidth * 100).toInt()}%",
            onValueChange = { onChange(morph.copy(bellyWidth = it)) },
        )
        CompactSliderRow(
            label = "Tinggi",
            value = morph.torsoHeight,
            range = 0.72f..1.35f,
            valueLabel = "${(morph.torsoHeight * 100).toInt()}%",
            onValueChange = { onChange(morph.copy(torsoHeight = it)) },
        )
        CompactSliderRow(
            label = "Tbl Tgn",
            value = morph.armThickness,
            range = 0.55f..1.65f,
            valueLabel = "${(morph.armThickness * 100).toInt()}%",
            onValueChange = { onChange(morph.copy(armThickness = it)) },
        )
        CompactSliderRow(
            label = "Pjg Tgn",
            value = morph.armLength,
            range = 0.65f..1.45f,
            valueLabel = "${(morph.armLength * 100).toInt()}%",
            onValueChange = { onChange(morph.copy(armLength = it)) },
        )
        CompactSliderRow(
            label = "Tbl Kki",
            value = morph.legThickness,
            range = 0.55f..1.65f,
            valueLabel = "${(morph.legThickness * 100).toInt()}%",
            onValueChange = { onChange(morph.copy(legThickness = it)) },
        )
        CompactSliderRow(
            label = "Pjg Kki",
            value = morph.legLength,
            range = 0.65f..1.40f,
            valueLabel = "${(morph.legLength * 100).toInt()}%",
            onValueChange = { onChange(morph.copy(legLength = it)) },
        )
    }
}

@Composable
private fun TelingaStylePanel(
    draft: CharacterState,
    onSelectEar: (EarStyle) -> Unit,
    onToggleOutline: () -> Unit,
    onToggleFeet: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            EarStyle.entries.forEach { ear ->
                StudioChip(
                    label = ear.label,
                    selected = draft.morph.earStyle == ear,
                    onClick = { onSelectEar(ear) },
                    accent = HandleSky,
                    onAccent = StudioBg,
                    tag = "body_ear_${ear.name.lowercase()}",
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            StudioChip(
                label = if (draft.outlineEnabled) "✓ Outline" else "Outline",
                selected = draft.outlineEnabled,
                onClick = onToggleOutline,
                modifier = Modifier.weight(1f),
            )
            StudioChip(
                label = if (draft.withFeet) "✓ Kaki" else "Kaki",
                selected = draft.withFeet,
                onClick = onToggleFeet,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
