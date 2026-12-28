package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BgmPreset
import com.example.model.SfxPreset
import com.example.model.StudioTab
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.formatTimeMs
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.MintPlay
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.YellowTintBg

// ---- 9. AUDIO (SFX komik + Musik Latar looping + Mixer) ----

@Composable
fun AudioTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
    onImportBgm: () -> Unit,
    onImportSfx: () -> Unit,
) {
    var subTab by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SubToggleBar(
            options = listOf("SFX", "Musik", "Mixer"),
            selectedIndex = subTab,
            onSelect = { subTab = it },
        )

        when (subTab) {
            0 -> SfxSubTab(
                uiState = uiState,
                viewModel = viewModel,
                onImportSfx = onImportSfx,
            )

            1 -> MusicSubTab(
                uiState = uiState,
                viewModel = viewModel,
                onImportBgm = onImportBgm,
            )

            else -> MixerSubTab(
                uiState = uiState,
                viewModel = viewModel,
            )
        }
    }
}

@Composable
private fun SfxSubTab(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
    onImportSfx: () -> Unit,
) {
    val scene = uiState.activeScene
    val presets = remember { SfxPreset.entries.filter { it != SfxPreset.CUSTOM } }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Header row: current playhead + import custom SFX file
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = SketchYellow,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Pasang di ${formatTimeMs(uiState.playheadMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            CompactActionButton(
                label = "Impor SFX",
                icon = Icons.Rounded.UploadFile,
                bgColor = HandleSky,
                fgColor = StudioBg,
                onClick = onImportSfx,
                modifier = Modifier.width(116.dp),
                tag = "import_sfx_button",
            )
        }

        // 3-column grid of comic SFX buttons (tap = play + add at playhead)
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            presets.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    rowItems.forEach { preset ->
                        val isLast = uiState.lastPlayedSfxPreset == preset
                        val icon = sfxIcon(preset)
                        val accent = sfxAccent(preset)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isLast) accent.copy(alpha = 0.22f) else StudioSurfaceElevated)
                                .border(
                                    width = if (isLast) 1.5.dp else 1.dp,
                                    color = if (isLast) accent else StudioOutline,
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .clickable { viewModel.addSfxAtPlayhead(preset) }
                                .testTag(preset.tag),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = preset.label,
                                    tint = if (isLast) accent else TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLast) TextPrimary else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Active SFX events placed on current shot
        if (scene.sfxEvents.isNotEmpty()) {
            SectionLabel("SFX di shot ini (${scene.sfxEvents.size})")
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                scene.sfxEvents.forEach { ev ->
                    Surface(
                        color = StudioSurfaceElevated,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, StudioOutline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 8.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                color = YellowTintBg,
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = formatTimeMs(ev.timeMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SketchYellow,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                text = ev.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { viewModel.previewSfxEvent(ev) },
                                modifier = Modifier.testTag("preview_sfx_${ev.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Putar ${ev.label}",
                                    tint = MintPlay,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = { viewModel.removeSfxEvent(ev.id) },
                                modifier = Modifier.testTag("delete_sfx_${ev.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Hapus ${ev.label}",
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

@Composable
private fun MusicSubTab(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
    onImportBgm: () -> Unit,
) {
    val proj = uiState.project
    val activePreset = proj.bgmPreset
    val builtInPresets = remember { BgmPreset.entries.filter { it != BgmPreset.CUSTOM } }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Import custom music + Preview + Clear row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CompactActionButton(
                label = "Impor Musik",
                icon = Icons.Rounded.UploadFile,
                bgColor = HandleSky,
                fgColor = StudioBg,
                onClick = onImportBgm,
                modifier = Modifier.weight(1f),
                tag = "import_bgm_button",
            )
            if (activePreset != BgmPreset.NONE) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (uiState.isPreviewingBgm) MintPlay else StudioSurfaceElevated)
                        .border(1.dp, MintPlay.copy(alpha = 0.7f), RoundedCornerShape(9.dp))
                        .clickable(onClick = viewModel::toggleBgmPreview)
                        .testTag("preview_bgm_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (uiState.isPreviewingBgm) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (uiState.isPreviewingBgm) "Hentikan musik" else "Putar musik",
                        tint = if (uiState.isPreviewingBgm) StudioBg else MintPlay,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(ElectricCoral.copy(alpha = 0.18f))
                        .clickable(onClick = viewModel::clearBgm)
                        .testTag("clear_bgm_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Hapus musik latar",
                        tint = ElectricCoral,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Custom file indicator when user imported MP3/WAV/M4A
        if (activePreset == BgmPreset.CUSTOM && !proj.bgmName.isNullOrBlank()) {
            Surface(
                color = YellowTintBg,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, SketchYellow.copy(alpha = 0.75f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = SketchYellow,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Aktif: ${proj.bgmName}",
                        style = MaterialTheme.typography.labelLarge,
                        color = SketchYellow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // 2-column grid of built-in looping BGM moods
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            builtInPresets.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    rowItems.forEach { preset ->
                        val selected = activePreset == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) YellowTintBg else StudioSurfaceElevated)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) SketchYellow else StudioOutline,
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .clickable { viewModel.setBgmPreset(preset) }
                                .testTag("bgm_${preset.name.lowercase()}"),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Icon(
                                    imageVector = if (preset == BgmPreset.NONE) Icons.Rounded.MusicOff else Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = if (selected) SketchYellow else TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) SketchYellow else TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = preset.mood,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        CompactSliderRow(
            label = "Volume",
            value = proj.bgmVolume,
            range = 0f..1f,
            valueLabel = "${(proj.bgmVolume * 100).toInt()}%",
            onValueChange = viewModel::setBgmVolume,
        )
    }
}

@Composable
private fun MixerSubTab(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.activeScene
    val proj = uiState.project

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MixerChannelRow(
            label = "Dialog",
            volume = scene.voiceVolume,
            onVolumeChange = viewModel::setVoiceVolume,
            tag = "mixer_voice",
        )
        MixerChannelRow(
            label = "SFX",
            volume = scene.sfxVolume,
            onVolumeChange = viewModel::setSfxVolume,
            tag = "mixer_sfx",
        )
        MixerChannelRow(
            label = "Musik",
            volume = proj.bgmVolume,
            onVolumeChange = viewModel::setBgmVolume,
            tag = "mixer_bgm",
        )

        StudioChip(
            label = if (proj.bgmAutoDuck) "✓ Auto-Ducking: Musik kecil saat dialog" else "Auto-Ducking: Mati",
            selected = proj.bgmAutoDuck,
            onClick = { viewModel.setBgmAutoDuck(!proj.bgmAutoDuck) },
            accent = HandleSky,
            onAccent = StudioBg,
            modifier = Modifier.fillMaxWidth(),
            tag = "mixer_auto_duck_toggle",
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .height(1.dp)
                .background(StudioOutline.copy(alpha = 0.55f)),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clickable { viewModel.setTab(StudioTab.DIALOG) }
                .testTag("goto_dialog_from_audio"),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, SketchYellow.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = SketchYellow,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Rekam Dubbing & Lip-Sync",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            maxLines = 1,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Buka tab Dialog",
                        tint = SketchYellow,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Dialog, SFX, dan musik latar otomatis tercampur saat Export MP4.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun MixerChannelRow(
    label: String,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    tag: String,
) {
    val muted = volume <= 0.005f
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(
            onClick = { onVolumeChange(if (muted) 0.75f else 0f) },
            modifier = Modifier.testTag("${tag}_mute"),
        ) {
            Icon(
                imageVector = if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = if (muted) "Bunyikan $label" else "Bisukan $label",
                tint = if (muted) ElectricCoral else HandleSky,
                modifier = Modifier.size(19.dp),
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            CompactSliderRow(
                label = label,
                value = volume,
                range = 0f..1f,
                valueLabel = "${(volume * 100).toInt()}%",
                onValueChange = onVolumeChange,
            )
        }
    }
}

private fun sfxIcon(preset: SfxPreset): ImageVector = when (preset) {
    SfxPreset.BOING -> Icons.Rounded.GraphicEq
    SfxPreset.BONK -> Icons.Rounded.Bolt
    SfxPreset.WHOOSH -> Icons.Rounded.Speed
    SfxPreset.POP -> Icons.Rounded.WaterDrop
    SfxPreset.DING -> Icons.Rounded.NotificationsActive
    SfxPreset.RIMSHOT -> Icons.Rounded.TheaterComedy
    SfxPreset.BOOM -> Icons.Rounded.Whatshot
    SfxPreset.SLIP -> Icons.Rounded.Speed
    SfxPreset.ERROR -> Icons.Rounded.ErrorOutline
    SfxPreset.SPARKLE -> Icons.Rounded.AutoAwesome
    SfxPreset.DRAMA -> Icons.Rounded.Bolt
    SfxPreset.CRICKET -> Icons.Rounded.BugReport
    SfxPreset.CUSTOM -> Icons.Rounded.MusicNote
}

private fun sfxAccent(preset: SfxPreset): Color = when (preset) {
    SfxPreset.BOING, SfxPreset.DING, SfxPreset.SPARKLE -> SketchYellow
    SfxPreset.BOOM, SfxPreset.ERROR, SfxPreset.DRAMA -> ElectricCoral
    SfxPreset.BONK, SfxPreset.RIMSHOT -> MintPlay
    else -> HandleSky
}
