package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FlipToBack
import androidx.compose.material.icons.rounded.FlipToFront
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PropCategory
import com.example.model.SavedPropItem
import com.example.model.StagePropItem
import com.example.model.StagePropType
import com.example.model.StudioTab
import com.example.rig.StagePropRenderer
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
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Tab Properti:
 * - Inspector ringkas di atas saat properti terpilih (Layer Depan/Belakang, Flip, Duplikat, Hapus, Ukuran, Putar, Opasitas)
 * - Filter kategori 1 baris tanpa scroll samping (Semua / Rumah / Warung / Luar / Galeri)
 * - Tombol import PNG/foto galeri yang otomatis tersimpan untuk dipakai ulang lintas shot/project
 * - Grid 3 kolom kartu mini-preview vektor & foto tersimpan
 */
@Composable
fun PropsTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
    onPickCustomProp: () -> Unit,
) {
    val scene = uiState.activeScene
    val selectedProp = scene.props.firstOrNull { it.id == uiState.selectedPropId }
    var selectedCategory by remember { mutableStateOf(PropCategory.ALL) }
    val builtInProps = remember { StagePropType.entries.filterNot { it == StagePropType.CUSTOM_IMAGE } }
    val visibleBuiltIns = remember(selectedCategory, builtInProps) {
        when (selectedCategory) {
            PropCategory.ALL -> builtInProps
            PropCategory.GALLERY -> emptyList()
            else -> builtInProps.filter { it.category == selectedCategory }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SubToggleBar(
            options = listOf("Properti", "Stiker"),
            selectedIndex = 0,
            onSelect = { idx ->
                if (idx == 1) viewModel.setTab(StudioTab.STICKER)
            },
        )

        // 1. Selected Prop Quick Controls (Layer, Flip, Duplicate, Delete + Sliders)
        if (selectedProp != null) {
            SelectedPropInspectorCard(
                prop = selectedProp,
                onToggleBehind = { viewModel.togglePropBehind(selectedProp.id) },
                onToggleFlip = { viewModel.togglePropFlip(selectedProp.id) },
                onDuplicate = { viewModel.duplicateProp(selectedProp.id) },
                onDelete = { viewModel.deleteProp(selectedProp.id) },
                onScaleChange = { viewModel.scaleProp(selectedProp.id, it) },
                onRotateChange = { viewModel.rotateProp(selectedProp.id, it) },
                onOpacityChange = { viewModel.setPropOpacity(selectedProp.id, it) },
            )
        }

        // 2. Single-row Category Filter (no horizontal scroll!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(StudioSurface)
                .border(1.dp, StudioOutline.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                .padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            PropCategory.entries.forEach { cat ->
                val active = cat == selectedCategory
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 32.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (active) StudioSurfaceElevated else Color.Transparent)
                        .border(
                            width = if (active) 1.dp else 0.dp,
                            color = if (active) SketchYellow.copy(alpha = 0.78f) else Color.Transparent,
                            shape = RoundedCornerShape(7.dp),
                        )
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 2.dp, vertical = 4.dp)
                        .testTag("prop_cat_${cat.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = cat.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (active) SketchYellow else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // 3. Import PNG / Gallery button (auto-saved in PropLibraryStore!)
        CompactActionButton(
            label = "Tambah Properti dari Galeri (PNG/Foto)",
            icon = Icons.Rounded.AddPhotoAlternate,
            bgColor = HandleSky,
            fgColor = StudioBg,
            onClick = onPickCustomProp,
            modifier = Modifier.fillMaxWidth(),
            tag = "add_custom_prop_button",
        )

        // 4. Saved Gallery Props (shown under Galeri or Semua)
        if ((selectedCategory == PropCategory.ALL || selectedCategory == PropCategory.GALLERY) && uiState.propLibrary.isNotEmpty()) {
            SectionLabel("Tersimpan (${uiState.propLibrary.size})")
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                uiState.propLibrary.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        rowItems.forEach { saved ->
                            SavedPropCard(
                                item = saved,
                                onAdd = { viewModel.addSavedProp(saved) },
                                onDelete = { viewModel.deleteSavedProp(saved) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else if (selectedCategory == PropCategory.GALLERY) {
            Text(
                text = "Belum ada properti gambar tersimpan. Tambahkan PNG/foto dari galeri di atas.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }

        // 5. Built-in 3-column vector prop catalog
        if (visibleBuiltIns.isNotEmpty()) {
            if (selectedCategory == PropCategory.ALL && uiState.propLibrary.isNotEmpty()) {
                SectionLabel("Benda Siap Pakai (${visibleBuiltIns.size})")
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                visibleBuiltIns.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        rowItems.forEach { propType ->
                            BuiltInPropCard(
                                type = propType,
                                onClick = { viewModel.addStageProp(propType) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 6. Active props placed in this shot (easy to select items hidden behind characters)
        if (scene.props.isNotEmpty()) {
            SectionLabel("Di Shot Ini (${scene.props.size})")
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                scene.props.forEach { pr ->
                    val isSel = pr.id == uiState.selectedPropId
                    Surface(
                        color = if (isSel) SketchYellow.copy(alpha = 0.14f) else StudioSurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (isSel) SketchYellow else StudioOutline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.selectProp(pr.id) }
                                .padding(start = 10.dp),
                        ) {
                            Text(
                                text = pr.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (isSel) SketchYellow else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (pr.behindCharacters) "Belakang" else "Depan",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                            )
                            IconButton(onClick = { viewModel.deleteProp(pr.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Hapus ${pr.label}",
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
private fun SelectedPropInspectorCard(
    prop: StagePropItem,
    onToggleBehind: () -> Unit,
    onToggleFlip: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onScaleChange: (Float) -> Unit,
    onRotateChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
) {
    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, SketchYellow.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = prop.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = SketchYellow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                PropMiniToolButton(
                    icon = if (prop.behindCharacters) Icons.Rounded.FlipToFront else Icons.Rounded.FlipToBack,
                    label = if (prop.behindCharacters) "Belakang" else "Depan",
                    active = prop.behindCharacters,
                    onClick = onToggleBehind,
                    tag = "prop_layer_toggle",
                )
                PropMiniToolButton(
                    icon = Icons.Rounded.Flip,
                    label = "Flip",
                    active = prop.flipX,
                    onClick = onToggleFlip,
                    tag = "prop_flip_button",
                )
                PropMiniIconButton(
                    icon = Icons.Rounded.ContentCopy,
                    contentDescription = "Duplikat properti",
                    tint = TextPrimary,
                    onClick = onDuplicate,
                    tag = "prop_duplicate_button",
                )
                PropMiniIconButton(
                    icon = Icons.Rounded.Delete,
                    contentDescription = "Hapus properti",
                    tint = ElectricCoral,
                    onClick = onDelete,
                    tag = "prop_delete_button",
                )
            }
            CompactSliderRow(
                label = "Ukur",
                value = prop.scale,
                range = 0.35f..3.0f,
                valueLabel = "%.1fx".format(prop.scale),
                onValueChange = onScaleChange,
            )
            CompactSliderRow(
                label = "Putar",
                value = prop.rotation,
                range = -180f..180f,
                valueLabel = "${prop.rotation.toInt()}°",
                onValueChange = onRotateChange,
            )
            CompactSliderRow(
                label = "Opak",
                value = prop.opacity,
                range = 0.15f..1.0f,
                valueLabel = "${(prop.opacity * 100).toInt()}%",
                onValueChange = onOpacityChange,
            )
        }
    }
}

@Composable
private fun PropMiniToolButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) SketchYellow else StudioSurfaceElevated)
            .border(1.dp, if (active) SketchYellow else StudioOutline, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) OnSketchYellow else TextPrimary,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                color = if (active) OnSketchYellow else TextPrimary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PropMiniIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    tag: String,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(StudioSurfaceElevated)
            .border(1.dp, StudioOutline, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun BuiltInPropCard(
    type: StagePropType,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = StudioSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.72f)),
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("prop_add_${type.name.lowercase()}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
            ) {
                drawIntoCanvas { canvas ->
                    StagePropRenderer.drawPropMiniPreview(
                        canvas = canvas.nativeCanvas,
                        w = size.width,
                        h = size.height,
                        type = type,
                    )
                }
            }
            Text(
                text = type.label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SavedPropCard(
    item: SavedPropItem,
    onAdd: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = StudioSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, HandleSky.copy(alpha = 0.65f)),
        modifier = modifier
            .height(68.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onAdd)
            .testTag("prop_saved_${item.id}"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                ) {
                    drawIntoCanvas { canvas ->
                        StagePropRenderer.drawPropMiniPreview(
                            canvas = canvas.nativeCanvas,
                            w = size.width,
                            h = size.height,
                            type = StagePropType.CUSTOM_IMAGE,
                            customPath = item.path,
                        )
                    }
                }
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Medium),
                    color = HandleSky,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .minimumInteractiveComponentSize()
                    .size(22.dp)
                    .clip(RoundedCornerShape(bottomStart = 7.dp))
                    .background(StudioBg.copy(alpha = 0.78f))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Hapus ${item.name}",
                    tint = ElectricCoral,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}
