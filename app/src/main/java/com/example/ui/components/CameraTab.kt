package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CameraPreset
import com.example.model.KeyframeEasing
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.formatTimeMs
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.MintPlay
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.YellowTintBg
import kotlinx.coroutines.delay
import kotlin.math.abs

// ---- 4. KAMERA (3 sub-tabs: Fokus · Gerak · Manual + Stage Camera Mode + Live Preview) ----

@Composable
fun CameraTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.effectiveSceneForStage
    val activeScene = uiState.activeScene
    val camCues = remember(activeScene.cues) {
        activeScene.cues.filter {
            it.characterId == null && (it.camZoom != null || it.camera != null || it.camX != null || it.camY != null || it.camTilt != null)
        }.sortedBy { it.timeMs }
    }
    val activeCamFxCount = listOf(
        activeScene.camShake,
        activeScene.camPunch,
        activeScene.camFollowId != null,
        activeScene.camBlur,
    ).count { it }
    var subTab by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Single sleek top action row: Mode Kamera + Reset + KF ◆
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (uiState.isCameraMode) HandleSky else StudioSurfaceElevated)
                    .border(
                        width = if (uiState.isCameraMode) 1.5.dp else 1.dp,
                        color = if (uiState.isCameraMode) HandleSky else StudioOutline,
                        shape = RoundedCornerShape(9.dp),
                    )
                    .clickable(onClick = viewModel::toggleCameraMode)
                    .testTag("toggle_camera_mode_button"),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenWith,
                        contentDescription = null,
                        tint = if (uiState.isCameraMode) StudioBg else HandleSky,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (uiState.isCameraMode) "Kamera: AKTIF" else "Mode Kamera",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (uiState.isCameraMode) StudioBg else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            IconButton(
                onClick = viewModel::resetCamera,
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(StudioSurfaceElevated)
                    .border(1.dp, StudioOutline, RoundedCornerShape(9.dp))
                    .testTag("reset_cam_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = if (camCues.isNotEmpty()) "Reset kamera dan keyframe" else "Reset kamera",
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }

            CompactActionButton(
                label = "KF ◆",
                icon = Icons.Rounded.Add,
                bgColor = HandleSky,
                fgColor = StudioBg,
                onClick = viewModel::addCameraKeyframeAtPlayhead,
                modifier = Modifier.widthIn(min = 78.dp),
                tag = "save_cam_kf_button",
            )
        }

        // 3 compact sub-tabs with subtle live counts
        SubToggleBar(
            options = listOf(
                "Fokus",
                if (activeCamFxCount > 0) "Gerak ($activeCamFxCount)" else "Gerak",
                if (camCues.isNotEmpty()) "Manual (${camCues.size})" else "Manual",
            ),
            selectedIndex = subTab,
            onSelect = { subTab = it },
        )

        when (subTab) {
            0 -> CameraFocusSubTab(uiState = uiState, viewModel = viewModel)
            1 -> CameraMotionSubTab(uiState = uiState, viewModel = viewModel)
            else -> CameraManualSubTab(
                uiState = uiState,
                viewModel = viewModel,
                camCues = camCues,
            )
        }
    }
}

@Composable
private fun CameraFocusSubTab(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.effectiveSceneForStage
    val chars = uiState.activeScene.characters

    data class FramingItem(
        val label: String,
        val spec: CameraFramePreviewSpec,
        val selected: Boolean,
        val tag: String,
        val onClick: () -> Unit,
    )

    val items = buildList {
        add(
            FramingItem(
                label = "Normal",
                spec = CameraFramePreviewSpec(1.0f, 0f, 0f, accent = HandleSky),
                selected = abs(scene.camZoom - 1.0f) < 0.05f && abs(scene.camX) < 0.03f && abs(scene.camTilt) < 1f,
                tag = "cam_normal",
                onClick = { viewModel.setCamera(CameraPreset.NORMAL) },
            ),
        )
        chars.forEach { ch ->
            val targetX = (ch.posX - 0.5f).coerceIn(-0.5f, 0.5f)
            val targetY = ((ch.posY - 0.36f * ch.scale) - 0.5f).coerceIn(-0.4f, 0.4f)
            add(
                FramingItem(
                    label = ch.name,
                    spec = CameraFramePreviewSpec(1.78f, targetX, targetY, accent = Color(ch.bodyColorHex)),
                    selected = scene.camZoom > 1.4f && abs(scene.camX - targetX) < 0.08f && abs(scene.camTilt) < 1.5f,
                    tag = "cam_focus_${ch.id}",
                    onClick = { viewModel.focusCameraOnCharacter(ch.id) },
                ),
            )
        }
        if (chars.size >= 2) {
            val midX = ((chars[0].posX + chars[1].posX) * 0.5f - 0.5f).coerceIn(-0.5f, 0.5f)
            val midY = (((chars[0].posY + chars[1].posY) * 0.5f - 0.34f) - 0.5f).coerceIn(-0.4f, 0.4f)
            val span = abs(chars[0].posX - chars[1].posX).coerceIn(0.15f, 0.9f)
            val zoom = (0.76f / span).coerceIn(1.05f, 1.65f)
            add(
                FramingItem(
                    label = "Dua Tokoh",
                    spec = CameraFramePreviewSpec(zoom, midX, midY, accent = MintPlay),
                    selected = abs(scene.camZoom - zoom) < 0.1f && abs(scene.camX - midX) < 0.08f,
                    tag = "cam_two_shot",
                    onClick = viewModel::focusCameraTwoShot,
                ),
            )
        }
        val focusChar = chars.firstOrNull { it.id == uiState.selectedCharId } ?: chars.firstOrNull()
        val dx = ((focusChar?.posX ?: 0.5f) - 0.5f).coerceIn(-0.5f, 0.5f)
        val dy = (((focusChar?.posY ?: 0.85f) - 0.38f * (focusChar?.scale ?: 1f)) - 0.5f).coerceIn(-0.4f, 0.4f)
        add(
            FramingItem(
                label = "Dramatis",
                spec = CameraFramePreviewSpec(2.05f, dx, dy, -5f, accent = ElectricCoral),
                selected = scene.camera == CameraPreset.DRAMATIC && scene.camZoom > 1.85f,
                tag = "cam_dramatic",
                onClick = viewModel::focusCameraDramatic,
            ),
        )
        add(
            FramingItem(
                label = "Miring Kiri",
                spec = CameraFramePreviewSpec(1.26f, 0f, 0f, -7f, accent = SketchYellow),
                selected = scene.camTilt <= -5f && scene.camZoom < 1.8f,
                tag = "cam_tilt_left",
                onClick = { viewModel.focusCameraTilt(-7f) },
            ),
        )
        add(
            FramingItem(
                label = "Miring Kanan",
                spec = CameraFramePreviewSpec(1.26f, 0f, 0f, 7f, accent = SketchYellow),
                selected = scene.camTilt >= 5f && scene.camZoom < 1.8f,
                tag = "cam_tilt_right",
                onClick = { viewModel.focusCameraTilt(7f) },
            ),
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        items.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                rowItems.forEach { item ->
                    CameraFramingCard(
                        label = item.label,
                        characters = chars,
                        previewSpec = item.spec,
                        selected = item.selected,
                        onClick = item.onClick,
                        tag = item.tag,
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
private fun CameraMotionSubTab(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val quickEasings = remember {
        listOf(
            KeyframeEasing.EASE_IN_OUT,
            KeyframeEasing.EASE_OUT,
            KeyframeEasing.EASE_IN,
            KeyframeEasing.BOUNCE,
            KeyframeEasing.SNAP,
        )
    }

    // Gentle repeating progress for live motion mini-previews (~15fps, low CPU)
    var motionProgress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var t = 0f
        while (true) {
            delay(66L)
            t = (t + 0.045f) % 1.25f
            motionProgress = t.coerceIn(0f, 1f)
        }
    }

    val active = uiState.activeScene
    val followName = remember(active.camFollowId, active.characters) {
        active.camFollowId?.let { id -> active.characters.firstOrNull { it.id == id }?.name }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Motion preview + Curve selector row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompactActionButton(
                label = if (uiState.isPreviewingCamera) "Stop" else "Lihat",
                icon = if (uiState.isPreviewingCamera) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                bgColor = if (uiState.isPreviewingCamera) ElectricCoral else MintPlay,
                fgColor = StudioBg,
                onClick = viewModel::previewCameraMotion,
                modifier = Modifier.widthIn(min = 78.dp),
                tag = "preview_camera_button",
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                quickEasings.forEach { easing ->
                    StudioChip(
                        label = easing.label,
                        selected = uiState.selectedEasing == easing,
                        onClick = { viewModel.setSelectedEasing(easing) },
                        accent = SketchYellow,
                        onAccent = StudioBg,
                        tag = "cam_easing_${easing.name.lowercase()}",
                    )
                }
            }
        }

        // Camera effects chips (live shake, punch, follow target, motion blur)
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            listOf(
                Triple("Goyang", active.camShake, viewModel::toggleCamShake),
                Triple("Hentak", active.camPunch, viewModel::toggleCamPunch),
                Triple(
                    if (followName != null) "Ikuti: $followName" else "Ikuti",
                    active.camFollowId != null,
                    viewModel::toggleCamFollow,
                ),
                Triple("Blur", active.camBlur, viewModel::toggleCamBlur),
            ).forEachIndexed { idx, (nama, aktif, aksi) ->
                val tagName = when (idx) {
                    0 -> "Goyang"
                    1 -> "Hentak"
                    2 -> "Ikuti"
                    else -> "Blur"
                }
                StudioChip(
                    label = nama,
                    selected = aktif,
                    onClick = { aksi() },
                    accent = HandleSky,
                    onAccent = StudioBg,
                    modifier = Modifier.weight(1f),
                    tag = "cam_fx_$tagName",
                )
            }
        }

        // 2-column grid of animated mini motion preview cards
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            StudioViewModel.CameraMotionPreset.entries.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    rowItems.forEach { motion ->
                        CameraMotionCard(
                            motion = motion,
                            progress = motionProgress,
                            onClick = { viewModel.applyCameraMotion(motion) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraManualSubTab(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
    camCues: List<com.example.model.TimelineCue>,
) {
    val scene = uiState.effectiveSceneForStage

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        CompactSliderRow(
            label = "Zoom",
            value = scene.camZoom,
            range = 0.85f..2.6f,
            valueLabel = "%.2fx".format(scene.camZoom),
            onValueChange = viewModel::setCameraZoom,
        )
        CompactSliderRow(
            label = "Geser X",
            value = scene.camX,
            range = -0.5f..0.5f,
            valueLabel = "%+d%%".format((scene.camX * 100f).toInt()),
            onValueChange = viewModel::setCameraX,
        )
        CompactSliderRow(
            label = "Geser Y",
            value = scene.camY,
            range = -0.4f..0.4f,
            valueLabel = "%+d%%".format((scene.camY * 100f).toInt()),
            onValueChange = viewModel::setCameraY,
        )
        CompactSliderRow(
            label = "Miring",
            value = scene.camTilt,
            range = -18f..18f,
            valueLabel = "%+.0f°".format(scene.camTilt),
            onValueChange = viewModel::setCameraTilt,
        )

        if (camCues.isNotEmpty()) {
            SectionLabel("Keyframe Kamera (${camCues.size})")
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                camCues.forEach { cue ->
                    val isNear = abs(cue.timeMs - uiState.playheadMs) <= 160L
                    Surface(
                        color = if (isNear) YellowTintBg else StudioSurfaceElevated,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(
                            width = if (isNear) 1.4.dp else 1.dp,
                            color = if (isNear) SketchYellow else StudioOutline,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 8.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { viewModel.seekTo(cue.timeMs) }
                                    .testTag("jump_cam_kf_${cue.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    color = HandleSky.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text(
                                        text = formatTimeMs(cue.timeMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = HandleSky,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    text = "◆ %.1fx · %+.0f°".format(cue.camZoom ?: 1f, cue.camTilt ?: 0f),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isNear) SketchYellow else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = cue.easing.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                )
                            }
                            IconButton(
                                onClick = { viewModel.deleteCameraKeyframe(cue.id) },
                                modifier = Modifier.testTag("delete_cam_kf_${cue.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Hapus keyframe kamera",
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
}
