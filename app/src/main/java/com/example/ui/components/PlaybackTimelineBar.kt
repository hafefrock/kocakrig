package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioOutlineSubtle
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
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

private const val DEFAULT_DP_PER_SECOND = 104f
private const val MIN_DP_PER_SECOND = 36f
private const val MAX_DP_PER_SECOND = 360f
private val PLAYHEAD_START_OFFSET = 14.dp
private val TRACK_RAIL_WIDTH = 34.dp
private val RULER_HEIGHT = 18.dp
private val SHOT_TRACK_HEIGHT = 36.dp
private val TEXT_TRACK_HEIGHT = 22.dp
private val FX_TRACK_HEIGHT = 20.dp
private val KF_TRACK_HEIGHT = 18.dp
private val VOICE_TRACK_HEIGHT = 24.dp
private val SFX_TRACK_HEIGHT = 21.dp
private val BGM_TRACK_HEIGHT = 20.dp
private val QUICK_ADD_ROW_HEIGHT = 24.dp
private val TRACK_GAP = 2.dp

/**
 * CapCut-style non-overlapping multi-track timeline tuned for phones:
 * - Slim single-line Transport Strip (timecode, Scene selector, Play/Stop, Keyframe ◆ & Auto)
 * - Compact Track Filter pills (Semua · Audio · Teks · FX·KF)
 * - Sticky Ruler + Shot clip strip pinned at the top
 * - Vertically scrollable separated lanes below (Teks, FX, KF Pose/Kamera/Ekspresi, Suara,
 *   auto-packed non-overlapping SFX lanes, and BGM) synced horizontally to one shared scrollState
 */
@Composable
fun PlaybackTimelineBar(
    uiState: StudioUiState,
    aspectLabel: String = "16:9",
    onCycleAspect: () -> Unit = {},
    compactMode: Boolean = false,
    maxTracksHeight: Dp = 152.dp,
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
    onJumpToAudioSubTab: (Int) -> Unit = { onJumpToTab(StudioTab.AUDIO) },
    onSelectVoiceClip: (globalShotIndex: Int, clipId: String, startMs: Long, characterId: String?) -> Unit = { gIdx, _, ms, _ ->
        onScrubInGroup(gIdx, ms)
        onJumpToTab(StudioTab.DIALOG)
    },
    onToggleKeyframe: () -> Unit,
    onToggleAutoKeyframe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeShots = uiState.shotsInActiveGroup
    val hasKfHere = uiState.hasKeyframeAtPlayhead
    var trackFilter by remember { mutableStateOf(TrackFilter.ALL) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var showEditSceneSheet by remember { mutableStateOf(false) }
    var showEditShotSheet by remember { mutableStateOf(false) }

    val hasAnyCaptions = remember(activeShots) { activeShots.any { it.second.caption.isNotBlank() } }
    val hasAnyFx = remember(activeShots) { activeShots.any { shot -> shot.second.activeVfx.any { !it.isHeadVfx } } }
    val hasAnyVoice = remember(activeShots) { activeShots.any { it.second.hasAnyVoiceAudio } }
    val hasAnySfx = remember(activeShots) { activeShots.any { it.second.sfxEvents.isNotEmpty() } }
    val hasBgm = uiState.project.bgmPreset == BgmPreset.CUSTOM && !uiState.project.bgmPath.isNullOrBlank()

    // Separate keyframe lanes so concurrent pose/camera/expression cues never collide
    val activeKfLanes = remember(activeShots) {
        val present = mutableSetOf<KeyframeLaneKind>()
        activeShots.forEach { (_, shot) ->
            shot.cues.forEach { cue -> present.addAll(classifyCueLanes(cue)) }
        }
        KeyframeLaneKind.entries.filter { it in present }
    }
    val hasAnyKeyframes = activeKfLanes.isNotEmpty()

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
    val verticalScrollState = rememberScrollState()

    // Precompute non-overlapping SFX lanes across the active scene group at current zoom level
    val packedSfxLanes = remember(activeShots, dpPerSecond) {
        val raw = mutableListOf<PackedSfxItem>()
        var cursorMs = 0L
        activeShots.forEach { (globalIdx, shot) ->
            val durMs = shot.durationMs.coerceAtLeast(500L)
            shot.sfxEvents.forEach { ev ->
                val absMs = cursorMs + ev.timeMs.coerceIn(0L, durMs)
                val startDp = (absMs / 1000f) * dpPerSecond
                val widthDp = estimateSfxPillWidthDp(ev.label)
                raw.add(
                    PackedSfxItem(
                        globalShotIndex = globalIdx,
                        eventId = ev.id,
                        label = ev.label,
                        startDp = startDp,
                        endDp = startDp + widthDp,
                        timeMs = ev.timeMs,
                    ),
                )
            }
            cursorMs += durMs
        }
        packSfxIntoLanes(raw, gapDp = 3f)
    }

    // Precompute separate color-coded voice lanes per character across the active scene group
    val voiceCharacterLanes = remember(activeShots, dpPerSecond, uiState.voiceWaveformMap, uiState.waveformMap) {
        val raw = mutableListOf<PackedVoiceClipItem>()
        var cursorMs = 0L
        activeShots.forEach { (globalIdx, shot) ->
            val durMs = shot.durationMs.coerceAtLeast(500L)
            shot.effectiveVoiceClips().forEach { clip ->
                val clipStart = clip.startMs.coerceIn(0L, durMs)
                val clipDur = clip.durationMs.coerceAtLeast(350L)
                val absStartMs = cursorMs + clipStart
                val startDp = (absStartMs / 1000f) * dpPerSecond
                val widthDp = ((clipDur / 1000f) * dpPerSecond).coerceAtLeast(28f)
                val owner = shot.characters.firstOrNull { it.id == clip.characterId }
                val ownerName = owner?.name ?: "Semua"
                val ownerColor = owner?.bodyColorHex ?: 0xFF38BDF8L
                val bars = uiState.voiceWaveformMap[clip.id]
                    ?: uiState.waveformMap[shot.id]
                    ?: emptyList()
                raw.add(
                    PackedVoiceClipItem(
                        globalShotIndex = globalIdx,
                        clipId = clip.id,
                        characterId = clip.characterId,
                        characterName = ownerName,
                        characterColorHex = ownerColor,
                        label = clip.name.substringBeforeLast('.').ifBlank { ownerName },
                        startDp = startDp,
                        endDp = startDp + widthDp,
                        startMs = clip.startMs,
                        durationMs = clipDur,
                        waveformBars = bars,
                    ),
                )
            }
            cursorMs += durMs
        }
        packVoiceClipsByCharacter(raw, gapDp = 2f)
    }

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

    // Playback / external seek / shot switch / pinch-zoom -> keep active timestamp anchored under playhead
    LaunchedEffect(currentGroupTimeMs, uiState.activeSceneGroupId, pxPerSec, isPinching, scrollState.maxValue) {
        if (scrollState.isScrollInProgress && !isPinching) return@LaunchedEffect
        val targetPx = ((currentGroupTimeMs / 1000f) * pxPerSec).roundToInt()
            .coerceIn(0, scrollState.maxValue)
        if (abs(scrollState.value - targetPx) > 1) {
            scrollState.scrollTo(targetPx)
        }
    }

    // Filtered lane visibility rules
    val showTextLane = hasAnyCaptions && (trackFilter == TrackFilter.ALL || trackFilter == TrackFilter.TEXT)
    val showFxLane = hasAnyFx && (trackFilter == TrackFilter.ALL || trackFilter == TrackFilter.FX_KF)
    val visibleKfLanes = if (trackFilter == TrackFilter.ALL || trackFilter == TrackFilter.FX_KF) activeKfLanes else emptyList()
    val showVoiceLane = hasAnyVoice && (trackFilter == TrackFilter.ALL || trackFilter == TrackFilter.AUDIO)
    val showSfxLanes = packedSfxLanes.isNotEmpty() && (trackFilter == TrackFilter.ALL || trackFilter == TrackFilter.AUDIO)
    val showBgmLane = hasBgm && (trackFilter == TrackFilter.ALL || trackFilter == TrackFilter.AUDIO)

    val showQuickText = !hasAnyCaptions && (trackFilter == TrackFilter.ALL || trackFilter == TrackFilter.TEXT)
    val showQuickFx = !hasAnyFx && (trackFilter == TrackFilter.ALL || trackFilter == TrackFilter.FX_KF)
    val showQuickVoice = !hasAnyVoice && (trackFilter == TrackFilter.ALL || trackFilter == TrackFilter.AUDIO)
    val showQuickSfx = !hasAnySfx && (trackFilter == TrackFilter.ALL || trackFilter == TrackFilter.AUDIO)
    val hasQuickAddRow = showQuickText || showQuickFx || showQuickVoice || showQuickSfx

    Surface(
        color = StudioSurface,
        modifier = modifier
            .fillMaxWidth()
            .border(width = 0.5.dp, color = StudioOutlineSubtle),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Sleek Single-Line Transport Strip
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioSurface),
            ) {
                val showInlineAspect = maxWidth >= 480.dp
                val showTotalTime = maxWidth >= 420.dp
                val showFilterLabel = maxWidth >= 430.dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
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
                                softWrap = false,
                            )
                            if (showTotalTime) {
                                Text(
                                    text = " / ${formatTimeMs(totalGroupMs)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = TextMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 26.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showEditSceneSheet = true }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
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
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    softWrap = false,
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
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                        if (!compactMode) {
                            Box {
                                val filterActive = trackFilter != TrackFilter.ALL
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = 26.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (filterActive) YellowTintBg else Color.Transparent)
                                        .clickable { showFilterMenu = true }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                        .testTag("timeline_filter_button"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.FilterList,
                                            contentDescription = "Filter track timeline",
                                            tint = if (filterActive) SketchYellow else TextMuted,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        if (showFilterLabel || filterActive) {
                                            Text(
                                                text = trackFilter.label,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 8.5.sp,
                                                    fontWeight = if (filterActive) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                                color = if (filterActive) SketchYellow else TextMuted,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                                DropdownMenu(
                                    expanded = showFilterMenu,
                                    onDismissRequest = { showFilterMenu = false },
                                    containerColor = StudioSurfaceElevated,
                                ) {
                                    TrackFilter.entries.forEach { filter ->
                                        val selected = trackFilter == filter
                                        val hasContent = when (filter) {
                                            TrackFilter.ALL -> false
                                            TrackFilter.AUDIO -> hasAnyVoice || hasAnySfx || hasBgm
                                            TrackFilter.TEXT -> hasAnyCaptions
                                            TrackFilter.FX_KF -> hasAnyFx || hasAnyKeyframes
                                        }
                                        val dotColor = when (filter) {
                                            TrackFilter.AUDIO -> AudioTrackBorder
                                            TrackFilter.TEXT -> CaptionTrackIcon
                                            TrackFilter.FX_KF -> SketchYellow
                                            TrackFilter.ALL -> Color.Transparent
                                        }
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Text(
                                                        text = filter.label,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (selected) SketchYellow else TextPrimary,
                                                    )
                                                    if (hasContent) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(dotColor),
                                                        )
                                                    }
                                                }
                                            },
                                            onClick = {
                                                trackFilter = filter
                                                showFilterMenu = false
                                            },
                                            modifier = Modifier.testTag("timeline_filter_${filter.name.lowercase()}"),
                                        )
                                    }
                                }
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

            // 2. Collapsible CapCut Multi-Track Timeline (Sticky Shot + Filter Bar + Vertical Scroll Lanes)
            AnimatedVisibility(
                visible = !compactMode,
                enter = expandVertically(tween(170)) + fadeIn(tween(140)),
                exit = shrinkVertically(tween(140)) + fadeOut(tween(100)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TimelineBg),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(StudioOutlineSubtle),
                    )

                    // Shared Multi-Track Container with Pinch-to-Zoom & Playhead spanning Sticky Shot + Scrollable Lanes
                    Row(modifier = Modifier.fillMaxWidth()) {
                        // Fixed Left Rail column: Sticky Shot header + vertically synced scrolling lane icons
                        Column(
                            modifier = Modifier
                                .width(TRACK_RAIL_WIDTH)
                                .background(StudioSurface.copy(alpha = 0.78f)),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Spacer(modifier = Modifier.height(RULER_HEIGHT))
                            TrackRailHeader(
                                icon = Icons.Rounded.Videocam,
                                label = null,
                                tint = TextSecondary,
                                height = SHOT_TRACK_HEIGHT,
                                contentDescription = "Edit shot aktif",
                                onClick = { showEditShotSheet = true },
                                tag = "timeline_edit_shot_button",
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(StudioOutlineSubtle),
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = maxTracksHeight)
                                    .verticalScroll(verticalScrollState, enabled = !isPinching)
                                    .padding(top = TRACK_GAP, bottom = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (showTextLane) {
                                    TrackRailHeader(
                                        icon = Icons.Rounded.Subtitles,
                                        label = null,
                                        tint = CaptionTrackIcon,
                                        height = TEXT_TRACK_HEIGHT,
                                        contentDescription = "Edit teks subtitle dialog",
                                        onClick = { onJumpToTab(StudioTab.DIALOG) },
                                        tag = "track_dialog_chip",
                                    )
                                    Spacer(modifier = Modifier.height(TRACK_GAP))
                                }
                                if (showFxLane) {
                                    TrackRailHeader(
                                        icon = Icons.Rounded.AutoAwesome,
                                        label = null,
                                        tint = CaptionTrackBorder,
                                        height = FX_TRACK_HEIGHT,
                                        contentDescription = "Buka tab Efek layar",
                                        onClick = { onJumpToTab(StudioTab.FX) },
                                        tag = "track_fx_chip",
                                    )
                                    Spacer(modifier = Modifier.height(TRACK_GAP))
                                }
                                visibleKfLanes.forEachIndexed { idx, kind ->
                                    val kfTint = when (kind) {
                                        KeyframeLaneKind.POSE -> SketchYellow.copy(alpha = 0.9f)
                                        KeyframeLaneKind.CAMERA -> HandleSky.copy(alpha = 0.9f)
                                        KeyframeLaneKind.EXPR -> ElectricCoral.copy(alpha = 0.9f)
                                    }
                                    val kfTag = if (idx == 0) "track_kf_chip" else "track_kf_${kind.name.lowercase()}_chip"
                                    val targetTab = if (kind == KeyframeLaneKind.CAMERA) StudioTab.CAMERA else StudioTab.ANIM
                                    TrackRailHeader(
                                        icon = Icons.Rounded.Diamond,
                                        label = kind.label.take(3),
                                        tint = kfTint,
                                        height = KF_TRACK_HEIGHT,
                                        contentDescription = "Buka keyframe ${kind.label}",
                                        onClick = { onJumpToTab(targetTab) },
                                        tag = kfTag,
                                    )
                                    Spacer(modifier = Modifier.height(TRACK_GAP))
                                }
                                if (showVoiceLane) {
                                    voiceCharacterLanes.forEachIndexed { laneIdx, vLane ->
                                        val laneColor = Color(vLane.characterColorHex)
                                        val shortName = vLane.characterName.trim().take(2).ifBlank { "S" }
                                        Box(
                                            modifier = Modifier
                                                .width(TRACK_RAIL_WIDTH)
                                                .height(VOICE_TRACK_HEIGHT)
                                                .clip(RoundedCornerShape(4.dp))
                                                .clickable {
                                                    val firstItem = vLane.items.firstOrNull()
                                                    if (firstItem != null) {
                                                        onSelectVoiceClip(
                                                            firstItem.globalShotIndex,
                                                            firstItem.clipId,
                                                            firstItem.startMs,
                                                            firstItem.characterId,
                                                        )
                                                    } else {
                                                        onJumpToTab(StudioTab.DIALOG)
                                                    }
                                                }
                                                .testTag(if (laneIdx == 0) "track_voice_chip" else "track_voice_lane_${laneIdx + 1}"),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(1.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(laneColor)
                                                        .border(0.5.dp, Color.Black.copy(alpha = 0.45f), CircleShape),
                                                )
                                                Text(
                                                    text = shortName,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 7.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        lineHeight = 8.sp,
                                                    ),
                                                    color = laneColor,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(TRACK_GAP))
                                    }
                                }
                                if (showSfxLanes) {
                                    packedSfxLanes.forEachIndexed { laneIdx, _ ->
                                        TrackRailHeader(
                                            icon = Icons.Rounded.Bolt,
                                            label = if (packedSfxLanes.size > 1) "${laneIdx + 1}" else null,
                                            tint = SketchYellow.copy(alpha = 0.85f),
                                            height = SFX_TRACK_HEIGHT,
                                            contentDescription = "Buka tab Audio untuk SFX baris ${laneIdx + 1}",
                                            onClick = { onJumpToAudioSubTab(0) },
                                            tag = if (laneIdx == 0) "track_sfx_chip" else "track_sfx_lane_${laneIdx + 1}",
                                        )
                                        Spacer(modifier = Modifier.height(TRACK_GAP))
                                    }
                                }
                                if (showBgmLane) {
                                    TrackRailHeader(
                                        icon = Icons.Rounded.MusicNote,
                                        label = null,
                                        tint = MintPlay.copy(alpha = 0.85f),
                                        height = BGM_TRACK_HEIGHT,
                                        contentDescription = "Buka tab Audio untuk musik latar",
                                        onClick = { onJumpToAudioSubTab(1) },
                                        tag = "track_bgm_chip",
                                    )
                                    Spacer(modifier = Modifier.height(TRACK_GAP))
                                }
                                if (hasQuickAddRow) {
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
                        }

                        // Right Timeline Lane Area with shared pinch-zoom gesture & continuous playhead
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
                            val trailingSpacerDp = (viewportWidthDp - PLAYHEAD_START_OFFSET - 32.dp).coerceAtLeast(16.dp)

                            Column(modifier = Modifier.fillMaxWidth()) {
                                // A. STICKY Ruler + Shot Strip (never scrolls vertically!)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(scrollState, enabled = !isPinching),
                                ) {
                                    Spacer(modifier = Modifier.width(PLAYHEAD_START_OFFSET))

                                    Column(modifier = Modifier.width(timelineWidthDp)) {
                                        TimelineRuler(
                                            totalDurationMs = totalGroupMs,
                                            widthDp = timelineWidthDp,
                                            dpPerSecond = dpPerSecond,
                                        )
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
                                                    else -> StudioSurfaceElevated
                                                }
                                                val shotHasFx = shot.activeVfx.any { !it.isHeadVfx }
                                                val shotHasSticker = shot.stickers.isNotEmpty()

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
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .background(if (isSelected) ScrimMedium else ScrimDark),
                                                    )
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
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                        ) {
                                                            Text(
                                                                text = "%.1fs".format(shotDurMs / 1000f),
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                                                color = if (isSelected) SketchYellow else Color.White.copy(alpha = 0.85f),
                                                                maxLines = 1,
                                                            )
                                                            if (shotHasFx || shotHasSticker) {
                                                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                    if (shotHasFx) {
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .size(4.5.dp)
                                                                                .clip(CircleShape)
                                                                                .background(CaptionTrackBorder),
                                                                        )
                                                                    }
                                                                    if (shotHasSticker) {
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .size(4.5.dp)
                                                                                .clip(CircleShape)
                                                                                .background(HandleSky),
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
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
                                    }

                                    // Slim docked `+` Add Shot square right after the last clip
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

                                    Spacer(modifier = Modifier.width(trailingSpacerDp))
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(0.5.dp)
                                        .background(StudioOutlineSubtle),
                                )

                                // B. VERTICALLY SCROLLABLE Separated Multi-Track Lanes (synced horizontally!)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = maxTracksHeight)
                                        .verticalScroll(verticalScrollState, enabled = !isPinching)
                                        .padding(top = TRACK_GAP, bottom = 4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(scrollState, enabled = !isPinching),
                                    ) {
                                        Spacer(modifier = Modifier.width(PLAYHEAD_START_OFFSET))

                                        Column(modifier = Modifier.width(timelineWidthDp)) {
                                            // 1. Teks / Subtitle Lane
                                            if (showTextLane) {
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
                                                Spacer(modifier = Modifier.height(TRACK_GAP))
                                            }

                                            // 2. FX / Screen Effects Lane
                                            if (showFxLane) {
                                                Row(
                                                    modifier = Modifier
                                                        .width(timelineWidthDp)
                                                        .height(FX_TRACK_HEIGHT),
                                                ) {
                                                    activeShots.forEach { (globalIdx, shot) ->
                                                        val shotDurMs = shot.durationMs.coerceAtLeast(500L)
                                                        val clipWidthDp = ((shotDurMs / 1000f) * dpPerSecond).dp
                                                        val screenFx = shot.activeVfx.filterNot { it.isHeadVfx }
                                                        val isSelected = globalIdx == uiState.activeSceneIndex
                                                        Box(
                                                            modifier = Modifier
                                                                .width(clipWidthDp)
                                                                .fillMaxHeight()
                                                                .padding(horizontal = 1.dp)
                                                                .clip(RoundedCornerShape(4.dp))
                                                                .background(
                                                                    if (screenFx.isNotEmpty()) CaptionTrackBorder.copy(alpha = 0.16f) else TimelineTrackBg,
                                                                )
                                                                .border(
                                                                    width = 0.5.dp,
                                                                    color = if (screenFx.isNotEmpty()) CaptionTrackBorder.copy(alpha = 0.5f) else Color.Transparent,
                                                                    shape = RoundedCornerShape(4.dp),
                                                                )
                                                                .clickable {
                                                                    if (!isSelected) onSelectShot(globalIdx)
                                                                    onJumpToTab(StudioTab.FX)
                                                                },
                                                        ) {
                                                            if (screenFx.isNotEmpty()) {
                                                                Text(
                                                                    text = screenFx.joinToString(" · ") { it.label },
                                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                                                    color = CaptionTrackIcon,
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
                                                Spacer(modifier = Modifier.height(TRACK_GAP))
                                            }

                                            // 3. Dedicated Keyframe Lanes (Pose | Kamera | Ekspresi — zero diamond stacking!)
                                            visibleKfLanes.forEach { laneKind ->
                                                val laneColor = when (laneKind) {
                                                    KeyframeLaneKind.POSE -> SketchYellow.copy(alpha = 0.9f)
                                                    KeyframeLaneKind.CAMERA -> HandleSky.copy(alpha = 0.9f)
                                                    KeyframeLaneKind.EXPR -> ElectricCoral.copy(alpha = 0.9f)
                                                }
                                                val targetTab = if (laneKind == KeyframeLaneKind.CAMERA) StudioTab.CAMERA else StudioTab.ANIM
                                                Row(
                                                    modifier = Modifier
                                                        .width(timelineWidthDp)
                                                        .height(KF_TRACK_HEIGHT),
                                                ) {
                                                    activeShots.forEach { (globalIdx, shot) ->
                                                        val shotDurMs = shot.durationMs.coerceAtLeast(500L)
                                                        val clipWidthDp = ((shotDurMs / 1000f) * dpPerSecond).dp
                                                        val isSelected = globalIdx == uiState.activeSceneIndex
                                                        val laneCues = shot.cues.filter { laneKind in classifyCueLanes(it) }
                                                        Box(
                                                            modifier = Modifier
                                                                .width(clipWidthDp)
                                                                .fillMaxHeight()
                                                                .padding(horizontal = 1.dp)
                                                                .clip(RoundedCornerShape(4.dp))
                                                                .background(TimelineTrackBg)
                                                                .clickable {
                                                                    if (!isSelected) onSelectShot(globalIdx)
                                                                    onJumpToTab(targetTab)
                                                                },
                                                        ) {
                                                            if (laneCues.isNotEmpty()) {
                                                                Canvas(modifier = Modifier.fillMaxSize()) {
                                                                    val r = 3.5.dp.toPx()
                                                                    val cy = size.height / 2f
                                                                    laneCues.forEach { cue ->
                                                                        val cx = (cue.timeMs.toFloat() / shotDurMs.toFloat()).coerceIn(0f, 1f) * size.width
                                                                        val isAtHead = isSelected && abs(cue.timeMs - uiState.playheadMs) <= 160L
                                                                        val diamond = Path().apply {
                                                                            moveTo(cx, cy - r)
                                                                            lineTo(cx + r, cy)
                                                                            lineTo(cx, cy + r)
                                                                            lineTo(cx - r, cy)
                                                                            close()
                                                                        }
                                                                        drawPath(diamond, color = if (isAtHead) PlayheadWhite else laneColor)
                                                                        drawPath(diamond, color = TimelineBg, style = Stroke(width = 0.8.dp.toPx()))
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(TRACK_GAP))
                                            }

                                            // 4. Separate Per-Character Voice Dialog Lanes (Tokoh A, Tokoh B, ...)
                                            if (showVoiceLane) {
                                                voiceCharacterLanes.forEach { vLane ->
                                                    val laneColor = Color(vLane.characterColorHex)
                                                    Box(
                                                        modifier = Modifier
                                                            .width(timelineWidthDp)
                                                            .height(VOICE_TRACK_HEIGHT)
                                                            .padding(horizontal = 1.dp)
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(TimelineTrackBg)
                                                            .clickable { onJumpToTab(StudioTab.DIALOG) },
                                                    ) {
                                                        vLane.items.forEach { item ->
                                                            val pillWidthDp = (item.endDp - item.startDp).coerceAtLeast(24f).dp
                                                            val maxOffset = (timelineWidthDp.value - pillWidthDp.value).coerceAtLeast(1f)
                                                            val clampedOffset = item.startDp.coerceIn(1f, maxOffset).dp
                                                            val isSelectedClip = uiState.selectedVoiceClipId == item.clipId
                                                            Box(
                                                                modifier = Modifier
                                                                    .align(Alignment.CenterStart)
                                                                    .offset(x = clampedOffset)
                                                                    .width(pillWidthDp)
                                                                    .fillMaxHeight()
                                                                    .clip(RoundedCornerShape(4.dp))
                                                                    .background(
                                                                        if (isSelectedClip) laneColor.copy(alpha = 0.28f)
                                                                        else laneColor.copy(alpha = 0.16f),
                                                                    )
                                                                    .border(
                                                                        width = if (isSelectedClip) 1.dp else 0.55.dp,
                                                                        color = laneColor.copy(alpha = if (isSelectedClip) 0.95f else 0.62f),
                                                                        shape = RoundedCornerShape(4.dp),
                                                                    )
                                                                    .clickable {
                                                                        onSelectVoiceClip(
                                                                            item.globalShotIndex,
                                                                            item.clipId,
                                                                            item.startMs,
                                                                            item.characterId,
                                                                        )
                                                                    }
                                                                    .testTag("timeline_voice_clip_${item.clipId}"),
                                                            ) {
                                                                Canvas(
                                                                    modifier = Modifier
                                                                        .fillMaxSize()
                                                                        .padding(horizontal = 3.dp, vertical = 2.dp),
                                                                ) {
                                                                    val drawBars = item.waveformBars.ifEmpty {
                                                                        List(16) { i -> 0.25f + ((i * 17) % 6) * 0.11f }
                                                                    }
                                                                    val step = size.width / drawBars.size.toFloat()
                                                                    val barW = (step * 0.5f).coerceAtLeast(1.5f)
                                                                    drawBars.forEachIndexed { idx, amp ->
                                                                        val h = (size.height * amp.coerceIn(0.18f, 1f)).coerceAtLeast(2f)
                                                                        drawRoundRect(
                                                                            color = laneColor.copy(alpha = 0.6f),
                                                                            topLeft = Offset(idx * step + (step - barW) / 2f, size.height - h),
                                                                            size = Size(barW, h),
                                                                            cornerRadius = CornerRadius(1.2f, 1.2f),
                                                                        )
                                                                    }
                                                                }
                                                                Row(
                                                                    modifier = Modifier
                                                                        .align(Alignment.TopStart)
                                                                        .padding(horizontal = 3.dp, vertical = 1.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                                ) {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .size(4.5.dp)
                                                                            .clip(CircleShape)
                                                                            .background(laneColor),
                                                                    )
                                                                    Text(
                                                                        text = "${item.characterName} · ${item.label}",
                                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                                            fontSize = 7.5.sp,
                                                                            fontWeight = FontWeight.SemiBold,
                                                                        ),
                                                                        color = Color.White.copy(alpha = 0.94f),
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(TRACK_GAP))
                                                }
                                            }

                                            // 5. Auto-Stacked Anti-Overlap SFX Lanes!
                                            if (showSfxLanes) {
                                                packedSfxLanes.forEach { laneItems ->
                                                    Box(
                                                        modifier = Modifier
                                                            .width(timelineWidthDp)
                                                            .height(SFX_TRACK_HEIGHT)
                                                            .padding(horizontal = 1.dp)
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(TimelineTrackBg)
                                                            .clickable { onJumpToAudioSubTab(0) },
                                                    ) {
                                                        laneItems.forEach { item ->
                                                            val pillWidthDp = (item.endDp - item.startDp).dp
                                                            val clampedOffset = item.startDp
                                                                .coerceIn(1f, (timelineWidthDp.value - (item.endDp - item.startDp)).coerceAtLeast(1f))
                                                                .dp
                                                            Row(
                                                                modifier = Modifier
                                                                    .align(Alignment.CenterStart)
                                                                    .offset(x = clampedOffset)
                                                                    .width(pillWidthDp)
                                                                    .height(17.dp)
                                                                    .clip(RoundedCornerShape(4.dp))
                                                                    .background(StudioSurfaceElevated)
                                                                    .border(
                                                                        width = 0.6.dp,
                                                                        color = SketchYellow.copy(alpha = 0.6f),
                                                                        shape = RoundedCornerShape(4.dp),
                                                                    )
                                                                    .clickable {
                                                                        onSelectShot(item.globalShotIndex)
                                                                        onSeek(item.timeMs)
                                                                        onJumpToAudioSubTab(0)
                                                                    }
                                                                    .padding(horizontal = 4.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.Bolt,
                                                                    contentDescription = null,
                                                                    tint = SketchYellow,
                                                                    modifier = Modifier.size(9.dp),
                                                                )
                                                                Text(
                                                                    text = item.label,
                                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                                        fontSize = 8.sp,
                                                                        fontWeight = FontWeight.Medium,
                                                                    ),
                                                                    color = TextPrimary,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(TRACK_GAP))
                                                }
                                            }

                                            // 6. BGM Continuous Track
                                            if (showBgmLane) {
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
                                                        .background(MintPlay.copy(alpha = 0.14f))
                                                        .border(0.5.dp, MintPlay.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                                                        .clickable { onJumpToAudioSubTab(1) },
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
                                                            modifier = Modifier.size(10.dp),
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
                                                Spacer(modifier = Modifier.height(TRACK_GAP))
                                            }

                                            // 7. Quick-add row for any missing tracks in current filter
                                            if (hasQuickAddRow) {
                                                Row(
                                                    modifier = Modifier
                                                        .height(QUICK_ADD_ROW_HEIGHT)
                                                        .padding(start = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    if (showQuickText) {
                                                        QuickTrackAddPill(
                                                            label = "+ Teks",
                                                            tint = CaptionTrackIcon,
                                                            tag = "track_dialog_chip",
                                                            onClick = { onJumpToTab(StudioTab.DIALOG) },
                                                        )
                                                    }
                                                    if (showQuickFx) {
                                                        QuickTrackAddPill(
                                                            label = "+ FX",
                                                            tint = CaptionTrackBorder,
                                                            tag = "track_fx_chip",
                                                            onClick = { onJumpToTab(StudioTab.FX) },
                                                        )
                                                    }
                                                    if (showQuickVoice) {
                                                        QuickTrackAddPill(
                                                            label = "+ Suara",
                                                            tint = AudioTrackBorder,
                                                            tag = "track_voice_chip",
                                                            onClick = { onJumpToTab(StudioTab.DIALOG) },
                                                        )
                                                    }
                                                    if (showQuickSfx) {
                                                        QuickTrackAddPill(
                                                            label = "+ SFX",
                                                            tint = SketchYellow.copy(alpha = 0.85f),
                                                            tag = "track_sfx_chip",
                                                            onClick = { onJumpToAudioSubTab(0) },
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(trailingSpacerDp + 31.dp))
                                    }
                                }
                            }

                            // Continuous Fixed Left-Anchored Playhead spanning sticky Shot + scrollable lanes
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

                            // Compact zoom badge (tap to reset to 1.0x)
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
                                            width = 0.75.dp,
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
                                            fontSize = 9.sp,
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
    icon: ImageVector,
    label: String?,
    tint: Color,
    height: Dp,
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
        if (label != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(9.5.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 7.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = tint,
                    maxLines = 1,
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(13.dp),
            )
        }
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
    widthDp: Dp,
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
