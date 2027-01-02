package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.ModelDownloadState
import com.example.ai.ModelStore
import com.example.ai.formatModelSize
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.MintPlay
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioOutlineSubtle
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit,
    downloadScope: CoroutineScope = rememberCoroutineScope(),
) {
    val context = LocalContext.current
    val scope = downloadScope
    val modelStates by ModelStore.states.collectAsState()
    var pendingDeleteModel by remember { mutableStateOf<ModelStore.Model?>(null) }
    var pendingDeleteAll by remember { mutableStateOf(false) }
    var isBatchDownloading by remember { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(Unit) {
        ModelStore.refresh(context)
    }

    val models = ModelStore.allModels
    val installedCount = models.count { modelStates[it.id] is ModelDownloadState.Ready }
    val totalUsedBytes = models.sumOf { (modelStates[it.id] as? ModelDownloadState.Ready)?.bytes ?: 0L }
    val totalApproxMb = models.sumOf { it.megabytes }
    val anyDownloading = models.any { modelStates[it.id] is ModelDownloadState.Downloading }
    val anyMissing = models.any { modelStates[it.id] !is ModelDownloadState.Ready }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(StudioOutline),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.settings_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("settings_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_dialog),
                        tint = TextSecondary,
                    )
                }
            }

            // Storage & Batch Action Summary Card
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, StudioOutlineSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(StudioSurfaceHighest),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storage,
                                contentDescription = null,
                                tint = if (installedCount == models.size) MintPlay else SketchYellow,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$installedCount dari ${models.size} model siap offline",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                            )
                            Text(
                                text = "Terpakai ${formatModelSize(totalUsedBytes)} · Total semua ~$totalApproxMb MB",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (anyMissing) {
                            Button(
                                onClick = {
                                    if (!isBatchDownloading && !anyDownloading) {
                                        isBatchDownloading = true
                                        scope.launch {
                                            try {
                                                var okCount = 0
                                                var failed = false
                                                for (m in models) {
                                                    if (ModelStore.isInstalled(context, m)) {
                                                        okCount++
                                                        continue
                                                    }
                                                    val ok = ModelStore.downloadDirect(context, m)
                                                    if (ok) okCount++ else failed = true
                                                }
                                                onShowMessage(
                                                    if (!failed) "Semua model AI siap dipakai offline."
                                                    else "Sebagian model belum terunduh ($okCount/${models.size}).",
                                                )
                                            } finally {
                                                isBatchDownloading = false
                                            }
                                        }
                                    }
                                },
                                enabled = !isBatchDownloading && !anyDownloading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SketchYellow,
                                    contentColor = OnSketchYellow,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_download_all_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isBatchDownloading) "Mengunduh..." else "Unduh Semua",
                                    maxLines = 1,
                                )
                            }
                        }

                        if (installedCount > 0) {
                            OutlinedButton(
                                onClick = { pendingDeleteAll = true },
                                enabled = !anyDownloading && !isBatchDownloading,
                                border = BorderStroke(1.dp, ElectricCoral.copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .let { if (!anyMissing) it.weight(1f) else it }
                                    .testTag("settings_delete_all_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = ElectricCoral,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Hapus Semua",
                                    color = ElectricCoral,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // Section Title
            Text(
                text = "Model AI Lokal (Unduh Sekali)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                text = "Semua model disimpan di penyimpanan aplikasi agar tetap jalan tanpa internet. Sebaiknya gunakan Wi-Fi untuk model besar.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )

            // Individual Model Cards
            models.forEach { model ->
                val state = modelStates[model.id] ?: ModelDownloadState.NotDownloaded
                ModelItemCard(
                    model = model,
                    state = state,
                    icon = modelIcon(model.id),
                    accent = modelAccent(model.id),
                    onDownload = {
                        scope.launch {
                            val ok = ModelStore.downloadDirect(context, model)
                            if (ok) {
                                onShowMessage("${model.title} siap dipakai offline.")
                            }
                        }
                    },
                    onCancel = { ModelStore.cancel(model.id) },
                    onDelete = { pendingDeleteModel = model },
                )
            }
        }
    }

    pendingDeleteModel?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteModel = null },
            containerColor = StudioSurfaceElevated,
            title = {
                Text(
                    text = "Hapus model ${target.title}?",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = "Ruang penyimpanan sekitar ${target.megabytes} MB akan dibebaskan. Model bisa diunduh ulang kapan saja dari Pengaturan.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDelete = target
                        pendingDeleteModel = null
                        scope.launch {
                            ModelStore.delete(context, toDelete)
                            onShowMessage("Model ${toDelete.title} dihapus.")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCoral,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.testTag("settings_confirm_delete_model"),
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteModel = null }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }

    if (pendingDeleteAll) {
        AlertDialog(
            onDismissRequest = { pendingDeleteAll = false },
            containerColor = StudioSurfaceElevated,
            title = {
                Text(
                    text = "Hapus semua model AI?",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = "Semua berkas model (${formatModelSize(totalUsedBytes)}) akan dihapus dari HP. Kamu bisa mengunduhnya kembali kapan saja.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteAll = false
                        scope.launch {
                            models.forEach { ModelStore.delete(context, it) }
                            onShowMessage("Semua model AI dihapus.")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCoral,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.testTag("settings_confirm_delete_all"),
                ) {
                    Text("Hapus Semua")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteAll = false }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun ModelItemCard(
    model: ModelStore.Model,
    state: ModelDownloadState,
    icon: ImageVector,
    accent: Color,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    val borderColor = when (state) {
        is ModelDownloadState.Ready -> MintPlay.copy(alpha = 0.55f)
        is ModelDownloadState.Downloading -> SketchYellow.copy(alpha = 0.75f)
        is ModelDownloadState.Error -> ElectricCoral.copy(alpha = 0.65f)
        ModelDownloadState.NotDownloaded -> StudioOutline
    }

    Surface(
        color = StudioSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("model_card_${model.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = model.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            color = StudioSurfaceHighest,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = when (state) {
                                    is ModelDownloadState.Ready -> formatModelSize(state.bytes)
                                    else -> "~${model.megabytes} MB"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }

                    Text(
                        text = model.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }

            // Progress bar while downloading
            AnimatedVisibility(visible = state is ModelDownloadState.Downloading) {
                if (state is ModelDownloadState.Downloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { state.progress },
                            color = SketchYellow,
                            trackColor = StudioOutline,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${formatModelSize(state.downloadedBytes)} / ${formatModelSize(state.totalBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                            Text(
                                text = "${(state.progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = SketchYellow,
                            )
                        }
                    }
                }
            }

            // Error hint
            AnimatedVisibility(visible = state is ModelDownloadState.Error) {
                if (state is ModelDownloadState.Error) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = ElectricCoral,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricCoral,
                        )
                    }
                }
            }

            // Status & Action row (full 48.dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    when (state) {
                        is ModelDownloadState.Ready -> {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Model siap offline",
                                tint = MintPlay,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Siap offline",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MintPlay,
                            )
                        }
                        is ModelDownloadState.Downloading -> {
                            Text(
                                text = "Mengunduh...",
                                style = MaterialTheme.typography.labelMedium,
                                color = SketchYellow,
                            )
                        }
                        is ModelDownloadState.Error -> {
                            Text(
                                text = "Gagal diunduh",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCoral,
                            )
                        }
                        ModelDownloadState.NotDownloaded -> {
                            Text(
                                text = "Belum diunduh",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                }

                when (state) {
                    is ModelDownloadState.Ready -> {
                        OutlinedButton(
                            onClick = onDelete,
                            border = BorderStroke(1.dp, ElectricCoral.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("model_delete_${model.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Hapus model ${model.title}",
                                tint = ElectricCoral,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Hapus", color = ElectricCoral, maxLines = 1)
                        }
                    }
                    is ModelDownloadState.Downloading -> {
                        OutlinedButton(
                            onClick = onCancel,
                            border = BorderStroke(1.dp, ElectricCoral.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("model_cancel_${model.id}"),
                        ) {
                            Text("Batal", color = ElectricCoral, maxLines = 1)
                        }
                    }
                    is ModelDownloadState.Error, ModelDownloadState.NotDownloaded -> {
                        Button(
                            onClick = onDownload,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = StudioBg,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("model_download_${model.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDownload,
                                contentDescription = "Unduh model ${model.title}",
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (state is ModelDownloadState.Error) "Coba Lagi" else "Unduh",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun modelIcon(modelId: String): ImageVector = when (modelId) {
    ModelStore.cutout.id -> Icons.Rounded.AutoFixHigh
    ModelStore.phones.id -> Icons.Rounded.RecordVoiceOver
    ModelStore.whisper.id -> Icons.Rounded.Subtitles
    ModelStore.color.id -> Icons.Rounded.Palette
    else -> Icons.Rounded.CloudDownload
}

private fun modelAccent(modelId: String): Color = when (modelId) {
    ModelStore.cutout.id -> HandleSky
    ModelStore.phones.id -> MintPlay
    ModelStore.whisper.id -> SketchYellow
    ModelStore.color.id -> ElectricCoral
    else -> SketchYellow
}
