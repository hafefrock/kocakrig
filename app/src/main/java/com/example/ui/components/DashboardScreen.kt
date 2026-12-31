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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.isBuiltin
import com.example.R
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.example.model.AspectMode
import com.example.model.CustomCharacterTemplate
import com.example.model.ProjectData
import com.example.rig.CharacterCanvasRenderer
import com.example.ui.StudioUiState
import com.example.ui.formatTimeMs
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.HandleSky
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.ScrimHeavy
import com.example.ui.theme.ScrimOverlay
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.SketchYellowDark
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioOutlineSubtle
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.YellowTintBg
import java.io.File

@Composable
fun DashboardScreen(
    uiState: StudioUiState,
    onOpenProject: (ProjectData) -> Unit,
    onCreateProject: (String, AspectMode) -> Unit,
    onDuplicateProject: (ProjectData) -> Unit,
    onDeleteProject: (String) -> Unit,
    onExportBackup: (ProjectData) -> Unit = {},
    onImportBackup: () -> Unit = {},
    onSaveCustomCharacter: (CustomCharacterTemplate) -> Unit = {},
    onDuplicateCustomCharacter: (CustomCharacterTemplate) -> Unit = {},
    onDeleteCustomCharacter: (String) -> Unit = {},
    onPickGalleryBg: () -> Unit,
    onDeleteSavedBg: (String) -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeDashTab by remember { mutableIntStateOf(0) } // 0 = Proyek, 1 = Karakter
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var showCustomCharDialog by remember { mutableStateOf(false) }
    var editingCustomChar by remember { mutableStateOf<CustomCharacterTemplate?>(null) }
    var pendingDeleteProject by remember { mutableStateOf<ProjectData?>(null) }
    var pendingDeleteCustomChar by remember { mutableStateOf<CustomCharacterTemplate?>(null) }
    var pendingDeleteBgPath by remember { mutableStateOf<String?>(null) }

    val sortedProjects = remember(uiState.projects) {
        uiState.projects.sortedByDescending { it.updatedAt }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(StudioSurface, StudioBg, StudioBg),
                ),
            ),
    ) {
        val columns = when {
            maxWidth >= 960.dp -> 4
            maxWidth >= 640.dp -> 3
            else -> 2
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1040.dp),
            ) {
                DashboardHeader(
                    onOpenGuide = onOpenGuide,
                )

                // Dashboard Hub Switcher: Proyek | Karakter Kustom
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SubToggleBar(
                        options = listOf(
                            "Proyek (${sortedProjects.size})",
                            "Karakter (${uiState.customCharacters.size})",
                        ),
                        selectedIndex = activeDashTab,
                        onSelect = { activeDashTab = it },
                    )
                }

                if (activeDashTab == 0) {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        // Hero Create New Project Card
                        item(key = "hero_new_project") {
                            NewProjectHeroCard(
                                onClick = { showNewProjectDialog = true },
                            )
                        }

                        // Projects Section Header + Import .kocak Backup button
                        item(key = "projects_header") {
                            SectionHeaderRow(
                                title = "Proyek Saya",
                                badgeText = "${sortedProjects.size}",
                                trailing = {
                                    Surface(
                                        color = StudioSurfaceElevated,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, HandleSky.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(onClick = onImportBackup)
                                            .testTag("dashboard_import_backup_button"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.FileUpload,
                                                contentDescription = "Impor backup proyek",
                                                tint = HandleSky,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = "Impor .kocak",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = HandleSky,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                },
                            )
                        }

                        // Projects Grid (with real mini-stage thumbnails)
                        if (sortedProjects.isEmpty()) {
                            item(key = "projects_empty") {
                                EmptyProjectsCard(onCreateClick = { showNewProjectDialog = true })
                            }
                        } else {
                            val rows = sortedProjects.chunked(columns)
                            items(count = rows.size, key = { "row_${rows[it].first().id}" }) { rowIdx ->
                                val rowItems = rows[rowIdx]
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    rowItems.forEach { proj ->
                                        DashboardProjectCard(
                                            project = proj,
                                            isRecent = proj.id == uiState.project.id,
                                            onOpen = { onOpenProject(proj) },
                                            onBackup = { onExportBackup(proj) },
                                            onDuplicate = { onDuplicateProject(proj) },
                                            onDelete = { pendingDeleteProject = proj },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(columns - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        // Saved Backgrounds Library Section
                        item(key = "backgrounds_section") {
                            SavedBackgroundsSection(
                                savedPaths = uiState.savedBackgrounds,
                                onAddBg = onPickGalleryBg,
                                onSelectBgToManage = { pendingDeleteBgPath = it },
                            )
                        }
                    }
                } else {
                    // Dedicated Karakter Kustom Library Tab
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item(key = "hero_new_custom_char") {
                            NewCustomCharacterHeroCard(
                                onClick = {
                                    editingCustomChar = null
                                    showCustomCharDialog = true
                                },
                            )
                        }

                        item(key = "custom_char_header") {
                            SectionHeaderRow(
                                title = "Karakter Kustom Tersimpan",
                                badgeText = "${uiState.customCharacters.size}",
                            )
                        }

                        if (uiState.customCharacters.isEmpty()) {
                            item(key = "custom_char_empty") {
                                Surface(
                                    color = StudioSurfaceElevated,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, StudioOutlineSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            editingCustomChar = null
                                            showCustomCharDialog = true
                                        },
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 28.dp, horizontal = 20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = TextMuted,
                                            modifier = Modifier.size(36.dp),
                                        )
                                        Text(
                                            text = "Belum ada karakter kustom",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary,
                                        )
                                        Text(
                                            text = "Rakit tokoh unikmu di sini agar langsung siap dipakai ulang di semua proyek.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                        )
                                    }
                                }
                            }
                        } else {
                            val rows = uiState.customCharacters.chunked(columns)
                            items(count = rows.size, key = { "cc_row_${rows[it].first().id}" }) { rowIdx ->
                                val rowItems = rows[rowIdx]
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    rowItems.forEach { tpl ->
                                        CustomCharacterCard(
                                            template = tpl,
                                            onEdit = {
                                                editingCustomChar = tpl
                                                showCustomCharDialog = true
                                            },
                                            onDuplicate = { onDuplicateCustomCharacter(tpl) },
                                            onDelete = { pendingDeleteCustomChar = tpl },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(columns - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewProjectDialog) {
        NewProjectDialog(
            suggestedName = "Episode ${uiState.projects.size + 1}",
            onConfirm = { name, aspect ->
                showNewProjectDialog = false
                onCreateProject(name, aspect)
            },
            onDismiss = { showNewProjectDialog = false },
        )
    }

    if (showCustomCharDialog) {
        CustomCharacterEditorDialog(
            initial = editingCustomChar,
            onSave = { tpl ->
                onSaveCustomCharacter(tpl)
                showCustomCharDialog = false
                editingCustomChar = null
            },
            onDismiss = {
                showCustomCharDialog = false
                editingCustomChar = null
            },
        )
    }

    pendingDeleteCustomChar?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCustomChar = null },
            containerColor = StudioSurfaceElevated,
            title = {
                Text("Hapus \"${target.name}\"?", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            },
            text = {
                Text(
                    "Karakter ini akan dihapus dari koleksi Dashboard.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCustomCharacter(target.id)
                        pendingDeleteCustomChar = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral, contentColor = Color.White),
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCustomChar = null }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }

    pendingDeleteProject?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProject = null },
            containerColor = StudioSurfaceElevated,
            title = {
                Text("Hapus \"${target.name}\"?", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            },
            text = {
                Text(
                    "Semua scene, shot, dan keyframe di proyek ini akan dihapus permanen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProject(target.id)
                        pendingDeleteProject = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral, contentColor = Color.White),
                    modifier = Modifier.testTag("dashboard_delete_project_confirm"),
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProject = null }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }

    pendingDeleteBgPath?.let { bgPath ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBgPath = null },
            containerColor = StudioSurfaceElevated,
            title = { Text("Kelola latar tersimpan", color = TextPrimary, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AsyncImage(
                        model = File(bgPath),
                        contentDescription = "Pratinjau latar tersimpan",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, StudioOutline, RoundedCornerShape(12.dp)),
                    )
                    Text(
                        "Foto ini siap dipakai di semua proyek. Hapus jika sudah tidak dibutuhkan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSavedBg(bgPath)
                        pendingDeleteBgPath = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral, contentColor = Color.White),
                    modifier = Modifier.testTag("dashboard_delete_bg_confirm"),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBgPath = null }) {
                    Text("Tutup", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun DashboardHeader(
    onOpenGuide: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SketchYellow),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Animation,
                    contentDescription = null,
                    tint = OnSketchYellow,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = TextPrimary,
                )
                Text(
                    text = "Studio Animasi Kartun 2D",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        IconButton(
            onClick = onOpenGuide,
            modifier = Modifier.testTag("dashboard_guide_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.HelpOutline,
                contentDescription = "Panduan cara edit",
                tint = TextSecondary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun NewProjectHeroCard(
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SketchYellow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("dashboard_new_project_card"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawCircle(
                        color = SketchYellowDark.copy(alpha = 0.35f),
                        radius = size.height * 1.15f,
                        center = Offset(size.width * 0.92f, size.height * 0.15f),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.18f),
                        radius = size.height * 0.52f,
                        center = Offset(size.width * 0.80f, size.height * 0.95f),
                    )
                }
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Proyek Baru",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = OnSketchYellow,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pilih judul & rasio video (9:16, 16:9, atau 1:1)",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSketchYellow.copy(alpha = 0.8f),
                        maxLines = 2,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(OnSketchYellow),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.cd_new_project),
                        tint = SketchYellow,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    badgeText: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
            )
            Surface(
                color = StudioSurfaceHighest,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun DashboardProjectCard(
    project: ProjectData,
    isRecent: Boolean,
    onOpen: () -> Unit,
    onBackup: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalDur = project.scenes.sumOf { it.durationMs }
    val groupCount = project.scenes.map { it.sceneGroupId }.distinct().size

    Surface(
        color = StudioSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (isRecent) 1.5.dp else 1.dp,
            color = if (isRecent) SketchYellow.copy(alpha = 0.85f) else StudioOutline,
        ),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .testTag("dashboard_project_card_${project.id}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Live mini-stage thumbnail
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.15f)
                    .background(StudioSurfaceHighest),
            ) {
                ProjectThumbnail(
                    project = project,
                    modifier = Modifier.fillMaxSize(),
                )
                // Top-left aspect badge
                Surface(
                    color = ScrimHeavy,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = project.aspectMode.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                // Bottom-right duration badge
                Surface(
                    color = ScrimHeavy,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp),
                ) {
                    Text(
                        text = formatTimeMs(totalDur),
                        style = MaterialTheme.typography.labelSmall,
                        color = SketchYellow,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            // Title & meta
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, top = 8.dp),
            ) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$groupCount scene · ${project.scenes.size} shot · ${formatRelativeTime(project.updatedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Action icons (full 48.dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBackup,
                    modifier = Modifier.testTag("dashboard_backup_${project.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Simpan backup .kocak",
                        tint = HandleSky,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = onDuplicate,
                    modifier = Modifier.testTag("dashboard_duplicate_${project.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.cd_duplicate_project),
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("dashboard_delete_${project.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Hapus proyek",
                        tint = ElectricCoral,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NewCustomCharacterHeroCard(
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = HandleSky,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("dashboard_new_custom_char_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Buat Karakter Kustom",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = StudioBg,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Rakit warna, bentuk, aksesoris & properti untuk semua proyek",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioBg.copy(alpha = 0.85f),
                    maxLines = 2,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(StudioBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Buat karakter kustom",
                    tint = HandleSky,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
private fun CustomCharacterCard(
    template: CustomCharacterTemplate,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = StudioSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, StudioOutline),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onEdit)
            .testTag("custom_char_card_${template.id}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.05f)
                    .background(StudioSurfaceHighest)
                    .padding(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawIntoCanvas { canvas ->
                        CharacterCanvasRenderer.drawCharacterPreview(
                            canvas = canvas.nativeCanvas,
                            char = template.character,
                            width = size.width,
                            height = size.height,
                        )
                    }
                }
                Surface(
                    color = ScrimHeavy,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.align(Alignment.TopStart),
                ) {
                    Text(
                        text = template.character.bodyStyle.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, top = 8.dp),
            ) {
                Text(
                    text = template.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit karakter", tint = SketchYellow, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDuplicate) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplikat karakter", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
                if (!template.isBuiltin) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus karakter", tint = ElectricCoral, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyProjectsCard(
    onCreateClick: () -> Unit,
) {
    Surface(
        color = StudioSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, StudioOutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCreateClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.MovieCreation,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = "Belum ada proyek",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Text(
                text = "Ketuk Proyek Baru di atas untuk mulai membuat animasi pertamamu.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
    }
}

@Composable
private fun SavedBackgroundsSection(
    savedPaths: List<String>,
    onAddBg: () -> Unit,
    onSelectBgToManage: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeaderRow(
            title = "Koleksi Latar",
            badgeText = "${savedPaths.size} foto",
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Add background card
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, HandleSky.copy(alpha = 0.7f)),
                modifier = Modifier
                    .size(width = 104.dp, height = 82.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onAddBg)
                    .testTag("dashboard_add_bg_button"),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = stringResource(R.string.cd_add_bg),
                        tint = HandleSky,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "+ Tambah",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        maxLines = 1,
                    )
                }
            }

            if (savedPaths.isEmpty()) {
                Surface(
                    color = StudioSurfaceElevated.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StudioOutlineSubtle),
                    modifier = Modifier
                        .height(82.dp)
                        .widthIn(min = 200.dp, max = 260.dp),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = "Tambahkan foto dari galeri agar siap dipakai di semua proyek.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 2,
                        )
                    }
                }
            } else {
                savedPaths.forEachIndexed { idx, path ->
                    Box(
                        modifier = Modifier
                            .size(width = 104.dp, height = 82.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, StudioOutline, RoundedCornerShape(12.dp))
                            .clickable { onSelectBgToManage(path) }
                            .testTag("dashboard_saved_bg_$idx"),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        AsyncImage(
                            model = File(path),
                            contentDescription = "Latar tersimpan ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ScrimOverlay)
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Foto ${idx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewProjectDialog(
    suggestedName: String,
    onConfirm: (String, AspectMode) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var aspect by remember { mutableStateOf(AspectMode.PORTRAIT_9_16) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceElevated,
        title = {
            Text(
                text = "Buat Proyek Baru",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Judul proyek") },
                    placeholder = { Text(suggestedName) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("new_project_name_input"),
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Rasio Video", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AspectMode.entries.forEach { mode ->
                            val selected = aspect == mode
                            Surface(
                                color = if (selected) YellowTintBg else StudioSurfaceHighest,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) SketchYellow else StudioOutline),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { aspect = mode }
                                    .testTag("new_project_aspect_${mode.name.lowercase()}"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) SketchYellow else TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.ifBlank { suggestedName }, aspect) },
                colors = ButtonDefaults.buttonColors(containerColor = SketchYellow, contentColor = OnSketchYellow),
                modifier = Modifier.testTag("new_project_confirm_button"),
            ) {
                Text("Buat & Edit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        },
    )
}

private fun formatRelativeTime(timestampMs: Long): String {
    val diffMs = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val mins = diffMs / 60_000L
    val hours = mins / 60L
    val days = hours / 24L
    return when {
        mins < 1 -> "Baru saja"
        mins < 60 -> "$mins mnt lalu"
        hours < 24 -> "$hours jam lalu"
        days < 7 -> "$days hari lalu"
        else -> "${days / 7} mgg lalu"
    }
}
