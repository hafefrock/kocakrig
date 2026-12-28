package com.example.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.formatTimeMs
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.MeterTrackBg
import com.example.ui.theme.MintPlay
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

// ---- 8. DIALOG (Unified: speaker + voice dubbing + waveform + subtitle + lip-sync!) ----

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
                fgColor = StudioBg,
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
                        tint = if (uiState.isPreviewingAudio) StudioBg else MintPlay,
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
                        color = MeterTrackBg,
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
