package com.example.ui.components

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BgmPreset
import com.example.model.SavedAudioItem
import com.example.model.StudioTab
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.formatTimeMs
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.MintPlay
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.YellowTintBg

// ---- 9. AUDIO (Pustaka SFX & Musik dari perangkat + Mixer) ----

@Composable
fun AudioTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
    onImportBgm: () -> Unit,
    onImportSfx: () -> Unit,
) {
    val subTab = uiState.audioSubTab.coerceIn(0, 2)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SubToggleBar(
            options = listOf("Dialog", "SFX", "Musik", "Mixer"),
            selectedIndex = subTab + 1,
            onSelect = { idx ->
                if (idx == 0) viewModel.setTab(StudioTab.DIALOG)
                else viewModel.setAudioSubTab(idx - 1)
            },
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
    val savedSfx = uiState.savedSfxLibrary

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Header row: current playhead + add SFX from device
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
                label = "Tambah SFX",
                icon = Icons.Rounded.UploadFile,
                bgColor = HandleSky,
                fgColor = StudioBg,
                onClick = onImportSfx,
                modifier = Modifier.widthIn(min = 112.dp),
                tag = "import_sfx_button",
            )
        }

        // Saved SFX library (auto-persisted across projects, tap to place, trash to delete)
        if (savedSfx.isEmpty()) {
            EmptyAudioLibraryCard(
                icon = Icons.Rounded.GraphicEq,
                title = "Belum ada SFX tersimpan",
                subtitle = "Tambahkan file audio dari galeri/HP. File otomatis tersimpan untuk dipakai ulang dan bisa dihapus kapan saja.",
            )
        } else {
            SectionLabel("SFX Tersimpan (${savedSfx.size})")
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                savedSfx.forEach { item ->
                    val isLast = uiState.lastPlayedSfxId == item.id
                    SavedSfxRow(
                        item = item,
                        highlighted = isLast,
                        onAddToShot = { viewModel.addSavedSfxAtPlayhead(item) },
                        onPreview = { viewModel.previewSavedSfx(item) },
                        onDelete = { viewModel.deleteSavedSfx(item) },
                    )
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
                                    contentDescription = "Hapus ${ev.label} dari shot",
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
private fun SavedSfxRow(
    item: SavedAudioItem,
    highlighted: Boolean,
    onAddToShot: () -> Unit,
    onPreview: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = if (highlighted) YellowTintBg else StudioSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = if (highlighted) SketchYellow else StudioOutline,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable(onClick = onAddToShot)
                    .testTag("add_saved_sfx_${item.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SketchYellow.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Pasang ${item.name}",
                        tint = SketchYellow,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (highlighted) SketchYellow else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (item.durationMs > 0L) {
                            "${formatShortDuration(item.durationMs)} · Ketuk untuk pasang"
                        } else {
                            "Ketuk untuk pasang"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                    )
                }
            }

            IconButton(
                onClick = onPreview,
                modifier = Modifier.testTag("play_saved_sfx_${item.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Dengar ${item.name}",
                    tint = MintPlay,
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_saved_sfx_${item.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Hapus ${item.name}",
                    tint = ElectricCoral,
                    modifier = Modifier.size(18.dp),
                )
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
    val hasActiveBgm = proj.bgmPreset == BgmPreset.CUSTOM && !proj.bgmPath.isNullOrBlank()
    val savedBgm = uiState.savedBgmLibrary

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Import custom music + Preview + Clear from project row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CompactActionButton(
                label = "Tambah Musik",
                icon = Icons.Rounded.UploadFile,
                bgColor = HandleSky,
                fgColor = StudioBg,
                onClick = onImportBgm,
                modifier = Modifier.weight(1f),
                tag = "import_bgm_button",
            )
            if (hasActiveBgm) {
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
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Lepas musik latar dari proyek",
                        tint = ElectricCoral,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Active music indicator
        if (hasActiveBgm && !proj.bgmName.isNullOrBlank()) {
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
                        text = "Aktif di proyek: ${proj.bgmName}",
                        style = MaterialTheme.typography.labelLarge,
                        color = SketchYellow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Saved BGM library (auto-persisted across projects, tap to use, trash to delete)
        if (savedBgm.isEmpty()) {
            EmptyAudioLibraryCard(
                icon = Icons.Rounded.LibraryMusic,
                title = "Belum ada musik tersimpan",
                subtitle = "Tambahkan MP3/WAV/M4A dari galeri/HP. File otomatis tersimpan untuk dipakai ulang dan bisa dihapus kapan saja.",
            )
        } else {
            SectionLabel("Musik Tersimpan (${savedBgm.size})")
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                savedBgm.forEach { item ->
                    val isSelected = proj.bgmPreset == BgmPreset.CUSTOM && proj.bgmPath == item.path
                    SavedBgmRow(
                        item = item,
                        selected = isSelected,
                        isPlaying = isSelected && uiState.isPreviewingBgm,
                        onSelect = { viewModel.selectSavedBgm(item) },
                        onDelete = { viewModel.deleteSavedBgm(item) },
                    )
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
private fun SavedBgmRow(
    item: SavedAudioItem,
    selected: Boolean,
    isPlaying: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = if (selected) YellowTintBg else StudioSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) SketchYellow else StudioOutline,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable(onClick = onSelect)
                    .testTag("select_saved_bgm_${item.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) MintPlay.copy(alpha = 0.22f) else HandleSky.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = if (selected) MintPlay else HandleSky,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) SketchYellow else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            if (item.durationMs > 0L) {
                                append(formatShortDuration(item.durationMs))
                                append(" · ")
                            }
                            append(if (selected) "Sedang dipilih" else "Ketuk untuk pakai")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) SketchYellow.copy(alpha = 0.85f) else TextMuted,
                        maxLines = 1,
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_saved_bgm_${item.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Hapus ${item.name}",
                    tint = ElectricCoral,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyAudioLibraryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
) {
    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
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

        val targetClip = uiState.selectedVoiceClip
        if (targetClip != null && java.io.File(targetClip.path).exists()) {
            val fxNames = remember {
                listOf(
                    "Normal", "Tupai", "Raksasa", "Radio", "Jernih", "Hangat",
                    "Anak Kecil", "Kakek", "Robot", "Monster", "Alien", "Hantu", "Gema", "Telepon",
                    "Bawah Air", "Megafon", "Bayi", "Ibu-ibu", "Bapak-bapak", "Raja Iblis", "Cempreng",
                    "Pilek", "Gemetar", "Walkie-Talkie", "TV Jadul", "Speaker Masjid",
                )
            }
            val ownerName = scene.characters.firstOrNull { it.id == targetClip.characterId }?.name ?: "Semua"
            val path = targetClip.path
            val activeFxMode = remember(path) {
                Regex("""_fx(\d+)\.wav$""").find(path)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            }
            val activeFxName = fxNames.getOrElse(activeFxMode) { "Normal" }
            var fxExpanded by remember(targetClip.id, path) { mutableStateOf(activeFxMode != 0) }

            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(
                    1.dp,
                    if (activeFxMode != 0) HandleSky.copy(alpha = 0.7f) else StudioOutline,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { fxExpanded = !fxExpanded }
                    .testTag("mixer_voice_fx_toggle"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (activeFxMode != 0) {
                            "Efek ($ownerName): $activeFxName"
                        } else {
                            "Efek Suara · $ownerName (${fxNames.size})"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (activeFxMode != 0) HandleSky else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = if (fxExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (fxExpanded) "Tutup daftar efek suara" else "Buka daftar efek suara",
                        tint = if (activeFxMode != 0) HandleSky else TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (fxExpanded) {
                fxNames.withIndex().chunked(9).forEach { baris ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        baris.forEach { (mode, nama) ->
                            StudioChip(
                                label = nama,
                                selected = activeFxMode == mode,
                                onClick = { viewModel.applyVoiceEffect(mode, targetClip.id) },
                                accent = HandleSky,
                                onAccent = StudioBg,
                                tag = "voice_fx_$mode",
                            )
                        }
                    }
                }
            }
        }

        StudioChip(
            label = if (proj.bgmAutoDuck) "✓ Auto-Ducking: Musik kecil saat dialog" else "Auto-Ducking: Mati",
            selected = proj.bgmAutoDuck,
            onClick = { viewModel.setBgmAutoDuck(!proj.bgmAutoDuck) },
            accent = HandleSky,
            onAccent = StudioBg,
            modifier = Modifier.fillMaxWidth(),
            tag = "mixer_auto_duck_toggle",
        )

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

private fun formatShortDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    if (totalSec < 60L) {
        val tenths = (ms % 1000L) / 100L
        return if (totalSec < 10L) "${totalSec}.${tenths}s" else "${totalSec}s"
    }
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
