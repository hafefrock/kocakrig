package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.MAX_DRAW_LAYERS
import com.example.ui.addDrawLayer
import com.example.ui.deleteDrawLayer
import com.example.ui.updateDrawLayer
import com.example.ui.clearStrokes
import com.example.ui.saveStrokesAsProp
import com.example.ui.setBrush
import com.example.ui.tidyStrokes
import com.example.ui.traceImage
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.TextSecondary

private val BrushColors = listOf(
    0xFF1A1A1AL, 0xFFFFFFFFL, 0xFFEF4444L, 0xFFFB923CL,
    0xFFFFFE22L, 0xFF4ADE80L, 0xFF38BDF8L, 0xFFC084FCL,
)

private val BrushSizes = listOf("Tipis" to 0.008f, "Sedang" to 0.016f, "Tebal" to 0.032f, "Jumbo" to 0.06f)

@Composable
fun DrawTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val brush = uiState.brush
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SubToggleBar(
            options = listOf("Kuas", "Penghapus", "Isi", "Dorong"),
            selectedIndex = if (brush.eraser) 1 else if (brush.fill) 2 else if (brush.push) 3 else 0,
            onSelect = { viewModel.setBrush(brush.copy(eraser = it == 1, fill = it == 2, push = it == 3)) },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BrushColors.forEach { hex ->
                val selected = !brush.eraser && brush.colorHex == hex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clickable { viewModel.setBrush(brush.copy(colorHex = hex, eraser = false)) }
                        .testTag("brush_color_$hex"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (selected) 32.dp else 26.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) SketchYellow else StudioOutline,
                                shape = CircleShape,
                            ),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            BrushSizes.forEach { (label, width) ->
                StudioChip(
                    label = label,
                    selected = brush.width == width,
                    onClick = { viewModel.setBrush(brush.copy(width = width)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf("Garis" to "line", "Pensil" to "pencil", "Spidol" to "marker", "Cat air" to "water", "Smudge" to "smudge").forEach { (label, kind) ->
                StudioChip(
                    label = label,
                    selected = !brush.eraser && !brush.fill && !brush.push && brush.brush == kind,
                    onClick = { viewModel.setBrush(brush.copy(brush = kind, eraser = false, fill = false, push = false)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf("Bebas" to 0f, "Halus" to 0.55f, "Super" to 0.82f).forEach { (label, strength) ->
                StudioChip(
                    label = label,
                    selected = brush.stabilizer == strength,
                    onClick = { viewModel.setBrush(brush.copy(stabilizer = strength)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (android.os.Build.VERSION.SDK_INT >= 29 && brush.brush in listOf("line", "pencil", "marker")) {
            StudioChip(
                label = "Tinta cepat (beta)",
                selected = brush.frontBuffer,
                onClick = { viewModel.setBrush(brush.copy(frontBuffer = !brush.frontBuffer)) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        val tracePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) viewModel.traceImage(uri)
        }
        StudioChip(
            label = "Jiplak gambar",
            selected = false,
            onClick = { tracePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.fillMaxWidth(),
            tag = "draw_trace",
        )

        val scene = uiState.activeScene
        val layers = scene.drawLayers
        val active = scene.activeLayer(brush.layer)
        val activeIndex = layers.indexOfFirst { it.id == active.id }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            layers.forEachIndexed { i, layer ->
                StudioChip(
                    label = "Lapis ${i + 1}" + if (layer.clip) " ↓" else "",
                    selected = layer.id == active.id,
                    onClick = { viewModel.setBrush(brush.copy(layer = layer.id)) },
                    tag = "draw_layer_${i + 1}",
                )
            }
            if (layers.size < MAX_DRAW_LAYERS) {
                StudioChip("+", false, viewModel::addDrawLayer, tag = "draw_layer_add")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val blends = listOf("normal" to "Normal", "multiply" to "Multiply", "overlay" to "Overlay", "screen" to "Screen")
            val blendIndex = blends.indexOfFirst { it.first == active.blend }.coerceAtLeast(0)
            StudioChip(
                label = "Blend: ${blends[blendIndex].second}",
                selected = blendIndex != 0,
                onClick = { viewModel.updateDrawLayer(active.copy(blend = blends[(blendIndex + 1) % blends.size].first)) },
                tag = "draw_layer_blend",
            )
            if (activeIndex > 0) {
                StudioChip("Klip", active.clip, { viewModel.updateDrawLayer(active.copy(clip = !active.clip)) }, tag = "draw_layer_clip")
            }
            if (brush.brush != "water" && brush.brush != "smudge") {
                StudioChip("Kunci alfa", brush.alphaLock, { viewModel.setBrush(brush.copy(alphaLock = !brush.alphaLock)) }, tag = "draw_alpha_lock")
            }
            StudioChip("Sembunyi", active.hidden, { viewModel.updateDrawLayer(active.copy(hidden = !active.hidden)) }, tag = "draw_layer_hide")
            if (layers.size > 1) {
                StudioChip("Hapus lapis", false, { viewModel.deleteDrawLayer(active.id) }, tag = "draw_layer_delete")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StudioChip("Undo", false, viewModel::undo, Modifier.weight(1f), tag = "draw_undo")
            StudioChip("Rapikan", false, viewModel::tidyStrokes, Modifier.weight(1f), tag = "draw_tidy")
            StudioChip("Hapus", false, viewModel::clearStrokes, Modifier.weight(1f), tag = "draw_clear")
            StudioChip("Simpan", false, viewModel::saveStrokesAsProp, Modifier.weight(1f), tag = "draw_save_prop")
        }

        Text(
            text = if (brush.push && !brush.eraser) {
                "Seret garis untuk mendorongnya. Ukuran kuas mengatur luas dorongan."
            } else if (brush.fill && !brush.eraser) {
                "Ketuk area di dalam garis untuk mewarnainya."
            } else {
                "Gambar langsung di panggung. Penghapus membuang satu garis utuh."
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
    }
}
