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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CaptionAnim
import com.example.model.CaptionFont
import com.example.model.CaptionShape
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.autoSubtitle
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
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val CAPTION_TEXT_SWATCHES = listOf(
    0xFF1A1A1AL to "Hitam",
    0xFFFFFFFFL to "Putih",
    0xFFFFFE22L to "Kuning",
    0xFFEF4444L to "Merah",
    0xFF38BDF8L to "Biru",
    0xFF34D399L to "Hijau",
    0xFFFF79B9L to "Pink",
    0xFFFB923CL to "Oranye",
)

private val CAPTION_BG_SWATCHES = listOf(
    0xFFFFFFFFL to "Putih",
    0xFF141722L to "Hitam",
    0xFFFFFE22L to "Kuning",
    0xFFEF4444L to "Merah",
    0xFF38BDF8L to "Biru",
    0xFFFF79B9L to "Pink",
    0xFF34D399L to "Hijau",
    0xFF8B5CF6L to "Ungu",
)

// ---- 8. DIALOG (Unified: voice dubbing + lip-sync + animated subtitle/speech bubble!) ----

@Composable
fun DialogTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
    onUploadAudio: () -> Unit,
    onToggleRecord: () -> Unit,
) {
    var subTab by remember { mutableIntStateOf(if (uiState.selectedCaption) 1 else 0) }
    LaunchedEffect(uiState.selectedCaption) {
        if (uiState.selectedCaption) subTab = 1
    }
    val scene = uiState.activeScene
    val effScene = uiState.effectiveSceneForStage
    val chars = scene.characters
    val voiceClips = scene.effectiveVoiceClips()
    val selectedClip = uiState.selectedVoiceClip
    val targetAll = uiState.dialogTargetAll && chars.size > 1
    val targetChar = if (targetAll) null else uiState.selectedCharacter

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SubToggleBar(
            options = listOf("Dialog", "SFX", "Musik", "Mixer"),
            selectedIndex = 0,
            onSelect = { idx ->
                if (idx > 0) viewModel.openAudioSubTab(idx - 1)
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioChip(
                label = "Suara & Teks",
                selected = subTab == 0,
                onClick = { subTab = 0 },
                modifier = Modifier.weight(1f),
                accent = HandleSky,
                onAccent = StudioBg,
                tag = "dialog_mode_voice",
            )
            StudioChip(
                label = "Gaya Balon",
                selected = subTab == 1,
                onClick = {
                    subTab = 1
                    if (scene.caption.isNotBlank()) {
                        viewModel.selectCaption(true)
                    }
                },
                modifier = Modifier.weight(1f),
                accent = HandleSky,
                onAccent = StudioBg,
                tag = "dialog_mode_bubble",
            )
        }

        if (subTab == 0) {
            // 1. Target character selector ("Siapa yang Bicara / Tambah suara ke tokoh mana?")
            if (chars.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = "Tokoh:",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                    chars.forEach { ch ->
                        val selected = !targetAll && targetChar?.id == ch.id
                        val count = voiceClips.count { it.characterId == ch.id }
                        val chColor = Color(ch.bodyColorHex)
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) chColor.copy(alpha = 0.22f) else StudioSurfaceElevated)
                                .border(
                                    width = if (selected) 1.dp else 0.6.dp,
                                    color = if (selected) chColor else StudioOutline,
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .clickable { viewModel.setSpeakerMode(ch.id) }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("speaker_chip_${ch.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(chColor)
                                    .border(0.6.dp, Color.Black.copy(alpha = 0.35f), CircleShape),
                            )
                            Text(
                                text = if (count > 0) "${ch.name} ($count)" else ch.name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (selected) TextPrimary else TextSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                    if (chars.size > 1) {
                        StudioChip(
                            label = "Semua",
                            selected = targetAll,
                            onClick = { viewModel.setSpeakerMode(null) },
                            modifier = Modifier.testTag("speaker_chip_all"),
                            accent = SketchYellow,
                            onAccent = OnSketchYellow,
                        )
                    }
                }
            }

            // 2. Voice source row: Rekam Mic / MP3/WAV (adds clip for selected character at current playhead!)
            val targetBadge = targetChar?.name ?: "Semua"
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                CompactActionButton(
                    label = if (uiState.isRecording) "Stop REC" else "Rekam · $targetBadge",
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
                    modifier = Modifier.weight(0.75f),
                    tag = "upload_audio_button",
                )
            }

            // 3. Live mic level meter while recording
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
                        text = "REC · $targetBadge",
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
            }

            // 4. Per-character voice clips list
            if (voiceClips.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    voiceClips.forEach { clip ->
                        val owner = chars.firstOrNull { it.id == clip.characterId }
                        val ownerColor = if (owner != null) Color(owner.bodyColorHex) else HandleSky
                        val ownerLabel = owner?.name ?: "Semua"
                        val isSelected = selectedClip?.id == clip.id
                        val isPreviewingThis = uiState.isPreviewingAudio && uiState.previewingVoiceClipId == clip.id
                        val bars = uiState.voiceWaveformMap[clip.id] ?: uiState.waveformBars

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) ownerColor.copy(alpha = 0.12f) else StudioSurfaceElevated)
                                .border(
                                    width = if (isSelected) 1.dp else 0.5.dp,
                                    color = if (isSelected) ownerColor.copy(alpha = 0.85f) else StudioOutline,
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .clickable { viewModel.selectVoiceClip(clip.id, seekToClip = true) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("voice_clip_row_${clip.id}"),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(ownerColor)
                                        .border(0.5.dp, Color.Black.copy(alpha = 0.35f), CircleShape),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$ownerLabel · ${clip.name.substringBeforeLast('.')}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "Mulai ${formatTimeMs(clip.startMs)} · Dur ${formatTimeMs(clip.durationMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (isPreviewingThis) MintPlay else StudioBg.copy(alpha = 0.55f))
                                        .clickable { viewModel.toggleAudioPreview(clip.id) }
                                        .testTag("preview_audio_button_${clip.id}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (isPreviewingThis) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPreviewingThis) "Hentikan pratinjau" else "Putar klip $ownerLabel",
                                        tint = if (isPreviewingThis) StudioBg else MintPlay,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(ElectricCoral.copy(alpha = 0.16f))
                                        .clickable { viewModel.removeVoiceClip(clip.id) }
                                        .testTag("delete_audio_button_${clip.id}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Hapus klip $ownerLabel",
                                        tint = ElectricCoral,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }

                            if (isSelected) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(14.dp)
                                        .padding(horizontal = 2.dp),
                                ) {
                                    val drawBars = bars.ifEmpty { List(24) { 0.18f } }
                                    val step = size.width / drawBars.size.coerceAtLeast(1)
                                    val barW = (step * 0.56f).coerceAtLeast(1.8f)
                                    val relProgress = ((uiState.playheadMs - clip.startMs).toFloat() / clip.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                                    drawBars.forEachIndexed { idx, amp ->
                                        val h = (size.height * amp.coerceIn(0.14f, 1f)).coerceAtLeast(2f)
                                        val x = idx * step + (step - barW) / 2f
                                        val active = (idx.toFloat() / drawBars.size.coerceAtLeast(1)) <= relProgress
                                        drawRoundRect(
                                            color = if (isPreviewingThis || active) ownerColor else ownerColor.copy(alpha = 0.35f),
                                            topLeft = Offset(x, (size.height - h) / 2f),
                                            size = Size(barW, h),
                                            cornerRadius = CornerRadius(barW / 2f),
                                        )
                                    }
                                }

                                // Compact start-time nudge & owner reassignment
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "Geser:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                    )
                                    StudioChip(
                                        label = "-0.5d",
                                        selected = false,
                                        onClick = { viewModel.moveVoiceClipStart(clip.id, clip.startMs - 500L) },
                                        accent = ownerColor,
                                        onAccent = StudioBg,
                                        tag = "voice_nudge_back",
                                    )
                                    StudioChip(
                                        label = "+0.5d",
                                        selected = false,
                                        onClick = { viewModel.moveVoiceClipStart(clip.id, clip.startMs + 500L) },
                                        accent = ownerColor,
                                        onAccent = StudioBg,
                                        tag = "voice_nudge_fwd",
                                    )
                                    StudioChip(
                                        label = "Di Playhead",
                                        selected = false,
                                        onClick = { viewModel.moveVoiceClipStart(clip.id, uiState.playheadMs) },
                                        accent = ownerColor,
                                        onAccent = StudioBg,
                                        tag = "voice_move_playhead",
                                    )
                                }

                                if (chars.size > 1) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "Pindah ke:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                        )
                                        chars.forEach { ch ->
                                            StudioChip(
                                                label = ch.name,
                                                selected = clip.characterId == ch.id,
                                                onClick = { viewModel.reassignVoiceClipCharacter(clip.id, ch.id) },
                                                accent = Color(ch.bodyColorHex),
                                                onAccent = StudioBg,
                                                tag = "voice_assign_${ch.id}",
                                            )
                                        }
                                        StudioChip(
                                            label = "Semua",
                                            selected = clip.characterId == null,
                                            onClick = { viewModel.reassignVoiceClipCharacter(clip.id, null) },
                                            accent = HandleSky,
                                            onAccent = StudioBg,
                                            tag = "voice_assign_all",
                                        )
                                    }
                                }

                                val recording = clip.path.substringAfterLast('/')
                                val canCleanAi = !recording.contains("_ai")
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CompactActionButton(
                                        label = "Teks Otomatis",
                                        icon = Icons.Rounded.Subtitles,
                                        bgColor = StudioBg.copy(alpha = 0.6f),
                                        fgColor = SketchYellow,
                                        onClick = { viewModel.autoSubtitle(clip.id) },
                                        modifier = Modifier.weight(1f),
                                        tag = "auto_subtitle_button",
                                    )
                                    if (canCleanAi) {
                                        CompactActionButton(
                                            label = "Bersihkan AI",
                                            icon = Icons.Rounded.AutoAwesome,
                                            bgColor = StudioBg.copy(alpha = 0.6f),
                                            fgColor = HandleSky,
                                            onClick = { viewModel.cleanVoiceAi(clip.id) },
                                            modifier = Modifier.weight(1f),
                                            tag = "clean_voice_ai_button",
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (!uiState.isRecording) {
                Text(
                    text = "Pilih tokoh lalu tekan Rekam / MP3-WAV untuk menambah klip suara di posisi garis putih.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }

            // 4. Dialogue bubble text
            CaptionTextField(
                caption = effScene.caption,
                onValueChange = viewModel::setCaption,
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
        } else {
            CaptionStylePanel(
                caption = effScene.caption,
                uiState = uiState,
                viewModel = viewModel,
            )
        }
    }
}

@Composable
private fun CaptionTextField(
    caption: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = caption,
        onValueChange = onValueChange,
        label = { Text("Teks Dialog", style = MaterialTheme.typography.bodySmall) },
        placeholder = { Text("Tulis dialog lucu di sini...", style = MaterialTheme.typography.bodySmall) },
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        trailingIcon = {
            if (caption.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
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
}

@Composable
private fun CaptionStylePanel(
    caption: String,
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val style = uiState.activeScene.captionStyle

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        CaptionTextField(
            caption = caption,
            onValueChange = viewModel::setCaption,
        )

        // Animation style + instant Preview button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionLabel("Animasi")
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(onClick = viewModel::previewCaptionAnimation)
                    .testTag("caption_preview_button"),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = MintPlay.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MintPlay.copy(alpha = 0.65f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Lihat animasi subtitle",
                            tint = MintPlay,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Lihat",
                            style = MaterialTheme.typography.labelMedium,
                            color = MintPlay,
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CaptionAnim.entries.forEach { anim ->
                StudioChip(
                    label = anim.label,
                    selected = style.anim == anim,
                    onClick = {
                        viewModel.updateCaptionStyle { it.copy(anim = anim) }
                        viewModel.previewCaptionAnimation()
                    },
                    tag = "caption_anim_${anim.name.lowercase()}",
                )
            }
        }

        // Shape style
        SectionLabel("Bentuk")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CaptionShape.entries.forEach { shape ->
                StudioChip(
                    label = shape.label,
                    selected = style.shape == shape,
                    onClick = { viewModel.updateCaptionStyle { it.copy(shape = shape) } },
                    tag = "caption_shape_${shape.name.lowercase()}",
                )
            }
        }
        if (style.shape == CaptionShape.COMIC_BUBBLE) {
            CompactSwitchRow(
                label = "Ekor balon ke pembicara",
                checked = style.showTail,
                onCheckedChange = { enabled ->
                    viewModel.updateCaptionStyle { it.copy(showTail = enabled) }
                },
            )
        }

        // Font style (each chip previews its own font!)
        SectionLabel("Font")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CaptionFont.entries.forEach { fontOpt ->
                val composeFamily = remember(fontOpt) {
                    when (fontOpt) {
                        CaptionFont.SPACE -> FontFamily(Font(R.font.space_grotesk, FontWeight.Bold))
                        CaptionFont.JAKARTA -> FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Bold))
                        CaptionFont.MONO -> FontFamily(Font(R.font.jetbrains_mono, FontWeight.Bold))
                        CaptionFont.SERIF -> FontFamily.Serif
                    }
                }
                val selected = style.font == fontOpt
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
                        .clickable { viewModel.updateCaptionStyle { it.copy(font = fontOpt) } }
                        .testTag("caption_font_${fontOpt.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        color = if (selected) SketchYellow else StudioSurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (selected) SketchYellow else StudioOutline),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = fontOpt.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = composeFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = if (selected) OnSketchYellow else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Text color swatches
        SectionLabel("Warna Teks")
        CaptionColorRow(
            swatches = CAPTION_TEXT_SWATCHES,
            selectedHex = style.textColorHex,
            onSelect = { hex -> viewModel.updateCaptionStyle { it.copy(textColorHex = hex) } },
            tagPrefix = "caption_text_color",
        )

        // Bubble / Pill background color swatches
        if (style.shape != CaptionShape.SUBTITLE) {
            SectionLabel("Warna Latar")
            CaptionColorRow(
                swatches = CAPTION_BG_SWATCHES,
                selectedHex = style.bgColorHex,
                onSelect = { hex -> viewModel.updateCaptionStyle { it.copy(bgColorHex = hex) } },
                tagPrefix = "caption_bg_color",
            )
        }

        // Scale slider
        CompactSliderRow(
            label = "Ukuran",
            value = style.scale,
            range = 0.6f..1.8f,
            valueLabel = "%.1fx".format(style.scale),
            onValueChange = { s -> viewModel.updateCaptionStyle { it.copy(scale = s) } },
        )

        // Quick position presets + reset (and free drag right on the stage!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Posisi:",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
            StudioChip(
                label = "Atas",
                selected = style.posY < 0.30f,
                onClick = { viewModel.moveCaption(0.5f, 0.16f) },
                tag = "caption_pos_top",
            )
            StudioChip(
                label = "Tengah",
                selected = style.posY in 0.30f..0.68f,
                onClick = { viewModel.moveCaption(0.5f, 0.50f) },
                tag = "caption_pos_mid",
            )
            StudioChip(
                label = "Bawah",
                selected = style.posY > 0.68f,
                onClick = { viewModel.moveCaption(0.5f, 0.87f) },
                tag = "caption_pos_bottom",
            )
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioSurfaceElevated)
                    .border(1.dp, StudioOutline, RoundedCornerShape(8.dp))
                    .clickable(onClick = viewModel::resetCaptionPosition)
                    .testTag("caption_reset_pos_button"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = "Reset posisi dan ukuran subtitle",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Text(
            text = "Tips: Sentuh & geser balon langsung di panggung untuk posisi bebas.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )
    }
}

@Composable
private fun CaptionColorRow(
    swatches: List<Pair<Long, String>>,
    selectedHex: Long,
    onSelect: (Long) -> Unit,
    tagPrefix: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        swatches.forEach { (hex, label) ->
            val selected = hex == selectedHex
            val swatchColor = Color(hex)
            val isLight = (0.299f * swatchColor.red + 0.587f * swatchColor.green + 0.114f * swatchColor.blue) > 0.6f
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onSelect(hex) }
                    .semantics { contentDescription = "Warna $label" }
                    .testTag("${tagPrefix}_${label.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .then(
                            if (selected) {
                                Modifier.border(1.5.dp, SketchYellow.copy(alpha = 0.9f), CircleShape)
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = 0.6.dp,
                                color = Color.White.copy(alpha = 0.16f),
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (isLight) Color(0xFF1A1A1A) else Color.White,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
