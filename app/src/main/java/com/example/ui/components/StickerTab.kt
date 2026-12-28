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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

// ---- 7. STIKER (Mini-preview picker + free-position/scale/rotate controls!) ----

@Composable
fun StickerTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.activeScene
    val selectedSticker = uiState.selectedStickerId?.let { id ->
        scene.stickers.firstOrNull { it.id == id }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Horizontal gallery of REAL drawn mini sticker previews
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StickerType.entries.forEach { type ->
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
                text = "Ketuk stiker untuk menambah. Geser di layar · tarik titik biru untuk ukuran & putar.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
            )
        }
    }
}
