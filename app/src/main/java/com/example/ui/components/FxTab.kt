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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ComicVfx
import com.example.model.VfxCategory
import com.example.rig.CharacterCanvasRenderer
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.MintPlay
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

// ---- 6. EFEK (20 Screen VFX with live Canvas mini previews) ----

@Composable
fun FxTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.effectiveSceneForStage
    val screenVfx = remember { ComicVfx.entries.filterNot { it.isHeadVfx } }
    val categories = remember { listOf(VfxCategory.ACTION, VfxCategory.WEATHER, VfxCategory.FILTER) }
    var selectedCategory by remember { mutableStateOf<VfxCategory?>(null) }
    val activeScreenVfx = remember(scene.activeVfx) {
        scene.activeVfx.filterNot { it.isHeadVfx }
    }
    val filteredVfx = remember(selectedCategory, screenVfx) {
        if (selectedCategory == null) screenVfx else screenVfx.filter { it.category == selectedCategory }
    }

    // Gentle 15 fps animation clock while the FX drawer is open — lively and battery-friendly
    var previewTimeSec by remember { mutableFloatStateOf(0.4f) }
    LaunchedEffect(Unit) {
        var t = 0.4f
        while (true) {
            delay(66L)
            t = (t + 0.066f) % 12f
            previewTimeSec = t
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Summary + reset row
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
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = SketchYellow,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (activeScreenVfx.isEmpty()) {
                            "${screenVfx.size} efek · ketuk untuk aktifkan"
                        } else {
                            "${activeScreenVfx.size} efek aktif di shot ini"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (activeScreenVfx.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .clickable {
                            activeScreenVfx.forEach { viewModel.toggleVfx(it) }
                        }
                        .testTag("reset_all_vfx"),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        color = StudioSurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StudioOutline),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Lepas semua efek",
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

        // Category filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioChip(
                label = "Semua (${screenVfx.size})",
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                accent = HandleSky,
                onAccent = StudioBg,
                tag = "vfx_cat_all",
            )
            categories.forEach { cat ->
                val count = screenVfx.count { it.category == cat }
                StudioChip(
                    label = "${cat.label} ($count)",
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    accent = HandleSky,
                    onAccent = StudioBg,
                    tag = "vfx_cat_${cat.name.lowercase()}",
                )
            }
        }

        // 3-column grid of real-rendered live mini preview cards
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            filteredVfx.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rowItems.forEach { vfx ->
                        val selected = scene.activeVfx.contains(vfx)
                        val accent = vfxAccent(vfx)
                        VfxMiniPreviewCard(
                            vfx = vfx,
                            selected = selected,
                            accent = accent,
                            timeSec = previewTimeSec,
                            onClick = { viewModel.toggleVfx(vfx) },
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
}

@Composable
private fun VfxMiniPreviewCard(
    vfx: ComicVfx,
    selected: Boolean,
    accent: Color,
    timeSec: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else StudioSurfaceElevated)
            .border(
                width = if (selected) 1.8.dp else 1.dp,
                color = if (selected) accent else StudioOutline,
                shape = RoundedCornerShape(11.dp),
            )
            .clickable(onClick = onClick)
            .testTag("vfx_${vfx.name.lowercase()}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(start = 3.dp, end = 3.dp, top = 3.dp)
                .clip(RoundedCornerShape(8.dp)),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawIntoCanvas { canvas ->
                    CharacterCanvasRenderer.drawVfxMiniPreview(
                        canvas = canvas.nativeCanvas,
                        w = size.width,
                        h = size.height,
                        vfx = vfx,
                        timeSec = timeSec,
                    )
                }
            }

            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "${vfx.label} aktif",
                        tint = StudioBg,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        }

        Text(
            text = vfx.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) accent else TextSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 5.dp),
        )
    }
}

private fun vfxAccent(vfx: ComicVfx): Color = when (vfx.category) {
    VfxCategory.ACTION -> ElectricCoral
    VfxCategory.WEATHER -> HandleSky
    VfxCategory.FILTER -> SketchYellow
    VfxCategory.HEAD -> MintPlay
}
