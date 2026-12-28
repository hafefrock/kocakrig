package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.BackgroundPreset
import com.example.rig.CharacterCanvasRenderer
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.GreenScreenPreview
import com.example.ui.theme.HandleSky
import com.example.ui.theme.ScrimOverlay
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StagePink
import com.example.ui.theme.StageWhite
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

// ---- 5. LATAR (Built-in presets, Green Screen, and saved/deletable custom photo library) ----

@Composable
fun BgTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
    onPickGalleryBg: () -> Unit,
) {
    val scene = uiState.effectiveSceneForStage
    val savedBgs = uiState.savedBackgrounds
    val activeCustomPath = if (scene.background == BackgroundPreset.GALLERY) scene.customBgUri else null
    var pendingDeletePath by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Built-in background presets
            BackgroundPreset.entries
                .filter { it != BackgroundPreset.GALLERY }
                .forEach { bg ->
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
                                BackgroundPreset.PINK -> StagePink
                                BackgroundPreset.WHITE -> StageWhite
                                BackgroundPreset.CHECKER -> GreenScreenPreview
                                else -> StudioSurfaceHighest
                            }
                            Box(modifier = Modifier.matchParentSize().background(fillColor))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ScrimOverlay)
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(bg.label, style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
                        }
                    }
                }

            // Always-visible button to add and save a new background photo
            Box(
                modifier = Modifier
                    .size(width = 82.dp, height = 68.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioSurfaceElevated)
                    .border(
                        width = 1.dp,
                        color = HandleSky.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(10.dp),
                    )
                    .clickable(onClick = onPickGalleryBg)
                    .testTag("bg_gallery_picker"),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Icon(
                    Icons.Rounded.AddPhotoAlternate,
                    contentDescription = stringResource(R.string.cd_add_bg),
                    tint = HandleSky,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = 14.dp)
                        .size(24.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ScrimOverlay)
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+ Tambah",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }

            // Saved custom backgrounds (reusable across scenes & projects)
            savedBgs.forEachIndexed { idx, path ->
                val selected = activeCustomPath == path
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
                        .clickable { viewModel.selectSavedBackground(path) }
                        .testTag("bg_saved_$idx"),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    AsyncImage(
                        model = File(path),
                        contentDescription = "Latar tersimpan ${idx + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ScrimOverlay)
                            .padding(vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (selected) "Dipakai" else "Foto ${idx + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) SketchYellow else Color.White,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Saved background status & delete control (48.dp touch target)
        if (savedBgs.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (activeCustomPath != null && activeCustomPath in savedBgs) {
                        "Foto aktif (${savedBgs.size} latar tersimpan)"
                    } else {
                        "${savedBgs.size} latar tersimpan — ketuk foto untuk pakai/hapus"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                if (activeCustomPath != null && activeCustomPath in savedBgs) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, ElectricCoral.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .clickable { pendingDeletePath = activeCustomPath }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("bg_delete_button"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_bg),
                            tint = ElectricCoral,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Hapus",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCoral,
                            maxLines = 1,
                        )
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

    pendingDeletePath?.let { targetPath ->
        AlertDialog(
            onDismissRequest = { pendingDeletePath = null },
            containerColor = StudioSurfaceElevated,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Hapus latar belakang?") },
            text = { Text("Foto ini akan dihapus permanen dari penyimpanan aplikasi.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSavedBackground(targetPath)
                        pendingDeletePath = null
                    },
                    modifier = Modifier.testTag("bg_delete_confirm_button"),
                ) {
                    Text("Hapus", color = ElectricCoral)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeletePath = null },
                    modifier = Modifier.testTag("bg_delete_cancel_button"),
                ) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }
}
