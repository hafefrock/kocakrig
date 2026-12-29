package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CharacterState
import com.example.ui.StudioViewModel
import com.example.ui.theme.HandleSky
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextSecondary
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

internal data class CameraFramePreviewSpec(
    val zoom: Float,
    val x: Float,
    val y: Float,
    val tiltDeg: Float = 0f,
    val accent: Color = HandleSky,
)

@Composable
internal fun CameraFramingCard(
    label: String,
    characters: List<CharacterState>,
    previewSpec: CameraFramePreviewSpec,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val accent = previewSpec.accent
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else StudioSurfaceElevated)
            .border(
                width = if (selected) 1.6.dp else 1.dp,
                color = if (selected) accent else StudioOutline,
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(start = 3.dp, end = 3.dp, top = 3.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(StudioBg),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Draw subtle horizon/floor line
                drawLine(
                    color = Color.White.copy(alpha = 0.08f),
                    start = Offset(0f, size.height * 0.80f),
                    end = Offset(size.width, size.height * 0.80f),
                    strokeWidth = 1.dp.toPx(),
                )

                // Draw tiny character silhouettes at their real stage positions
                characters.forEach { ch ->
                    val cx = ch.posX.coerceIn(0.08f, 0.92f) * size.width
                    val cy = ch.posY.coerceIn(0.35f, 0.95f) * size.height
                    val charColor = Color(ch.bodyColorHex)
                    val s = (size.height * 0.22f * ch.scale).coerceIn(5.dp.toPx(), 13.dp.toPx())
                    // Body
                    drawRoundRect(
                        color = charColor.copy(alpha = 0.85f),
                        topLeft = Offset(cx - s * 0.48f, cy - s * 1.15f),
                        size = Size(s * 0.96f, s * 1.15f),
                        cornerRadius = CornerRadius(s * 0.28f, s * 0.28f),
                    )
                    // Head
                    drawCircle(
                        color = Color(0xFFFFE8C8),
                        radius = s * 0.40f,
                        center = Offset(cx, cy - s * 1.50f),
                    )
                }

                // Draw viewfinder crop frame matching zoom, pan, tilt
                val safeZoom = previewSpec.zoom.coerceIn(0.85f, 2.5f)
                val fw = (size.width / safeZoom).coerceAtMost(size.width - 4.dp.toPx())
                val fh = (size.height / safeZoom).coerceAtMost(size.height - 4.dp.toPx())
                val fcx = ((0.5f + previewSpec.x) * size.width).coerceIn(fw * 0.5f, size.width - fw * 0.5f)
                val fcy = ((0.5f + previewSpec.y) * size.height).coerceIn(fh * 0.5f, size.height - fh * 0.5f)

                rotate(degrees = previewSpec.tiltDeg, pivot = Offset(fcx, fcy)) {
                    drawRoundRect(
                        color = accent.copy(alpha = 0.14f),
                        topLeft = Offset(fcx - fw * 0.5f, fcy - fh * 0.5f),
                        size = Size(fw, fh),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    )
                    drawRoundRect(
                        color = if (selected) accent else accent.copy(alpha = 0.88f),
                        topLeft = Offset(fcx - fw * 0.5f, fcy - fh * 0.5f),
                        size = Size(fw, fh),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        style = Stroke(width = 1.6.dp.toPx()),
                    )
                }
            }

            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "$label aktif",
                        tint = StudioBg,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) accent else TextSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
        )
    }
}

@Composable
internal fun CameraMotionCard(
    motion: StudioViewModel.CameraMotionPreset,
    progress: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = when (motion) {
        StudioViewModel.CameraMotionPreset.WHIP_ZOOM,
        StudioViewModel.CameraMotionPreset.TILT_DRAMA,
        -> SketchYellow
        else -> HandleSky
    }

    val (startSpec, endSpec) = motionPreviewSpecs(motion)
    val t = progress.coerceIn(0f, 1f)
    val eased = t * t * (3f - 2f * t)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSurfaceElevated)
            .border(1.dp, StudioOutline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("cam_motion_${motion.name.lowercase()}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .padding(start = 3.dp, end = 3.dp, top = 3.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(StudioBg),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pad = 4.dp.toPx()
                // Start frame (dashed muted)
                drawMotionRect(startSpec, Color.White.copy(alpha = 0.28f), dashed = true, pad = pad)
                // Arrow from start center to end center
                val sc = motionCenter(startSpec, size)
                val ec = motionCenter(endSpec, size)
                val dist = kotlin.math.hypot(ec.x - sc.x, ec.y - sc.y)
                if (dist > 6.dp.toPx()) {
                    drawArrow(sc, ec, accent.copy(alpha = 0.75f))
                }
                // Live moving frame
                val cur = CameraFramePreviewSpec(
                    zoom = lerp(startSpec.zoom, endSpec.zoom, eased),
                    x = lerp(startSpec.x, endSpec.x, eased),
                    y = lerp(startSpec.y, endSpec.y, eased),
                    tiltDeg = lerp(startSpec.tiltDeg, endSpec.tiltDeg, eased),
                    accent = accent,
                )
                drawMotionRect(cur, accent, dashed = false, pad = pad)
            }
        }

        Text(
            text = motion.label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
        )
    }
}

private fun motionPreviewSpecs(
    motion: StudioViewModel.CameraMotionPreset,
): Pair<CameraFramePreviewSpec, CameraFramePreviewSpec> = when (motion) {
    StudioViewModel.CameraMotionPreset.ZOOM_IN ->
        CameraFramePreviewSpec(1.0f, 0f, 0f) to CameraFramePreviewSpec(2.0f, 0f, -0.05f)
    StudioViewModel.CameraMotionPreset.ZOOM_OUT ->
        CameraFramePreviewSpec(2.0f, 0f, -0.05f) to CameraFramePreviewSpec(1.0f, 0f, 0f)
    StudioViewModel.CameraMotionPreset.PAN_LR ->
        CameraFramePreviewSpec(1.65f, -0.22f, 0f) to CameraFramePreviewSpec(1.65f, 0.22f, 0f)
    StudioViewModel.CameraMotionPreset.PAN_RL ->
        CameraFramePreviewSpec(1.65f, 0.22f, 0f) to CameraFramePreviewSpec(1.65f, -0.22f, 0f)
    StudioViewModel.CameraMotionPreset.WHIP_ZOOM ->
        CameraFramePreviewSpec(1.02f, 0f, 0f, 0f) to CameraFramePreviewSpec(2.15f, 0f, -0.06f, -8f)
    StudioViewModel.CameraMotionPreset.TILT_DRAMA ->
        CameraFramePreviewSpec(1.30f, -0.05f, 0f, 5f) to CameraFramePreviewSpec(1.75f, 0.04f, -0.04f, -12f)
    StudioViewModel.CameraMotionPreset.FLOAT ->
        CameraFramePreviewSpec(1.25f, -0.10f, -0.06f, -3f) to CameraFramePreviewSpec(1.42f, 0.10f, 0.06f, 3f)
    StudioViewModel.CameraMotionPreset.DOLLY_DOWN ->
        CameraFramePreviewSpec(1.60f, 0f, -0.22f) to CameraFramePreviewSpec(1.60f, 0f, 0.18f)
}

private fun DrawScope.motionCenter(spec: CameraFramePreviewSpec, canvasSize: Size): Offset {
    val safeZoom = spec.zoom.coerceIn(1f, 2.5f)
    val fw = canvasSize.width / safeZoom
    val fh = canvasSize.height / safeZoom
    val x = ((0.5f + spec.x) * canvasSize.width).coerceIn(fw * 0.5f, canvasSize.width - fw * 0.5f)
    val y = ((0.5f + spec.y) * canvasSize.height).coerceIn(fh * 0.5f, canvasSize.height - fh * 0.5f)
    return Offset(x, y)
}

private fun DrawScope.drawMotionRect(
    spec: CameraFramePreviewSpec,
    color: Color,
    dashed: Boolean,
    pad: Float,
) {
    val safeZoom = spec.zoom.coerceIn(1f, 2.5f)
    val fw = ((size.width - pad * 2f) / safeZoom).coerceAtLeast(10.dp.toPx())
    val fh = ((size.height - pad * 2f) / safeZoom).coerceAtLeast(8.dp.toPx())
    val c = motionCenter(spec, size)
    val stroke = if (dashed) {
        Stroke(
            width = 1.1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
        )
    } else {
        Stroke(width = 1.6.dp.toPx())
    }
    rotate(degrees = spec.tiltDeg, pivot = c) {
        if (!dashed) {
            drawRoundRect(
                color = color.copy(alpha = 0.14f),
                topLeft = Offset(c.x - fw * 0.5f, c.y - fh * 0.5f),
                size = Size(fw, fh),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            )
        }
        drawRoundRect(
            color = color,
            topLeft = Offset(c.x - fw * 0.5f, c.y - fh * 0.5f),
            size = Size(fw, fh),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            style = stroke,
        )
    }
}

private fun DrawScope.drawArrow(start: Offset, end: Offset, color: Color) {
    drawLine(color = color, start = start, end = end, strokeWidth = 1.3.dp.toPx(), cap = StrokeCap.Round)
    val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
    val headLen = 4.5.dp.toPx()
    val a1 = angle + Math.toRadians(150.0)
    val a2 = angle - Math.toRadians(150.0)
    val path = Path().apply {
        moveTo(end.x, end.y)
        lineTo(end.x + (cos(a1) * headLen).toFloat(), end.y + (sin(a1) * headLen).toFloat())
        moveTo(end.x, end.y)
        lineTo(end.x + (cos(a2) * headLen).toFloat(), end.y + (sin(a2) * headLen).toFloat())
    }
    drawPath(path, color = color, style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round))
}

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
