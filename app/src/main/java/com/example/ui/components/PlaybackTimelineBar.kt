package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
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
import com.example.model.BgmPreset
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
import com.example.ui.theme.MintPlay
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
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

private const val DEFAULT_DP_PER_SECOND = 104f
private const val MIN_DP_PER_SECOND = 36f
private const val MAX_DP_PER_SECOND = 360f
private val PLAYHEAD_START_OFFSET = 14.dp
private val TRACK_RAIL_WIDTH = 30.dp
private val RULER_HEIGHT = 18.dp
private val SHOT_TRACK_HEIGHT = 36.dp
private val TEXT_TRACK_HEIGHT = 19.dp
private val KF_TRACK_HEIGHT = 15.dp
private val VOICE_TRACK_HEIGHT = 20.dp
private val SFX_TRACK_HEIGHT = 19.dp
private val BGM_TRACK_HEIGHT = 17.dp
private val QUICK_ADD_ROW_HEIGHT = 22.dp
private val TRACK_GAP = 2.dp

/**
 * CapCut / VN / Alight Motion-style multi-track video timeline:
 * - Single sleek Transport Strip (Timecode, Scene dropdown, center Play/Stop, Keyframe ◆ & Auto)
 * - Fixed left labeled Track Rail (Shot / Teks / KF / Suara / SFX / optional BGM)
 * - Horizontally scrollable proportional clip tracks aligned under a fixed center white playhead
 */
@Composable
fun PlaybackTimelineBar(
    uiState: StudioUiState,
    aspectLabel: String = "16:9",
    onCycleAspect: () -> Unit = {},
    compactMode: Boolean = false,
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
    val hasAnyCaptions = remember(activeShots) { activeShots.any { it.second.caption.isNotBlank() } }
    val hasAnyKeyframes = remember(activeShots) { activeShots.any { it.second.cues.isNotEmpty() } }
    val hasAnyVoice = remember(activeShots) { activeShots.any { !it.second.audioPath.isNullOrBlank() } }
    val hasAnySfx = remember(activeShots) { activeShots.any { it.second.sfxEvents.isNotEmpty() } }
    val hasBgm = uiState.project.bgmPreset == BgmPreset.CUSTOM && !uiState.project.bgmPath.isNullOrBlank()
    val hasMissingQuickTracks = !hasAnyCaptions || !hasAnyVoice || !hasAnySfx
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
    var dpPerSecond by remember { mutableFloatStateOf(DEFAULT_DP_PER_SECOND) }
    var isPinching by remember { mutableStateOf(false) }
    val pxPerSec = with(density) { dpPerSecond.dp.toPx() }
    val scrollState = rememberScrollState()

    val latestShots by rememberUpdatedState(activeShots)
    val latestTotalGroupMs by rememberUpdatedState(totalGroupMs)
    val latestOnScrub by rememberUpdatedState(onScrubInGroup)
    val latestPxPerSec by rememberUpdatedState(pxPerSec)
    val latestDpPerSecond by rememberUpdatedState(dpPerSecond)
    val latestIsPinching by rememberUpdatedState(isPinching)

    // User horizontal drag -> scrub smoothly across shots inside the active Scene
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.value to scrollState.isScrollInProgress }
            .collect { (scrollPx, dragging) ->
                if (!dragging || latestIsPinching) return@collect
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

    // Playback / external seek / shot switch / pinch-zoom -> keep active timestamp centered under playhead
    LaunchedEffect(currentGroupTimeMs, uiState.activeSceneGroupId, pxPerSec, isPinching, scrollState.maxValue) {
        if (scrollState.isScrollInProgress && !isPinching) return@LaunchedEffect
        val targetPx = ((currentGroupTimeMs / 1000f) * pxPerSec).roundToInt()
            .coerceIn(0, scrollState.maxValue)
        if (abs(scrollState.value - targetPx) > 1) {
            scrollState.scrollTo(targetPx)
        }
    }

    Surface(
        color = StudioSurface,
        modifier = modifier
            .fillMaxWidth()
            .border(width = 0.5.dp, color = StudioOutlineSubtle),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Sleek Single-Line Transport Strip (CapCut x Alight Motion density, 48dp hit targets preserved)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioSurface),
            ) {
                val showInlineAspect = maxWidth >= 480.dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Left: Single-line timecode + subtle borderless Scene selector
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 2.dp, end = 2.dp),
                        ) {
                            Text(
                                text = formatTimeMs(currentGroupTimeMs),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = TextPrimary,
                                maxLines = 1,
                            )
                            Text(
                                text = " / ${formatTimeMs(totalGroupMs)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = TextMuted,
                                maxLines = 1,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 26.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showEditSceneSheet = true }
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                .testTag("timeline_add_scene_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                val activeGroupTrans = uiState.sceneGroups.getOrNull(uiState.activeSceneGroupIndex)?.transitionIn
                                Text(
                                    text = "S${uiState.activeSceneGroupIndex + 1}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = TextPrimary,
                                    maxLines = 1,
                                )
                                if (uiState.activeSceneGroupIndex > 0 && activeGroupTrans != null && activeGroupTrans != SceneTransition.NONE) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(HandleSky),
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Pilih atau kelola scene",
                                    tint = TextMuted,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                        if (showInlineAspect) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(StudioSurfaceElevated.copy(alpha = 0.65f))
                                    .clickable(onClick = onCycleAspect)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("aspect_ratio_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = aspectLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = TextSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    // Center: Compact borderless Stop + Play/Pause circle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onStop)
                                .testTag("stop_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = stringResource(R.string.cd_stop_button),
                                tint = TextMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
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
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }

                    // Right: Calm Keyframe ◆ + borderless Auto/Man toggle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(26.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (hasKfHere) YellowTintBg else Color.Transparent)
                                .clickable(onClick = onToggleKeyframe)
                                .testTag("keyframe_toggle_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Diamond,
                                contentDescription = if (hasKfHere) "Hapus keyframe" else "Tambah keyframe",
                                tint = if (hasKfHere) SketchYellow else TextSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (uiState.autoKeyframe) YellowTintBg else Color.Transparent)
                                .clickable(onClick = onToggleAutoKeyframe)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("auto_kf_toggle"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (uiState.autoKeyframe) "Auto" else "Man",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = if (uiState.autoKeyframe) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (uiState.autoKeyframe) SketchYellow else TextMuted,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // 2. Collapsible Multi-Track Timeline Surface (auto-hides empty tracks like CapCut)
            AnimatedVisibility(
                visible = !compactMode,
                enter = expandVertically(tween(170)) + fadeIn(tween(140)),
                exit = shrinkVertically(tween(140)) + fadeOut(tween(100)),
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TimelineBg)
                    .padding(bottom = 3.dp),
            ) {
                // Slim Icon-Only Left Track Rail
                Column(
                    modifier = Modifier
                        .width(TRACK_RAIL_WIDTH)
                        .background(StudioSurface.copy(alpha = 0.72f)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(modifier = Modifier.height(RULER_HEIGHT))
                    TrackRailHeader(
                        icon = Icons.Rounded.Videocam,
                        tint = TextSecondary,
                        height = SHOT_TRACK_HEIGHT,
                        contentDescription = "Edit shot aktif",
                        onClick = { showEditShotSheet = true },
                        tag = "timeline_edit_shot_button",
                    )
                    if (hasAnyCaptions) {
                        Spacer(modifier = Modifier.height(TRACK_GAP))
                        TrackRailHeader(
                            icon = Icons.Rounded.Subtitles,
                            tint = CaptionTrackIcon,
                            height = TEXT_TRACK_HEIGHT,
                            contentDescription = "Edit teks subtitle dialog",
                            onClick = { onJumpToTab(StudioTab.DIALOG) },
                            tag = "track_dialog_chip",
                        )
                    }
                    if (hasAnyKeyframes) {
                        Spacer(modifier = Modifier.height(TRACK_GAP))
                        TrackRailHeader(
                            icon = Icons.Rounded.Diamond,
                            tint = ElectricCoral.copy(alpha = 0.85f),
                            height = KF_TRACK_HEIGHT,
                            contentDescription = "Buka tab Animasi & Keyframe",
                            onClick = { onJumpToTab(StudioTab.ANIM) },
                            tag = "track_kf_chip",
                        )
                    }
                    if (hasAnyVoice) {
                        Spacer(modifier = Modifier.height(TRACK_GAP))
                        TrackRailHeader(
                            icon = Icons.Rounded.Mic,
                            tint = AudioTrackBorder,
                            height = VOICE_TRACK_HEIGHT,
                            contentDescription = "Buka tab Dialog untuk rekaman suara",
                            onClick = { onJumpToTab(StudioTab.DIALOG) },
                            tag = "track_voice_chip",
                        )
                    }
                    if (hasAnySfx) {
                        Spacer(modifier = Modifier.height(TRACK_GAP))
                        TrackRailHeader(
                            icon = Icons.Rounded.Bolt,
                            tint = SketchYellow.copy(alpha = 0.85f),
                            height = SFX_TRACK_HEIGHT,
                            contentDescription = "Buka tab Audio untuk SFX",
                            onClick = { onJumpToTab(StudioTab.AUDIO) },
                            tag = "track_sfx_chip",
                        )
                    }
                    if (hasBgm) {
                        Spacer(modifier = Modifier.height(TRACK_GAP))
                        TrackRailHeader(
                            icon = Icons.Rounded.MusicNote,
                            tint = MintPlay.copy(alpha = 0.85f),
                            height = BGM_TRACK_HEIGHT,
                            contentDescription = "Buka tab Audio untuk musik latar",
                            onClick = { onJumpToTab(StudioTab.AUDIO) },
                            tag = "track_bgm_chip",
                        )
                    }
                    if (hasMissingQuickTracks) {
                        Spacer(modifier = Modifier.height(TRACK_GAP))
                        Box(
                            modifier = Modifier
                                .width(TRACK_RAIL_WIDTH)
                                .height(QUICK_ADD_ROW_HEIGHT),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                }

                // Horizontally Scrollable Multi-Track Lane with 2-Finger Pinch Zoom & Left-Anchored Playhead
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                var pinchingThisGesture = false
                                do {
                                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                    val pressedCount = event.changes.count { it.pressed }
                                    if (pressedCount >= 2) {
                                        val zoom = event.calculateZoom()
                                        if (zoom.isFinite() && abs(zoom - 1f) > 0.002f) {
                                            pinchingThisGesture = true
                                            isPinching = true
                                            val next = (latestDpPerSecond * zoom)
                                                .coerceIn(MIN_DP_PER_SECOND, MAX_DP_PER_SECOND)
                                            if (abs(next - latestDpPerSecond) > 0.1f) {
                                                dpPerSecond = next
                                            }
                                        } else if (pinchingThisGesture) {
                                            isPinching = true
                                        }
                                        event.changes.forEach { change ->
                                            if (change.positionChanged()) change.consume()
                                        }
                                    } else if (pinchingThisGesture) {
                                        // Swallow trailing lift after pinch so clips/scroll do not misfire
                                        event.changes.forEach { change -> change.consume() }
                                    }
                                } while (event.changes.any { it.pressed })
                                isPinching = false
                            }
                        }
                        .testTag("timeline_scrubber"),
                ) {
                    val viewportWidthDp = maxWidth
                    val timelineWidthDp = ((totalGroupMs / 1000f) * dpPerSecond).dp

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(scrollState, enabled = !isPinching),
                    ) {
                        Spacer(modifier = Modifier.width(PLAYHEAD_START_OFFSET))

                        Column(modifier = Modifier.width(timelineWidthDp)) {
                            // A. Adaptive Time Ruler
                            TimelineRuler(
                                totalDurationMs = totalGroupMs,
                                widthDp = timelineWidthDp,
                                dpPerSecond = dpPerSecond,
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
                                    val clipWidthDp = ((shotDurMs / 1000f) * dpPerSecond).dp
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
                                            .clip(RoundedCornerShape(5.dp))
                                            .border(
                                                width = if (isSelected) 1.5.dp else 0.5.dp,
                                                color = if (isSelected) PlayheadWhite else StudioOutline.copy(alpha = 0.7f),
                                                shape = RoundedCornerShape(5.dp),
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

                                        // Slim CapCut-style white trim grip handles on active clip
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .width(3.5.dp)
                                                    .fillMaxHeight()
                                                    .background(PlayheadWhite),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterEnd)
                                                    .width(3.5.dp)
                                                    .fillMaxHeight()
                                                    .background(PlayheadWhite),
                                            )
                                        }

                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(
                                                    start = if (isSelected) 7.dp else 5.dp,
                                                    end = if (isSelected) 7.dp else 5.dp,
                                                    top = 2.dp,
                                                    bottom = 2.dp,
                                                ),
                                            verticalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "%.1fs".format(shotDurMs / 1000f),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                                color = if (isSelected) SketchYellow else Color.White.copy(alpha = 0.85f),
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = "${localIdx + 1}. ${shot.title}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }

                            // C. Teks / Subtitle Track (auto-shown only when at least one shot has caption)
                            if (hasAnyCaptions) {
                            Spacer(modifier = Modifier.height(TRACK_GAP))
                            Row(
                                modifier = Modifier
                                    .width(timelineWidthDp)
                                    .height(TEXT_TRACK_HEIGHT),
                            ) {
                                activeShots.forEach { (globalIdx, shot) ->
                                    val shotDurMs = shot.durationMs.coerceAtLeast(500L)
                                    val clipWidthDp = ((shotDurMs / 1000f) * dpPerSecond).dp
                                    val hasCaption = shot.caption.isNotBlank()
                                    val isSelected = globalIdx == uiState.activeSceneIndex

                                    Box(
                                        modifier = Modifier
                                            .width(clipWidthDp)
                                            .fillMaxHeight()
                                            .padding(horizontal = 1.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (hasCaption) CaptionTrackBg else TimelineTrackBg)
                                            .border(
                                                width = 0.5.dp,
                                                color = if (hasCaption) CaptionTrackBorder.copy(alpha = 0.55f) else Color.Transparent,
                                                shape = RoundedCornerShape(4.dp),
                                            )
                                            .clickable {
                                                if (!isSelected) onSelectShot(globalIdx)
                                                onJumpToTab(StudioTab.DIALOG)
                                            },
                                    ) {
                                        if (hasCaption) {
                                            Text(
                                                text = shot.caption,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                color = TextPrimary.copy(alpha = 0.92f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .padding(horizontal = 5.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            }

                            // D. Keyframe ◆ Track (auto-shown when cues exist)
                            if (hasAnyKeyframes) {
                            Spacer(modifier = Modifier.height(TRACK_GAP))
                            Row(
                                modifier = Modifier
                                    .width(timelineWidthDp)
                                    .height(KF_TRACK_HEIGHT),
                            ) {
                                activeShots.forEach { (globalIdx, shot) ->
                                    val shotDurMs = shot.durationMs.coerceAtLeast(500L)
                                    val clipWidthDp = ((shotDurMs / 1000f) * dpPerSecond).dp
                                    val isSelected = globalIdx == uiState.activeSceneIndex

                                    Box(
                                        modifier = Modifier
                                            .width(clipWidthDp)
                                            .fillMaxHeight()
                                            .padding(horizontal = 1.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(TimelineTrackBg)
                                            .clickable {
                                                if (!isSelected) onSelectShot(globalIdx)
                                                onJumpToTab(StudioTab.ANIM)
                                            },
                                    ) {
                                        if (shot.cues.isNotEmpty()) {
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                val r = 3.5.dp.toPx()
                                                val cy = size.height / 2f
                                                shot.cues.forEach { cue ->
                                                    val cx = (cue.timeMs.toFloat() / shotDurMs.toFloat()).coerceIn(0f, 1f) * size.width
                                                    val isAtHead = isSelected && abs(cue.timeMs - uiState.playheadMs) <= 160L
                                                    val color = when {
                                                        isAtHead -> PlayheadWhite
                                                        cue.pose != null -> SketchYellow.copy(alpha = 0.9f)
                                                        cue.camZoom != null || cue.camera != null -> HandleSky.copy(alpha = 0.9f)
                                                        else -> ElectricCoral.copy(alpha = 0.9f)
                                                    }
                                                    val diamond = Path().apply {
                                                        moveTo(cx, cy - r)
                                                        lineTo(cx + r, cy)
                                                        lineTo(cx, cy + r)
                                                        lineTo(cx - r, cy)
                                                        close()
                                                    }
                                                    drawPath(diamond, color = color)
                                                    drawPath(diamond, color = TimelineBg, style = Stroke(width = 0.8.dp.toPx()))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            }

                            // E. Suara Dialog / Voiceover Waveform Track (auto-shown when audio exists)
                            if (hasAnyVoice) {
                            Spacer(modifier = Modifier.height(TRACK_GAP))
                            Row(
                                modifier = Modifier
                                    .width(timelineWidthDp)
                                    .height(VOICE_TRACK_HEIGHT),
                            ) {
                                activeShots.forEach { (globalIdx, shot) ->
                                    val shotDurMs = shot.durationMs.coerceAtLeast(500L)
                                    val clipWidthDp = ((shotDurMs / 1000f) * dpPerSecond).dp
                                    val isSelected = globalIdx == uiState.activeSceneIndex
                                    val hasAudio = !shot.audioPath.isNullOrBlank()
                                    val bars = uiState.waveformMap[shot.id]
                                        ?: if (isSelected) uiState.waveformBars else emptyList()

                                    Box(
                                        modifier = Modifier
                                            .width(clipWidthDp)
                                            .fillMaxHeight()
                                            .padding(horizontal = 1.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (hasAudio) AudioTrackBg else TimelineTrackBg)
                                            .border(
                                                width = 0.5.dp,
                                                color = if (hasAudio) AudioTrackBorder.copy(alpha = 0.5f) else Color.Transparent,
                                                shape = RoundedCornerShape(4.dp),
                                            )
                                            .clickable {
                                                if (!isSelected) onSelectShot(globalIdx)
                                                onJumpToTab(StudioTab.DIALOG)
                                            },
                                    ) {
                                        if (hasAudio) {
                                            Canvas(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                            ) {
                                                val drawBars = bars.ifEmpty {
                                                    List(20) { i -> 0.25f + ((i * 17) % 6) * 0.11f }
                                                }
                                                val step = size.width / drawBars.size.toFloat()
                                                val barW = (step * 0.5f).coerceAtLeast(1.8f)
                                                drawBars.forEachIndexed { idx, amp ->
                                                    val h = (size.height * amp.coerceIn(0.18f, 1f)).coerceAtLeast(2f)
                                                    drawRoundRect(
                                                        color = AudioTrackBorder.copy(alpha = 0.72f),
                                                        topLeft = Offset(idx * step + (step - barW) / 2f, size.height - h),
                                                        size = Size(barW, h),
                                                        cornerRadius = CornerRadius(1.5f, 1.5f),
                                                    )
                                                }
                                            }
                                            val audioLabel = shot.audioName?.substringBeforeLast('.') ?: "Dialog"
                                            Text(
                                                text = audioLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Medium),
                                                color = Color.White.copy(alpha = 0.9f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            }

                            // F. SFX Track (auto-shown when SFX events exist; calm dark pills with subtle accent)
                            if (hasAnySfx) {
                            Spacer(modifier = Modifier.height(TRACK_GAP))
                            Row(
                                modifier = Modifier
                                    .width(timelineWidthDp)
                                    .height(SFX_TRACK_HEIGHT),
                            ) {
                                activeShots.forEach { (globalIdx, shot) ->
                                    val shotDurMs = shot.durationMs.coerceAtLeast(500L)
                                    val clipWidthDp = ((shotDurMs / 1000f) * dpPerSecond).dp
                                    val isSelected = globalIdx == uiState.activeSceneIndex
                                    val hasSfx = shot.sfxEvents.isNotEmpty()

                                    Box(
                                        modifier = Modifier
                                            .width(clipWidthDp)
                                            .fillMaxHeight()
                                            .padding(horizontal = 1.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (hasSfx) YellowTintBg.copy(alpha = 0.32f) else TimelineTrackBg)
                                            .border(
                                                width = 0.5.dp,
                                                color = if (hasSfx) SketchYellow.copy(alpha = 0.35f) else Color.Transparent,
                                                shape = RoundedCornerShape(4.dp),
                                            )
                                            .clickable {
                                                if (!isSelected) onSelectShot(globalIdx)
                                                onJumpToTab(StudioTab.AUDIO)
                                            },
                                    ) {
                                        if (hasSfx) {
                                            shot.sfxEvents.forEach { ev ->
                                                val frac = (ev.timeMs.toFloat() / shotDurMs.toFloat()).coerceIn(0f, 1f)
                                                val maxOffsetDp = (clipWidthDp - 42.dp).coerceAtLeast(0.dp)
                                                val offsetX = (clipWidthDp * frac - 4.dp).coerceIn(2.dp, maxOffsetDp)
                                                Row(
                                                    modifier = Modifier
                                                        .align(Alignment.CenterStart)
                                                        .offset(x = offsetX)
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(StudioSurfaceElevated)
                                                        .border(0.6.dp, SketchYellow.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Bolt,
                                                        contentDescription = null,
                                                        tint = SketchYellow,
                                                        modifier = Modifier.size(8.5.dp),
                                                    )
                                                    Text(
                                                        text = ev.label,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 8.sp,
                                                            fontWeight = FontWeight.Medium,
                                                        ),
                                                        color = TextPrimary,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            }

                            // G. Optional BGM Track (calm green strip when music is active)
                            if (hasBgm) {
                                Spacer(modifier = Modifier.height(TRACK_GAP))
                                val bgmLabel = buildString {
                                    append(uiState.project.bgmName?.takeIf { it.isNotBlank() } ?: uiState.project.bgmPreset.label)
                                    if (uiState.project.bgmAutoDuck) append(" · Duck")
                                }
                                Box(
                                    modifier = Modifier
                                        .width(timelineWidthDp)
                                        .height(BGM_TRACK_HEIGHT)
                                        .padding(horizontal = 1.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MintPlay.copy(alpha = 0.12f))
                                        .border(0.5.dp, MintPlay.copy(alpha = 0.42f), RoundedCornerShape(4.dp))
                                        .clickable { onJumpToTab(StudioTab.AUDIO) },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .padding(horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MusicNote,
                                            contentDescription = null,
                                            tint = MintPlay.copy(alpha = 0.9f),
                                            modifier = Modifier.size(9.5.dp),
                                        )
                                        Text(
                                            text = bgmLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Medium,
                                            ),
                                            color = MintPlay.copy(alpha = 0.92f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            // H. Single slim CapCut-style quick-add row for any empty tracks
                            if (hasMissingQuickTracks) {
                                Spacer(modifier = Modifier.height(TRACK_GAP))
                                Row(
                                    modifier = Modifier
                                        .height(QUICK_ADD_ROW_HEIGHT)
                                        .padding(start = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (!hasAnyCaptions) {
                                        QuickTrackAddPill(
                                            label = "+ Teks",
                                            tint = CaptionTrackIcon,
                                            tag = "track_dialog_chip",
                                            onClick = { onJumpToTab(StudioTab.DIALOG) },
                                        )
                                    }
                                    if (!hasAnyVoice) {
                                        QuickTrackAddPill(
                                            label = "+ Suara",
                                            tint = AudioTrackBorder,
                                            tag = "track_voice_chip",
                                            onClick = { onJumpToTab(StudioTab.DIALOG) },
                                        )
                                    }
                                    if (!hasAnySfx) {
                                        QuickTrackAddPill(
                                            label = "+ SFX",
                                            tint = SketchYellow.copy(alpha = 0.85f),
                                            tag = "track_sfx_chip",
                                            onClick = { onJumpToTab(StudioTab.AUDIO) },
                                        )
                                    }
                                }
                            }
                        }

                        // Docked slim CapCut-style `+` Add Shot square right after the last clip
                        Box(
                            modifier = Modifier
                                .padding(start = 5.dp, top = RULER_HEIGHT + 5.dp)
                                .minimumInteractiveComponentSize()
                                .size(26.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(AddClipSurface)
                                .clickable(onClick = onAddShot)
                                .testTag("timeline_add_shot_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Tambah shot baru",
                                tint = AddClipIcon,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        // Trailing spacer so the very end of the last clip can scroll under the left playhead
                        Spacer(modifier = Modifier.width((viewportWidthDp - PLAYHEAD_START_OFFSET - 32.dp).coerceAtLeast(16.dp)))
                    }

                    // Slim Fixed Left-Anchored Playhead Line + Cap
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val cx = PLAYHEAD_START_OFFSET.toPx()
                        val capR = 3.2.dp.toPx()
                        val lineTop = 3.5.dp.toPx()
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
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }

                    // Compact zoom badge (shown while pinching or zoomed away from 1.0x; tap to reset)
                    val zoomRatio = dpPerSecond / DEFAULT_DP_PER_SECOND
                    if (isPinching || abs(zoomRatio - 1f) > 0.05f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(end = 6.dp)
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 20.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (isPinching) SketchYellow else StudioSurfaceElevated.copy(alpha = 0.92f),
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isPinching) SketchYellow else StudioOutline,
                                    shape = RoundedCornerShape(999.dp),
                                )
                                .clickable(enabled = !isPinching) { dpPerSecond = DEFAULT_DP_PER_SECOND }
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                .testTag("timeline_zoom_badge"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "%.1f×".format(zoomRatio),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = if (isPinching) OnSketchYellow else TextPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            }
        }
    }

    if (showEditSceneSheet) {
        EditSceneBottomSheet(
            uiState = uiState,
            aspectLabel = aspectLabel,
            onCycleAspect = onCycleAspect,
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
private fun TrackRailHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    height: androidx.compose.ui.unit.Dp,
    contentDescription: String,
    onClick: () -> Unit,
    tag: String,
) {
    Box(
        modifier = Modifier
            .width(TRACK_RAIL_WIDTH)
            .height(height)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(13.dp),
        )
    }
}

@Composable
private fun QuickTrackAddPill(
    label: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(4.dp))
            .background(TimelineTrackBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 2.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
private fun TimelineRuler(
    totalDurationMs: Long,
    widthDp: androidx.compose.ui.unit.Dp,
    dpPerSecond: Float,
) {
    val totalSec = (totalDurationMs / 1000f).coerceAtLeast(0.5f)
    val tickColor = TimelineRulerTick
    val labelColor = TimelineRulerText
    val density = LocalDensity.current
    val textSizePx = with(density) { 8.5.dp.toPx() }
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
        val pxPerSec = with(density) { dpPerSecond.dp.toPx() }
        // Choose readable tick/label intervals based on current zoom density
        val minorMs: Int
        val majorEvery: Int
        when {
            dpPerSecond < 52f -> { minorMs = 1000; majorEvery = 2 }
            dpPerSecond < 90f -> { minorMs = 500; majorEvery = 2 }
            dpPerSecond < 175f -> { minorMs = 250; majorEvery = 4 }
            else -> { minorMs = 100; majorEvery = 5 }
        }
        val maxStep = ((totalSec * 1000f) / minorMs).toInt()
        for (i in 0..maxStep) {
            val ms = i * minorMs
            val sec = ms / 1000f
            val x = sec * pxPerSec
            if (x > size.width + 2f) break
            val isMajor = i % majorEvery == 0
            val isWholeSec = ms % 1000 == 0
            val tickTop = when {
                isMajor -> size.height * 0.52f
                isWholeSec || (minorMs == 100 && ms % 500 == 0) -> size.height * 0.64f
                else -> size.height * 0.74f
            }
            drawLine(
                color = tickColor,
                start = Offset(x, tickTop),
                end = Offset(x, size.height),
                strokeWidth = if (isMajor) 1.2.dp.toPx() else 0.8.dp.toPx(),
            )
            if (isMajor) {
                val wholeSec = ms / 1000
                val remMs = ms % 1000
                val label = if (remMs == 0) {
                    "%02d:%02d".format(wholeSec / 60, wholeSec % 60)
                } else {
                    "%02d:%02d.%d".format(wholeSec / 60, wholeSec % 60, remMs / 100)
                }
                val ctx = drawContext.canvas
                ctx.nativeCanvas.drawText(label, x + 2.dp.toPx(), size.height * 0.44f, paint)
            }
        }
    }
}
