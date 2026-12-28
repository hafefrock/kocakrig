package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.BackgroundPreset
import com.example.model.StudioTab
import com.example.rig.CharacterCanvasRenderer
import com.example.ui.StudioUiState
import com.example.ui.formatTimeMs
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.MintPlay
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

/**
 * Professional Film / CapCut-style Two-Level Scene -> Shots Timeline:
 * - Row 1: Compact transport + total film time + active Scene/Shot badge + Keyframe ◆
 * - Row 2: Track SCENE (Scene 1, Scene 2, ... + `+ Scene` button to create a new Scene)
 * - Row 3: Track SHOT (ONLY Shots inside the selected Scene + `+ Shot` button)
 * - Row 4: Track Dialog (T) & Track Audio/Scrubber (♫) synced to the active Shot
 */
@Composable
fun PlaybackTimelineBar(
    uiState: StudioUiState,
    onTogglePlay: () -> Unit,
    onStop: () -> Unit,
    onSeek: (Long) -> Unit,
    onSelectSceneGroup: (String) -> Unit,
    onAddSceneGroup: () -> Unit,
    onRenameSceneGroup: (String) -> Unit,
    onDeleteSceneGroup: () -> Unit,
    onSelectShot: (Int) -> Unit,
    onAddShot: () -> Unit,
    onRenameShot: (String) -> Unit,
    onSetShotDuration: (Long) -> Unit,
    onDuplicateShot: () -> Unit,
    onMoveShot: (Int) -> Unit,
    onDeleteShot: (Int) -> Unit,
    onJumpToTab: (StudioTab) -> Unit,
    onToggleKeyframe: () -> Unit,
    onToggleAutoKeyframe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scene = uiState.activeScene
    val dur = scene.durationMs.coerceAtLeast(500L)
    val progress = (uiState.playheadMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    val hasKfHere = uiState.hasKeyframeAtPlayhead
    val latestDur by rememberUpdatedState(dur)
    val latestOnSeek by rememberUpdatedState(onSeek)
    val sceneScrollState = rememberScrollState()
    val shotScrollState = rememberScrollState()
    val activeShots = uiState.shotsInActiveGroup
    var showEditSceneSheet by remember { mutableStateOf(false) }
    var showEditShotSheet by remember { mutableStateOf(false) }

    // Keep the active Scene pill visible when playback crosses Scene boundaries
    LaunchedEffect(uiState.activeSceneGroupIndex) {
        val approxOffset = (uiState.activeSceneGroupIndex * 180).coerceAtLeast(0)
        sceneScrollState.animateScrollTo(approxOffset.coerceAtMost(sceneScrollState.maxValue))
    }

    // Keep the active Shot visible inside its Scene while switching Scenes or playing
    LaunchedEffect(uiState.activeSceneGroupId, uiState.localShotIndexInGroup) {
        val approxOffset = (uiState.localShotIndexInGroup * 220).coerceAtLeast(0)
        shotScrollState.animateScrollTo(approxOffset.coerceAtMost(shotScrollState.maxValue))
    }

    Surface(
        color = StudioSurface,
        modifier = modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = StudioOutline.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            // Row 1: Transport + Film Timecode + Active Shot Badge + Keyframe toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(width = 36.dp, height = 30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (uiState.isPlaying) SketchYellow else MintPlay)
                            .clickable(onClick = onTogglePlay)
                            .testTag("play_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_button),
                            tint = Color(0xFF12141A),
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .clickable(onClick = onStop)
                            .testTag("stop_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = stringResource(R.string.cd_stop_button),
                            tint = TextSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }

                    Text(
                        text = formatTimeMs(uiState.globalPlayheadMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        maxLines = 1,
                    )
                    Text(
                        text = "/ ${formatTimeMs(uiState.totalProjectDurationMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (uiState.isRecording) {
                        Surface(color = ElectricCoral, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "REC",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                    } else {
                        Text(
                            text = "S${uiState.activeSceneGroupIndex + 1} · ${uiState.localShotIndexInGroup + 1}/${activeShots.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = HandleSky,
                            maxLines = 1,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (hasKfHere) SketchYellow else StudioSurfaceHighest)
                            .border(1.dp, if (hasKfHere) SketchYellow else ElectricCoral.copy(alpha = 0.8f), RoundedCornerShape(7.dp))
                            .clickable(onClick = onToggleKeyframe)
                            .testTag("keyframe_toggle_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Diamond,
                            contentDescription = if (hasKfHere) "Hapus keyframe" else "Tambah keyframe",
                            tint = if (hasKfHere) OnSketchYellow else ElectricCoral,
                            modifier = Modifier.size(13.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(26.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (uiState.autoKeyframe) Color(0xFF333114) else StudioSurfaceHighest)
                            .border(1.dp, if (uiState.autoKeyframe) SketchYellow else StudioOutline, RoundedCornerShape(7.dp))
                            .clickable(onClick = onToggleAutoKeyframe)
                            .padding(horizontal = 6.dp)
                            .testTag("auto_kf_toggle"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (uiState.autoKeyframe) "Auto" else "Man",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.autoKeyframe) SketchYellow else TextSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Row 2: Track SCENE (Tap Scene 1 / Scene 2 to switch all Shots below; `+ Scene` makes a new Scene!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(sceneScrollState),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                uiState.sceneGroups.forEachIndexed { gIdx, group ->
                    val isGroupSelected = group.id == uiState.activeSceneGroupId
                    Surface(
                        color = if (isGroupSelected) SketchYellow else StudioSurfaceElevated,
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isGroupSelected) SketchYellow else StudioOutline,
                        ),
                        modifier = Modifier
                            .height(26.dp)
                            .clickable {
                                if (isGroupSelected) showEditSceneSheet = true
                                else onSelectSceneGroup(group.id)
                            }
                            .testTag("scene_group_$gIdx"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "S${gIdx + 1} · ${group.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isGroupSelected) OnSketchYellow else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "(${group.shotCount})",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isGroupSelected) OnSketchYellow.copy(alpha = 0.78f) else TextMuted,
                                maxLines = 1,
                            )
                            if (isGroupSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit scene",
                                    tint = OnSketchYellow,
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                        }
                    }
                }

                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(7.dp),
                    border = BorderStroke(1.dp, HandleSky.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .height(26.dp)
                        .clickable(onClick = onAddSceneGroup)
                        .testTag("timeline_add_scene_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Tambah scene baru",
                            tint = HandleSky,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Scene",
                            style = MaterialTheme.typography.labelSmall,
                            color = HandleSky,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Row 3: Track SHOT (Only Shots belonging to the active Scene — `+ Shot` adds inside this Scene!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(shotScrollState),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                activeShots.forEachIndexed { localIdx, (globalIdx, shot) ->
                    val isSelected = globalIdx == uiState.activeSceneIndex
                    val bgResId = CharacterCanvasRenderer.getBackgroundResId(shot.background)
                    val bgFill = when (shot.background) {
                        BackgroundPreset.PINK -> Color(0xFFFF79B9)
                        BackgroundPreset.WHITE -> Color(0xFFE2E8F0)
                        else -> Color(0xFF282E42)
                    }

                    Box(
                        modifier = Modifier
                            .width(104.dp)
                            .height(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) SketchYellow else StudioOutline,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .clickable {
                                if (isSelected) showEditShotSheet = true
                                else onSelectShot(globalIdx)
                            }
                            .testTag("shot_node_$globalIdx"),
                    ) {
                        if (bgResId != null) {
                            val previewPainter = if (LocalInspectionMode.current) painterResource(bgResId) else null
                            AsyncImage(
                                model = bgResId,
                                contentDescription = shot.title,
                                placeholder = previewPainter,
                                error = previewPainter,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize(),
                            )
                        } else {
                            Box(modifier = Modifier.matchParentSize().background(bgFill))
                        }

                        // Dark readability scrim
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(if (isSelected) Color(0x660E1016) else Color(0x990E1016)),
                        )

                        // Progress fill along bottom edge of active Shot
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth(progress)
                                    .height(3.dp)
                                    .background(SketchYellow),
                            )
                        }

                        Column(
                            modifier = Modifier
                                .matchParentSize()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                // Tiny dots showing characters in this shot
                                shot.characters.take(3).forEach { ch ->
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color(ch.bodyColorHex)),
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                Text(
                                    text = "%.1fs".format(shot.durationMs / 1000f),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) SketchYellow else Color.White,
                                    maxLines = 1,
                                )
                            }
                            Text(
                                text = "${localIdx + 1}. ${shot.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (localIdx < activeShots.lastIndex) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(3.dp))

                // Prominent `+ Shot` button adds a Shot inside the currently selected Scene
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, SketchYellow),
                    modifier = Modifier
                        .height(42.dp)
                        .clickable(onClick = onAddShot)
                        .testTag("timeline_add_shot_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Tambah shot baru",
                            tint = SketchYellow,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Shot",
                            style = MaterialTheme.typography.labelMedium,
                            color = SketchYellow,
                            maxLines = 1,
                        )
                    }
                }

                // Explicit edit chip for the active Shot (duration, rename, duplicate, reorder, delete)
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(width = 40.dp, height = 42.dp)
                        .clickable { showEditShotSheet = true }
                        .testTag("timeline_edit_shot_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit shot aktif",
                            tint = HandleSky,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // Row 3: Active Shot Mini Tracks (T Dialog chip + Scrubbable Audio/Keyframe Lane)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Quick Dialog / Subtitle Lane chip (tap jumps right to FX/Dialog!)
                Surface(
                    color = if (scene.caption.isNotBlank()) Color(0xFF2B2440) else StudioSurfaceElevated,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(
                        1.dp,
                        if (scene.caption.isNotBlank()) Color(0xFFA78BFA).copy(alpha = 0.7f) else StudioOutline.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier
                        .width(106.dp)
                        .height(28.dp)
                        .clickable { onJumpToTab(StudioTab.DIALOG) }
                        .testTag("track_dialog_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Subtitles,
                            contentDescription = "Edit dialog",
                            tint = if (scene.caption.isNotBlank()) Color(0xFFC4B5FD) else TextMuted,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = scene.caption.ifBlank { "+ Dialog" },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (scene.caption.isNotBlank()) TextPrimary else TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Scrubbable Audio Waveform & In-Shot Keyframe Track
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(StudioSurfaceElevated)
                        .border(1.dp, StudioOutline.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                latestOnSeek((frac * latestDur).toLong())
                            }
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                latestOnSeek((frac * latestDur).toLong())
                            }
                        }
                        .testTag("timeline_scrubber"),
                ) {
                    Canvas(
                        modifier = Modifier
                            .matchParentSize()
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    ) {
                        val bars = if (uiState.waveformBars.isNotEmpty()) {
                            uiState.waveformBars
                        } else {
                            List(34) { i -> 0.16f + ((i * 19) % 7) * 0.05f }
                        }
                        val step = size.width / bars.size.toFloat()
                        val barW = (step * 0.52f).coerceAtLeast(2f)
                        bars.forEachIndexed { idx, amp ->
                            val frac = idx.toFloat() / bars.size.toFloat()
                            val h = (size.height * 0.72f * amp).coerceAtLeast(2f)
                            val color = when {
                                frac <= progress -> HandleSky.copy(alpha = if (uiState.waveformBars.isNotEmpty()) 0.92f else 0.5f)
                                uiState.waveformBars.isNotEmpty() -> Color(0xFF475569)
                                else -> Color(0xFF2B3246)
                            }
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(idx * step + (step - barW) / 2f, size.height - h),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(2f, 2f),
                            )
                        }

                        // Optional in-shot ◆ keyframes
                        val r = 4.dp.toPx()
                        val cy = size.height * 0.36f
                        scene.cues.forEach { cue ->
                            val cx = (cue.timeMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f) * size.width
                            val isAtHead = abs(cue.timeMs - uiState.playheadMs) <= 160L
                            val color = when {
                                isAtHead -> Color.White
                                cue.pose != null -> SketchYellow
                                cue.camZoom != null || cue.camera != null -> HandleSky
                                else -> ElectricCoral
                            }
                            val diamond = Path().apply {
                                moveTo(cx, cy - r)
                                lineTo(cx + r, cy)
                                lineTo(cx, cy + r)
                                lineTo(cx - r, cy)
                                close()
                            }
                            drawPath(diamond, color = color)
                            drawPath(diamond, color = Color(0xFF0E1016), style = Stroke(width = 1.dp.toPx()))
                        }

                        // Playhead needle
                        val px = progress * size.width
                        drawLine(
                            color = SketchYellow,
                            start = Offset(px, 0f),
                            end = Offset(px, size.height),
                            strokeWidth = 1.8.dp.toPx(),
                        )
                    }

                    if (scene.audioPath == null && uiState.waveformBars.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(horizontal = 6.dp)
                                .clickable { onJumpToTab(StudioTab.DIALOG) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Tambah suara dialog",
                                tint = TextMuted,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = "Geser / + Suara",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditSceneSheet) {
        EditSceneBottomSheet(
            uiState = uiState,
            onRename = onRenameSceneGroup,
            onAddSceneGroup = {
                onAddSceneGroup()
                showEditSceneSheet = false
            },
            onDeleteSceneGroup = {
                onDeleteSceneGroup()
                showEditSceneSheet = false
            },
            onDismiss = { showEditSceneSheet = false },
        )
    }

    if (showEditShotSheet) {
        EditShotBottomSheet(
            uiState = uiState,
            onRename = onRenameShot,
            onSetDuration = onSetShotDuration,
            onAddShot = {
                onAddShot()
                showEditShotSheet = false
            },
            onDuplicateShot = {
                onDuplicateShot()
                showEditShotSheet = false
            },
            onMoveShot = onMoveShot,
            onDeleteShot = {
                onDeleteShot(uiState.activeSceneIndex)
                showEditShotSheet = false
            },
            onDismiss = { showEditShotSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditSceneBottomSheet(
    uiState: StudioUiState,
    onRename: (String) -> Unit,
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
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Edit Scene ${groupIdx + 1}",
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onAddSceneGroup,
                    colors = ButtonDefaults.buttonColors(containerColor = HandleSky, contentColor = Color(0xFF0E1016)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("add_scene_group_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Scene Baru", maxLines = 1)
                }
                if (uiState.sceneGroups.size > 1) {
                    Button(
                        onClick = onDeleteSceneGroup,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral.copy(alpha = 0.2f), contentColor = ElectricCoral),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("delete_scene_group_button"),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hapus Scene", maxLines = 1)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditShotBottomSheet(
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
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onAddShot,
                    colors = ButtonDefaults.buttonColors(containerColor = SketchYellow, contentColor = OnSketchYellow),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("add_scene_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Shot Baru", maxLines = 1)
                }
                Button(
                    onClick = onDuplicateShot,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioSurfaceElevated, contentColor = HandleSky),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Duplikat", maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onMoveShot(-1) },
                    enabled = localIdx > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioSurfaceElevated, contentColor = TextPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text("◀ Geser", maxLines = 1)
                }
                Button(
                    onClick = { onMoveShot(1) },
                    enabled = localIdx < groupShots.lastIndex,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioSurfaceElevated, contentColor = TextPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text("Geser ▶", maxLines = 1)
                }
                if (totalShots > 1) {
                    Button(
                        onClick = onDeleteShot,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral.copy(alpha = 0.2f), contentColor = ElectricCoral),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Hapus shot", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
