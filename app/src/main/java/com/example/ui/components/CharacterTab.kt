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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AccessoryType
import com.example.model.BodyStyle
import com.example.model.CharacterState
import com.example.model.HandPropType
import com.example.model.RigView
import com.example.model.StudioTab
import com.example.rig.CharacterCanvasRenderer
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.duplicateCharacter
import com.example.ui.setCharLineColor
import com.example.ui.toggleSelectedCharLipSync
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.SwatchNames
import com.example.ui.theme.SwatchPalette
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CharacterTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.activeScene
    val ch = uiState.selectedCharacter

    if (!uiState.isEditingCharacter || ch == null) {
        CharacterGalleryView(
            charactersOnStage = scene.characters,
            customCharacters = uiState.customCharacters,
            selectedCharId = ch?.id,
            onAddByStyle = { style -> viewModel.addCharacter(style) },
            onAddFromTemplate = { tpl -> viewModel.addCharacterFromTemplate(tpl) },
            onEditCharacter = { id -> viewModel.openCharacterEditor(id) },
        )
        return
    }

    CharacterEditView(
        uiState = uiState,
        ch = ch,
        viewModel = viewModel,
    )
}



@Composable
private fun CharacterEditView(
    uiState: StudioUiState,
    ch: CharacterState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.activeScene
    val effectiveChar = uiState.effectiveSceneForStage.characters
        .firstOrNull { it.id == ch.id } ?: ch
    val hasScaleKf = scene.cues.any { it.characterId == ch.id && it.scale != null }

    var subTab by remember { mutableIntStateOf(0) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember(ch.id) { mutableStateOf(ch.name) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showFreeformEditor by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // Edit mode header: Back to gallery + character name + Rename + Delete
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconButton(
                onClick = viewModel::closeCharacterEditor,
                modifier = Modifier.testTag("char_edit_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali ke daftar tokoh",
                    tint = SketchYellow,
                    modifier = Modifier.size(20.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(Color(ch.bodyColorHex))
                    .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = ch.name,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            IconButton(
                onClick = { viewModel.duplicateCharacter(ch.id) },
                modifier = Modifier.testTag("duplicate_char_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Duplikat tokoh",
                    tint = HandleSky,
                    modifier = Modifier.size(18.dp),
                )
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

        SubToggleBar(
            options = listOf("Tampilan", "Garis", "Lainnya"),
            selectedIndex = subTab,
            onSelect = { subTab = it },
        )

        if (subTab == 0) {
            // 1. Arah hadap (text chips)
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

            // 3. Warna badan (full-width row so circles never clip awkwardly beside a label)
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Text(
                    text = "Warna",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 2.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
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
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(1.5.dp, Color.White.copy(alpha = 0.92f), CircleShape)
                                        } else {
                                            Modifier
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(21.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = 0.6.dp,
                                            color = Color.White.copy(alpha = 0.16f),
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = checkColor,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Shortcut bar to dedicated Aksesoris tab
            val equippedList = buildList {
                ch.activeAccessories.forEach { add(it.label) }
                if (ch.handProp != HandPropType.NONE) add(ch.handProp.label)
            }
            val equippedSummary = if (equippedList.isEmpty()) "Kosong" else equippedList.joinToString(", ")

            // Quick launch into full Freeform Body Shape Editor (Sculpt / Draw / Proportions / Ears)
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(
                    1.dp,
                    if (!ch.morph.isNeutral) SketchYellow.copy(alpha = 0.65f) else HandleSky.copy(alpha = 0.5f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showFreeformEditor = true }
                    .testTag("open_freeform_body_from_char"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = if (!ch.morph.isNeutral) SketchYellow else HandleSky,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (ch.morph.hasCustomOutline) "Bentuk: Siluet Gambar"
                            else if (!ch.morph.isNeutral) "Bentuk: Kustom"
                            else "Ubah Bentuk Bebas",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (!ch.morph.isNeutral) SketchYellow else HandleSky,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Buka editor bentuk bebas",
                        tint = if (!ch.morph.isNeutral) SketchYellow else HandleSky,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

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
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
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
        } else if (subTab == 1) {
            // Sub-tab 2: semua pengaturan garis
            ToggleOptionChip(
                label = "Garis tepi",
                checked = ch.outlineEnabled,
                onToggle = viewModel::setOutlineEnabled,
                modifier = Modifier.fillMaxWidth(),
                tag = "toggle_outline",
            )
            if (ch.outlineEnabled) {
                CompactSliderRow(
                    label = "Tebal",
                    value = ch.outlineWidth,
                    range = 2f..14f,
                    valueLabel = "${ch.outlineWidth.toInt()}px",
                    onValueChange = viewModel::setOutlineWidth,
                )
            }
            CompactSliderRow(
                label = "Kasar",
                value = ch.roughness,
                range = 0f..8f,
                valueLabel = "%.1f".format(ch.roughness),
                onValueChange = viewModel::setRoughness,
            )

            ToggleOptionChip(
                label = "Garis bergetar (Boil)",
                checked = ch.lineBoil,
                onToggle = viewModel::setLineBoil,
                modifier = Modifier.fillMaxWidth(),
                tag = "toggle_boil",
            )

            Text(
                text = "Warna Garis",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                modifier = Modifier.padding(start = 2.dp, top = 2.dp),
            )
            val lineSwatches = remember {
                listOf(
                    0xFF1A1A1AL to "Hitam",
                    0xFF3F2E21L to "Coklat",
                    0xFF1E3A8AL to "Biru",
                    0xFF7F1D1DL to "Merah",
                    0xFF14532DL to "Hijau",
                    0xFF581C87L to "Ungu",
                    0xFFFFFFFFL to "Putih",
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                lineSwatches.forEach { (hex, label) ->
                    val swatchColor = Color(hex)
                    val isSelected = (ch.lineColorHex and 0xFFFFFFFFL) == (hex and 0xFFFFFFFFL)
                    val checkColor = if (swatchColor.luminance() > 0.45f) OnSketchYellow else Color.White
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { viewModel.setCharLineColor(hex) }
                            .semantics { contentDescription = "Warna garis $label" }
                            .testTag("line_swatch_${label.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .then(
                                    if (isSelected) {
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
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = checkColor,
                                        modifier = Modifier.size(11.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Sub-tab 3: Lainnya
            CompactSliderRow(
                label = if (hasScaleKf) "Ukuran ◆" else "Ukuran",
                value = effectiveChar.scale,
                range = 0.5f..1.5f,
                valueLabel = "${(effectiveChar.scale * 100).toInt()}%",
                onValueChange = viewModel::setCharScale,
            )
            CompactSliderRow(
                label = "Lentur",
                value = ch.meshStrength,
                range = 0f..2f,
                valueLabel = "${(ch.meshStrength * 100).toInt()}%",
                onValueChange = viewModel::setMeshStrength,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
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

            if (scene.characters.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    StudioChip(
                        label = "Layer Mundur",
                        selected = false,
                        onClick = { viewModel.moveCharacterLayer(ch.id, -1) },
                        modifier = Modifier.weight(1f),
                        tag = "char_layer_back",
                    )
                    StudioChip(
                        label = "Layer Maju",
                        selected = false,
                        onClick = { viewModel.moveCharacterLayer(ch.id, +1) },
                        modifier = Modifier.weight(1f),
                        tag = "char_layer_front",
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .height(1.dp)
                    .background(StudioOutline.copy(alpha = 0.55f)),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToggleOptionChip(
                    label = "Ikut bicara",
                    checked = ch.lipSyncEnabled,
                    onToggle = { viewModel.toggleSelectedCharLipSync() },
                    modifier = Modifier.weight(1f),
                    tag = "toggle_char_lipsync",
                )
                StudioChip(
                    label = "Dialog",
                    selected = false,
                    onClick = { viewModel.setTab(StudioTab.DIALOG) },
                    accent = SketchYellow,
                    onAccent = OnSketchYellow,
                    tag = "goto_dialog_from_char",
                )
            }
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = com.example.ui.theme.StudioSurface,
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
            containerColor = com.example.ui.theme.StudioSurface,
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

    if (showFreeformEditor) {
        FreeformBodyEditorDialog(
            character = ch,
            onApply = { updated ->
                viewModel.updateCharacterMorph(
                    morph = updated.morph,
                    outlineEnabled = updated.outlineEnabled,
                    withFeet = updated.withFeet,
                    bodyStyle = updated.bodyStyle,
                )
                showFreeformEditor = false
            },
            onDismiss = { showFreeformEditor = false },
        )
    }
}


