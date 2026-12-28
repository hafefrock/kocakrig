package com.example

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
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
import com.example.ui.StudioViewModel
import com.example.ui.components.ExportProgressDialog
import com.example.ui.components.PlaybackTimelineBar
import com.example.ui.components.ProjectsBottomSheet
import com.example.ui.components.QuickGuideBottomSheet
import com.example.ui.components.StageViewport
import com.example.ui.components.StudioDock
import com.example.ui.theme.KocakRigTheme
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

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

    val micDeniedMsg = stringResource(R.string.msg_mic_denied)

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importAudioUri(uri)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.setCustomBackgroundUri(uri)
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

    val triggerPickGalleryBg = {
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(StudioBg),
        ) {
            // Top Studio Toolbar
            TopStudioBar(
                projectName = uiState.project.name,
                aspectLabel = uiState.project.aspectMode.label,
                onOpenProjects = { viewModel.setShowProjectsSheet(true) },
                onOpenGuide = { viewModel.setShowGuideSheet(true) },
                onCycleAspect = viewModel::cycleAspectMode,
                onExport = viewModel::exportVideo,
            )

            // Adaptive Layout: side-by-side on tablets/landscape, CapCut full-screen stack on phones
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 680.dp

                BackHandler(enabled = !isWide && uiState.isToolDrawerOpen) {
                    viewModel.closeToolDrawer()
                }

                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.weight(1.2f).fillMaxHeight()) {
                            StageViewport(
                                uiState = uiState,
                                onSelectCharacter = viewModel::selectCharacter,
                                onMoveCharacter = viewModel::moveCharacter,
                                onDragHandle = viewModel::dragRigHandle,
                                onSelectSticker = viewModel::selectSticker,
                                onMoveSticker = viewModel::moveSticker,
                                onTransformSticker = viewModel::transformSticker,
                                modifier = Modifier.weight(1f),
                            )
                            PlaybackTimelineBar(
                                uiState = uiState,
                                onTogglePlay = viewModel::togglePlay,
                                onStop = viewModel::stopPlayback,
                                onSeek = viewModel::seekTo,
                                onSelectSceneGroup = viewModel::selectSceneGroup,
                                onAddSceneGroup = viewModel::addSceneGroup,
                                onRenameSceneGroup = viewModel::renameActiveSceneGroup,
                                onDeleteSceneGroup = viewModel::deleteActiveSceneGroup,
                                onSelectShot = viewModel::selectScene,
                                onAddShot = viewModel::addScene,
                                onRenameShot = viewModel::renameActiveScene,
                                onSetShotDuration = viewModel::setSceneDuration,
                                onDuplicateShot = viewModel::duplicateActiveScene,
                                onMoveShot = viewModel::moveActiveScene,
                                onDeleteShot = viewModel::deleteScene,
                                onJumpToTab = viewModel::setTab,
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
                            alwaysExpanded = true,
                            modifier = Modifier.weight(0.8f).fillMaxHeight(),
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        StageViewport(
                            uiState = uiState,
                            onSelectCharacter = viewModel::selectCharacter,
                            onMoveCharacter = viewModel::moveCharacter,
                            onDragHandle = viewModel::dragRigHandle,
                            onSelectSticker = viewModel::selectSticker,
                            onMoveSticker = viewModel::moveSticker,
                            onTransformSticker = viewModel::transformSticker,
                            modifier = Modifier.weight(1f),
                        )
                        PlaybackTimelineBar(
                            uiState = uiState,
                            onTogglePlay = viewModel::togglePlay,
                            onStop = viewModel::stopPlayback,
                            onSeek = viewModel::seekTo,
                            onSelectSceneGroup = viewModel::selectSceneGroup,
                            onAddSceneGroup = viewModel::addSceneGroup,
                            onRenameSceneGroup = viewModel::renameActiveSceneGroup,
                            onDeleteSceneGroup = viewModel::deleteActiveSceneGroup,
                            onSelectShot = viewModel::selectScene,
                            onAddShot = viewModel::addScene,
                            onRenameShot = viewModel::renameActiveScene,
                            onSetShotDuration = viewModel::setSceneDuration,
                            onDuplicateShot = viewModel::duplicateActiveScene,
                            onMoveShot = viewModel::moveActiveScene,
                            onDeleteShot = viewModel::deleteScene,
                            onJumpToTab = viewModel::setTab,
                            onToggleKeyframe = viewModel::toggleKeyframeAtPlayhead,
                            onToggleAutoKeyframe = viewModel::toggleAutoKeyframe,
                        )
                        StudioDock(
                            uiState = uiState,
                            viewModel = viewModel,
                            onPickGalleryBg = triggerPickGalleryBg,
                            onUploadAudio = triggerUploadAudio,
                            onToggleRecord = triggerRecord,
                            alwaysExpanded = false,
                        )
                    }
                }
            }
        }
    }

    if (uiState.showProjectsSheet) {
        ProjectsBottomSheet(
            projects = uiState.projects,
            currentProjectId = uiState.project.id,
            onOpenProject = viewModel::openProject,
            onCreateProject = viewModel::createNewProject,
            onLoadSampleFilm = viewModel::loadSampleFilmProject,
            onDeleteProject = viewModel::deleteProject,
            onDismiss = { viewModel.setShowProjectsSheet(false) },
        )
    }

    ExportProgressDialog(
        state = uiState.exportState,
        onDismiss = viewModel::dismissExportDialog,
    )

    if (uiState.showGuideSheet) {
        QuickGuideBottomSheet(
            onTryDemoMotion = viewModel::createDemoMotionKeyframes,
            onDismiss = { viewModel.setShowGuideSheet(false) },
        )
    }
}

@Composable
private fun TopStudioBar(
    projectName: String,
    aspectLabel: String,
    onOpenProjects: () -> Unit,
    onOpenGuide: () -> Unit,
    onCycleAspect: () -> Unit,
    onExport: () -> Unit,
) {
    Surface(
        color = StudioSurface,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .border(width = 1.dp, color = StudioOutline.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Project Selector Pill (48dp touch height, sleek 36dp visual surface)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable(onClick = onOpenProjects)
                    .testTag("projects_button"),
                contentAlignment = Alignment.CenterStart,
            ) {
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = stringResource(R.string.cd_projects_button),
                            tint = SketchYellow,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = projectName,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Compact Help / Quick Guide button
            IconButton(
                onClick = onOpenGuide,
                modifier = Modifier.testTag("guide_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.HelpOutline,
                    contentDescription = "Panduan cara edit",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }

            // Aspect ratio switch pill (compact 36dp visual inside 48dp touch zone)
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clickable(onClick = onCycleAspect)
                    .testTag("aspect_ratio_button"),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier.height(36.dp),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = aspectLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Export MP4 Primary Action (compact 36dp visual inside 48dp touch zone)
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clickable(onClick = onExport)
                    .testTag("export_button"),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = SketchYellow,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(36.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MovieCreation,
                            contentDescription = stringResource(R.string.cd_export_button),
                            tint = OnSketchYellow,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_export),
                            style = MaterialTheme.typography.labelLarge,
                            color = OnSketchYellow,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
