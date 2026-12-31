package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.model.AspectMode
import com.example.model.ExportFps
import com.example.model.ExportResolution
import com.example.model.ProjectData
import com.example.ui.ExportUiState
import com.example.ui.formatTimeMs
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.MintPlay
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.YellowTintCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsBottomSheet(
    projects: List<ProjectData>,
    currentProjectId: String,
    onOpenProject: (ProjectData) -> Unit,
    onCreateProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    var pendingDeleteProject by remember { mutableStateOf<ProjectData?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp, bottom = 4.dp)
                    .size(width = 32.dp, height = 3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(StudioOutline),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Proyek Animasi", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close_dialog), tint = TextSecondary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("Judul episode baru...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        onCreateProject(newName.ifBlank { "Episode ${projects.size + 1}" })
                        newName = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SketchYellow, contentColor = OnSketchYellow),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 42.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Buat")
                }
            }

            projects.forEach { proj ->
                val isCurrent = proj.id == currentProjectId
                val totalDur = proj.scenes.sumOf { it.durationMs }
                val groupCount = proj.scenes.map { it.sceneGroupId }.distinct().size
                Surface(
                    color = if (isCurrent) YellowTintCard else StudioSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isCurrent) SketchYellow else StudioOutline),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenProject(proj) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                Icons.Rounded.Movie,
                                contentDescription = null,
                                tint = if (isCurrent) SketchYellow else TextSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(proj.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "$groupCount scene · ${proj.scenes.size} shot · ${formatTimeMs(totalDur)} · ${proj.aspectMode.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                        if (projects.size > 1) {
                            IconButton(onClick = { pendingDeleteProject = proj }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Hapus proyek", tint = ElectricCoral, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteProject?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProject = null },
            containerColor = StudioSurface,
            title = {
                Text("Hapus \"${target.name}\"?", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            },
            text = {
                Text(
                    "Semua scene, shot, dan keyframe di proyek ini akan dihapus permanen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProject(target.id)
                        pendingDeleteProject = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral, contentColor = Color.White),
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProject = null }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
fun ExportProgressDialog(
    state: ExportUiState,
    onDismiss: () -> Unit,
) {
    if (state is ExportUiState.Idle) return
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = { if (state !is ExportUiState.Running) onDismiss() },
        containerColor = StudioSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (state) {
                    is ExportUiState.Running -> Text("Merender...", color = TextPrimary)
                    is ExportUiState.Success -> {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MintPlay)
                        Text("Hasil Siap!", color = TextPrimary)
                    }
                    is ExportUiState.Error -> {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = ElectricCoral)
                        Text("Export Gagal", color = TextPrimary)
                    }
                    ExportUiState.Idle -> Unit
                }
            }
        },
        text = {
            when (state) {
                is ExportUiState.Running -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Menggambar karakter, efek komik, dan kamera frame demi frame...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        LinearProgressIndicator(
                            progress = { state.progress },
                            color = SketchYellow,
                            trackColor = StudioSurfaceElevated,
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                        )
                        Text(
                            "${(state.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = SketchYellow,
                        )
                    }
                }
                is ExportUiState.Success -> {
                    Text(
                        "Tersimpan di folder ${if (state.result.cacheFile.extension == "gif") "Pictures" else "Movies"}/KocakRig (${formatTimeMs(state.result.durationMs)}). Siap dibagikan ke TikTok, Reels, atau YouTube Shorts!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
                is ExportUiState.Error -> {
                    Text(state.message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                ExportUiState.Idle -> Unit
            }
        },
        confirmButton = {
            if (state is ExportUiState.Success) {
                Button(
                    onClick = {
                        val shareUri = state.result.galleryUri ?: FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            state.result.cacheFile,
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = if (state.result.cacheFile.extension == "gif") "image/gif" else "video/mp4"
                            putExtra(Intent.EXTRA_STREAM, shareUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Bagikan dari KocakRig"))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SketchYellow, contentColor = OnSketchYellow),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bagikan")
                }
            }
        },
        dismissButton = {
            if (state !is ExportUiState.Running) {
                TextButton(onClick = onDismiss) {
                    Text("Tutup", color = TextSecondary)
                }
            }
        },
    )
}

@Composable
fun ExportOptionsDialog(
    aspectMode: AspectMode,
    resolution: ExportResolution,
    fpsOption: ExportFps,
    onSelectResolution: (ExportResolution) -> Unit,
    onSelectFps: (ExportFps) -> Unit,
    onStartExport: () -> Unit,
    onExportGif: () -> Unit,
    onDismiss: () -> Unit,
) {
    val (outW, outH) = aspectMode.exportDimensions(resolution)
    val supported = androidx.compose.runtime.remember(aspectMode, fpsOption) {
        ExportResolution.entries.filter { com.example.export.isExportSupported(aspectMode, it, fpsOption) }
    }
    // Pilihan 2K/4K bisa jadi tidak didukung setelah rasio atau FPS diganti
    androidx.compose.runtime.LaunchedEffect(supported, resolution) {
        if (resolution !in supported) onSelectResolution(ExportResolution.FHD_1080P)
    }
    val speedHint = when {
        resolution.shortEdge > 1080 ->
            "Sangat tajam (${outW}×${outH}), render lebih lama dan file besar."
        resolution == ExportResolution.FHD_1080P && fpsOption == ExportFps.FPS_60 ->
            "Paling tajam & halus (render sedikit lebih lama)."
        resolution == ExportResolution.FHD_1080P ->
            "Kualitas tajam Full HD (${outW}×${outH})."
        fpsOption == ExportFps.FPS_60 ->
            "Gerakan sangat halus di ukuran file ringan."
        else ->
            "Cepat dirender & hemat penyimpanan (${outW}×${outH})."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Pengaturan Ekspor", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Rasio ${aspectMode.label} · ${outW}×${outH} px · ${fpsOption.label}",
                    color = SketchYellow,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Resolusi", color = TextSecondary, style = MaterialTheme.typography.labelMedium)
                    supported.chunked(3).forEach { line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        line.forEach { res ->
                            val selected = res == resolution
                            Surface(
                                color = if (selected) SketchYellow else StudioSurfaceElevated,
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectResolution(res) }
                                    .testTag("export_res_${res.shortEdge}"),
                            ) {
                                androidx.compose.foundation.layout.Box(
                                    modifier = Modifier.padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = res.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) OnSketchYellow else TextPrimary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Frame Rate (FPS)", color = TextSecondary, style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ExportFps.entries.forEach { fps ->
                            val selected = fps == fpsOption
                            Surface(
                                color = if (selected) SketchYellow else StudioSurfaceElevated,
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectFps(fps) }
                                    .testTag("export_fps_${fps.fps}"),
                            ) {
                                androidx.compose.foundation.layout.Box(
                                    modifier = Modifier.padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = fps.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) OnSketchYellow else TextPrimary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = speedHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                TextButton(
                    onClick = onExportGif,
                    modifier = Modifier.fillMaxWidth().testTag("export_gif_button"),
                ) {
                    Text("Ekspor GIF (tanpa suara · 360p · 10 FPS)", color = SketchYellow, style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onStartExport,
                colors = ButtonDefaults.buttonColors(containerColor = SketchYellow, contentColor = OnSketchYellow),
                modifier = Modifier.testTag("export_confirm_button"),
            ) {
                Text("Mulai Ekspor")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        },
    )
}

