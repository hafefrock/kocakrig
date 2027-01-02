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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AccessoryType
import com.example.model.HandPropType
import com.example.rig.CharacterCanvasRenderer
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.clearHeadFaceAccessories
import com.example.ui.theme.HandleSky
import com.example.ui.theme.LightTileBg
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val AccessoryPreviewTileBg = LightTileBg

@Composable
fun AccessoriesTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.activeScene
    val ch = uiState.selectedCharacter
    if (ch == null) {
        EmptyCharacterPrompt(
            onAddCharacter = viewModel::addCharacter,
            subtitle = "Tambahkan tokoh dulu untuk memasang aksesori atau properti.",
        )
        return
    }
    var subTab by remember { mutableIntStateOf(0) }

    val headAccessories = remember { AccessoryType.entries.filter { it != AccessoryType.NONE && it.isHeadSlot } }
    val faceAccessories = remember { AccessoryType.entries.filter { !it.isHeadSlot } }
    val activeHeadFaceCount = ch.activeAccessories.size
    val hasHandProp = ch.handProp != HandPropType.NONE

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        // Quick character switcher + Reset button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                    val totalEquipped = item.activeAccessories.size + if (item.handProp != HandPropType.NONE) 1 else 0
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clickable { viewModel.selectCharacter(item.id) }
                            .testTag("acc_select_char_${item.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            color = if (isSelected) chipColor else StudioSurfaceElevated,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) Color.White else StudioOutline,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) textOnAccent.copy(alpha = 0.28f) else chipColor)
                                        .border(1.dp, Color.Black.copy(alpha = 0.2f), CircleShape),
                                )
                                Text(
                                    text = if (totalEquipped > 0) "${item.name} ($totalEquipped)" else item.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) textOnAccent else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            val canClearCurrent = if (subTab == 0) activeHeadFaceCount > 0 else hasHandProp
            if (canClearCurrent) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .clickable {
                            if (subTab == 0) {
                                viewModel.clearHeadFaceAccessories()
                            } else {
                                viewModel.setHandProp(HandPropType.NONE)
                            }
                        }
                        .testTag("reset_all_accessories"),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        color = StudioSurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StudioOutline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = if (subTab == 0) {
                                    "Lepas aksesori kepala dan wajah"
                                } else {
                                    "Lepas properti tangan"
                                },
                                tint = TextSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Lepas",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        SubToggleBar(
            options = listOf(
                if (activeHeadFaceCount > 0) "Kepala & Wajah ($activeHeadFaceCount)" else "Kepala & Wajah",
                if (hasHandProp) "Tangan (${ch.handProp.label})" else "Tangan",
            ),
            selectedIndex = subTab,
            onSelect = { subTab = it },
        )

        if (subTab == 0) {
            // Row 1: Kepala (pilih salah satu)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(modifier = Modifier.width(50.dp)) {
                    Text(
                        text = "Kepala",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                    )
                    Text(
                        text = "Pilih 1",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AccessoryPreviewCard(
                        accessory = AccessoryType.NONE,
                        labelOverride = "Kosong",
                        selected = ch.hasAccessory(AccessoryType.NONE),
                        accent = SketchYellow,
                        onClick = { viewModel.toggleAccessory(AccessoryType.NONE) },
                    )
                    headAccessories.forEach { acc ->
                        AccessoryPreviewCard(
                            accessory = acc,
                            selected = ch.hasAccessory(acc),
                            accent = SketchYellow,
                            onClick = { viewModel.toggleAccessory(acc) },
                        )
                    }
                }
            }

            // Row 2: Wajah (bisa digabung bebas dengan Kepala!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(modifier = Modifier.width(50.dp)) {
                    Text(
                        text = "Wajah",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                    )
                    Text(
                        text = "Gabung",
                        style = MaterialTheme.typography.labelSmall,
                        color = HandleSky,
                        maxLines = 1,
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    faceAccessories.forEach { acc ->
                        AccessoryPreviewCard(
                            accessory = acc,
                            selected = ch.hasAccessory(acc),
                            accent = HandleSky,
                            onClick = { viewModel.toggleAccessory(acc) },
                        )
                    }
                }
            }
        } else {
            // Properti Tangan
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HandPropType.entries.forEach { prop ->
                    HandPropPreviewCard(
                        prop = prop,
                        selected = ch.handProp == prop,
                        onClick = { viewModel.setHandProp(prop) },
                    )
                }
            }

            if (hasHandProp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Pegang",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        modifier = Modifier.width(50.dp),
                    )
                    StudioChip(
                        label = "Tangan Kanan",
                        selected = !ch.propOnLeftHand,
                        onClick = { viewModel.setPropOnLeftHand(false) },
                        modifier = Modifier.weight(1f),
                        accent = HandleSky,
                        onAccent = StudioBg,
                        tag = "prop_hand_right",
                    )
                    StudioChip(
                        label = "Tangan Kiri",
                        selected = ch.propOnLeftHand,
                        onClick = { viewModel.setPropOnLeftHand(true) },
                        modifier = Modifier.weight(1f),
                        accent = HandleSky,
                        onAccent = StudioBg,
                        tag = "prop_hand_left",
                    )
                }
            } else {
                Text(
                    text = "Pilih properti tangan (Mic, Uang, Wajan, Sandal, dll.) lalu pilih tangan kanan atau kiri.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun AccessoryPreviewCard(
    accessory: AccessoryType,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    labelOverride: String? = null,
) {
    val label = labelOverride ?: if (accessory == AccessoryType.NONE) "Kosong" else accessory.label
    Surface(
        color = if (selected) accent.copy(alpha = 0.20f) else StudioSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accent else StudioOutline,
        ),
        modifier = Modifier
            .size(width = 66.dp, height = 62.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("acc_${accessory.name.lowercase()}"),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 3.dp, vertical = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 34.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (accessory == AccessoryType.NONE) StudioSurface else AccessoryPreviewTileBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(width = 40.dp, height = 30.dp)) {
                        drawIntoCanvas { canvas ->
                            CharacterCanvasRenderer.drawAccessoryPreview(
                                canvas = canvas.nativeCanvas,
                                accessory = accessory,
                                width = size.width,
                                height = size.height,
                                lineColor = android.graphics.Color.parseColor("#1A1A1A"),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) accent else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected && accessory != AccessoryType.NONE) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = StudioBg,
                        modifier = Modifier.size(9.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HandPropPreviewCard(
    prop: HandPropType,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val label = if (prop == HandPropType.NONE) "Kosong" else prop.label
    Surface(
        color = if (selected) HandleSky.copy(alpha = 0.20f) else StudioSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) HandleSky else StudioOutline,
        ),
        modifier = Modifier
            .size(width = 72.dp, height = 66.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("prop_${prop.name.lowercase()}"),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 52.dp, height = 38.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (prop == HandPropType.NONE) StudioSurface else AccessoryPreviewTileBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(width = 42.dp, height = 32.dp)) {
                        drawIntoCanvas { canvas ->
                            CharacterCanvasRenderer.drawHandPropPreview(
                                canvas = canvas.nativeCanvas,
                                prop = prop,
                                width = size.width,
                                height = size.height,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) HandleSky else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected && prop != HandPropType.NONE) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(HandleSky),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = StudioBg,
                        modifier = Modifier.size(9.dp),
                    )
                }
            }
        }
    }
}
