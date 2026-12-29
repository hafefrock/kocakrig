package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AnimPreset
import com.example.model.BrowMode
import com.example.model.KeyframeEasing
import com.example.model.MouthShape
import com.example.rig.KeyframeEvaluator
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.formatTimeMs
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.YellowTintBg
import kotlinx.coroutines.delay
import kotlin.math.abs

// ---- 1. ANIMASI (Badan | Wajah | KF — zero horizontal scrolling, visual mini-previews) ----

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
    var selectedCategory by remember(ch.id) { mutableStateOf(animCategoryOf(ch.anim)) }
    val charCues = scene.cues.filter { it.characterId == null || it.characterId == ch.id }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SubToggleBar(
            options = listOf("Badan", "Wajah", "Pose (${uiState.savedPoses.size})", "KF (${charCues.size})"),
            selectedIndex = subTab,
            onSelect = { subTab = it },
        )

        when (subTab) {
            0 -> BodyAnimSubTab(
                chName = ch.name,
                activeAnim = ch.anim,
                animSpeed = ch.animSpeed,
                bodyColorHex = ch.bodyColorHex,
                selectedCategory = selectedCategory,
                onSelectCategory = { selectedCategory = it },
                onSelectAnim = viewModel::setAnim,
                onSpeedChange = viewModel::setAnimSpeed,
                onResetPose = viewModel::resetPose,
            )

            1 -> FaceAnimSubTab(
                chEyeScaleY = ch.eyeScaleY,
                chPupilX = ch.pupilX,
                chPupilY = ch.pupilY,
                chBrow = ch.brow,
                chMouth = ch.mouth,
                viewModel = viewModel,
            )

            2 -> PoseLibrarySubTab(
                poses = uiState.savedPoses,
                chName = ch.name,
                onSave = viewModel::saveCurrentPose,
                onApply = viewModel::applySavedPose,
                onDelete = viewModel::deleteSavedPose,
            )

            else -> KeyframeAnimSubTab(
                chName = ch.name,
                uiState = uiState,
                charCues = charCues,
                viewModel = viewModel,
            )
        }
    }
}

@Composable
private fun BodyAnimSubTab(
    chName: String,
    activeAnim: AnimPreset,
    animSpeed: Float,
    bodyColorHex: Long,
    selectedCategory: AnimCategory,
    onSelectCategory: (AnimCategory) -> Unit,
    onSelectAnim: (AnimPreset) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onResetPose: () -> Unit,
) {
    val allPresets = remember { AnimPreset.entries.toList() }
    val visiblePresets = remember(selectedCategory, allPresets) {
        if (selectedCategory == AnimCategory.ALL) allPresets
        else allPresets.filter { animCategoryOf(it) == selectedCategory }
    }

    // Gentle live preview clock (~12fps) animating only the selected mini-card
    var previewTimeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(activeAnim) {
        if (activeAnim == AnimPreset.NONE) return@LaunchedEffect
        var t = 0f
        while (true) {
            delay(80L)
            t = (t + 0.08f) % 12f
            previewTimeSec = t
        }
    }

    val activeAccent = animAccentColor(activeAnim)

    // Always-visible summary + quick reset (never buried at bottom of long list!)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            color = StudioSurfaceElevated,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.55f)),
            modifier = Modifier.weight(1f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "$chName:",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                )
                Text(
                    text = if (activeAnim == AnimPreset.NONE) "Manual" else "${activeAnim.label} · %.1fx".format(animSpeed),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = activeAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = 34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(StudioSurfaceElevated)
                .border(1.dp, StudioOutline, RoundedCornerShape(8.dp))
                .clickable(onClick = onResetPose)
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("reset_pose_button"),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Reset pose badan",
                    tint = TextPrimary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "Reset",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 1,
                )
            }
        }
    }

    if (activeAnim != AnimPreset.NONE) {
        CompactSliderRow(
            label = "Cepat",
            value = animSpeed,
            range = 0.4f..2.2f,
            valueLabel = "%.1fx".format(animSpeed),
            onValueChange = onSpeedChange,
        )
    }

    // Single-row filter bar — fits phone width with zero horizontal scroll
    AnimCategoryBar(
        selected = selectedCategory,
        onSelect = onSelectCategory,
    )

    // Clean 3-column grid of visual pose cards (zero horizontal scroll!)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        visiblePresets.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                rowItems.forEach { preset ->
                    AnimPresetCard(
                        preset = preset,
                        selected = activeAnim == preset,
                        previewTimeSec = previewTimeSec,
                        bodyColorHex = bodyColorHex,
                        onClick = { onSelectAnim(preset) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(3 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun FaceAnimSubTab(
    chEyeScaleY: Float,
    chPupilX: Float,
    chPupilY: Float,
    chBrow: BrowMode,
    chMouth: MouthShape,
    viewModel: StudioViewModel,
) {
    val eyeOptions = remember {
        listOf(
            1.0f to "Normal",
            0.42f to "Sipit",
            0.10f to "Merem",
            1.24f to "Melotot",
        )
    }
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
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(min = 36.dp),
        )
        eyeOptions.forEach { (scale, label) ->
            val selected = when (scale) {
                1.0f -> chEyeScaleY in 0.85f..1.12f
                0.42f -> chEyeScaleY in 0.26f..0.84f
                0.10f -> chEyeScaleY < 0.26f
                else -> chEyeScaleY > 1.12f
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
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(min = 36.dp),
        )
        StudioChip("Kiri", chPupilX < -4f, { viewModel.lookAt(-11f, 0f) }, Modifier.weight(1f), tag = "look_left")
        StudioChip("Tengah", chPupilX == 0f && chPupilY == 0f, { viewModel.lookAt(0f, 0f) }, Modifier.weight(1f), tag = "look_center")
        StudioChip("Kanan", chPupilX > 4f, { viewModel.lookAt(11f, 0f) }, Modifier.weight(1f), tag = "look_right")
        StudioChip("Atas", chPupilY < -4f, { viewModel.lookAt(0f, -9f) }, Modifier.weight(1f), tag = "look_up")
    }

    // Wrapping 4-column grid instead of horizontal scroll!
    SectionLabel("Raut Wajah")
    val faceOverrides = remember {
        listOf(
            Triple("Auto", BrowMode.NORMAL, MouthShape.IDLE),
            Triple("Smirk", BrowMode.SUSPECT, MouthShape.SMIRK),
            Triple("Marah", BrowMode.ANGRY, MouthShape.IDLE),
            Triple("Kaget", BrowMode.SHOCK, MouthShape.O),
            Triple("Sedih", BrowMode.SAD, MouthShape.SAD),
            Triple("Curiga", BrowMode.SUSPECT, MouthShape.IDLE),
            Triple("Teriak", BrowMode.ANGRY, MouthShape.SCREAM),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        faceOverrides.chunked(4).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                rowItems.forEach { (label, brow, mouth) ->
                    val selected = chBrow == brow && chMouth == mouth
                    StudioChip(
                        label = label,
                        selected = selected,
                        onClick = { viewModel.setFaceOverride(brow, mouth) },
                        modifier = Modifier.weight(1f),
                        accent = ElectricCoral,
                        onAccent = Color.White,
                        tag = "face_${label.lowercase()}",
                    )
                }
                repeat(4 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun KeyframeAnimSubTab(
    chName: String,
    uiState: StudioUiState,
    charCues: List<com.example.model.TimelineCue>,
    viewModel: StudioViewModel,
) {
    SectionLabel("Kurva Gerak ($chName)")
    EasingGraphPreview(
        easing = uiState.selectedEasing,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
    )

    // Wrapping 4+3 grid for all 7 easing presets (zero horizontal scroll!)
    val easings = remember { KeyframeEasing.entries.toList() }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        easings.chunked(4).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                rowItems.forEach { easing ->
                    StudioChip(
                        label = easing.label,
                        selected = uiState.selectedEasing == easing,
                        onClick = { viewModel.setSelectedEasing(easing) },
                        modifier = Modifier.weight(1f),
                        accent = HandleSky,
                        onAccent = StudioBg,
                        tag = "easing_${easing.name.lowercase()}",
                    )
                }
                repeat(4 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }

    if (charCues.isEmpty()) {
        Text(
            text = "Belum ada keyframe untuk $chName. Geser timeline lalu tekan ◆ di atas.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.padding(vertical = 4.dp),
        )
    } else {
        SectionLabel("Daftar Keyframe (${charCues.size})")
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            charCues.forEach { cue ->
                val isNear = abs(cue.timeMs - uiState.playheadMs) <= 160L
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
                    border = BorderStroke(1.dp, if (isNear) SketchYellow else ElectricCoral.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.seekTo(cue.timeMs) }
                            .padding(start = 10.dp),
                    ) {
                        Text(
                            text = formatTimeMs(cue.timeMs),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isNear) SketchYellow else HandleSky,
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "$badge · ${cue.easing.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { viewModel.removeCue(cue.id) }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Hapus keyframe",
                                tint = ElectricCoral,
                                modifier = Modifier.size(16.dp),
                            )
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
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("easing_graph_preview"),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val padTop = h * 0.18f
            val padBottom = h * 0.16f
            val usableH = (h - padTop - padBottom).coerceAtLeast(10f)

            val gridColor = StudioOutline.copy(alpha = 0.45f)
            drawLine(gridColor, Offset(0f, padTop), Offset(w, padTop), strokeWidth = 1f)
            drawLine(gridColor, Offset(0f, h - padBottom), Offset(w, h - padBottom), strokeWidth = 1f)
            drawLine(gridColor, Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), strokeWidth = 1f)

            drawLine(
                color = TextSecondary.copy(alpha = 0.25f),
                start = Offset(0f, h - padBottom),
                end = Offset(w, padTop),
                strokeWidth = 1.5f,
            )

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

            val curV = KeyframeEvaluator.applyEasing(u, easing)
            val dx = u * w
            val dy = (h - padBottom) - curV * usableH
            drawCircle(color = SketchYellow, radius = 4.5.dp.toPx(), center = Offset(dx, dy))
            drawCircle(color = StudioBg, radius = 1.8.dp.toPx(), center = Offset(dx, dy))
        }
    }
}
