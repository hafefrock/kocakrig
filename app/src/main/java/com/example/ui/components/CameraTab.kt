package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.CameraPreset
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.theme.HandleSky
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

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
                    onAccent = StudioBg,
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
                fgColor = StudioBg,
                onClick = viewModel::addCameraKeyframeAtPlayhead,
                modifier = Modifier.weight(1f),
                tag = "save_cam_kf_button",
            )
        }
    }
}
