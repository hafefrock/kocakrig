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
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.runtime.collectAsState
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
import com.example.ai.ModelDownloadState
import com.example.ai.ModelStore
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
    onOpenSettings: () -> Unit = {},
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
                .windowInsetsPadding(WindowInsets.statusBars),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1040.dp),
            ) {
                DashboardHeader(
                    onOpenGuide = onOpenGuide,
                    onOpenSettings = onOpenSettings,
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
