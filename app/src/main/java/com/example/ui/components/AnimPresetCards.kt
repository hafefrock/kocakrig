package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AnimPreset
import com.example.model.BrowMode
import com.example.model.CharacterState
import com.example.model.MouthShape
import com.example.model.RigView
import com.example.rig.RigAnimator
import com.example.ui.previewTimeForPreset
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

internal enum class AnimCategory(val label: String) {
    ALL("Semua"),
    BASIC("Gerak"),
    COMEDY("Komedi"),
    STYLE("Gaya"),
}

internal fun animCategoryOf(preset: AnimPreset): AnimCategory = when (preset) {
    AnimPreset.NONE,
    AnimPreset.IDLE,
    AnimPreset.TALK,
    AnimPreset.WAVE,
    AnimPreset.WALK,
    AnimPreset.RUN,
    AnimPreset.JUMP,
    AnimPreset.SNEAK,
    AnimPreset.STOMP,
    AnimPreset.CLAP,
    AnimPreset.NOD,
    AnimPreset.POINT,
    -> AnimCategory.BASIC

    AnimPreset.ANGRY,
    AnimPreset.SHOCK,
    AnimPreset.SAD,
    AnimPreset.THINK,
    AnimPreset.LAUGH,
    AnimPreset.DANCE,
    AnimPreset.DIZZY,
    AnimPreset.CRY,
    AnimPreset.SHY,
    AnimPreset.SHIVER,
    AnimPreset.FACEPALM,
    AnimPreset.SHRUG,
    AnimPreset.SLEEPY,
    -> AnimCategory.COMEDY

    AnimPreset.DAB,
    AnimPreset.FLEX,
    AnimPreset.BOW,
    AnimPreset.PANIC,
    AnimPreset.SLIP,
    -> AnimCategory.STYLE
}

internal fun animAccentColor(preset: AnimPreset): Color = when (animCategoryOf(preset)) {
    AnimCategory.COMEDY -> ElectricCoral
    AnimCategory.STYLE -> HandleSky
    else -> SketchYellow
}

internal fun animOnAccentColor(preset: AnimPreset): Color = when (animCategoryOf(preset)) {
    AnimCategory.COMEDY -> Color.White
    AnimCategory.STYLE -> StudioBg
    else -> OnSketchYellow
}

@Composable
internal fun AnimCategoryBar(
    selected: AnimCategory,
    onSelect: (AnimCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(StudioSurface)
            .border(1.dp, StudioOutline.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        AnimCategory.entries.forEach { cat ->
            val active = cat == selected
            val accent = when (cat) {
                AnimCategory.COMEDY -> ElectricCoral
                AnimCategory.STYLE -> HandleSky
                else -> SketchYellow
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 32.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (active) StudioSurfaceElevated else Color.Transparent)
                    .border(
                        width = if (active) 1.dp else 0.dp,
                        color = if (active) accent.copy(alpha = 0.78f) else Color.Transparent,
                        shape = RoundedCornerShape(7.dp),
                    )
                    .clickable { onSelect(cat) }
                    .padding(horizontal = 2.dp, vertical = 4.dp)
                    .testTag("anim_cat_${cat.name.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = cat.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (active) accent else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Compact visual preset card showing a live mini pose silhouette directly from RigAnimator
 * so users immediately recognize every animation without guessing or horizontal scrolling.
 */
@Composable
internal fun AnimPresetCard(
    preset: AnimPreset,
    selected: Boolean,
    previewTimeSec: Float,
    bodyColorHex: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = animAccentColor(preset)
    val sampleChar = remember(preset, bodyColorHex) {
        CharacterState(
            name = "",
            bodyColorHex = bodyColorHex,
            view = RigView.FRONT,
            anim = preset,
            brow = BrowMode.NORMAL,
            mouth = MouthShape.IDLE,
        )
    }
    val sampleTime = if (selected && preset != AnimPreset.NONE) {
        previewTimeSec
    } else {
        previewTimeForPreset(preset)
    }
    val eval = RigAnimator.evaluate(sampleChar, sampleTime)
    val bodyTint = if (selected) Color(bodyColorHex) else Color(bodyColorHex).copy(alpha = 0.85f)

    Surface(
        color = if (selected) accent.copy(alpha = 0.16f) else StudioSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else StudioOutline.copy(alpha = 0.7f),
        ),
        modifier = modifier
            .height(60.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("anim_${preset.name.lowercase()}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .size(width = 48.dp, height = 34.dp),
                ) {
                    val scale = size.height / 580f
                    val ox = size.width / 2f - 300f * scale
                    val oy = size.height - 560f * scale
                    val p = eval.pose

                    val shoulderY = 272f + p.squash * 0.55f + p.bodyY
                    val hipY = 398f + p.squash * 0.25f + p.bodyY
                    val headY = 174f + p.squash * 0.7f + p.bodyY
                    val bodyCx = 300f + p.bodyX
                    val limbColor = Color.White.copy(alpha = if (selected) 0.95f else 0.78f)
                    val strokeW = 2.1.dp.toPx()

                    withTransform({
                        translate(left = ox, top = oy)
                        scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
                        rotate(
                            degrees = (p.lean * 0.45f).coerceIn(-28f, 28f),
                            pivot = Offset(bodyCx, hipY),
                        )
                    }) {
                        // Legs
                        drawLine(
                            color = limbColor,
                            start = Offset(bodyCx - 28f, hipY),
                            end = Offset(p.legL.x, p.legL.y),
                            strokeWidth = strokeW / scale,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = limbColor,
                            start = Offset(bodyCx + 28f, hipY),
                            end = Offset(p.legR.x, p.legR.y),
                            strokeWidth = strokeW / scale,
                            cap = StrokeCap.Round,
                        )
                        // Arms
                        drawLine(
                            color = limbColor,
                            start = Offset(bodyCx - 58f, shoulderY),
                            end = Offset(p.armL.x, p.armL.y),
                            strokeWidth = strokeW / scale,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = limbColor,
                            start = Offset(bodyCx + 58f, shoulderY),
                            end = Offset(p.armR.x, p.armR.y),
                            strokeWidth = strokeW / scale,
                            cap = StrokeCap.Round,
                        )
                        // Torso bean
                        drawLine(
                            color = bodyTint,
                            start = Offset(bodyCx, shoulderY),
                            end = Offset(bodyCx, hipY - 12f),
                            strokeWidth = 104f,
                            cap = StrokeCap.Round,
                        )
                        // Head
                        drawCircle(
                            color = bodyTint,
                            radius = 78f,
                            center = Offset(bodyCx, headY),
                        )
                        // Tiny eyes for instant mood readability
                        val eyeH = (16f * eval.eyeScaleY).coerceAtLeast(4f)
                        drawLine(
                            color = Color(0xFF1A1A1A),
                            start = Offset(bodyCx - 26f + eval.pupilX * 1.4f, headY - eyeH * 0.4f + eval.pupilY * 1.4f),
                            end = Offset(bodyCx - 26f + eval.pupilX * 1.4f, headY + eyeH * 0.4f + eval.pupilY * 1.4f),
                            strokeWidth = 14f,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = Color(0xFF1A1A1A),
                            start = Offset(bodyCx + 26f + eval.pupilX * 1.4f, headY - eyeH * 0.4f + eval.pupilY * 1.4f),
                            end = Offset(bodyCx + 26f + eval.pupilX * 1.4f, headY + eyeH * 0.4f + eval.pupilY * 1.4f),
                            strokeWidth = 14f,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // Subtle category dot top-left for quick scanning in "Semua" view
                if (preset != AnimPreset.NONE) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (selected) accent else accent.copy(alpha = 0.55f)),
                    )
                }
            }

            Text(
                text = preset.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) accent else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
