package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FlipToBack
import androidx.compose.material.icons.rounded.FlipToFront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.StickerType
import com.example.rig.CharacterCanvasRenderer
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.cutoutSticker
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

// ---- 7. STIKER (Mini-preview picker + Custom Photo Sticker + Layer order + free transform) ----

@Composable
fun StickerTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
    onPickCustomImage: () -> Unit = {},
) {
    val scene = uiState.activeScene
    val selectedSticker = uiState.selectedStickerId?.let { id ->
        scene.stickers.firstOrNull { it.id == id }
    }
    val builtInStickers = remember { StickerType.entries.filter { it != StickerType.CUSTOM_IMAGE } }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Horizontal gallery: "+ Foto" from gallery + REAL drawn mini sticker previews
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, HandleSky.copy(alpha = 0.8f)),
                modifier = Modifier
                    .size(width = 62.dp, height = 62.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onPickCustomImage)
                    .testTag("add_sticker_custom_image"),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = "Impor foto stiker",
                        tint = HandleSky,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "+ Foto",
                        style = MaterialTheme.typography.bodySmall,
                        color = HandleSky,
                        maxLines = 1,
                    )
                }
            }

            builtInStickers.forEach { type ->
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier
                        .size(width = 62.dp, height = 62.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { viewModel.addSticker(type) }
                        .testTag("add_sticker_${type.name.lowercase()}"),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(4.dp),
                    ) {
                        Canvas(modifier = Modifier.size(34.dp)) {
                            drawIntoCanvas { canvas ->
                                CharacterCanvasRenderer.drawStickerGraphic(
                                    canvas = canvas.nativeCanvas,
                                    type = type,
                                    cx = size.width * 0.5f,
                                    cy = size.height * 0.5f,
                                    size = size.minDimension * 0.92f,
                                    timeSec = 0f,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = type.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (selectedSticker != null) {
            if (selectedSticker.type == StickerType.CUSTOM_IMAGE &&
                selectedSticker.customImagePath?.endsWith("_cut.png") == false
            ) {
                CompactActionButton(
                    label = "Potong Latar",
                    icon = Icons.Rounded.ContentCut,
                    bgColor = StudioSurfaceElevated,
                    fgColor = HandleSky,
                    onClick = { viewModel.cutoutSticker(selectedSticker.id) },
                    modifier = Modifier.fillMaxWidth(),
                    tag = "cutout_selected_sticker",
                )
            }
            CompactSliderRow(
                label = "Ukuran",
                value = selectedSticker.scale,
                range = 0.4f..2.8f,
                valueLabel = "${(selectedSticker.scale * 100).toInt()}%",
                onValueChange = { viewModel.scaleSticker(selectedSticker.id, it) },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    CompactSliderRow(
                        label = "Putar",
                        value = selectedSticker.rotation,
                        range = -180f..180f,
                        valueLabel = "%+.0f°".format(selectedSticker.rotation),
                        onValueChange = { viewModel.rotateSticker(selectedSticker.id, it) },
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioSurfaceElevated)
                        .clickable { viewModel.moveStickerLayer(selectedSticker.id, -1) }
                        .testTag("sticker_layer_back"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FlipToBack,
                        contentDescription = "Pindah ke belakang",
                        tint = TextPrimary,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioSurfaceElevated)
                        .clickable { viewModel.moveStickerLayer(selectedSticker.id, +1) }
                        .testTag("sticker_layer_front"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FlipToFront,
                        contentDescription = "Pindah ke depan",
                        tint = TextPrimary,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ElectricCoral.copy(alpha = 0.2f))
                        .clickable { viewModel.deleteSticker(selectedSticker.id) }
                        .testTag("delete_selected_sticker"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Hapus stiker",
                        tint = ElectricCoral,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            Text(
                text = "Ketuk stiker atau + Foto. Geser di layar · tarik titik biru untuk ukuran & putar.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
            )
        }
    }
}
