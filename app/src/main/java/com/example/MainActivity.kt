package com.example

import com.example.ui.commitStroke
import com.example.ui.openGambar
import com.example.ui.showMessage
import com.example.ui.addDrawingProp
import androidx.compose.foundation.layout.navigationBars
import com.example.ui.exportGif
import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.StudioTab
import com.example.ui.AppScreen
import com.example.ui.StudioViewModel
import com.example.ui.components.DashboardScreen
import com.example.ui.components.ExportOptionsDialog
import com.example.ui.components.ExportProgressDialog
import com.example.ui.components.PlaybackTimelineBar
import com.example.ui.components.QuickGuideBottomSheet
import com.example.ui.components.SettingsBottomSheet
import com.example.ui.components.StageViewport
import com.example.ui.components.StudioDock
import com.example.ui.theme.HandleSky
import com.example.ui.theme.KocakRigTheme
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KocakRigTheme {
                KocakRigStudioApp()
            }
        }
    }
}

@Composable
fun KocakRigStudioApp(
    viewModel: StudioViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showRenameDialog by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    val micDeniedMsg = stringResource(R.string.msg_mic_denied)

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importAudioUri(uri)
    }

    val bgmPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importBgmUri(uri)
    }

    val sfxPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importCustomSfxUri(uri)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.setCustomBackgroundUri(
                uri = uri,
                applyToActiveScene = uiState.currentScreen == AppScreen.STUDIO,
            )
        }
    }

    val stickerPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.importCustomImageStickerUri(uri)
    }

    val propPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.importCustomPropUri(uri)
    }

    var pendingBackupProject by remember { mutableStateOf<com.example.model.ProjectData?>(null) }
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val target = pendingBackupProject ?: uiState.project
        if (uri != null) viewModel.exportProjectBackup(uri, target)
        pendingBackupProject = null
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importProjectBackup(uri)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.toggleRecording()
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(micDeniedMsg)
            }
        }
    }

    val triggerRecord = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.toggleRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val triggerUploadAudio = {
        audioPicker.launch(arrayOf("audio/*"))
    }

    val triggerImportBgm = {
        bgmPicker.launch(arrayOf("audio/*"))
    }

    val triggerImportSfx = {
        sfxPicker.launch(arrayOf("audio/*"))
    }

    val triggerPickGalleryBg = {
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val triggerPickCustomSticker = {
        stickerPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val triggerPickCustomProp = {
        propPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val triggerExportBackup: (com.example.model.ProjectData) -> Unit = { proj ->
        pendingBackupProject = proj
        val safe = proj.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "proyek" }
        exportBackupLauncher.launch("$safe.kocak")
    }

    val triggerImportBackup = {
        importBackupLauncher.launch(arrayOf("*/*"))
    }

    LaunchedEffect(uiState.statusToast) {
        val msg = uiState.statusToast
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissToast()
        }
    }

    Scaffold(
        containerColor = StudioBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        com.example.ai.ModelDownloadDialog()
        AnimatedContent(
            targetState = uiState.currentScreen,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "app_screen_transition",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(StudioBg),
        ) { screen ->
            when (screen) {
                AppScreen.GAMBAR -> {
                    com.example.ui.components.GambarScreen(
                        onBack = viewModel::openDashboard,
                        onSendToStudio = { viewModel.addDrawingProp(it) },
                        onMessage = { viewModel.showMessage(it) },
                    )
                }

                AppScreen.DASHBOARD -> Column(modifier = Modifier.fillMaxSize()) {
                    DashboardScreen(
                        modifier = Modifier.weight(1f),
                        uiState = uiState,
                        onOpenProject = viewModel::openProject,
                        onCreateProject = viewModel::createNewProject,
                        onDuplicateProject = viewModel::duplicateProject,
                        onDeleteProject = viewModel::deleteProject,
                        onExportBackup = triggerExportBackup,
                        onImportBackup = triggerImportBackup,
                        onSaveCustomCharacter = viewModel::saveCustomCharacterTemplate,
                        onDuplicateCustomCharacter = viewModel::duplicateCustomCharacterTemplate,
                        onDeleteCustomCharacter = viewModel::deleteCustomCharacterTemplate,
                        onPickGalleryBg = triggerPickGalleryBg,
                        onDeleteSavedBg = viewModel::deleteSavedBackground,
                        onOpenGuide = { viewModel.setShowGuideSheet(true) },
                        onOpenSettings = { showSettingsSheet = true },
                    )
                    Surface(
                        color = StudioSurface,
                        border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Surface(
                                color = StudioSurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, HandleSky.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clickable { viewModel.openGambar() }
                                    .testTag("dashboard_open_gambar_button"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Brush,
                                        contentDescription = "Buka Studio Gambar",
                                        tint = HandleSky,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Studio Gambar",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = HandleSky,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                AppScreen.STUDIO -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Top Studio Toolbar with Back to Dashboard + tappable Rename title + Undo/Redo
                        TopStudioBar(
                            projectName = uiState.project.name,
                            canUndo = uiState.canUndo,
                            canRedo = uiState.canRedo,
                            onUndo = viewModel::undo,
                            onRedo = viewModel::redo,
                            onBackToDashboard = viewModel::openDashboard,
                            onRenameProject = { showRenameDialog = true },
                            onExport = viewModel::openExportOptions,
                        )

                        // Adaptive Layout: side-by-side on tablets/landscape, CapCut full-screen stack on phones
                        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            val isWide = maxWidth >= 680.dp

                            BackHandler(enabled = !isWide && uiState.isToolDrawerOpen) {
                                viewModel.closeToolDrawer()
                            }
                            BackHandler(enabled = isWide || !uiState.isToolDrawerOpen) {
                                viewModel.openDashboard()
                            }

                            if (isWide) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    Column(modifier = Modifier.weight(1.2f).fillMaxHeight()) {
                                        StageViewport(
                                            uiState = uiState,
                                            onSelectCharacter = viewModel::selectCharacterFromStage,
                                            onMoveCharacter = viewModel::moveCharacter,
                                            onDragHandle = viewModel::dragRigHandle,
                                            onSelectSticker = viewModel::selectSticker,
                                            onMoveSticker = viewModel::moveSticker,
                                            onTransformSticker = viewModel::transformSticker,
                                            onSelectProp = viewModel::selectProp,
                                            onMoveProp = viewModel::moveProp,
                                            onTransformProp = viewModel::transformProp,
                                            onSelectCaption = viewModel::selectCaption,
                                            onMoveCaption = viewModel::moveCaption,
                                            onTransformCamera = viewModel::transformCameraByStage,
                                            onExitCameraMode = { viewModel.setCameraMode(false) },
                                            onTapEmpty = viewModel::clearStageSelection,
                                            onDrawStroke = viewModel::commitStroke,
                                            modifier = Modifier.weight(1f),
                                        )
                                        PlaybackTimelineBar(
                                            uiState = uiState,
                                            aspectLabel = uiState.project.aspectMode.label,
                                            onCycleAspect = viewModel::cycleAspectMode,
                                            compactMode = false,
                                            maxTracksHeight = 220.dp,
                                            onTogglePlay = viewModel::togglePlay,
                                            onStop = viewModel::stopPlayback,
                                            onSeek = viewModel::seekTo,
                                            onScrubInGroup = viewModel::seekToShotAndTime,
                                            onSelectSceneGroup = viewModel::selectSceneGroup,
                                            onAddSceneGroup = viewModel::addSceneGroup,
                                            onRenameSceneGroup = viewModel::renameActiveSceneGroup,
                                            onSetSceneTransition = viewModel::setActiveSceneGroupTransition,
                                            onPreviewSceneTransition = viewModel::previewActiveSceneTransition,
                                            onDeleteSceneGroup = viewModel::deleteActiveSceneGroup,
                                            onSelectShot = viewModel::selectScene,
                                            onAddShot = viewModel::addScene,
                                            onRenameShot = viewModel::renameActiveScene,
                                            onSetShotDuration = viewModel::setSceneDuration,
                                            onDuplicateShot = viewModel::duplicateActiveScene,
                                            onMoveShot = viewModel::moveActiveScene,
                                            onDeleteShot = viewModel::deleteScene,
                                            onJumpToTab = viewModel::setTab,
                                            onJumpToAudioSubTab = viewModel::openAudioSubTab,
                                            onSelectVoiceClip = { gIdx, clipId, startMs, _ ->
                                                viewModel.seekToShotAndTime(gIdx, startMs)
                                                viewModel.selectVoiceClip(clipId, seekToClip = false)
                                                viewModel.setTab(StudioTab.DIALOG)
                                            },
                                            onToggleKeyframe = viewModel::toggleKeyframeAtPlayhead,
                                            onToggleAutoKeyframe = viewModel::toggleAutoKeyframe,
                                        )
                                    }
                                    StudioDock(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onPickGalleryBg = triggerPickGalleryBg,
                                        onUploadAudio = triggerUploadAudio,
                                        onToggleRecord = triggerRecord,
                                        onImportBgm = triggerImportBgm,
                                        onImportSfx = triggerImportSfx,
                                        onPickCustomSticker = triggerPickCustomSticker,
                                        onPickCustomProp = triggerPickCustomProp,
                                        alwaysExpanded = true,
                                        modifier = Modifier.weight(0.8f).fillMaxHeight(),
                                    )
                                }
                            } else {
                                val maxDrawerHeight = (maxHeight * 0.34f).coerceIn(184.dp, 276.dp)
                                val maxTimelineTracksHeight = (maxHeight * 0.22f).coerceIn(108.dp, 168.dp)
                                Column(modifier = Modifier.fillMaxSize()) {
                                    StageViewport(
                                        uiState = uiState,
                                        onSelectCharacter = viewModel::selectCharacterFromStage,
                                        onMoveCharacter = viewModel::moveCharacter,
                                        onDragHandle = viewModel::dragRigHandle,
                                        onSelectSticker = viewModel::selectSticker,
                                        onMoveSticker = viewModel::moveSticker,
                                        onTransformSticker = viewModel::transformSticker,
                                        onSelectProp = viewModel::selectProp,
                                        onMoveProp = viewModel::moveProp,
                                        onTransformProp = viewModel::transformProp,
                                        onSelectCaption = viewModel::selectCaption,
                                        onMoveCaption = viewModel::moveCaption,
                                        onTransformCamera = viewModel::transformCameraByStage,
                                        onExitCameraMode = { viewModel.setCameraMode(false) },
                                        onTapEmpty = viewModel::clearStageSelection,
                                        onDrawStroke = viewModel::commitStroke,
                                        modifier = Modifier.weight(1f),
                                    )
                                    PlaybackTimelineBar(
                                        uiState = uiState,
                                        aspectLabel = uiState.project.aspectMode.label,
                                        onCycleAspect = viewModel::cycleAspectMode,
                                        compactMode = uiState.isToolDrawerOpen,
                                        maxTracksHeight = maxTimelineTracksHeight,
                                        onTogglePlay = viewModel::togglePlay,
                                        onStop = viewModel::stopPlayback,
                                        onSeek = viewModel::seekTo,
                                        onScrubInGroup = viewModel::seekToShotAndTime,
                                        onSelectSceneGroup = viewModel::selectSceneGroup,
                                        onAddSceneGroup = viewModel::addSceneGroup,
                                        onRenameSceneGroup = viewModel::renameActiveSceneGroup,
                                        onSetSceneTransition = viewModel::setActiveSceneGroupTransition,
                                        onPreviewSceneTransition = viewModel::previewActiveSceneTransition,
                                        onDeleteSceneGroup = viewModel::deleteActiveSceneGroup,
                                        onSelectShot = viewModel::selectScene,
                                        onAddShot = viewModel::addScene,
                                        onRenameShot = viewModel::renameActiveScene,
                                        onSetShotDuration = viewModel::setSceneDuration,
                                        onDuplicateShot = viewModel::duplicateActiveScene,
                                        onMoveShot = viewModel::moveActiveScene,
                                        onDeleteShot = viewModel::deleteScene,
                                        onJumpToTab = viewModel::setTab,
                                        onJumpToAudioSubTab = viewModel::openAudioSubTab,
                                        onSelectVoiceClip = { gIdx, clipId, startMs, _ ->
                                            viewModel.seekToShotAndTime(gIdx, startMs)
                                            viewModel.selectVoiceClip(clipId, seekToClip = false)
                                            viewModel.setTab(StudioTab.DIALOG)
                                        },
                                        onToggleKeyframe = viewModel::toggleKeyframeAtPlayhead,
                                        onToggleAutoKeyframe = viewModel::toggleAutoKeyframe,
                                    )
                                    StudioDock(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onPickGalleryBg = triggerPickGalleryBg,
                                        onUploadAudio = triggerUploadAudio,
                                        onToggleRecord = triggerRecord,
                                        onImportBgm = triggerImportBgm,
                                        onImportSfx = triggerImportSfx,
                                        onPickCustomSticker = triggerPickCustomSticker,
                                        onPickCustomProp = triggerPickCustomProp,
                                        alwaysExpanded = false,
                                        maxDrawerHeight = maxDrawerHeight,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        var draft by remember(uiState.project.name) { mutableStateOf(uiState.project.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = StudioSurfaceElevated,
            title = { Text("Ubah Nama Proyek", color = TextPrimary, style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("rename_project_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameCurrentProject(draft)
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SketchYellow, contentColor = OnSketchYellow),
                    modifier = Modifier.testTag("rename_project_confirm"),
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }

    if (uiState.showExportOptionsDialog) {
        ExportOptionsDialog(
            aspectMode = uiState.project.aspectMode,
            resolution = uiState.exportResolution,
            fpsOption = uiState.exportFps,
            onSelectResolution = viewModel::setExportResolution,
            onSelectFps = viewModel::setExportFps,
            onStartExport = viewModel::exportVideo,
            onExportGif = viewModel::exportGif,
            onDismiss = viewModel::dismissExportOptions,
        )
    }

    ExportProgressDialog(
        state = uiState.exportState,
        onDismiss = viewModel::dismissExportDialog,
    )

    if (uiState.showGuideSheet) {
        QuickGuideBottomSheet(
            onTryDemoMotion = {
                if (uiState.currentScreen == AppScreen.DASHBOARD && uiState.projects.isNotEmpty()) {
                    viewModel.openProject(uiState.projects.first())
                }
                viewModel.createDemoMotionKeyframes()
            },
            onDismiss = { viewModel.setShowGuideSheet(false) },
        )
    }

    if (showSettingsSheet) {
        SettingsBottomSheet(
            downloadScope = coroutineScope,
            onDismiss = { showSettingsSheet = false },
            onShowMessage = { viewModel.showMessage(it) },
        )
    }
}

@Composable
private fun TopStudioBar(
    projectName: String,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onBackToDashboard: () -> Unit,
    onRenameProject: () -> Unit,
    onExport: () -> Unit,
) {
    Surface(
        color = StudioSurface,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                // Back to Dashboard button (full 48dp touch target)
                IconButton(
                    onClick = onBackToDashboard,
                    modifier = Modifier.testTag("back_to_dashboard_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_dashboard),
                        tint = SketchYellow,
                        modifier = Modifier.size(20.dp),
                    )
                }

                // Clean borderless tappable Project Title
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable(onClick = onRenameProject)
                        .padding(horizontal = 2.dp)
                        .testTag("projects_button"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = projectName,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.cd_rename_project),
                        tint = TextSecondary,
                        modifier = Modifier.size(13.dp),
                    )
                }

                // Undo / Redo buttons (full 48dp touch targets)
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.testTag("undo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo",
                        tint = if (canUndo) TextPrimary else TextSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier.testTag("redo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Redo",
                        tint = if (canRedo) TextPrimary else TextSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp),
                    )
                }

                // Slim Export MP4 pill (full 48dp touch target)
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .padding(start = 2.dp, end = 6.dp)
                        .clickable(onClick = onExport)
                        .testTag("export_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        color = SketchYellow,
                        shape = RoundedCornerShape(7.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MovieCreation,
                                contentDescription = stringResource(R.string.cd_export_button),
                                tint = OnSketchYellow,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = stringResource(R.string.action_export),
                                style = MaterialTheme.typography.labelSmall,
                                color = OnSketchYellow,
                                maxLines = 1,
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
}
