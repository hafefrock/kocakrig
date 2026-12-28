package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import com.example.rig.KeyframeEvaluator
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AnimPreset
import com.example.model.BrowMode
import com.example.model.KeyframeEasing
import com.example.model.MouthShape
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.formatTimeMs
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.YellowTintBg

// ---- 1. ANIMASI (Badan | Wajah | Keyframe sub-toggle) ----

@Composable
fun AnimTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.effectiveSceneForStage
    val ch = scene.characters.firstOrNull { it.id == uiState.selectedCharId } ?: scene.characters.firstOrNull()
    if (ch == null) {
        EmptyCharacterPrompt(onAddCharacter = viewModel::addCharacter)
        return
    }
    var subTab by remember { mutableIntStateOf(0) }

    val charCues = scene.cues.filter { it.characterId == null || it.characterId == ch.id }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SubToggleBar(
            options = listOf("Badan", "Wajah", "Keyframe (${charCues.size})"),
            selectedIndex = subTab,
            onSelect = { subTab = it },
        )

        when (subTab) {
            0 -> {
                val basicPresets = listOf(
                    AnimPreset.NONE, AnimPreset.IDLE, AnimPreset.TALK,
                    AnimPreset.WAVE, AnimPreset.WALK, AnimPreset.RUN, AnimPreset.JUMP,
                )
                val comedyPresets = listOf(
                    AnimPreset.ANGRY, AnimPreset.SHOCK, AnimPreset.SAD,
                    AnimPreset.THINK, AnimPreset.LAUGH, AnimPreset.DANCE, AnimPreset.DIZZY,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    basicPresets.forEach { preset ->
                        StudioChip(
                            label = preset.label,
                            selected = ch.anim == preset,
                            onClick = { viewModel.setAnim(preset) },
                            tag = "anim_${preset.name.lowercase()}",
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    comedyPresets.forEach { preset ->
                        StudioChip(
                            label = preset.label,
                            selected = ch.anim == preset,
                            onClick = { viewModel.setAnim(preset) },
                            accent = ElectricCoral,
                            onAccent = Color.White,
                            tag = "anim_${preset.name.lowercase()}",
                        )
                    }
                }

                if (ch.anim != AnimPreset.NONE) {
                    CompactSliderRow(
                        label = "Cepat",
                        value = ch.animSpeed,
                        range = 0.4f..2.2f,
                        valueLabel = "%.1fx".format(ch.animSpeed),
                        onValueChange = viewModel::setAnimSpeed,
                    )
                }

                CompactActionButton(
                    label = "Reset Pose Badan (${ch.name})",
                    icon = Icons.Rounded.Refresh,
                    bgColor = StudioSurfaceElevated,
                    fgColor = TextPrimary,
                    onClick = viewModel::resetPose,
                    modifier = Modifier.fillMaxWidth(),
                    tag = "reset_pose_button",
                )
            }

            1 -> {
                // Pure facial overrides (no duplicate body presets, no Depan/3/4 angle, no A/O/E note)
                val eyeOptions = listOf(
                    1.0f to "Normal",
                    0.42f to "Sipit",
                    0.10f to "Merem",
                    1.24f to "Melotot",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Mata",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        modifier = Modifier.width(36.dp),
                    )
                    eyeOptions.forEach { (scale, label) ->
                        val selected = when (scale) {
                            1.0f -> ch.eyeScaleY in 0.85f..1.12f
                            0.42f -> ch.eyeScaleY in 0.26f..0.84f
                            0.10f -> ch.eyeScaleY < 0.26f
                            else -> ch.eyeScaleY > 1.12f
                        }
                        StudioChip(
                            label = label,
                            selected = selected,
                            onClick = { viewModel.setEyeScaleY(scale) },
                            modifier = Modifier.weight(1f),
                            accent = HandleSky,
                            onAccent = StudioBg,
                            tag = "eye_${label.lowercase()}",
                        )
                    }
                }

                // Exaggerated eye gaze offsets so the pupil shift reads clearly on mobile screens
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Lirik",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        modifier = Modifier.width(36.dp),
                    )
                    StudioChip("Kiri", ch.pupilX < -4f, { viewModel.lookAt(-11f, 0f) }, Modifier.weight(1f), tag = "look_left")
                    StudioChip("Tengah", ch.pupilX == 0f && ch.pupilY == 0f, { viewModel.lookAt(0f, 0f) }, Modifier.weight(1f), tag = "look_center")
                    StudioChip("Kanan", ch.pupilX > 4f, { viewModel.lookAt(11f, 0f) }, Modifier.weight(1f), tag = "look_right")
                    StudioChip("Atas", ch.pupilY < -4f, { viewModel.lookAt(0f, -9f) }, Modifier.weight(1f), tag = "look_up")
                }

                // 1-tap expression override (updates brow + mouth together without duplicate body motion)
                val faceOverrides = listOf(
                    Triple("Ikut Gerak", BrowMode.NORMAL, MouthShape.IDLE),
                    Triple("Smirk", BrowMode.SUSPECT, MouthShape.SMIRK),
                    Triple("Marah", BrowMode.ANGRY, MouthShape.IDLE),
                    Triple("Kaget", BrowMode.SHOCK, MouthShape.O),
                    Triple("Sedih", BrowMode.SAD, MouthShape.SAD),
                    Triple("Curiga", BrowMode.SUSPECT, MouthShape.IDLE),
                    Triple("Teriak", BrowMode.ANGRY, MouthShape.SCREAM),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Raut",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        modifier = Modifier.width(36.dp),
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        faceOverrides.forEach { (label, brow, mouth) ->
                            val selected = ch.brow == brow && ch.mouth == mouth
                            StudioChip(
                                label = label,
                                selected = selected,
                                onClick = { viewModel.setFaceOverride(brow, mouth) },
                                accent = ElectricCoral,
                                onAccent = Color.White,
                                tag = "face_${label.lowercase().replace(" ", "_")}",
                            )
                        }
                    }
                }
            }

            else -> {
                SectionLabel("Graph Editor · Kurva Gerak (${ch.name})")
                EasingGraphPreview(
                    easing = uiState.selectedEasing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    KeyframeEasing.entries.forEach { easing ->
                        StudioChip(
                            label = easing.label,
                            selected = uiState.selectedEasing == easing,
                            onClick = { viewModel.setSelectedEasing(easing) },
                            accent = HandleSky,
                            onAccent = StudioBg,
                            tag = "easing_${easing.name.lowercase()}",
                        )
                    }
                }

                if (charCues.isEmpty()) {
                    Text(
                        text = "Belum ada keyframe untuk ${ch.name}. Geser timeline lalu tekan ◆ di atas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        charCues.forEach { cue ->
                            val isNear = kotlin.math.abs(cue.timeMs - uiState.playheadMs) <= 160L
                            val badge = when {
                                cue.pose != null -> "◆ Pose"
                                cue.anim != null -> cue.anim.label
                                cue.eyeScaleY != null || cue.pupilX != null || cue.pupilY != null -> "◆ Wajah"
                                cue.brow != null || cue.mouth != null -> "◆ Raut"
                                cue.camZoom != null || cue.camera != null -> "◆ Cam"
                                else -> "KF"
                            }
                            Surface(
                                color = if (isNear) YellowTintBg else StudioSurfaceElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (isNear) SketchYellow else ElectricCoral.copy(alpha = 0.7f)),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clickable { viewModel.seekTo(cue.timeMs) }
                                        .padding(start = 8.dp),
                                ) {
                                    Text(
                                        text = "${formatTimeMs(cue.timeMs)} $badge · ${cue.easing.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isNear) SketchYellow else TextPrimary,
                                        maxLines = 1,
                                    )
                                    IconButton(
                                        onClick = { viewModel.removeCue(cue.id) },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Hapus keyframe",
                                            tint = ElectricCoral,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EasingGraphPreview(
    easing: KeyframeEasing,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "easing_preview_dot")
    val u by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "easing_u",
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSurface)
            .border(1.dp, StudioOutline, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("easing_graph_preview"),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val padTop = h * 0.18f
            val padBottom = h * 0.16f
            val usableH = (h - padTop - padBottom).coerceAtLeast(10f)

            // Subtle reference grid lines
            val gridColor = StudioOutline.copy(alpha = 0.45f)
            drawLine(gridColor, Offset(0f, padTop), Offset(w, padTop), strokeWidth = 1f)
            drawLine(gridColor, Offset(0f, h - padBottom), Offset(w, h - padBottom), strokeWidth = 1f)
            drawLine(gridColor, Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), strokeWidth = 1f)

            // Linear reference diagonal
            drawLine(
                color = TextSecondary.copy(alpha = 0.25f),
                start = Offset(0f, h - padBottom),
                end = Offset(w, padTop),
                strokeWidth = 1.5f,
            )

            // Real easing curve matching KeyframeEvaluator!
            val path = Path()
            val steps = 48
            for (i in 0..steps) {
                val t = i.toFloat() / steps.toFloat()
                val v = KeyframeEvaluator.applyEasing(t, easing)
                val x = t * w
                val y = (h - padBottom) - v * usableH
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = HandleSky,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )

            // Animated dot gliding along the curve
            val curV = KeyframeEvaluator.applyEasing(u, easing)
            val dx = u * w
            val dy = (h - padBottom) - curV * usableH
            drawCircle(color = SketchYellow, radius = 4.5.dp.toPx(), center = Offset(dx, dy))
            drawCircle(color = StudioBg, radius = 1.8.dp.toPx(), center = Offset(dx, dy))
        }
    }
}
