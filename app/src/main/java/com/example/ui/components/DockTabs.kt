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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AccessoryType
import com.example.model.AnimPreset
import com.example.model.BackgroundPreset
import com.example.model.BrowMode
import com.example.model.CameraPreset
import com.example.model.ComicVfx
import com.example.model.HandPropType
import com.example.model.KeyframeEasing
import com.example.model.MouthShape
import com.example.model.RigView
import com.example.model.StickerType
import com.example.rig.CharacterCanvasRenderer
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.formatTimeMs
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.MintPlay
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.SwatchPalette
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
private fun CompactActionButton(
    label: String,
    icon: ImageVector,
    bgColor: Color,
    fgColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String? = null,
) {
    Box(
        modifier = modifier
            .height(42.dp)
            .clickable(onClick = onClick)
            .let { if (tag != null) it.testTag(tag) else it },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = bgColor,
            shape = RoundedCornerShape(9.dp),
            border = if (bgColor == StudioSurfaceElevated) BorderStroke(1.dp, StudioOutline) else null,
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                Icon(icon, contentDescription = null, tint = fgColor, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, color = fgColor, maxLines = 1)
            }
        }
    }
}

@Composable
private fun CompactToggleChip(
    label: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    StudioChip(
        label = if (checked) "✓ $label" else label,
        selected = checked,
        onClick = { onToggle(!checked) },
        modifier = modifier,
        accent = HandleSky,
        onAccent = Color(0xFF0E1016),
    )
}

@Composable
private fun CompactSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextPrimary, maxLines = 1)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.scale(0.80f),
        )
    }
}

// ---- 1. ANIMASI (Badan | Wajah | Keyframe sub-toggle) ----

@Composable
fun AnimTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.effectiveSceneForStage
    val ch = scene.characters.firstOrNull { it.id == uiState.selectedCharId } ?: scene.characters.first()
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
                            onAccent = Color(0xFF0E1016),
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
                SectionLabel("Kurva Gerak (${ch.name})")
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                    KeyframeEasing.entries.forEach { easing ->
                        StudioChip(
                            label = easing.label,
                            selected = uiState.selectedEasing == easing,
                            onClick = { viewModel.setSelectedEasing(easing) },
                            modifier = Modifier.weight(1f),
                            accent = HandleSky,
                            onAccent = Color(0xFF0E1016),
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
                                color = if (isNear) Color(0xFF333114) else StudioSurfaceElevated,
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

// ---- 2. TOKOH (Gaya & Arah Badan | Detail sub-toggle) ----

@Composable
fun CharacterTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.activeScene
    val ch = uiState.selectedCharacter
    var subTab by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        SubToggleBar(
            options = listOf("Gaya (${ch.name})", "Detail & Opsi"),
            selectedIndex = subTab,
            onSelect = { subTab = it },
        )

        if (subTab == 0) {
            // Character switcher + swatches
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                scene.characters.forEach { item ->
                    StudioChip(
                        label = item.name,
                        selected = item.id == ch.id,
                        onClick = { viewModel.selectCharacter(item.id) },
                        accent = Color(item.bodyColorHex),
                        onAccent = Color(0xFF14151B),
                    )
                }
                if (scene.characters.size < 3) {
                    StudioChip(
                        label = "+ Tokoh",
                        selected = false,
                        onClick = viewModel::addCharacter,
                        tag = "add_char_button",
                    )
                }
                if (scene.characters.size > 1) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(onClick = viewModel::removeSelectedCharacter),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Hapus karakter",
                            tint = ElectricCoral,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Body facing angle moved here from old Wajah tab
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                RigView.entries.forEach { v ->
                    StudioChip(
                        label = v.label,
                        selected = ch.view == v,
                        onClick = { viewModel.setView(v) },
                        modifier = Modifier.weight(1f),
                        accent = HandleSky,
                        onAccent = Color(0xFF0E1016),
                        tag = "view_${v.name.lowercase()}",
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SwatchPalette.forEach { color ->
                    val hexLong = color.toArgb().toLong() and 0xFFFFFFFFL
                    val isSelected = (ch.bodyColorHex and 0xFFFFFFFFL) == hexLong
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) Color.White else StudioOutline,
                                shape = CircleShape,
                            )
                            .clickable { viewModel.setBodyColor(hexLong) },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                AccessoryType.entries.forEach { acc ->
                    StudioChip(
                        label = acc.label,
                        selected = ch.accessory == acc,
                        onClick = { viewModel.setAccessory(acc) },
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                HandPropType.entries.forEach { prop ->
                    StudioChip(
                        label = if (prop == HandPropType.NONE) "Polos" else prop.label,
                        selected = ch.handProp == prop,
                        onClick = { viewModel.setHandProp(prop) },
                        accent = HandleSky,
                        onAccent = Color(0xFF0E1016),
                    )
                }
            }
        } else {
            CompactSliderRow("Ukuran", ch.scale, 0.5f..1.5f, "${(ch.scale * 100).toInt()}%", viewModel::setCharScale)
            CompactSliderRow("Outline", ch.outlineWidth, 2f..14f, "${ch.outlineWidth.toInt()}px", viewModel::setOutlineWidth)
            CompactSliderRow("Kasar", ch.roughness, 0f..8f, "%.1f".format(ch.roughness), viewModel::setRoughness)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                CompactToggleChip("Boil", ch.lineBoil, viewModel::setLineBoil, Modifier.weight(1f))
                CompactToggleChip("Lip", ch.lipSyncEnabled, viewModel::setLipSyncEnabled, Modifier.weight(1f))
                CompactToggleChip("IK", uiState.showHandles, viewModel::setShowHandles, Modifier.weight(1f))
                CompactToggleChip("Kaki", ch.withFeet, {
                    viewModel.setWithFeet(it)
                    viewModel.setShowShadow(true)
                }, Modifier.weight(1f))
            }
        }
    }
}

// ---- 4. KAMERA (Quick character focus + 1-tap motion + 100% free manual sliders!) ----

@Composable
fun CameraTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.effectiveSceneForStage
    val chars = uiState.activeScene.characters
    val hasCamKf = uiState.activeScene.cues.any { it.characterId == null && (it.camZoom != null || it.camera != null) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Row 1: Fokus Cepat (1-tap shortcuts — never locks manual aim!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Fokus:",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
            StudioChip(
                label = "Normal",
                selected = scene.camera == CameraPreset.NORMAL && kotlin.math.abs(scene.camZoom - 1.0f) < 0.05f,
                onClick = { viewModel.setCamera(CameraPreset.NORMAL) },
                tag = "cam_normal",
            )
            chars.forEach { ch ->
                val targetX = (ch.posX - 0.5f).coerceIn(-0.5f, 0.5f)
                val isNearChar = scene.camZoom > 1.3f && kotlin.math.abs(scene.camX - targetX) < 0.08f && scene.camera != CameraPreset.DRAMATIC
                StudioChip(
                    label = ch.name,
                    selected = isNearChar,
                    onClick = { viewModel.focusCameraOnCharacter(ch.id) },
                    tag = "cam_focus_${ch.id}",
                )
            }
            StudioChip(
                label = "Dramatis",
                selected = scene.camera == CameraPreset.DRAMATIC,
                onClick = viewModel::focusCameraDramatic,
                tag = "cam_dramatic",
            )
        }

        // Row 2: Gerak Kamera Otomatis (1-tap 2-keyframe smooth motion!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Gerak:",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
            StudioViewModel.CameraMotionPreset.entries.forEach { motion ->
                StudioChip(
                    label = motion.label,
                    selected = false,
                    onClick = { viewModel.applyCameraMotion(motion) },
                    accent = HandleSky,
                    onAccent = Color(0xFF0E1016),
                    tag = "cam_motion_${motion.name.lowercase()}",
                )
            }
        }

        // Row 3: Kontrol Manual Bebas (arahkan ke barang, meja, atau sudut mana pun!)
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

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            CompactActionButton(
                label = if (hasCamKf) "Reset + KF" else "Reset Cam",
                icon = Icons.Rounded.Refresh,
                bgColor = StudioSurfaceElevated,
                fgColor = TextPrimary,
                onClick = viewModel::resetCamera,
                modifier = Modifier.weight(1f),
                tag = "reset_cam_button",
            )
            CompactActionButton(
                label = "KF Kamera ◆",
                icon = Icons.Rounded.Add,
                bgColor = HandleSky,
                fgColor = Color(0xFF0E1016),
                onClick = viewModel::addCameraKeyframeAtPlayhead,
                modifier = Modifier.weight(1f),
                tag = "save_cam_kf_button",
            )
        }
    }
}

// ---- 5. FX & LATAR (Efek | Latar sub-toggle) ----

// ---- 5. LATAR (Dedicated background picker with Green Screen & Gallery preview!) ----

@Composable
fun BgTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
    onPickGalleryBg: () -> Unit,
) {
    val scene = uiState.effectiveSceneForStage
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BackgroundPreset.entries.forEach { bg ->
                if (bg == BackgroundPreset.GALLERY) {
                    val selected = scene.background == bg
                    val customPath = scene.customBgUri
                    Box(
                        modifier = Modifier
                            .size(width = 82.dp, height = 68.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioSurfaceElevated)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) SketchYellow else StudioOutline,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .clickable(onClick = onPickGalleryBg)
                            .testTag("bg_gallery_picker"),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (!customPath.isNullOrBlank()) {
                            AsyncImage(
                                model = java.io.File(customPath),
                                contentDescription = bg.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize(),
                            )
                        } else {
                            Icon(
                                Icons.Rounded.Image,
                                contentDescription = stringResource(R.string.cd_bg_thumbnail),
                                tint = if (selected) SketchYellow else HandleSky,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(bottom = 12.dp)
                                    .size(22.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xAA0E1016))
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (!customPath.isNullOrBlank()) "Ganti Foto" else bg.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                } else {
                    val resId = CharacterCanvasRenderer.getBackgroundResId(bg)
                    val selected = scene.background == bg
                    Box(
                        modifier = Modifier
                            .size(width = 82.dp, height = 68.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) SketchYellow else StudioOutline,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .clickable { viewModel.setBackground(bg) }
                            .testTag("bg_${bg.name.lowercase()}"),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (resId != null) {
                            val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
                            AsyncImage(
                                model = resId,
                                contentDescription = bg.label,
                                placeholder = previewPainter,
                                error = previewPainter,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize(),
                            )
                        } else {
                            val fillColor = when (bg) {
                                BackgroundPreset.PINK -> Color(0xFFFF79B9)
                                BackgroundPreset.WHITE -> Color(0xFFF8FAFC)
                                BackgroundPreset.CHECKER -> Color(0xFF16A34A)
                                else -> Color(0xFF282E42)
                            }
                            Box(modifier = Modifier.matchParentSize().background(fillColor))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xAA0E1016))
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(bg.label, style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
                        }
                    }
                }
            }
        }
        if (scene.background == BackgroundPreset.CHECKER) {
            Text(
                text = "Saat export MP4 otomatis jadi layar hijau (green screen).",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
            )
        }
    }
}

// ---- 6. EFEK (Screen VFX only — toggle each chip directly) ----

@Composable
fun FxTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.effectiveSceneForStage
    val screenVfx = ComicVfx.entries.filterNot { it.isHeadVfx }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        screenVfx.forEach { vfx ->
            StudioChip(
                label = vfx.label,
                selected = scene.activeVfx.contains(vfx),
                onClick = { viewModel.toggleVfx(vfx) },
                accent = HandleSky,
                onAccent = Color(0xFF0E1016),
                tag = "vfx_${vfx.name.lowercase()}",
            )
        }
    }
}

// ---- 7. STIKER (Mini-preview picker + free-position/scale/rotate controls!) ----

@Composable
fun StickerTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.activeScene
    val selectedSticker = uiState.selectedStickerId?.let { id ->
        scene.stickers.firstOrNull { it.id == id }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Horizontal gallery of REAL drawn mini sticker previews
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StickerType.entries.forEach { type ->
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier
                        .size(width = 62.dp, height = 62.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { viewModel.addSticker(type) }
                        .testTag("add_sticker_${type.name.lowercase()}"),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(4.dp),
                    ) {
                        Canvas(modifier = Modifier.size(34.dp)) {
                            drawIntoCanvas { canvas ->
                                CharacterCanvasRenderer.drawStickerGraphic(
                                    canvas = canvas.nativeCanvas,
                                    type = type,
                                    cx = size.width * 0.5f,
                                    cy = size.height * 0.5f,
                                    size = size.minDimension * 0.92f,
                                    timeSec = 0f,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = type.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (selectedSticker != null) {
            CompactSliderRow(
                label = "Ukuran",
                value = selectedSticker.scale,
                range = 0.4f..2.8f,
                valueLabel = "${(selectedSticker.scale * 100).toInt()}%",
                onValueChange = { viewModel.scaleSticker(selectedSticker.id, it) },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    CompactSliderRow(
                        label = "Putar",
                        value = selectedSticker.rotation,
                        range = -180f..180f,
                        valueLabel = "%+.0f°".format(selectedSticker.rotation),
                        onValueChange = { viewModel.rotateSticker(selectedSticker.id, it) },
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ElectricCoral.copy(alpha = 0.2f))
                        .clickable { viewModel.deleteSticker(selectedSticker.id) }
                        .testTag("delete_selected_sticker"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Hapus stiker",
                        tint = ElectricCoral,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            Text(
                text = "Ketuk stiker untuk menambah. Geser di layar · tarik titik biru untuk ukuran & putar.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
            )
        }
    }
}

// ---- 7. DIALOG (Unified: speaker + voice dubbing + waveform + subtitle + lip-sync!) ----

@Composable
fun DialogTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
    onUploadAudio: () -> Unit,
    onToggleRecord: () -> Unit,
) {
    val scene = uiState.activeScene
    val effScene = uiState.effectiveSceneForStage
    val chars = scene.characters
    val allSpeaking = chars.size > 1 && chars.all { it.lipSyncEnabled }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // 1. Voice source row: Rekam Mic, MP3/WAV, Preview Play, Delete
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            CompactActionButton(
                label = if (uiState.isRecording) "Stop REC" else "Rekam Mic",
                icon = if (uiState.isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                bgColor = if (uiState.isRecording) ElectricCoral else StudioSurfaceElevated,
                fgColor = if (uiState.isRecording) Color.White else ElectricCoral,
                onClick = onToggleRecord,
                modifier = Modifier.weight(1f),
                tag = "record_button",
            )
            CompactActionButton(
                label = "MP3/WAV",
                icon = Icons.Rounded.UploadFile,
                bgColor = HandleSky,
                fgColor = Color(0xFF0E1016),
                onClick = onUploadAudio,
                modifier = Modifier.weight(1f),
                tag = "upload_audio_button",
            )
            if (scene.audioPath != null) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (uiState.isPreviewingAudio) MintPlay else StudioSurfaceElevated)
                        .border(1.dp, MintPlay.copy(alpha = 0.65f), RoundedCornerShape(9.dp))
                        .clickable(onClick = viewModel::toggleAudioPreview)
                        .testTag("preview_audio_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (uiState.isPreviewingAudio) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (uiState.isPreviewingAudio) "Hentikan pratinjau" else "Putar suara",
                        tint = if (uiState.isPreviewingAudio) Color(0xFF0E1016) else MintPlay,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(ElectricCoral.copy(alpha = 0.2f))
                        .clickable(onClick = viewModel::clearAudio)
                        .testTag("delete_audio_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Hapus audio",
                        tint = ElectricCoral,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // 2. Live mic level meter while recording, OR compact mini waveform + duration chip
        if (uiState.isRecording) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ElectricCoral.copy(alpha = 0.14f))
                    .border(1.dp, ElectricCoral.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "REC",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCoral,
                )
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp),
                ) {
                    val level = uiState.liveMicLevel.coerceIn(0f, 1f)
                    drawRoundRect(
                        color = Color(0xFF2B2430),
                        cornerRadius = CornerRadius(size.height / 2f),
                    )
                    if (level > 0.01f) {
                        drawRoundRect(
                            color = ElectricCoral,
                            size = Size(size.width * level, size.height),
                            cornerRadius = CornerRadius(size.height / 2f),
                        )
                    }
                }
                Text(
                    text = "${(uiState.liveMicLevel * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                )
            }
        } else if (scene.audioPath != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioSurfaceElevated)
                    .border(1.dp, StudioOutline, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(18.dp),
                ) {
                    val bars = uiState.waveformBars.ifEmpty { List(24) { 0.18f } }
                    val step = size.width / bars.size.coerceAtLeast(1)
                    val barW = (step * 0.58f).coerceAtLeast(2f)
                    val progress = (uiState.playheadMs.toFloat() / scene.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                    bars.forEachIndexed { idx, amp ->
                        val h = (size.height * amp.coerceIn(0.12f, 1f)).coerceAtLeast(3f)
                        val x = idx * step + (step - barW) / 2f
                        val active = (idx.toFloat() / bars.size.coerceAtLeast(1)) <= progress
                        drawRoundRect(
                            color = if (uiState.isPreviewingAudio || active) SketchYellow else HandleSky.copy(alpha = 0.5f),
                            topLeft = Offset(x, (size.height - h) / 2f),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f),
                        )
                    }
                }
                Text(
                    text = formatTimeMs(scene.audioDurationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = SketchYellow,
                    maxLines = 1,
                )
            }
        }

        // 3. Who speaks (controls lipSyncEnabled right inside Dialog!)
        if (chars.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Bicara:",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
                chars.forEach { ch ->
                    val selected = !allSpeaking && ch.lipSyncEnabled
                    StudioChip(
                        label = ch.name,
                        selected = selected,
                        onClick = { viewModel.setSpeakerMode(ch.id) },
                        modifier = Modifier.testTag("speaker_chip_${ch.id}"),
                        accent = SketchYellow,
                        onAccent = OnSketchYellow,
                    )
                }
                if (chars.size > 1) {
                    StudioChip(
                        label = "Semua",
                        selected = allSpeaking,
                        onClick = { viewModel.setSpeakerMode(null) },
                        modifier = Modifier.testTag("speaker_chip_all"),
                        accent = SketchYellow,
                        onAccent = OnSketchYellow,
                    )
                }
            }
        }

        // 4. Dialogue bubble text
        OutlinedTextField(
            value = effScene.caption,
            onValueChange = viewModel::setCaption,
            label = { Text("Teks Dialog", style = MaterialTheme.typography.bodySmall) },
            placeholder = { Text("Tulis dialog lucu di sini...", style = MaterialTheme.typography.bodySmall) },
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            trailingIcon = {
                if (effScene.caption.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setCaption("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Hapus dialog",
                            tint = ElectricCoral,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("caption_input"),
        )

        // 5. Compact lip-sync tuning
        CompactSliderRow(
            label = "Peka",
            value = scene.lipSensitivity,
            range = 0.4f..2.6f,
            valueLabel = "%.1fx".format(scene.lipSensitivity),
            onValueChange = viewModel::setLipSensitivity,
        )
        CompactSwitchRow("Angguk kepala saat bicara", scene.headNodOnTalk, viewModel::setHeadNod)
    }
}
