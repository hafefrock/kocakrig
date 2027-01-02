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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AccessoryType
import com.example.model.BodyStyle
import com.example.model.CharacterState
import com.example.model.CustomCharacterTemplate
import com.example.model.HandPropType
import com.example.model.RigView
import com.example.rig.CharacterCanvasRenderer
import com.example.ui.theme.HandleSky
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
internal fun CharacterGalleryView(
    charactersOnStage: List<CharacterState>,
    customCharacters: List<CustomCharacterTemplate>,
    selectedCharId: String?,
    onAddByStyle: (BodyStyle) -> Unit,
    onAddFromTemplate: (CustomCharacterTemplate) -> Unit,
    onEditCharacter: (String) -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    val showPicker = picking || charactersOnStage.isEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!showPicker) {
            SectionLabel("Di Panggung (${charactersOnStage.size}) · Ketuk untuk edit")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                charactersOnStage.forEach { item ->
                    val isSelected = item.id == selectedCharId
                    val itemColor = Color(item.bodyColorHex)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .width(74.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onEditCharacter(item.id) }
                            .testTag("stage_char_card_${item.id}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(72.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) SketchYellow.copy(alpha = 0.14f) else StudioSurfaceElevated,
                                )
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) SketchYellow else StudioOutline,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .padding(horizontal = 4.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                drawIntoCanvas { canvas ->
                                    CharacterCanvasRenderer.drawCharacterPreview(
                                        canvas = canvas.nativeCanvas,
                                        char = item,
                                        width = size.width,
                                        height = size.height,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(itemColor)
                                    .border(1.dp, Color.Black.copy(alpha = 0.35f), CircleShape),
                            )
                            if (item.lipSyncEnabled) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(SketchYellow)
                                        .border(1.dp, StudioBg, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Ikut bicara",
                                        tint = OnSketchYellow,
                                        modifier = Modifier.size(11.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) SketchYellow else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(74.dp)
                        .height(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(2.dp, SketchYellow, RoundedCornerShape(12.dp))
                        .clickable { picking = true }
                        .semantics { contentDescription = "Tambah tokoh" }
                        .testTag("gallery_add_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = SketchYellow,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SectionLabel("Pilih Tokoh")
                if (charactersOnStage.isNotEmpty()) {
                    TextButton(
                        onClick = { picking = false },
                        modifier = Modifier.testTag("gallery_picker_close"),
                    ) {
                        Text("Batal", color = TextSecondary)
                    }
                }
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(BodyStyle.selectable, key = { it.name }) { style ->
                    val plainPreview = remember(style) {
                        CharacterState(
                            id = "preview_${style.name}",
                            name = style.label,
                            bodyColorHex = com.example.rig.presetFor(style)?.color ?: 0xFFFFFE22L,
                            bodyStyle = style,
                            view = RigView.FRONT,
                            accessory = AccessoryType.NONE,
                            extraAccessories = emptyList(),
                            handProp = HandPropType.NONE,
                        )
                    }
                    PickerCard(
                        previewChar = plainPreview,
                        label = style.label,
                        tag = "gallery_add_${style.name.lowercase()}",
                        onClick = {
                            picking = false
                            onAddByStyle(style)
                        },
                    )
                }
                items(customCharacters, key = { it.id }) { tpl ->
                    PickerCard(
                        previewChar = tpl.character,
                        label = tpl.name,
                        tag = "gallery_custom_${tpl.id}",
                        onClick = {
                            picking = false
                            onAddFromTemplate(tpl)
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun PickerCard(
    previewChar: CharacterState,
    label: String,
    tag: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.width(74.dp),
    ) {
        CharacterMiniPreviewCard(
            previewChar = previewChar,
            selected = false,
            accent = SketchYellow,
            onAccent = OnSketchYellow,
            contentDescription = "Tambah $label",
            tag = tag,
            onClick = onClick,
            showAddBadge = true,
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun LabeledTokohRow(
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
internal fun ToggleOptionChip(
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

@Composable
internal fun CharacterMiniPreviewCard(
    previewChar: CharacterState,
    selected: Boolean,
    accent: Color,
    onAccent: Color,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit,
    showAddBadge: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) accent.copy(alpha = 0.16f) else StudioSurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accent else StudioOutline,
        ),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .semantics { this.contentDescription = contentDescription }
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawIntoCanvas { canvas ->
                    CharacterCanvasRenderer.drawCharacterPreview(
                        canvas = canvas.nativeCanvas,
                        char = previewChar,
                        width = size.width,
                        height = size.height,
                    )
                }
            }
            if (showAddBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(SketchYellow),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = OnSketchYellow,
                        modifier = Modifier.size(14.dp),
                    )
                }
            } else if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = onAccent,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}
