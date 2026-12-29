package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.SceneTransition
import com.example.ui.StudioUiState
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditSceneBottomSheet(
    uiState: StudioUiState,
    aspectLabel: String = "16:9",
    onCycleAspect: () -> Unit = {},
    onSelectSceneGroup: (String) -> Unit,
    onRename: (String) -> Unit,
    onSetTransition: (SceneTransition, Long?) -> Unit,
    onPreviewTransition: () -> Unit,
    onAddSceneGroup: () -> Unit,
    onDeleteSceneGroup: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scene = uiState.activeScene
    val groupIdx = uiState.activeSceneGroupIndex
    val activeGroup = uiState.sceneGroups.getOrNull(groupIdx)
    val groupShots = uiState.shotsInActiveGroup

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp, bottom = 2.dp)
                    .size(width = 32.dp, height = 3.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(StudioOutline),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Scene ${groupIdx + 1} · ${scene.sceneGroupName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "${groupShots.size} Shot · total %.1fs".format((activeGroup?.totalDurationMs ?: scene.durationMs) / 1000f),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = TextSecondary)
                }
            }

            // Screen aspect ratio toggle (always reachable even on narrow phones)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Rasio Layar",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                StudioChip(
                    label = aspectLabel,
                    selected = true,
                    onClick = onCycleAspect,
                    tag = "sheet_aspect_ratio_button",
                )
            }

            // Quick switcher between all Scenes in this project
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                uiState.sceneGroups.forEachIndexed { gIdx, group ->
                    val selected = group.id == uiState.activeSceneGroupId
                    Surface(
                        color = if (selected) SketchYellow else StudioSurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (selected) SketchYellow else StudioOutline),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { onSelectSceneGroup(group.id) }
                            .testTag("scene_group_$gIdx"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "S${gIdx + 1} · ${group.name}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) OnSketchYellow else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "(${group.shotCount})",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) OnSketchYellow.copy(alpha = 0.78f) else TextMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = scene.sceneGroupName,
                onValueChange = onRename,
                label = { Text("Nama Scene", style = MaterialTheme.typography.bodySmall) },
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scene_group_title_input"),
            )

            // Scene-to-Scene incoming transition controls (only for Scene 2+)
            if (groupIdx > 0) {
                val curTransition = activeGroup?.transitionIn ?: SceneTransition.NONE
                val curDurMs = (activeGroup?.transitionDurationMs ?: 450L).coerceIn(200L, 1000L)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Transisi Masuk (dari Scene $groupIdx)",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                        )
                        if (curTransition != SceneTransition.NONE) {
                            Surface(
                                color = StudioSurfaceElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, HandleSky.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        onPreviewTransition()
                                        onDismiss()
                                    }
                                    .testTag("preview_scene_transition_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Lihat transisi",
                                        tint = HandleSky,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Lihat",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = HandleSky,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SceneTransition.entries.forEach { trans ->
                            val isSelected = trans == curTransition
                            Surface(
                                color = if (isSelected) HandleSky else StudioSurfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (isSelected) HandleSky else StudioOutline),
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { onSetTransition(trans, null) }
                                    .testTag("scene_transition_${trans.name.lowercase()}"),
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = trans.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) StudioBg else TextPrimary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    if (curTransition != SceneTransition.NONE) {
                        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Durasi Transisi", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Text("%.2f dtk".format(curDurMs / 1000f), style = MaterialTheme.typography.labelMedium, color = HandleSky)
                            }
                            Slider(
                                value = curDurMs / 1000f,
                                onValueChange = { onSetTransition(curTransition, (it * 1000f).toLong().coerceIn(200L, 1000L)) },
                                valueRange = 0.2f..1.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = HandleSky,
                                    activeTrackColor = HandleSky,
                                ),
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "Transisi antar scene aktif mulai Scene 2 ke atas (shot dalam satu scene tetap cut tajam).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(
                    onClick = onAddSceneGroup,
                    colors = ButtonDefaults.buttonColors(containerColor = HandleSky, contentColor = StudioBg),
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 40.dp).testTag("add_scene_group_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Scene Baru", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
                if (uiState.sceneGroups.size > 1) {
                    Button(
                        onClick = onDeleteSceneGroup,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral.copy(alpha = 0.2f), contentColor = ElectricCoral),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 40.dp).testTag("delete_scene_group_button"),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hapus Scene", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditShotBottomSheet(
    uiState: StudioUiState,
    onRename: (String) -> Unit,
    onSetDuration: (Long) -> Unit,
    onAddShot: () -> Unit,
    onDuplicateShot: () -> Unit,
    onMoveShot: (Int) -> Unit,
    onDeleteShot: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scene = uiState.activeScene
    val localIdx = uiState.localShotIndexInGroup
    val groupShots = uiState.shotsInActiveGroup
    val totalShots = uiState.project.scenes.size

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp, bottom = 2.dp)
                    .size(width = 32.dp, height = 3.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(StudioOutline),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Edit Shot ${localIdx + 1}/${groupShots.size}",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = scene.sceneGroupName,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = TextSecondary)
                }
            }

            OutlinedTextField(
                value = scene.title,
                onValueChange = onRename,
                label = { Text("Nama Shot", style = MaterialTheme.typography.bodySmall) },
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shot_title_input"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Durasi Shot", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("%.1f detik".format(scene.durationMs / 1000f), style = MaterialTheme.typography.labelLarge, color = SketchYellow)
                }
                Slider(
                    value = scene.durationMs / 1000f,
                    onValueChange = { onSetDuration((it * 1000f).toLong()) },
                    valueRange = 0.8f..20f,
                    colors = SliderDefaults.colors(
                        thumbColor = SketchYellow,
                        activeTrackColor = SketchYellow,
                    ),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(
                    onClick = onAddShot,
                    colors = ButtonDefaults.buttonColors(containerColor = SketchYellow, contentColor = OnSketchYellow),
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 40.dp).testTag("add_scene_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Shot Baru", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
                Button(
                    onClick = onDuplicateShot,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioSurfaceElevated, contentColor = HandleSky),
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Duplikat", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(
                    onClick = { onMoveShot(-1) },
                    enabled = localIdx > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioSurfaceElevated, contentColor = TextPrimary),
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                ) {
                    Text("◀ Geser", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
                Button(
                    onClick = { onMoveShot(1) },
                    enabled = localIdx < groupShots.lastIndex,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioSurfaceElevated, contentColor = TextPrimary),
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                ) {
                    Text("Geser ▶", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
                if (totalShots > 1) {
                    Button(
                        onClick = onDeleteShot,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral.copy(alpha = 0.2f), contentColor = ElectricCoral),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Hapus shot", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
