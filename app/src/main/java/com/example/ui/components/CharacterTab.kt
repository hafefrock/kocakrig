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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BodyStyle
import com.example.model.HandPropType
import com.example.model.RigView
import com.example.model.StudioTab
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.SwatchNames
import com.example.ui.theme.SwatchPalette
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CharacterTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.activeScene
    val ch = uiState.selectedCharacter
    if (ch == null) {
        EmptyCharacterPrompt(onAddCharacter = viewModel::addCharacter)
        return
    }
    val effectiveChar = uiState.effectiveSceneForStage.characters
        .firstOrNull { it.id == ch.id } ?: ch
    val hasScaleKf = scene.cues.any { it.characterId == ch.id && it.scale != null }

    var subTab by remember { mutableIntStateOf(0) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember { mutableStateOf(ch.name) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Persistent character switcher header (always visible in both Gaya & Detail)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                scene.characters.forEach { item ->
                    val chipColor = Color(item.bodyColorHex)
                    val isSelected = item.id == ch.id
                    val textOnAccent = if (chipColor.luminance() > 0.45f) OnSketchYellow else Color.White
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clickable { viewModel.selectCharacter(item.id) }
                            .testTag("select_char_${item.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            color = if (isSelected) chipColor else StudioSurfaceElevated,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) Color.White else StudioOutline,
                            ),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) textOnAccent.copy(alpha = 0.25f) else chipColor)
                                        .border(1.dp, Color.Black.copy(alpha = 0.2f), CircleShape),
                                )
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) textOnAccent else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                if (scene.characters.size < 3) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clickable(onClick = viewModel::addCharacter)
                            .testTag("add_char_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            color = SketchYellow.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, SketchYellow.copy(alpha = 0.65f)),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = SketchYellow,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "Tokoh",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SketchYellow,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        color = StudioSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.6f)),
                    ) {
                        Text(
                            text = "Maks 3",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            IconButton(
                onClick = {
                    renameDraft = ch.name
                    showRenameDialog = true
                },
                modifier = Modifier.testTag("rename_char_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Ganti nama tokoh",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }

            if (scene.characters.isNotEmpty()) {
                IconButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.testTag("delete_char_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Hapus tokoh",
                        tint = ElectricCoral,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        SubToggleBar(
            options = listOf("Gaya", "Detail"),
            selectedIndex = subTab,
            onSelect = { subTab = it },
        )

        if (subTab == 0) {
            // 1. Bentuk tubuh (Klasik | Alien)
            LabeledTokohRow(label = "Bentuk") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    BodyStyle.entries.forEach { style ->
                        StudioChip(
                            label = style.label,
                            selected = ch.bodyStyle == style,
                            onClick = { viewModel.setBodyStyle(style) },
                            modifier = Modifier.weight(1f),
                            accent = SketchYellow,
                            onAccent = OnSketchYellow,
                            tag = "body_style_${style.name.lowercase()}",
                        )
                    }
                }
            }

            // 2. Arah hadap
            LabeledTokohRow(label = "Arah") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    RigView.entries.forEach { v ->
                        StudioChip(
                            label = v.label,
                            selected = ch.view == v,
                            onClick = { viewModel.setView(v) },
                            modifier = Modifier.weight(1f),
                            accent = HandleSky,
                            onAccent = StudioBg,
                            tag = "view_${v.name.lowercase()}",
                        )
                    }
                }
            }

            // 2. Warna badan
            LabeledTokohRow(label = "Warna") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SwatchPalette.forEachIndexed { idx, color ->
                        val hexLong = color.toArgb().toLong() and 0xFFFFFFFFL
                        val isSelected = (ch.bodyColorHex and 0xFFFFFFFFL) == hexLong
                        val swatchName = SwatchNames.getOrElse(idx) { "Warna ${idx + 1}" }
                        val checkColor = if (color.luminance() > 0.45f) OnSketchYellow else Color.White
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { viewModel.setBodyColor(hexLong) }
                                .semantics { contentDescription = "Warna $swatchName" }
                                .testTag("swatch_${idx}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 30.dp else 26.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) Color.White else StudioOutline,
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = checkColor,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Shortcut bar to dedicated Aksesoris tab with live summary
            val equippedList = buildList {
                ch.activeAccessories.forEach { add(it.label) }
                if (ch.handProp != HandPropType.NONE) add(ch.handProp.label)
            }
            val equippedSummary = if (equippedList.isEmpty()) "Kosong" else equippedList.joinToString(", ")

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable { viewModel.setTab(StudioTab.ACCESSORIES) }
                    .testTag("goto_accessories_from_char"),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, if (equippedList.isNotEmpty()) SketchYellow.copy(alpha = 0.55f) else StudioOutline),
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
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Checkroom,
                                contentDescription = null,
                                tint = if (equippedList.isNotEmpty()) SketchYellow else TextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Aksesoris: $equippedSummary",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (equippedList.isNotEmpty()) TextPrimary else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Buka tab Aksesoris",
                            tint = SketchYellow,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        } else {
            // Sub-tab 2: Detail (synced Ukuran + Outline/Roughness + separated Kaki/Bayang + Editor/Dialog links)
            CompactSliderRow(
                label = if (hasScaleKf) "Ukuran ◆" else "Ukuran",
                value = effectiveChar.scale,
                range = 0.5f..1.5f,
                valueLabel = "${(effectiveChar.scale * 100).toInt()}%",
                onValueChange = viewModel::setCharScale,
            )
            Box(modifier = Modifier.alpha(if (ch.outlineEnabled) 1f else 0.45f)) {
                CompactSliderRow(
                    label = "Outline",
                    value = ch.outlineWidth,
                    range = 2f..14f,
                    valueLabel = if (ch.outlineEnabled) "${ch.outlineWidth.toInt()}px" else "Mati",
                    onValueChange = { if (ch.outlineEnabled) viewModel.setOutlineWidth(it) },
                )
            }
            CompactSliderRow(
                label = "Kasar",
                value = ch.roughness,
                range = 0f..8f,
                valueLabel = "%.1f".format(ch.roughness),
                onValueChange = viewModel::setRoughness,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ToggleOptionChip(
                    label = "Garis",
                    checked = ch.outlineEnabled,
                    onToggle = viewModel::setOutlineEnabled,
                    modifier = Modifier.weight(1f),
                    tag = "toggle_outline",
                )
                ToggleOptionChip(
                    label = "Boil",
                    checked = ch.lineBoil,
                    onToggle = viewModel::setLineBoil,
                    modifier = Modifier.weight(1f),
                    tag = "toggle_boil",
                )
                ToggleOptionChip(
                    label = "Kaki",
                    checked = ch.withFeet,
                    onToggle = viewModel::setWithFeet,
                    modifier = Modifier.weight(1f),
                    tag = "toggle_feet",
                )
                ToggleOptionChip(
                    label = "Bayang",
                    checked = ch.showShadow,
                    onToggle = viewModel::setShowShadow,
                    modifier = Modifier.weight(1f),
                    tag = "toggle_shadow",
                )
            }

            // Editor-global & Dialog shortcut clearly separated from character properties
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .height(1.dp)
                    .background(StudioOutline.copy(alpha = 0.55f)),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ToggleOptionChip(
                    label = "Titik IK (Editor)",
                    checked = uiState.showHandles,
                    onToggle = viewModel::setShowHandles,
                    modifier = Modifier.weight(1f),
                    tag = "toggle_ik_handles",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { viewModel.setTab(StudioTab.DIALOG) }
                        .testTag("goto_dialog_from_char"),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        color = StudioSurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (ch.lipSyncEnabled) SketchYellow.copy(alpha = 0.7f) else StudioOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = if (ch.lipSyncEnabled) SketchYellow else TextSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (ch.lipSyncEnabled) "Bicara: Aktif" else "Atur Dialog",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (ch.lipSyncEnabled) SketchYellow else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = StudioSurface,
            title = {
                Text(
                    text = "Ganti Nama Tokoh",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
            },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it.take(16) },
                    label = { Text("Nama", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_char_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setCharName(renameDraft)
                        showRenameDialog = false
                    },
                    enabled = renameDraft.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SketchYellow,
                        contentColor = OnSketchYellow,
                    ),
                    modifier = Modifier.testTag("rename_char_confirm"),
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = StudioSurface,
            title = {
                Text(
                    text = "Hapus ${ch.name}?",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
            },
            text = {
                Text(
                    text = "Tokoh ini akan dihapus dari shot aktif.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeSelectedCharacter()
                        showDeleteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCoral,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.testTag("delete_char_confirm"),
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun LabeledTokohRow(
    label: String,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            maxLines = 1,
            modifier = Modifier.width(44.dp),
        )
        Box(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}

@Composable
private fun ToggleOptionChip(
    label: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    tag: String? = null,
) {
    StudioChip(
        label = if (checked) "✓ $label" else label,
        selected = checked,
        onClick = { onToggle(!checked) },
        modifier = modifier,
        accent = HandleSky,
        onAccent = StudioBg,
        tag = tag,
    )
}
