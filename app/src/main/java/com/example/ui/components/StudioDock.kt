package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.StudioTab
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.YellowTintBg

/**
 * CapCut / Alight Motion-inspired bottom toolbar + collapsible low-scroll tool drawer.
 * On portrait phones, the drawer stays collapsed by default so the stage owns ~72% of the screen.
 * Tapping any tool icon opens a crisp, compact drawer above the toolstrip; tapping it again or tapping empty stage area closes it.
 */
@Composable
fun StudioDock(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
    onPickGalleryBg: () -> Unit,
    onUploadAudio: () -> Unit,
    onToggleRecord: () -> Unit,
    onImportBgm: () -> Unit,
    onImportSfx: () -> Unit,
    onPickCustomSticker: () -> Unit = {},
    onPickCustomProp: () -> Unit = {},
    alwaysExpanded: Boolean = false,
    maxDrawerHeight: Dp = 256.dp,
    modifier: Modifier = Modifier,
) {
    val drawerVisible = alwaysExpanded || uiState.isToolDrawerOpen

    Surface(
        color = StudioSurface,
        modifier = modifier
            .fillMaxWidth()
            .then(if (!alwaysExpanded) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Wide/tablet mode keeps tool strip along the top edge for easy ergonomics
            if (alwaysExpanded) {
                ToolStripRow(
                    activeTab = uiState.activeTab,
                    isDrawerOpen = true,
                    onTapTab = viewModel::setTab,
                )
            }

            // Collapsible compact tool drawer
            AnimatedVisibility(
                visible = drawerVisible,
                enter = expandVertically(tween(170)) + fadeIn(tween(140)),
                exit = shrinkVertically(tween(140)) + fadeOut(tween(100)),
            ) {
                val scrollState = rememberScrollState()
                LaunchedEffect(uiState.activeTab, uiState.isEditingCharacter) {
                    scrollState.scrollTo(0)
                }
                val parentTab: StudioTab? = when (uiState.activeTab) {
                    StudioTab.ACCESSORIES -> StudioTab.CHAR
                    StudioTab.STICKER -> StudioTab.PROPS
                    else -> null
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioSurfaceElevated.copy(alpha = 0.34f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(StudioOutline.copy(alpha = 0.45f)),
                    )
                    if (!alwaysExpanded) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.closeToolDrawer() }
                                .padding(top = 5.dp, bottom = 2.dp)
                                .testTag("drawer_collapse_handle"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(28.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(StudioOutline.copy(alpha = 0.85f)),
                            )
                        }
                    }
                    if (parentTab != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StudioSurface.copy(alpha = 0.7f))
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable { viewModel.setTab(parentTab) }
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                    .testTag("drawer_back_parent_tab"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Kembali ke ${parentTab.label}",
                                    tint = SketchYellow,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = parentTab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SketchYellow,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (!alwaysExpanded) Modifier.heightIn(max = maxDrawerHeight) else Modifier)
                            .verticalScroll(scrollState)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        AnimatedContent(
                            targetState = uiState.activeTab,
                            transitionSpec = {
                                fadeIn(tween(120)) togetherWith fadeOut(tween(90))
                            },
                            label = "dock_tab_content",
                        ) { tab ->
                            when (tab) {
                                StudioTab.ANIM -> AnimTabContent(uiState, viewModel)
                                StudioTab.CHAR -> CharacterTabContent(uiState, viewModel)
                                StudioTab.ACCESSORIES -> AccessoriesTabContent(uiState, viewModel)
                                StudioTab.PROPS -> PropsTabContent(uiState, viewModel, onPickCustomProp)
                                StudioTab.BG -> BgTabContent(uiState, viewModel, onPickGalleryBg)
                                StudioTab.CAMERA -> CameraTabContent(uiState, viewModel)
                                StudioTab.FX -> FxTabContent(uiState, viewModel)
                                StudioTab.STICKER -> StickerTabContent(uiState, viewModel, onPickCustomSticker)
                                StudioTab.DIALOG -> DialogTabContent(uiState, viewModel, onUploadAudio, onToggleRecord)
                                StudioTab.AUDIO -> AudioTabContent(uiState, viewModel, onImportBgm, onImportSfx)
                            }
                        }
                    }
                }
            }

            // Portrait phone mode anchors the sleek CapCut toolstrip right at the bottom thumb zone
            if (!alwaysExpanded) {
                ToolStripRow(
                    activeTab = uiState.activeTab,
                    isDrawerOpen = uiState.isToolDrawerOpen,
                    onTapTab = viewModel::toggleTab,
                )
            }
        }
    }
}

private val PRIMARY_DOCK_TABS = listOf(
    StudioTab.ANIM,
    StudioTab.CHAR,
    StudioTab.PROPS,
    StudioTab.BG,
    StudioTab.CAMERA,
    StudioTab.FX,
    StudioTab.DIALOG,
)

@Composable
private fun ToolStripRow(
    activeTab: StudioTab,
    isDrawerOpen: Boolean,
    onTapTab: (StudioTab) -> Unit,
) {
    val effectiveTab = when (activeTab) {
        StudioTab.ACCESSORIES -> StudioTab.CHAR
        StudioTab.STICKER -> StudioTab.PROPS
        StudioTab.AUDIO -> StudioTab.DIALOG
        else -> activeTab
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioSurface)
            .border(width = 1.dp, color = StudioOutline.copy(alpha = 0.45f))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PRIMARY_DOCK_TABS.forEach { tab ->
            val selected = isDrawerOpen && tab == effectiveTab
            val icon: ImageVector = when (tab) {
                StudioTab.ANIM -> Icons.Rounded.PlayCircle
                StudioTab.CHAR -> Icons.Rounded.Person
                StudioTab.ACCESSORIES -> Icons.Rounded.Checkroom
                StudioTab.PROPS -> Icons.Rounded.Chair
                StudioTab.BG -> Icons.Rounded.Wallpaper
                StudioTab.CAMERA -> Icons.Rounded.Videocam
                StudioTab.FX -> Icons.Rounded.AutoAwesome
                StudioTab.STICKER -> Icons.Rounded.EmojiEmotions
                StudioTab.DIALOG -> Icons.Rounded.RecordVoiceOver
                StudioTab.AUDIO -> Icons.Rounded.MusicNote
            }
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable { onTapTab(tab) }
                    .padding(horizontal = 5.dp)
                    .testTag("tab_${tab.name.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = if (selected) SketchYellow else TextSecondary.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) SketchYellow else TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) SketchYellow else Color.Transparent),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondary,
        maxLines = 1,
        modifier = Modifier.padding(top = 2.dp),
    )
}

@Composable
internal fun SubToggleBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            options.forEachIndexed { idx, label ->
                val active = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { onSelect(idx) },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) SketchYellow else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(2.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) SketchYellow else Color.Transparent),
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(StudioOutline.copy(alpha = 0.5f)),
        )
    }
}

/**
 * Slim CapCut / Alight Motion pill chip:
 * Calm tinted fill with hairline accent ring when selected, keeping a full 48dp touch target.
 */
@Composable
internal fun StudioChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = SketchYellow,
    onAccent: Color = OnSketchYellow,
    tag: String? = null,
) {
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(onClick = onClick)
            .let { if (tag != null) it.testTag(tag) else it },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = if (selected) accent.copy(alpha = 0.16f) else StudioSurfaceElevated.copy(alpha = 0.65f),
            shape = RoundedCornerShape(7.dp),
            border = if (selected) BorderStroke(0.75.dp, accent.copy(alpha = 0.7f)) else null,
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) accent else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun CompactSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(58.dp),
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = valueLabel,
            style = MaterialTheme.typography.labelSmall,
            color = SketchYellow,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(42.dp),
        )
    }
}
