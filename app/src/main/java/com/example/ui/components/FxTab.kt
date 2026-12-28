package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.ComicVfx
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.theme.HandleSky
import com.example.ui.theme.StudioBg

// ---- 6. EFEK (Screen VFX only — toggle each chip directly) ----

@Composable
fun FxTabContent(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
) {
    val scene = uiState.effectiveSceneForStage
    val screenVfx = ComicVfx.entries.filterNot { it.isHeadVfx }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        screenVfx.forEach { vfx ->
            StudioChip(
                label = vfx.label,
                selected = scene.activeVfx.contains(vfx),
                onClick = { viewModel.toggleVfx(vfx) },
                accent = HandleSky,
                onAccent = StudioBg,
                tag = "vfx_${vfx.name.lowercase()}",
            )
        }
    }
}
