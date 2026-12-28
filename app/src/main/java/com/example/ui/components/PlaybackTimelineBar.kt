package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.BackgroundPreset
import com.example.model.SceneTransition
import com.example.model.StudioTab
import com.example.rig.CharacterCanvasRenderer
import com.example.ui.StudioUiState
import com.example.ui.formatTimeMs
import com.example.ui.theme.AddClipIcon
import com.example.ui.theme.AddClipSurface
import com.example.ui.theme.AudioTrackBg
import com.example.ui.theme.AudioTrackBorder
import com.example.ui.theme.CaptionTrackBg
import com.example.ui.theme.CaptionTrackBorder
import com.example.ui.theme.CaptionTrackIcon
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.LightTileBg
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.PlayIconDark
import com.example.ui.theme.PlayheadWhite
import com.example.ui.theme.ScrimDark
import com.example.ui.theme.ScrimMedium
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StagePink
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioOutlineSubtle
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TimelineBg
import com.example.ui.theme.TimelineRulerText
import com.example.ui.theme.TimelineRulerTick
import com.example.ui.theme.TimelineTrackBg
import com.example.ui.theme.YellowTintBg
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private const val DP_PER_SECOND = 104f
private val TRACK_RAIL_WIDTH = 38.dp
private val RULER_HEIGHT = 22.dp
private val SHOT_TRACK_HEIGHT = 44.dp
private val OVERLAY_TRACK_HEIGHT = 24.dp
private val AUDIO_TRACK_HEIGHT = 24.dp

/**
 * CapCut / VN / Alight Motion-style multi-track video timeline:
 * - Single sleek Transport Strip (Timecode, Scene dropdown, center Play/Stop, Keyframe ◆ & Auto)
 * - Fixed left Track Icon Rail (Shot / Text+KF / Audio)
 * - Horizontally scrollable proportional clip tracks aligned under a fixed center white playhead
 */
@Composable
fun PlaybackTimelineBar(
    uiState: StudioUiState,
    onTogglePlay: () -> Unit,
    onStop: () -> Unit,
    onSeek: (Long) -> Unit,
    onScrubInGroup: (Int, Long) -> Unit = { _, ms -> onSeek(ms) },
    onSelectSceneGroup: (String) -> Unit,
    onAddSceneGroup: () -> Unit,
    onRenameSceneGroup: (String) -> Unit,
    onSetSceneTransition: (SceneTransition, Long?) -> Unit = { _, _ -> },
    onPreviewSceneTransition: () -> Unit = {},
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
    val activeShots = uiState.shotsInActiveGroup
    val hasKfHere = uiState.hasKeyframeAtPlayhead
    var showEditSceneSheet by remember { mutableStateOf(false) }
    var showEditShotSheet by remember { mutableStateOf(false) }

    val totalGroupMs = remember(activeShots) {
        activeShots.sumOf { it.second.durationMs.coerceAtLeast(500L) }.coerceAtLeast(500L)
    }
    val offsetBeforeActiveShotMs = remember(activeShots, uiState.activeSceneIndex) {
        var sum = 0L
        for ((gIdx, shot) in activeShots) {
            if (gIdx == uiState.activeSceneIndex) break
            sum += shot.durationMs.coerceAtLeast(500L)
        }
        sum
    }
    val currentGroupTimeMs = (offsetBeforeActiveShotMs + uiState.playheadMs).coerceIn(0L, totalGroupMs)

    val density = LocalDensity.current
    val pxPerSec = with(density) { DP_PER_SECOND.dp.toPx() }
    val scrollState = rememberScrollState()

    val latestShots by rememberUpdatedState(activeShots)
    val latestTotalGroupMs by rememberUpdatedState(totalGroupMs)
    val latestOnScrub by rememberUpdatedState(onScrubInGroup)
    val latestPxPerSec by rememberUpdatedState(pxPerSec)

    // User horizontal drag -> scrub smoothly across shots inside the active Scene
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.value to scrollState.isScrollInProgress }
            .collect { (scrollPx, dragging) ->
                if (!dragging) return@collect
                val shots = latestShots
                if (shots.isEmpty()) return@collect
                val targetMs = ((scrollPx / latestPxPerSec) * 1000f)
                    .toLong()
                    .coerceIn(0L, latestTotalGroupMs)
                var cursor = 0L
                var chosenGlobalIdx = shots.last().first
                var localMs = shots.last().second.durationMs.coerceAtLeast(500L)
                for ((gIdx, shot) in shots) {
                    val d = shot.durationMs.coerceAtLeast(500L)
                    if (targetMs <= cursor + d) {
                        chosenGlobalIdx = gIdx
                        localMs = (targetMs - cursor).coerceIn(0L, d)
                        break
                    }
                    cursor += d
                }
                latestOnScrub(chosenGlobalIdx, localMs)
            }
    }

    // Playback / external seek / shot switch -> keep active timestamp centered under playhead
    LaunchedEffect(currentGroupTimeMs, uiState.activeSceneGroupId) {
        if (scrollState.isScrollInProgress) return@LaunchedEffect
        val targetPx = ((currentGroupTimeMs / 1000f) * pxPerSec).roundToInt()
            .coerceIn(0, scrollState.maxValue)
        if (abs(scrollState.value - targetPx) > 2) {
            scrollState.scrollTo(targetPx)
        }
    }

    Surface(
        color = StudioSurface,
        modifier = modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = StudioOutline.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Sleek Transport Strip (CapCut-style single bar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioSurface)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Left: Timecode + Scene dropdown pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Column(modifier = Modifier.padding(start = 2.dp)) {
                        Text(
                            text = formatTimeMs(currentGroupTimeMs),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                            maxLines = 1,
                        )
                        Text(
                            text = formatTimeMs(totalGroupMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(28.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(StudioSurfaceElevated)
                            .border(1.dp, StudioOutline, RoundedCornerShape(7.dp))
                            .clickable { showEditSceneSheet = true }
                            .padding(horizontal = 7.dp)
                            .testTag("timeline_add_scene_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            val activeGroupTrans = uiState.sceneGroups.getOrNull(uiState.activeSceneGroupIndex)?.transitionIn
                            Text(
                                text = "S${uiState.activeSceneGroupIndex + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = SketchYellow,
                                maxLines = 1,
                            )
                            if (uiState.activeSceneGroupIndex > 0 && activeGroupTrans != null && activeGroupTrans != SceneTransition.NONE) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(HandleSky),
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Pilih atau kelola scene",
                                tint = TextSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }

                // Center: Play/Pause + Stop/Rewind
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onStop)
                            .testTag("stop_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = stringResource(R.string.cd_stop_button),
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(width = 44.dp, height = 34.dp)
                            .clip(CircleShape)
                            .background(if (uiState.isPlaying) SketchYellow else PlayheadWhite)
                            .clickable(onClick = onTogglePlay)
                            .testTag("play_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_button),
                            tint = PlayIconDark,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Right: Keyframe ◆ + Auto/Man toggle
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (hasKfHere) SketchYellow else StudioSurfaceHighest)
                            .border(1.dp, if (hasKfHere) SketchYellow else ElectricCoral.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleKeyframe)
                            .testTag("keyframe_toggle_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Diamond,
                            contentDescription = if (hasKfHere) "Hapus keyframe" else "Tambah keyframe",
                            tint = if (hasKfHere) OnSketchYellow else ElectricCoral,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (uiState.autoKeyframe) YellowTintBg else StudioSurfaceHighest)
                            .border(1.dp, if (uiState.autoKeyframe) SketchYellow else StudioOutline, RoundedCornerShape(8.dp))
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

            // 2. Multi-Track Timeline Surface with Fixed Left Icon Rail & Fixed Center Playhead
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TimelineBg)
                    .border(width = 1.dp, color = StudioOutlineSubtle)
                    .padding(bottom = 4.dp),
            ) {
                // Fixed Left Track Icon Rail
                Column(
                    modifier = Modifier
                        .width(TRACK_RAIL_WIDTH)
                        .background(StudioSurface),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(modifier = Modifier.height(RULER_HEIGHT))
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(width = TRACK_RAIL_WIDTH, height = SHOT_TRACK_HEIGHT)
                            .clickable { showEditShotSheet = true }
                            .testTag("timeline_edit_shot_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = "Edit shot aktif",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(width = TRACK_RAIL_WIDTH, height = OVERLAY_TRACK_HEIGHT)
                            .clickable { onJumpToTab(StudioTab.DIALOG) }
                            .testTag("track_dialog_chip"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Subtitles,
                            contentDescription = "Edit dialog",
                            tint = CaptionTrackIcon,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(width = TRACK_RAIL_WIDTH, height = AUDIO_TRACK_HEIGHT)
                            .clickable { onJumpToTab(StudioTab.AUDIO) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Buka tab Audio & SFX",
                            tint = HandleSky,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }

                // Horizontally Scrollable Multi-Track Lane with Fixed Center Playhead
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timeline_scrubber"),
                ) {
                    val halfViewportDp = maxWidth / 2
                    val timelineWidthDp = ((totalGroupMs / 1000f) * DP_PER_SECOND).dp

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(scrollState),
                    ) {
                        Spacer(modifier = Modifier.width(halfViewportDp))

                        Column(modifier = Modifier.width(timelineWidthDp)) {
                            // A. Time Ruler (0s, 1s, 2s... with 0.5s minor ticks)
                            TimelineRuler(
                                totalDurationMs = totalGroupMs,
                                widthDp = timelineWidthDp,
                            )

                            // B. Main Video / Shot Clip Strip (proportional width!)
                            Row(
                                modifier = Modifier
                                    .width(timelineWidthDp)
                                    .height(SHOT_TRACK_HEIGHT),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                activeShots.forEachIndexed { localIdx, (globalIdx, shot) ->
                                    val shotDurMs = shot.durationMs.coerceAtLeast(500L)
                                    val clipWidthDp = ((shotDurMs / 1000f) * DP_PER_SECOND).dp
                                    val isSelected = globalIdx == uiState.activeSceneIndex
                                    val bgResId = CharacterCanvasRenderer.getBackgroundResId(shot.background)
                                    val bgFill = when (shot.background) {
                                        BackgroundPreset.PINK -> StagePink
                                        BackgroundPreset.WHITE -> LightTileBg
                                        else -> StudioSurfaceHighest
                                    }

                                    Box(
                                        modifier = Modifier
                                            .width(clipWidthDp)
                                            .fillMaxHeight()
                                            .padding(horizontal = 1.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) PlayheadWhite else StudioOutline,
                                                shape = RoundedCornerShape(6.dp),
                                            )
                                            .clickable {
                                                if (isSelected) showEditShotSheet = true
                                                else onSelectShot(globalIdx)
                                            }
                                            .testTag("shot_node_$globalIdx"),
                                    ) {
                                        when {
                                            bgResId != null -> {
                                                val previewPainter = if (LocalInspectionMode.current) painterResource(bgResId) else null
                                                AsyncImage(
                                                    model = bgResId,
                                                    contentDescription = shot.title,
                                                    placeholder = previewPainter,
                                                    error = previewPainter,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                            shot.background == BackgroundPreset.GALLERY && !shot.customBgUri.isNullOrBlank() -> {
                                                AsyncImage(
                                                    model = File(shot.customBgUri),
                                                    contentDescription = shot.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                            else -> {
                                                Box(modifier = Modifier.fillMaxSize().background(bgFill))
                                            }
                                        }

                                        // Readability scrim
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(if (isSelected) ScrimMedium else ScrimDark),
                                        )

                                        // CapCut-style white trim grip handles on active clip
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .width(6.dp)
                                                    .fillMaxHeight()
                                                    .background(PlayheadWhite),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterEnd)
                                                    .width(6.dp)
                                                    .fillMaxHeight()
                                                    .background(PlayheadWhite),
                                            )
                                        }

                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = if (isSelected) 9.dp else 5.dp, vertical = 3.dp),
                                            verticalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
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
                                                    text = "%.1fs".format(shotDurMs / 1000f),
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
                                }
                            }

                            Spacer(modifier = Modifier.height(3.dp))

                            // C. Dialog & Keyframe Track (aligned pixel-for-pixel to ruler!)
                            Row(
                                modifier = Modifier
                                    .width(timelineWidthDp)
                                    .height(OVERLAY_TRACK_HEIGHT),
                            ) {
                                activeShots.forEach { (globalIdx, shot) ->
                                    val shotDurMs = shot.durationMs.coerceAtLeast(500L)
                                    val clipWidthDp = ((shotDurMs / 1000f) * DP_PER_SECOND).dp
                                    val hasCaption = shot.caption.isNotBlank()
                                    val isSelected = globalIdx == uiState.activeSceneIndex

                                    Box(
                                        modifier = Modifier
                                            .width(clipWidthDp)
                                            .fillMaxHeight()
                                            .padding(horizontal = 1.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(if (hasCaption) CaptionTrackBg else TimelineTrackBg)
                                            .border(
                                                width = 1.dp,
                                                color = if (hasCaption) CaptionTrackBorder.copy(alpha = 0.75f) else StudioOutlineSubtle,
                                                shape = RoundedCornerShape(5.dp),
                                            )
                                            .clickable {
                                                if (!isSelected) onSelectShot(globalIdx)
                                                onJumpToTab(StudioTab.DIALOG)
                                            },
                                    ) {
                                        if (hasCaption) {
                                            Text(
                                                text = shot.caption,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .padding(horizontal = 6.dp),
                                            )
                                        }
                                        // Draw keyframe ◆ diamonds at exact timestamp inside shot
                                        if (shot.cues.isNotEmpty()) {
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                val r = 4.dp.toPx()
                                                val cy = size.height / 2f
                                                shot.cues.forEach { cue ->
                                                    val cx = (cue.timeMs.toFloat() / shotDurMs.toFloat()).coerceIn(0f, 1f) * size.width
                                                    val isAtHead = isSelected && abs(cue.timeMs - uiState.playheadMs) <= 160L
                                                    val color = when {
                                                        isAtHead -> PlayheadWhite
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
                                                    drawPath(diamond, color = TimelineBg, style = Stroke(width = 1.dp.toPx()))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(3.dp))

                            // D. Audio / Voiceover Waveform Track (aligned to ruler!)
                            Row(
                                modifier = Modifier
                                    .width(timelineWidthDp)
                                    .height(AUDIO_TRACK_HEIGHT),
                            ) {
                                activeShots.forEach { (globalIdx, shot) ->
                                    val shotDurMs = shot.durationMs.coerceAtLeast(500L)
                                    val clipWidthDp = ((shotDurMs / 1000f) * DP_PER_SECOND).dp
                                    val isSelected = globalIdx == uiState.activeSceneIndex
                                    val hasAudio = !shot.audioPath.isNullOrBlank()
                                    val hasSfx = shot.sfxEvents.isNotEmpty()
                                    val bars = uiState.waveformMap[shot.id]
                                        ?: if (isSelected) uiState.waveformBars else emptyList()

                                    Box(
                                        modifier = Modifier
                                            .width(clipWidthDp)
                                            .fillMaxHeight()
                                            .padding(horizontal = 1.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(if (hasAudio || hasSfx) AudioTrackBg else TimelineTrackBg)
                                            .border(
                                                width = 1.dp,
                                                color = when {
                                                    hasAudio -> AudioTrackBorder.copy(alpha = 0.65f)
                                                    hasSfx -> SketchYellow.copy(alpha = 0.55f)
                                                    else -> StudioOutlineSubtle
                                                },
                                                shape = RoundedCornerShape(5.dp),
                                            )
                                            .clickable {
                                                if (!isSelected) onSelectShot(globalIdx)
                                                onJumpToTab(StudioTab.AUDIO)
                                            },
                                    ) {
                                        if (hasAudio) {
                                            Canvas(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 4.dp, vertical = 3.dp),
                                            ) {
                                                val drawBars = bars.ifEmpty {
                                                    List(20) { i -> 0.25f + ((i * 17) % 6) * 0.11f }
                                                }
                                                val step = size.width / drawBars.size.toFloat()
                                                val barW = (step * 0.55f).coerceAtLeast(2f)
                                                drawBars.forEachIndexed { idx, amp ->
                                                    val h = (size.height * amp.coerceIn(0.16f, 1f)).coerceAtLeast(2f)
                                                    drawRoundRect(
                                                        color = AudioTrackBorder.copy(alpha = 0.85f),
                                                        topLeft = Offset(idx * step + (step - barW) / 2f, size.height - h),
                                                        size = Size(barW, h),
                                                        cornerRadius = CornerRadius(1.5f, 1.5f),
                                                    )
                                                }
                                            }
                                        } else if (isSelected && !hasSfx) {
                                            Text(
                                                text = "+ Audio / SFX",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted,
                                                maxLines = 1,
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .padding(horizontal = 6.dp),
                                            )
                                        }
                                        // Draw SFX event markers right on top of the audio track at exact timestamps!
                                        if (hasSfx) {
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                val r = 3.5.dp.toPx()
                                                shot.sfxEvents.forEach { ev ->
                                                    val cx = (ev.timeMs.toFloat() / shotDurMs.toFloat()).coerceIn(0f, 1f) * size.width
                                                    val cy = r + 2.dp.toPx()
                                                    drawCircle(color = TimelineBg, radius = r + 1.dp.toPx(), center = Offset(cx, cy))
                                                    drawCircle(color = SketchYellow, radius = r, center = Offset(cx, cy))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Docked CapCut-style white `+` Add Shot square right after the last clip
                        Box(
                            modifier = Modifier
                                .padding(start = 6.dp, top = RULER_HEIGHT + 6.dp)
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(AddClipSurface)
                                .clickable(onClick = onAddShot)
                                .testTag("timeline_add_shot_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Tambah shot baru",
                                tint = AddClipIcon,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        // Trailing spacer so the very end of the last clip can scroll under center playhead
                        Spacer(modifier = Modifier.width((halfViewportDp - 38.dp).coerceAtLeast(16.dp)))
                    }

                    // Fixed Center Vertical Playhead Line + Diamond Cap (CapCut signature!)
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val cx = size.width / 2f
                        val capR = 4.dp.toPx()
                        val lineTop = 4.dp.toPx()
                        val cap = Path().apply {
                            moveTo(cx - capR, lineTop - capR)
                            lineTo(cx + capR, lineTop - capR)
                            lineTo(cx, lineTop + capR)
                            close()
                        }
                        drawPath(cap, color = PlayheadWhite)
                        drawLine(
                            color = PlayheadWhite,
                            start = Offset(cx, lineTop),
                            end = Offset(cx, size.height),
                            strokeWidth = 2.dp.toPx(),
                        )
                    }
                }
            }
        }
    }

    if (showEditSceneSheet) {
        EditSceneBottomSheet(
            uiState = uiState,
            onSelectSceneGroup = onSelectSceneGroup,
            onRename = onRenameSceneGroup,
            onSetTransition = onSetSceneTransition,
            onPreviewTransition = onPreviewSceneTransition,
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

@Composable
private fun TimelineRuler(
    totalDurationMs: Long,
    widthDp: androidx.compose.ui.unit.Dp,
) {
    val totalSec = (totalDurationMs / 1000f).coerceAtLeast(0.5f)
    val tickColor = TimelineRulerTick
    val labelColor = TimelineRulerText
    val density = LocalDensity.current
    val textSizePx = with(density) { 9.5.dp.toPx() }
    val paint = remember(labelColor, textSizePx) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(
                (labelColor.alpha * 255).toInt(),
                (labelColor.red * 255).toInt(),
                (labelColor.green * 255).toInt(),
                (labelColor.blue * 255).toInt(),
            )
            textSize = textSizePx
            textAlign = android.graphics.Paint.Align.LEFT
        }
    }

    Canvas(
        modifier = Modifier
            .width(widthDp)
            .height(RULER_HEIGHT),
    ) {
        val pxPerSec = with(density) { DP_PER_SECOND.dp.toPx() }
        val maxHalfSec = (totalSec * 2f).toInt()
        for (i in 0..maxHalfSec) {
            val sec = i * 0.5f
            val x = sec * pxPerSec
            if (x > size.width + 2f) break
            val isMajor = i % 2 == 0
            val tickTop = if (isMajor) size.height * 0.55f else size.height * 0.72f
            drawLine(
                color = tickColor,
                start = Offset(x, tickTop),
                end = Offset(x, size.height),
                strokeWidth = if (isMajor) 1.2.dp.toPx() else 0.8.dp.toPx(),
            )
            if (isMajor) {
                val whole = i / 2
                val label = "00:%02d".format(whole)
                val ctx = drawContext.canvas
                ctx.nativeCanvas.drawText(label, x + 2.dp.toPx(), size.height * 0.44f, paint)
            }
        }
    }
}
