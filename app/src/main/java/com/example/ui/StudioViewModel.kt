package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioEngine
import com.example.audio.AudioEnvelope
import com.example.data.AppDatabase
import com.example.data.AudioLibraryStore
import com.example.data.CustomCharacterStore
import com.example.data.PoseLibraryStore
import com.example.data.ProjectBackupManager
import com.example.data.ProjectRepository
import com.example.data.PropLibraryStore
import com.example.export.VideoExporter
import com.example.model.AudioLibraryKind
import com.example.model.CustomCharacterTemplate
import com.example.model.SavedPose
import com.example.model.AccessoryType
import com.example.model.AnimPreset
import com.example.model.AspectMode
import com.example.model.BackgroundPreset
import com.example.model.BgmPreset
import com.example.model.BodyStyle
import com.example.model.BrowMode
import com.example.model.CameraPreset
import com.example.model.CaptionAnim
import com.example.model.CaptionStyle
import com.example.model.CharacterState
import com.example.model.ComicVfx
import com.example.model.ExportFps
import com.example.model.ExportResolution
import com.example.model.HandPropType
import com.example.model.KeyframeEasing
import com.example.model.MouthShape
import com.example.model.ProjectData
import com.example.model.RigView
import com.example.model.SavedAudioItem
import com.example.model.SavedPropItem
import com.example.model.SceneState
import com.example.model.SceneTransition
import com.example.model.SfxEvent
import com.example.model.SfxPreset
import com.example.model.StagePropItem
import com.example.model.StagePropType
import com.example.model.StickerType
import com.example.model.StudioTab
import com.example.model.VoiceClip
import com.example.model.createBlankProject
import com.example.rig.CharacterCanvasRenderer
import com.example.rig.KeyframeEvaluator
import com.example.rig.RigAnimator
import com.example.rig.VoiceClipLipSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.sin

/**
 * Coordinates studio UI state, persistence, audio lip-sync, playback loop, and MP4 export.
 * UI state models live in StudioUiState.kt; pure scene transforms live in
 * StudioKeyframeOps.kt, StudioCharacterOps.kt, and StudioSceneOps.kt.
 */
class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ProjectRepository(AppDatabase.getInstance(application).projectDao())
    private val audioEngine = AudioEngine(application)

    internal val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val audioEnvelopes = mutableMapOf<String, AudioEnvelope>()
    private val firedSfxIds = mutableSetOf<String>()
    private val firedVoiceClipIds = mutableSetOf<String>()
    private val undoStack = ArrayDeque<ProjectData>()
    private val redoStack = ArrayDeque<ProjectData>()
    private var lastUndoPushMs = 0L
    private var currentDuckFactor = 1.0f
    private var tickJob: Job? = null
    private var saveJob: Job? = null
    private var presetPreviewJob: Job? = null
    private var captionPreviewJob: Job? = null
    private var cameraPreviewJob: Job? = null
    private var lastBoilMs = 0L
    private var lastMouthSwitchMs = 0L
    private var lastLipMouth: MouthShape = MouthShape.IDLE

    init {
        viewModelScope.launch {
            // Remove legacy pre-seeded starter template project if present
            repository.deleteProject("proj_starter_v3")
            val existing = repository.allProjects.first()
            if (existing.isNotEmpty()) {
                loadProjectIntoStudio(existing.first())
            } else {
                loadProjectIntoStudio(createBlankProject())
            }
        }
        viewModelScope.launch {
            repository.allProjects.collect { list ->
                _uiState.update { it.copy(projects = list) }
            }
        }
        refreshSavedBackgrounds()
        viewModelScope.launch {
            val poses = PoseLibraryStore.loadAll(getApplication())
            _uiState.update { it.copy(savedPoses = poses) }
        }
        viewModelScope.launch {
            val loaded = CustomCharacterStore.loadAll(getApplication())
            _uiState.update { it.copy(customCharacters = loaded) }
        }
        viewModelScope.launch {
            AudioLibraryStore.cleanupLegacySynthAssets(getApplication())
            val audioItems = AudioLibraryStore.loadAll(getApplication())
            _uiState.update {
                it.copy(
                    savedSfxLibrary = audioItems.filter { a -> a.kind == AudioLibraryKind.SFX }.sortedByDescending { a -> a.createdAt },
                    savedBgmLibrary = audioItems.filter { a -> a.kind == AudioLibraryKind.BGM }.sortedByDescending { a -> a.createdAt },
                )
            }
        }
        viewModelScope.launch {
            val props = PropLibraryStore.loadAll(getApplication()).sortedByDescending { it.createdAt }
            _uiState.update { it.copy(propLibrary = props) }
        }
        startIdleAnimationLoop()
    }

    private fun startIdleAnimationLoop() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            var lastTick = System.nanoTime()
            while (true) {
                delay(16L) // ~60fps smooth studio canvas
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastTick) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastTick = nowNs
                val nowMs = System.currentTimeMillis()

                var transitionScene: SceneState? = null
                val sfxToFire = mutableListOf<Pair<SfxEvent, Float>>()
                val voiceClipsToFire = mutableListOf<Pair<VoiceClip, Float>>()
                _uiState.update { state ->
                    if (!state.isPlaying) {
                        // Paused: keep character, VFX, camera shake, blinking & line boil completely frozen!
                        return@update if (!state.isRecording && (state.liveMouth != null || state.liveNodY != 0f || state.liveMicLevel != 0f || state.liveCharMouths.isNotEmpty())) {
                            state.copy(
                                liveMouth = null,
                                liveNodY = 0f,
                                liveMicLevel = 0f,
                                liveCharMouths = emptyMap(),
                                liveCharNodYs = emptyMap(),
                            )
                        } else {
                            state
                        }
                    }

                    val scene = state.activeScene
                    val newPlayheadRaw = state.playheadMs + (dt * 1000f).toLong()
                    var newPlayhead = newPlayheadRaw
                    var newSceneIdx = state.activeSceneIndex
                    var newSelectedCharId = state.selectedCharId
                    var newSelectedStickerId = state.selectedStickerId
                    var newSelectedVoiceClipId = state.selectedVoiceClipId
                    var newWaveformBars = state.waveformBars
                    var newMouth = state.liveMouth
                    var newNodY = state.liveNodY
                    var newLevel = state.liveMicLevel
                    var newCharMouths = emptyMap<String, MouthShape>()
                    var newCharNodYs = emptyMap<String, Float>()

                    // Trigger timed SFX events on the current shot
                    scene.sfxEvents.forEach { ev ->
                        if (ev.id !in firedSfxIds && newPlayhead >= ev.timeMs) {
                            firedSfxIds.add(ev.id)
                            sfxToFire.add(ev to scene.sfxVolume)
                        }
                    }

                    // Trigger timed per-character VoiceClips on the current shot
                    val activeClips = scene.effectiveVoiceClips()
                    activeClips.forEach { clip ->
                        if (clip.id !in firedVoiceClipIds && newPlayhead >= clip.startMs && newPlayhead < clip.startMs + clip.durationMs.coerceAtLeast(200L)) {
                            firedVoiceClipIds.add(clip.id)
                            voiceClipsToFire.add(clip to scene.voiceVolume)
                        }
                    }

                    // Per-character lip-sync evaluation from all active VoiceClips
                    if (activeClips.isNotEmpty()) {
                        val eff = KeyframeEvaluator.evaluateSceneAtTime(scene, newPlayhead)
                        val lipFrame = VoiceClipLipSync.evaluateAtTime(
                            scene = scene,
                            effectiveScene = eff,
                            localMs = newPlayhead,
                            envelopes = audioEnvelopes,
                        )
                        newLevel = lipFrame.maxLevel
                        newCharMouths = lipFrame.mouths
                        newCharNodYs = lipFrame.nodYs
                        newMouth = lipFrame.mouths.values.firstOrNull()
                        newNodY = lipFrame.nodYs.values.firstOrNull() ?: 0f
                    } else {
                        newLevel = 0f
                        newMouth = null
                        newNodY = 0f
                    }

                    var targetSceneForBoil = scene
                    var newPrevBgBitmap = state.prevBgBitmap
                    if (newPlayhead >= scene.durationMs) {
                        newPrevBgBitmap = state.bgBitmap
                        newSceneIdx = if (newSceneIdx < state.project.scenes.lastIndex) newSceneIdx + 1 else 0
                        newPlayhead = 0L
                        firedSfxIds.clear()
                        firedVoiceClipIds.clear()
                        val targetScene = state.project.scenes[newSceneIdx]
                        targetSceneForBoil = targetScene
                        transitionScene = targetScene
                        newSelectedCharId = targetScene.characters.firstOrNull()?.id
                        newSelectedStickerId = null
                        newSelectedVoiceClipId = targetScene.effectiveVoiceClips().firstOrNull()?.id
                        val firstClipId = targetScene.effectiveVoiceClips().firstOrNull()?.id
                        newWaveformBars = (firstClipId?.let { audioEnvelopes[it]?.waveformBars }
                            ?: audioEnvelopes[targetScene.id]?.waveformBars)
                            ?: emptyList()
                    }

                    val anyBoil = targetSceneForBoil.characters.any { it.lineBoil }
                    val newBoil = if (nowMs - lastBoilMs >= 160L && anyBoil) {
                        lastBoilMs = nowMs
                        (state.boilSeed % 5) + 1
                    } else state.boilSeed

                    state.copy(
                        animTimeSec = newPlayhead / 1000f,
                        boilSeed = newBoil,
                        playheadMs = newPlayhead,
                        activeSceneIndex = newSceneIdx,
                        selectedCharId = newSelectedCharId,
                        selectedStickerId = newSelectedStickerId,
                        selectedVoiceClipId = newSelectedVoiceClipId,
                        waveformBars = newWaveformBars,
                        prevBgBitmap = newPrevBgBitmap,
                        liveMouth = newMouth,
                        liveNodY = newNodY,
                        liveCharMouths = newCharMouths,
                        liveCharNodYs = newCharNodYs,
                        liveMicLevel = newLevel,
                    )
                }

                // Trigger I/O & audio side-effects safely outside StateFlow.update
                val curState = _uiState.value
                if (curState.isPlaying && curState.project.bgmPreset == BgmPreset.CUSTOM && !curState.project.bgmPath.isNullOrBlank() && curState.project.bgmVolume > 0.001f) {
                    val targetDuck = if (curState.project.bgmAutoDuck && curState.activeScene.hasAnyVoiceAudio && curState.liveMicLevel > 0.09f) {
                        0.28f
                    } else {
                        1.0f
                    }
                    val coeff = if (targetDuck < currentDuckFactor) 0.25f else 0.06f
                    currentDuckFactor += (targetDuck - currentDuckFactor) * coeff
                    audioEngine.setBgmVolume((curState.project.bgmVolume * currentDuckFactor).coerceIn(0f, 1f))
                } else {
                    currentDuckFactor = 1.0f
                }
                if (sfxToFire.isNotEmpty()) {
                    sfxToFire.forEach { (ev, masterVol) ->
                        launch {
                            val path = resolveSfxEventPath(ev) ?: return@launch
                            audioEngine.playSfx(path, ev.volume * masterVol)
                        }
                    }
                }
                if (voiceClipsToFire.isNotEmpty() && curState.isPlaying) {
                    voiceClipsToFire.forEach { (clip, masterVol) ->
                        val offset = (curState.playheadMs - clip.startMs).coerceAtLeast(0L)
                        audioEngine.startVoiceClip(clip.id, clip.path, offset, clip.volume, masterVol)
                    }
                }
                transitionScene?.let { nextScene ->
                    loadBgForScene(nextScene)
                    audioEngine.stopVoiceClips()
                    startVoiceClipsAtPlayhead(nextScene, 0L)
                    if (_uiState.value.activeSceneIndex == 0) {
                        startBgmForPlayback(0L)
                    }
                }
            }
        }
    }

    private fun startVoiceClipsAtPlayhead(scene: SceneState, playheadMs: Long) {
        firedVoiceClipIds.clear()
        scene.effectiveVoiceClips().forEach { clip ->
            val clipEnd = clip.startMs + clip.durationMs.coerceAtLeast(200L)
            if (playheadMs >= clipEnd) {
                firedVoiceClipIds.add(clip.id)
            } else if (playheadMs >= clip.startMs) {
                firedVoiceClipIds.add(clip.id)
                audioEngine.startVoiceClip(
                    clipId = clip.id,
                    path = clip.path,
                    offsetMs = (playheadMs - clip.startMs).coerceAtLeast(0L),
                    clipVolume = clip.volume,
                    masterVolume = scene.voiceVolume,
                )
            }
        }
    }

    private fun loadProjectIntoStudio(project: ProjectData) {
        val safeScene = project.scenes.firstOrNull() ?: SceneState()
        val needsBgBitmap = CharacterCanvasRenderer.getBackgroundResId(safeScene.background) != null ||
            (safeScene.background == BackgroundPreset.GALLERY && !safeScene.customBgUri.isNullOrBlank())
        _uiState.update {
            it.copy(
                project = project,
                activeSceneIndex = 0,
                selectedCharId = safeScene.characters.firstOrNull()?.id,
                selectedStickerId = null,
                selectedVoiceClipId = safeScene.effectiveVoiceClips().firstOrNull()?.id,
                dialogTargetAll = false,
                playheadMs = 0L,
                animTimeSec = 0f,
                boilSeed = 1,
                isPlaying = false,
                isPreviewingAudio = false,
                previewingVoiceClipId = null,
                isPreviewingBgm = false,
                liveMouth = null,
                liveNodY = 0f,
                liveCharMouths = emptyMap(),
                liveCharNodYs = emptyMap(),
                liveMicLevel = 0f,
                bgBitmap = if (needsBgBitmap) it.bgBitmap else null,
                waveformBars = audioEnvelopes[safeScene.id]?.waveformBars ?: emptyList(),
            )
        }
        firedSfxIds.clear()
        firedVoiceClipIds.clear()
        undoStack.clear()
        redoStack.clear()
        currentDuckFactor = 1.0f
        _uiState.update { it.copy(canUndo = false, canRedo = false) }
        audioEngine.stopBgm()
        audioEngine.stopAllSfx()
        loadBgForScene(safeScene)
        viewModelScope.launch {
            for (sc in project.scenes) {
                for (clip in sc.effectiveVoiceClips()) {
                    val env = audioEngine.analyzeAudioFile(clip.path)
                    audioEnvelopes[clip.id] = env
                    if (sc.audioPath != null && clip.id.startsWith(com.example.model.LEGACY_VOICE_CLIP_PREFIX)) {
                        audioEnvelopes[sc.id] = env
                    }
                    _uiState.update { st ->
                        st.copy(
                            voiceWaveformMap = st.voiceWaveformMap + (clip.id to env.waveformBars),
                            waveformMap = if (clip == sc.effectiveVoiceClips().firstOrNull()) st.waveformMap + (sc.id to env.waveformBars) else st.waveformMap,
                            waveformBars = if (sc.id == st.activeScene.id && clip == sc.effectiveVoiceClips().firstOrNull()) env.waveformBars else st.waveformBars,
                        )
                    }
                }
            }
        }
    }

    private fun loadBgBitmapSync(scene: SceneState): Bitmap? {
        val ctx = getApplication<Application>()
        return when {
            CharacterCanvasRenderer.getBackgroundResId(scene.background) != null -> {
                val resId = CharacterCanvasRenderer.getBackgroundResId(scene.background)!!
                runCatching { BitmapFactory.decodeResource(ctx.resources, resId) }.getOrNull()
            }
            scene.background == BackgroundPreset.GALLERY && !scene.customBgUri.isNullOrBlank() -> {
                runCatching {
                    val file = File(scene.customBgUri)
                    if (file.exists()) {
                        BitmapFactory.decodeFile(file.absolutePath)
                    } else {
                        ctx.contentResolver.openInputStream(Uri.parse(scene.customBgUri))?.use {
                            BitmapFactory.decodeStream(it)
                        }
                    }
                }.getOrNull()
            }
            else -> null
        }
    }

    private fun loadBgForScene(scene: SceneState) {
        val scenes = _uiState.value.project.scenes
        val sceneIdx = scenes.indexOfFirst { it.id == scene.id }
        val prevScene = if (sceneIdx > 0 && scenes[sceneIdx - 1].sceneGroupId != scene.sceneGroupId) {
            scenes[sceneIdx - 1]
        } else null
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = loadBgBitmapSync(scene)
            val prevBmp = prevScene?.let { loadBgBitmapSync(it) }
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(bgBitmap = bmp, prevBgBitmap = prevBmp ?: it.prevBgBitmap.takeIf { _ -> prevScene != null }) }
            }
        }
    }

    internal fun scheduleAutoSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(450L)
            repository.saveProject(_uiState.value.project)
        }
    }

    internal fun recordUndoSnapshot(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastUndoPushMs < 380L) return
        lastUndoPushMs = now
        val snap = _uiState.value.project
        if (undoStack.lastOrNull() == snap) return
        undoStack.addLast(snap)
        while (undoStack.size > 25) undoStack.removeFirst()
        redoStack.clear()
        _uiState.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = false) }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        cancelPresetPreview()
        val current = _uiState.value.project
        redoStack.addLast(current)
        val safeIdx = _uiState.value.activeSceneIndex.coerceIn(0, prev.scenes.lastIndex.coerceAtLeast(0))
        val targetScene = prev.scenes.getOrNull(safeIdx)
        _uiState.update {
            it.copy(
                project = prev,
                activeSceneIndex = safeIdx,
                selectedCharId = targetScene?.characters?.firstOrNull { c -> c.id == it.selectedCharId }?.id
                    ?: targetScene?.characters?.firstOrNull()?.id,
                selectedStickerId = targetScene?.stickers?.firstOrNull { s -> s.id == it.selectedStickerId }?.id,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        targetScene?.let(::loadBgForScene)
        scheduleAutoSave()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        cancelPresetPreview()
        val current = _uiState.value.project
        undoStack.addLast(current)
        val safeIdx = _uiState.value.activeSceneIndex.coerceIn(0, next.scenes.lastIndex.coerceAtLeast(0))
        val targetScene = next.scenes.getOrNull(safeIdx)
        _uiState.update {
            it.copy(
                project = next,
                activeSceneIndex = safeIdx,
                selectedCharId = targetScene?.characters?.firstOrNull { c -> c.id == it.selectedCharId }?.id
                    ?: targetScene?.characters?.firstOrNull()?.id,
                selectedStickerId = targetScene?.stickers?.firstOrNull { s -> s.id == it.selectedStickerId }?.id,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        targetScene?.let(::loadBgForScene)
        scheduleAutoSave()
    }

    internal fun updateActiveScene(transform: (SceneState) -> SceneState) {
        recordUndoSnapshot()
        _uiState.update { state ->
            val scenes = state.project.scenes.toMutableList()
            if (scenes.isEmpty()) return@update state
            val idx = state.activeSceneIndex.coerceIn(0, scenes.lastIndex)
            scenes[idx] = transform(scenes[idx])
            state.copy(project = state.project.copy(scenes = scenes))
        }
        scheduleAutoSave()
    }

    private fun updateSelectedChar(transform: (CharacterState) -> CharacterState) {
        updateActiveScene { scene ->
            val targetId = _uiState.value.selectedCharId ?: scene.characters.firstOrNull()?.id ?: return@updateActiveScene scene
            val updatedChars = scene.characters.map { c -> if (c.id == targetId) transform(c) else c }
            scene.copy(characters = updatedChars)
        }
    }

    // ---- Top bar & navigation ----

    fun setTab(tab: StudioTab) = _uiState.update {
        it.copy(
            activeTab = tab,
            isToolDrawerOpen = true,
            isEditingCharacter = if (tab == StudioTab.CHAR) false else it.isEditingCharacter,
            isCameraMode = if (tab != StudioTab.CAMERA) false else it.isCameraMode,
        )
    }
    fun setAudioSubTab(index: Int) = _uiState.update {
        it.copy(audioSubTab = index.coerceIn(0, 2))
    }
    fun openAudioSubTab(index: Int) = _uiState.update {
        it.copy(
            activeTab = StudioTab.AUDIO,
            audioSubTab = index.coerceIn(0, 2),
            isToolDrawerOpen = true,
            isCameraMode = false,
        )
    }
    fun toggleTab(tab: StudioTab) = _uiState.update {
        val effectiveTab = when (it.activeTab) {
            StudioTab.ACCESSORIES -> StudioTab.CHAR
            StudioTab.STICKER -> StudioTab.PROPS
            StudioTab.AUDIO -> StudioTab.DIALOG
            else -> it.activeTab
        }
        if (it.isToolDrawerOpen && effectiveTab == tab) {
            it.copy(isToolDrawerOpen = false, isEditingCharacter = false, isCameraMode = false)
        } else {
            it.copy(
                activeTab = tab,
                isToolDrawerOpen = true,
                isEditingCharacter = if (tab == StudioTab.CHAR) false else it.isEditingCharacter,
                isCameraMode = if (tab != StudioTab.CAMERA) false else it.isCameraMode,
            )
        }
    }
    fun closeToolDrawer() = _uiState.update {
        it.copy(isToolDrawerOpen = false, isEditingCharacter = false, isCameraMode = false)
    }
    fun openCharacterEditor(id: String) = _uiState.update {
        it.copy(selectedCharId = id, selectedPropId = null, selectedStickerId = null, selectedCaption = false, isEditingCharacter = true, isCameraMode = false, showHandles = true)
    }
    fun closeCharacterEditor() = _uiState.update { it.copy(isEditingCharacter = false) }
    fun selectCharacterFromStage(id: String) = _uiState.update {
        it.copy(
            selectedCharId = id,
            selectedPropId = null,
            selectedStickerId = null,
            selectedCaption = false,
            isCameraMode = false,
            showHandles = true,
            isEditingCharacter = if (it.activeTab == StudioTab.CHAR && it.isToolDrawerOpen) true else it.isEditingCharacter,
        )
    }
    fun clearStageSelection() = _uiState.update {
        it.copy(
            selectedPropId = null,
            selectedStickerId = null,
            selectedCaption = false,
            showHandles = false,
            isEditingCharacter = false,
            isCameraMode = false,
            isToolDrawerOpen = false,
        )
    }
    fun setShowHandles(show: Boolean) = _uiState.update { it.copy(showHandles = show) }
    fun setShowProjectsSheet(show: Boolean) = _uiState.update { it.copy(showProjectsSheet = show) }
    fun setShowGuideSheet(show: Boolean) = _uiState.update { it.copy(showGuideSheet = show) }
    fun dismissToast() = _uiState.update { it.copy(statusToast = null) }

    fun createDemoMotionKeyframes() {
        val ch = _uiState.value.selectedCharacter ?: run {
            _uiState.update { it.copy(statusToast = "Tambahkan tokoh dulu di tab Tokoh.") }
            return
        }
        updateActiveScene { sc -> applyDemoMotionToScene(sc, ch) }
        _uiState.update {
            it.copy(
                activeTab = StudioTab.ANIM,
                isToolDrawerOpen = false,
                playheadMs = 0L,
                animTimeSec = 0f,
                boilSeed = 1,
                isPlaying = true,
            )
        }
    }

    fun cycleAspectMode() {
        _uiState.update { st ->
            val next = when (st.project.aspectMode) {
                AspectMode.PORTRAIT_9_16 -> AspectMode.LANDSCAPE_16_9
                AspectMode.LANDSCAPE_16_9 -> AspectMode.SQUARE_1_1
                AspectMode.SQUARE_1_1 -> AspectMode.PORTRAIT_9_16
            }
            st.copy(project = st.project.copy(aspectMode = next))
        }
        scheduleAutoSave()
    }

    // ---- Playback & Timeline ----

    fun togglePlay() {
        cancelPresetPreview()
        cancelCaptionPreview()
        cancelCameraPreview()
        val state = _uiState.value
        if (state.isRecording) stopRecording()
        if (state.isPlaying) {
            audioEngine.pausePlayback()
            audioEngine.pauseBgm()
            audioEngine.stopAllSfx()
            firedVoiceClipIds.clear()
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    isPreviewingAudio = false,
                    previewingVoiceClipId = null,
                    isPreviewingBgm = false,
                    liveMouth = null,
                    liveNodY = 0f,
                    liveCharMouths = emptyMap(),
                    liveCharNodYs = emptyMap(),
                    liveMicLevel = 0f,
                )
            }
        } else {
            firedSfxIds.clear()
            state.activeScene.sfxEvents.forEach { ev ->
                if (ev.timeMs < state.playheadMs) firedSfxIds.add(ev.id)
            }
            startVoiceClipsAtPlayhead(state.activeScene, state.playheadMs)
            startBgmForPlayback(state.globalPlayheadMs)
            _uiState.update {
                it.copy(
                    isPlaying = true,
                    selectedCaption = false,
                    isCameraMode = false,
                    isToolDrawerOpen = false,
                    isEditingCharacter = false,
                    isPreviewingAudio = false,
                    previewingVoiceClipId = null,
                    isPreviewingBgm = false,
                    animTimeSec = state.playheadMs / 1000f,
                )
            }
        }
    }

    fun stopPlayback() {
        cancelPresetPreview()
        cancelCaptionPreview()
        firedSfxIds.clear()
        firedVoiceClipIds.clear()
        audioEngine.stopPlayback()
        audioEngine.stopBgm()
        audioEngine.stopAllSfx()
        _uiState.update {
            it.copy(
                isPlaying = false,
                isPreviewingAudio = false,
                previewingVoiceClipId = null,
                isPreviewingBgm = false,
                playheadMs = 0L,
                animTimeSec = 0f,
                boilSeed = 1,
                liveMouth = null,
                liveNodY = 0f,
                liveCharMouths = emptyMap(),
                liveCharNodYs = emptyMap(),
                liveMicLevel = 0f,
            )
        }
    }

    fun seekTo(ms: Long) {
        cancelPresetPreview()
        val clamped = ms.coerceIn(0L, _uiState.value.activeScene.durationMs)
        firedSfxIds.clear()
        _uiState.value.activeScene.sfxEvents.forEach { ev ->
            if (ev.timeMs < clamped) firedSfxIds.add(ev.id)
        }
        _uiState.update {
            it.copy(
                playheadMs = clamped,
                animTimeSec = clamped / 1000f,
                boilSeed = ((clamped / 160L).toInt() % 5) + 1,
            )
        }
        if (_uiState.value.isPlaying) {
            val st = _uiState.value
            audioEngine.stopVoiceClips()
            startVoiceClipsAtPlayhead(st.activeScene, clamped)
            startBgmForPlayback(st.globalPlayheadMs)
        }
    }

    fun seekToShotAndTime(globalShotIndex: Int, localMs: Long) {
        val st = _uiState.value
        val scenes = st.project.scenes
        if (scenes.isEmpty()) return
        val safeIdx = globalShotIndex.coerceIn(0, scenes.lastIndex)
        val targetScene = scenes[safeIdx]
        val clamped = localMs.coerceIn(0L, targetScene.durationMs.coerceAtLeast(500L))
        val shotChanged = safeIdx != st.activeSceneIndex
        cancelPresetPreview()
        firedSfxIds.clear()
        firedVoiceClipIds.clear()
        targetScene.sfxEvents.forEach { ev ->
            if (ev.timeMs < clamped) firedSfxIds.add(ev.id)
        }
        if (shotChanged && (st.isPlaying || st.isPreviewingAudio || st.isPreviewingBgm)) {
            audioEngine.stopPlayback()
            audioEngine.stopBgm()
            audioEngine.stopAllSfx()
        }
        val firstClipId = targetScene.effectiveVoiceClips().firstOrNull()?.id
        _uiState.update {
            it.copy(
                activeSceneIndex = safeIdx,
                selectedCharId = if (shotChanged) {
                    targetScene.characters.firstOrNull { ch -> ch.id == it.selectedCharId }?.id
                        ?: targetScene.characters.firstOrNull()?.id
                } else {
                    it.selectedCharId
                },
                selectedStickerId = if (shotChanged) null else it.selectedStickerId,
                selectedVoiceClipId = if (shotChanged) firstClipId else it.selectedVoiceClipId,
                playheadMs = clamped,
                animTimeSec = clamped / 1000f,
                boilSeed = ((clamped / 160L).toInt() % 5) + 1,
                isPlaying = if (shotChanged) false else it.isPlaying,
                isPreviewingAudio = if (shotChanged) false else it.isPreviewingAudio,
                previewingVoiceClipId = if (shotChanged) null else it.previewingVoiceClipId,
                isPreviewingBgm = if (shotChanged) false else it.isPreviewingBgm,
                waveformBars = if (shotChanged) {
                    (firstClipId?.let { id -> audioEnvelopes[id]?.waveformBars }
                        ?: audioEnvelopes[targetScene.id]?.waveformBars) ?: emptyList()
                } else it.waveformBars,
            )
        }
        if (shotChanged) {
            loadBgForScene(targetScene)
        }
    }

    fun toggleAutoKeyframe() {
        _uiState.update {
            val next = !it.autoKeyframe
            it.copy(
                autoKeyframe = next,
            )
        }
    }

    fun setSelectedEasing(easing: KeyframeEasing) {
        _uiState.update { it.copy(selectedEasing = easing) }
        val st = _uiState.value
        val chId = st.selectedCharacter?.id ?: return
        val near = st.activeScene.cues.firstOrNull {
            it.characterId == chId && abs(it.timeMs - st.playheadMs) <= 160L
        }
        if (near != null) {
            updateActiveScene { sc ->
                sc.copy(cues = sc.cues.map { if (it.id == near.id) it.copy(easing = easing) else it })
            }
        }
    }

    fun toggleKeyframeAtPlayhead() {
        val st = _uiState.value
        val chId = st.selectedCharacter?.id ?: run {
            _uiState.update { it.copy(statusToast = "Tambahkan tokoh dulu di tab Tokoh.") }
            return
        }
        val existing = st.activeScene.cues.firstOrNull {
            (it.characterId == null || it.characterId == chId) &&
                abs(it.timeMs - st.playheadMs) <= 160L
        }
        if (existing != null) {
            removeCue(existing.id)
        } else {
            addCueAtPlayhead()
        }
    }

    fun jumpPrevKeyframe() {
        val st = _uiState.value
        val prev = st.activeScene.cues.filter { it.timeMs < st.playheadMs - 100L }.maxByOrNull { it.timeMs }
        seekTo(prev?.timeMs ?: 0L)
    }

    fun jumpNextKeyframe() {
        val st = _uiState.value
        val next = st.activeScene.cues.filter { it.timeMs > st.playheadMs + 100L }.minByOrNull { it.timeMs }
        seekTo(next?.timeMs ?: st.activeScene.durationMs)
    }

    fun addCueAtPlayhead() {
        val st = _uiState.value
        val selected = st.selectedCharacter ?: return
        val effScene = st.effectiveSceneForStage
        val ch = effScene.characters.firstOrNull { it.id == selected.id } ?: selected
        val basePose = if (ch.anim == AnimPreset.NONE) {
            ch.pose
        } else {
            RigAnimator.evaluate(ch, st.animTimeSec * st.activeScene.animSpeed * ch.animSpeed).pose
        }
        upsertKeyframeForCharacter(st.playheadMs, ch.copy(pose = basePose), effScene, st.selectedEasing)
    }

    private fun upsertKeyframeForCharacter(
        timeMs: Long,
        char: CharacterState,
        scene: SceneState,
        easing: KeyframeEasing = _uiState.value.selectedEasing,
    ) = updateActiveScene { sc -> upsertCharacterKeyframeInScene(sc, timeMs, char, scene, easing) }

    fun removeCue(cueId: String) = updateActiveScene { sc -> sc.copy(cues = sc.cues.filterNot { it.id == cueId }) }

    // ---- Audio Upload & Live Mic Recording (Per-Character VoiceClips) ----

    private fun currentDialogTargetCharId(st: StudioUiState): String? {
        return if (st.dialogTargetAll && st.activeScene.characters.size > 1) null
        else st.selectedCharacter?.id
    }

    private fun addVoiceClipToActiveScene(
        file: File,
        name: String,
        env: AudioEnvelope,
        targetCharId: String?,
        startMs: Long,
    ) {
        val newClip = VoiceClip(
            characterId = targetCharId,
            path = file.absolutePath,
            name = name,
            startMs = startMs.coerceAtLeast(0L),
            durationMs = env.durationMs.coerceAtLeast(500L),
            volume = 1.0f,
        )
        audioEnvelopes[newClip.id] = env
        val sceneId = _uiState.value.activeScene.id
        updateActiveScene { raw ->
            val sc = raw.materializeVoiceClips()
            val updatedClips = (sc.voiceClips + newClip).sortedBy { it.startMs }
            val neededDurMs = (newClip.startMs + newClip.durationMs).coerceIn(1500L, 120_000L)
            sc.copy(
                voiceClips = updatedClips,
                durationMs = maxOf(sc.durationMs, neededDurMs),
            )
        }
        _uiState.update {
            it.copy(
                selectedVoiceClipId = newClip.id,
                waveformBars = env.waveformBars,
                waveformMap = it.waveformMap + (sceneId to env.waveformBars),
                voiceWaveformMap = it.voiceWaveformMap + (newClip.id to env.waveformBars),
            )
        }
    }

    fun selectVoiceClip(clipId: String?, seekToClip: Boolean = false) {
        val st = _uiState.value
        val clip = st.activeScene.effectiveVoiceClips().firstOrNull { it.id == clipId }
        _uiState.update {
            it.copy(
                selectedVoiceClipId = clipId,
                selectedCharId = clip?.characterId ?: it.selectedCharId,
                dialogTargetAll = clip != null && clip.characterId == null && it.activeScene.characters.size > 1,
                waveformBars = clipId?.let { id -> audioEnvelopes[id]?.waveformBars } ?: it.waveformBars,
            )
        }
        if (seekToClip && clip != null) {
            seekTo(clip.startMs)
        }
    }

    fun removeVoiceClip(clipId: String) {
        audioEngine.stopPlayback()
        audioEnvelopes.remove(clipId)
        val sceneId = _uiState.value.activeScene.id
        var nextClipId: String? = null
        updateActiveScene { raw ->
            val sc = if (clipId.startsWith(com.example.model.LEGACY_VOICE_CLIP_PREFIX)) {
                raw.copy(audioPath = null, audioName = null, audioDurationMs = 0L, voiceClips = emptyList())
            } else {
                raw.materializeVoiceClips().let { mat ->
                    val kept = mat.voiceClips.filterNot { it.id == clipId }
                    nextClipId = kept.firstOrNull()?.id
                    mat.copy(voiceClips = kept)
                }
            }
            sc
        }
        _uiState.update {
            val nextBars = nextClipId?.let { id -> audioEnvelopes[id]?.waveformBars } ?: emptyList()
            it.copy(
                selectedVoiceClipId = nextClipId,
                waveformBars = nextBars,
                waveformMap = if (nextClipId == null) it.waveformMap - sceneId else it.waveformMap + (sceneId to nextBars),
                voiceWaveformMap = it.voiceWaveformMap - clipId,
                isPreviewingAudio = false,
                previewingVoiceClipId = null,
                liveMouth = null,
                liveCharMouths = emptyMap(),
                liveCharNodYs = emptyMap(),
                liveMicLevel = 0f,
            )
        }
    }

    fun moveVoiceClipStart(clipId: String, newStartMs: Long) {
        val clamped = newStartMs.coerceIn(0L, 119_500L)
        updateActiveScene { raw ->
            val sc = raw.materializeVoiceClips()
            val targetId = if (clipId.startsWith(com.example.model.LEGACY_VOICE_CLIP_PREFIX)) {
                sc.voiceClips.firstOrNull()?.id ?: return@updateActiveScene sc
            } else clipId
            val updated = sc.voiceClips.map { vc ->
                if (vc.id == targetId) vc.copy(startMs = clamped) else vc
            }.sortedBy { it.startMs }
            val maxEnd = updated.maxOfOrNull { it.startMs + it.durationMs } ?: sc.durationMs
            sc.copy(
                voiceClips = updated,
                durationMs = maxOf(sc.durationMs, maxEnd.coerceIn(1500L, 120_000L)),
            )
        }
    }

    fun reassignVoiceClipCharacter(clipId: String, characterId: String?) {
        updateActiveScene { raw ->
            val sc = raw.materializeVoiceClips()
            val targetId = if (clipId.startsWith(com.example.model.LEGACY_VOICE_CLIP_PREFIX)) {
                sc.voiceClips.firstOrNull()?.id ?: return@updateActiveScene sc
            } else clipId
            val updated = sc.voiceClips.map { vc ->
                if (vc.id == targetId) vc.copy(characterId = characterId) else vc
            }
            sc.copy(voiceClips = updated)
        }
        _uiState.update {
            it.copy(
                selectedCharId = characterId ?: it.selectedCharId,
                dialogTargetAll = characterId == null && it.activeScene.characters.size > 1,
            )
        }
    }

    fun setVoiceClipVolume(clipId: String, volume: Float) {
        val v = volume.coerceIn(0f, 1.5f)
        updateActiveScene { raw ->
            val sc = raw.materializeVoiceClips()
            val targetId = if (clipId.startsWith(com.example.model.LEGACY_VOICE_CLIP_PREFIX)) {
                sc.voiceClips.firstOrNull()?.id ?: return@updateActiveScene sc
            } else clipId
            sc.copy(
                voiceClips = sc.voiceClips.map { vc ->
                    if (vc.id == targetId) vc.copy(volume = v) else vc
                },
            )
        }
    }

    fun importAudioUri(uri: Uri) {
        val st = _uiState.value
        val sceneId = st.activeScene.id
        val targetCharId = currentDialogTargetCharId(st)
        val insertMs = st.playheadMs
        viewModelScope.launch {
            val copied = audioEngine.copyAudioUriToInternal(uri, sceneId)
            if (copied == null) {
                _uiState.update { it.copy(statusToast = "Gagal membuka file audio") }
                return@launch
            }
            val (file, name) = copied
            val env = audioEngine.analyzeAudioFile(file.absolutePath)
            addVoiceClipToActiveScene(file, name, env, targetCharId, insertMs)
        }
    }

    fun clearAudio() {
        val selectedId = _uiState.value.selectedVoiceClip?.id
        if (selectedId != null) {
            removeVoiceClip(selectedId)
            return
        }
        val sceneId = _uiState.value.activeScene.id
        audioEngine.stopPlayback()
        audioEnvelopes.remove(sceneId)
        updateActiveScene { sc -> sc.copy(audioPath = null, audioName = null, audioDurationMs = 0L, voiceClips = emptyList()) }
        _uiState.update {
            it.copy(
                selectedVoiceClipId = null,
                waveformBars = emptyList(),
                waveformMap = it.waveformMap - sceneId,
                isPreviewingAudio = false,
                previewingVoiceClipId = null,
                liveMouth = null,
                liveCharMouths = emptyMap(),
                liveCharNodYs = emptyMap(),
                liveMicLevel = 0f,
            )
        }
    }

    fun toggleAudioPreview(clipId: String? = null) {
        val st = _uiState.value
        val targetClip = if (clipId != null) {
            st.activeScene.effectiveVoiceClips().firstOrNull { it.id == clipId }
        } else {
            st.selectedVoiceClip
        } ?: return
        if (st.isRecording) return
        if (st.isPreviewingAudio && st.previewingVoiceClipId == targetClip.id) {
            audioEngine.stopPlayback()
            _uiState.update { it.copy(isPreviewingAudio = false, previewingVoiceClipId = null) }
            return
        }
        if (st.isPlaying) audioEngine.pausePlayback()
        _uiState.update {
            it.copy(
                isPlaying = false,
                isPreviewingAudio = true,
                previewingVoiceClipId = targetClip.id,
                selectedVoiceClipId = targetClip.id,
            )
        }
        audioEngine.playFile(targetClip.path, 0L, (st.activeScene.voiceVolume * targetClip.volume).coerceIn(0f, 1f)) {
            _uiState.update { it.copy(isPreviewingAudio = false, previewingVoiceClipId = null) }
        }
    }

    fun setSpeakerMode(charId: String?) {
        _uiState.update {
            it.copy(
                selectedCharId = charId ?: it.selectedCharId,
                dialogTargetAll = charId == null && it.activeScene.characters.size > 1,
            )
        }
        updateActiveScene { sc ->
            sc.copy(
                characters = sc.characters.map { c ->
                    c.copy(lipSyncEnabled = if (charId == null) true else c.id == charId)
                },
            )
        }
    }

    fun toggleRecording() {
        if (_uiState.value.isRecording) {
            stopRecording()
        } else {
            if (_uiState.value.isPlaying) stopPlayback()
            if (_uiState.value.isPreviewingAudio) {
                audioEngine.stopPlayback()
                _uiState.update { it.copy(isPreviewingAudio = false, previewingVoiceClipId = null) }
            }
            val st = _uiState.value
            val sceneId = st.activeScene.id
            val targetCharId = currentDialogTargetCharId(st)
            recordingTargetCharId = targetCharId
            recordingStartMs = st.playheadMs
            val started = audioEngine.startRecording(sceneId) { rms, zcr ->
                val cur = _uiState.value
                val sens = cur.activeScene.lipSensitivity
                val vol = (rms * sens).coerceIn(0f, 1f)
                val targetAnim = cur.activeScene.characters.firstOrNull { it.id == targetCharId }?.anim
                    ?: cur.selectedCharacter?.anim ?: AnimPreset.NONE
                val mouth = RigAnimator.solveLipSyncMouth(vol, zcr, targetAnim)
                val nodY = if (cur.activeScene.headNodOnTalk) vol * 6f else 0f
                val mouthMap = if (targetCharId != null) {
                    mapOf(targetCharId to mouth)
                } else {
                    cur.activeScene.characters.associate { it.id to mouth }
                }
                val nodMap = if (targetCharId != null) {
                    mapOf(targetCharId to nodY)
                } else {
                    cur.activeScene.characters.associate { it.id to nodY }
                }
                _uiState.update {
                    it.copy(
                        liveMicLevel = vol,
                        liveMouth = mouth,
                        liveNodY = nodY,
                        liveCharMouths = mouthMap,
                        liveCharNodYs = nodMap,
                    )
                }
            }
            _uiState.update {
                if (started) it.copy(isRecording = true)
                else it.copy(statusToast = "Tidak bisa akses mikrofon")
            }
        }
    }

    private var recordingTargetCharId: String? = null
    private var recordingStartMs: Long = 0L

    fun stopRecording() {
        val targetCharId = recordingTargetCharId
        val startMs = recordingStartMs
        val charName = _uiState.value.activeScene.characters.firstOrNull { it.id == targetCharId }?.name
        val file = audioEngine.stopRecording()
        _uiState.update {
            it.copy(
                isRecording = false,
                liveMicLevel = 0f,
                liveMouth = null,
                liveNodY = 0f,
                liveCharMouths = emptyMap(),
                liveCharNodYs = emptyMap(),
            )
        }
        if (file != null) {
            viewModelScope.launch {
                val env = audioEngine.analyzeAudioFile(file.absolutePath)
                val clipLabel = if (charName != null) "Dub $charName" else "Rekaman Dubbing"
                addVoiceClipToActiveScene(file, clipLabel, env, targetCharId, startMs)
            }
        }
    }

    fun cleanVoiceAi(clipId: String? = null) {
        val st = _uiState.value
        val scene = st.activeScene
        val targetClip = scene.effectiveVoiceClips().firstOrNull { it.id == (clipId ?: st.selectedVoiceClipId) }
            ?: scene.effectiveVoiceClips().firstOrNull()
            ?: return
        val rawPath = targetClip.path
        stopPlayback()
        _uiState.update { it.copy(statusToast = "Membersihkan suara...") }
        viewModelScope.launch {
            val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val source = audioEngine.resolveVoiceSource(rawPath) ?: return@withContext null
                runCatching { com.example.audio.VoiceCleanup.aiClean(source) }.getOrNull()
            }
            if (file == null || _uiState.value.activeScene.effectiveVoiceClips().none { it.path == rawPath }) {
                _uiState.update { it.copy(statusToast = "Suara tidak dibersihkan.") }
                return@launch
            }
            val env = audioEngine.analyzeAudioFile(file.absolutePath)
            var updatedClipId = targetClip.id
            updateActiveScene { raw ->
                if (raw.id != scene.id) return@updateActiveScene raw
                val sc = raw.materializeVoiceClips()
                val match = sc.voiceClips.firstOrNull { it.id == targetClip.id }
                    ?: sc.voiceClips.firstOrNull { it.path == rawPath }
                    ?: return@updateActiveScene sc
                updatedClipId = match.id
                sc.copy(
                    voiceClips = sc.voiceClips.map { vc ->
                        if (vc.id == match.id) vc.copy(path = file.absolutePath) else vc
                    },
                )
            }
            audioEnvelopes[updatedClipId] = env
            _uiState.update {
                it.copy(
                    selectedVoiceClipId = updatedClipId,
                    waveformBars = env.waveformBars,
                    waveformMap = it.waveformMap + (scene.id to env.waveformBars),
                    voiceWaveformMap = it.voiceWaveformMap + (updatedClipId to env.waveformBars),
                    statusToast = "Suara dibersihkan",
                )
            }
        }
    }

    fun applyVoiceEffect(mode: Int, clipId: String? = null) {
        val st = _uiState.value
        val scene = st.activeScene
        val targetClip = scene.effectiveVoiceClips().firstOrNull { it.id == (clipId ?: st.selectedVoiceClipId) }
            ?: scene.effectiveVoiceClips().firstOrNull()
            ?: return
        val rawPath = targetClip.path
        stopPlayback()
        _uiState.update { it.copy(statusToast = if (mode == 0) "Mengembalikan suara..." else "Menerapkan efek suara...") }
        viewModelScope.launch {
            val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val source = audioEngine.resolveVoiceSource(rawPath) ?: return@withContext null
                runCatching { com.example.audio.VoiceCleanup.applyEffect(source, mode) }.getOrNull()
            }
            if (file == null || _uiState.value.activeScene.effectiveVoiceClips().none { it.path == rawPath }) {
                _uiState.update { it.copy(statusToast = "Efek suara gagal diterapkan.") }
                return@launch
            }
            val env = audioEngine.analyzeAudioFile(file.absolutePath)
            var updatedClipId = targetClip.id
            updateActiveScene { raw ->
                if (raw.id != scene.id) return@updateActiveScene raw
                val sc = raw.materializeVoiceClips()
                val match = sc.voiceClips.firstOrNull { it.id == targetClip.id }
                    ?: sc.voiceClips.firstOrNull { it.path == rawPath }
                    ?: return@updateActiveScene sc
                updatedClipId = match.id
                sc.copy(
                    voiceClips = sc.voiceClips.map { vc ->
                        if (vc.id == match.id) vc.copy(path = file.absolutePath) else vc
                    },
                )
            }
            audioEnvelopes[updatedClipId] = env
            _uiState.update {
                it.copy(
                    selectedVoiceClipId = updatedClipId,
                    waveformBars = env.waveformBars,
                    waveformMap = it.waveformMap + (scene.id to env.waveformBars),
                    voiceWaveformMap = it.voiceWaveformMap + (updatedClipId to env.waveformBars),
                    statusToast = null,
                )
            }
        }
    }

    // ---- Audio Tab: Saved Audio Library (SFX & BGM from device), & Mixer ----

    private fun resolveSfxEventPath(event: SfxEvent): String? =
        event.customPath?.takeIf { it.isNotBlank() && File(it).exists() }

    private fun resolveBgmPath(project: ProjectData): String? =
        project.bgmPath?.takeIf { project.bgmPreset == BgmPreset.CUSTOM && File(it).exists() }

    private suspend fun persistAudioLibrary() {
        val st = _uiState.value
        AudioLibraryStore.saveAll(getApplication(), st.savedSfxLibrary + st.savedBgmLibrary)
    }

    private fun startBgmForPlayback(globalStartMs: Long) {
        val proj = _uiState.value.project
        if (proj.bgmPreset != BgmPreset.CUSTOM || proj.bgmVolume <= 0.001f) {
            audioEngine.stopBgm()
            return
        }
        val path = resolveBgmPath(proj)
        if (path == null) {
            audioEngine.stopBgm()
            return
        }
        viewModelScope.launch {
            if (_uiState.value.isPlaying || _uiState.value.isPreviewingBgm) {
                audioEngine.playBgm(path, globalStartMs, proj.bgmVolume, loop = true)
            }
        }
    }

    fun previewSavedSfx(item: SavedAudioItem) {
        if (!File(item.path).exists()) {
            _uiState.update { it.copy(statusToast = "File SFX tidak ditemukan.") }
            return
        }
        _uiState.update { it.copy(lastPlayedSfxId = item.id) }
        audioEngine.playSfx(item.path, _uiState.value.activeScene.sfxVolume)
    }

    fun addSavedSfxAtPlayhead(item: SavedAudioItem) {
        if (!File(item.path).exists()) {
            _uiState.update { it.copy(statusToast = "File SFX tidak ditemukan.") }
            return
        }
        val st = _uiState.value
        val ev = SfxEvent(
            id = UUID.randomUUID().toString(),
            preset = SfxPreset.CUSTOM,
            label = item.name,
            timeMs = st.playheadMs.coerceIn(0L, st.activeScene.durationMs),
            customPath = item.path,
            volume = 1.0f,
        )
        updateActiveScene { sc ->
            sc.copy(sfxEvents = (sc.sfxEvents + ev).sortedBy { it.timeMs })
        }
        firedSfxIds.add(ev.id)
        _uiState.update {
            it.copy(
                lastPlayedSfxId = item.id,
            )
        }
        audioEngine.playSfx(item.path, st.activeScene.sfxVolume)
    }

    fun previewSfxEvent(event: SfxEvent) {
        val path = resolveSfxEventPath(event) ?: return
        audioEngine.playSfx(path, event.volume * _uiState.value.activeScene.sfxVolume)
    }

    fun importCustomSfxUri(uri: Uri) {
        viewModelScope.launch {
            val copied = audioEngine.copySfxUriToInternal(uri)
            if (copied == null) {
                _uiState.update { it.copy(statusToast = "Gagal membuka file SFX.") }
                return@launch
            }
            val (file, name) = copied
            val durationMs = audioEngine.getAudioDurationMs(file)
            val cleanLabel = name.substringBeforeLast('.').take(24).ifBlank { "SFX" }
            val savedItem = SavedAudioItem(
                id = UUID.randomUUID().toString(),
                kind = AudioLibraryKind.SFX,
                name = cleanLabel,
                path = file.absolutePath,
                durationMs = durationMs,
            )
            val st = _uiState.value
            val ev = SfxEvent(
                id = UUID.randomUUID().toString(),
                preset = SfxPreset.CUSTOM,
                label = cleanLabel,
                timeMs = st.playheadMs.coerceIn(0L, st.activeScene.durationMs),
                customPath = file.absolutePath,
                volume = 1.0f,
            )
            _uiState.update { state ->
                state.copy(
                    savedSfxLibrary = listOf(savedItem) + state.savedSfxLibrary,
                    lastPlayedSfxId = savedItem.id,
                )
            }
            persistAudioLibrary()
            updateActiveScene { sc ->
                sc.copy(sfxEvents = (sc.sfxEvents + ev).sortedBy { it.timeMs })
            }
            firedSfxIds.add(ev.id)
            audioEngine.playSfx(file.absolutePath, st.activeScene.sfxVolume)
        }
    }

    fun deleteSavedSfx(item: SavedAudioItem) {
        viewModelScope.launch {
            _uiState.update { st ->
                val cleanedScenes = st.project.scenes.map { sc ->
                    sc.copy(sfxEvents = sc.sfxEvents.filterNot { it.customPath == item.path })
                }
                st.copy(
                    savedSfxLibrary = st.savedSfxLibrary.filterNot { it.id == item.id },
                    lastPlayedSfxId = if (st.lastPlayedSfxId == item.id) null else st.lastPlayedSfxId,
                    project = st.project.copy(scenes = cleanedScenes),
                )
            }
            persistAudioLibrary()
            scheduleAutoSave()
            AudioLibraryStore.deleteAudioFile(item.path)
        }
    }

    fun removeSfxEvent(eventId: String) {
        firedSfxIds.remove(eventId)
        updateActiveScene { sc -> sc.copy(sfxEvents = sc.sfxEvents.filterNot { it.id == eventId }) }
    }

    fun setVoiceVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        audioEngine.setVoiceVolume(v)
        updateActiveScene { it.copy(voiceVolume = v) }
    }

    fun setSfxVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        updateActiveScene { it.copy(sfxVolume = v) }
    }

    fun selectSavedBgm(item: SavedAudioItem) {
        if (!File(item.path).exists()) {
            _uiState.update { it.copy(statusToast = "File musik tidak ditemukan.") }
            return
        }
        val st = _uiState.value
        _uiState.update {
            it.copy(
                project = it.project.copy(
                    bgmPreset = BgmPreset.CUSTOM,
                    bgmPath = item.path,
                    bgmName = item.name,
                ),
                isPreviewingBgm = true,
            )
        }
        scheduleAutoSave()
        audioEngine.playBgm(
            item.path,
            if (st.isPlaying) st.globalPlayheadMs else 0L,
            _uiState.value.project.bgmVolume,
            loop = true,
        )
    }

    fun importBgmUri(uri: Uri) {
        viewModelScope.launch {
            val copied = audioEngine.copyBgmUriToInternal(uri)
            if (copied == null) {
                _uiState.update { it.copy(statusToast = "Gagal membuka file musik.") }
                return@launch
            }
            val (file, name) = copied
            val durationMs = audioEngine.getAudioDurationMs(file)
            val cleanName = name.substringBeforeLast('.').take(28).ifBlank { "Musik" }
            val savedItem = SavedAudioItem(
                id = UUID.randomUUID().toString(),
                kind = AudioLibraryKind.BGM,
                name = cleanName,
                path = file.absolutePath,
                durationMs = durationMs,
            )
            _uiState.update { st ->
                val proj = st.project.copy(
                    bgmPreset = BgmPreset.CUSTOM,
                    bgmPath = file.absolutePath,
                    bgmName = cleanName,
                )
                st.copy(
                    savedBgmLibrary = listOf(savedItem) + st.savedBgmLibrary,
                    project = proj,
                    isPreviewingBgm = true,
                )
            }
            persistAudioLibrary()
            scheduleAutoSave()
            audioEngine.playBgm(file.absolutePath, 0L, _uiState.value.project.bgmVolume, loop = true)
        }
    }

    fun deleteSavedBgm(item: SavedAudioItem) {
        val wasActive = _uiState.value.project.bgmPath == item.path
        if (wasActive) {
            audioEngine.stopBgm()
        }
        viewModelScope.launch {
            _uiState.update { st ->
                val updatedProject = if (st.project.bgmPath == item.path) {
                    st.project.copy(bgmPreset = BgmPreset.NONE, bgmPath = null, bgmName = null)
                } else {
                    st.project
                }
                st.copy(
                    savedBgmLibrary = st.savedBgmLibrary.filterNot { it.id == item.id },
                    project = updatedProject,
                    isPreviewingBgm = if (wasActive) false else st.isPreviewingBgm,
                )
            }
            persistAudioLibrary()
            scheduleAutoSave()
            AudioLibraryStore.deleteAudioFile(item.path)
        }
    }

    fun clearBgm() {
        audioEngine.stopBgm()
        _uiState.update { st ->
            st.copy(
                project = st.project.copy(bgmPreset = BgmPreset.NONE, bgmPath = null, bgmName = null),
                isPreviewingBgm = false,
            )
        }
        scheduleAutoSave()
    }

    fun setBgmVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        audioEngine.setBgmVolume(v)
        _uiState.update { st -> st.copy(project = st.project.copy(bgmVolume = v)) }
        scheduleAutoSave()
    }

    fun setBgmAutoDuck(enabled: Boolean) {
        _uiState.update { st ->
            st.copy(
                project = st.project.copy(bgmAutoDuck = enabled),
            )
        }
        scheduleAutoSave()
    }

    fun toggleBgmPreview() {
        val st = _uiState.value
        val path = resolveBgmPath(st.project) ?: return
        if (st.isPreviewingBgm) {
            audioEngine.stopBgm()
            _uiState.update { it.copy(isPreviewingBgm = false) }
            return
        }
        if (st.isPlaying) {
            audioEngine.pausePlayback()
            _uiState.update { it.copy(isPlaying = false) }
        }
        _uiState.update { it.copy(isPreviewingBgm = true) }
        audioEngine.playBgm(path, 0L, _uiState.value.project.bgmVolume, loop = true)
    }

    // ---- Rig, Character, Face Controls ----

    fun selectCharacter(id: String) = _uiState.update { it.copy(selectedCharId = id, selectedStickerId = null, selectedCaption = false) }

    fun setView(view: RigView) {
        updateSelectedChar { c ->
            c.copy(view = view, pose = if (c.anim == AnimPreset.NONE) RigAnimator.restPose(view, c.bodyStyle) else c.pose)
        }
    }

    fun setBodyStyle(style: BodyStyle) {
        updateSelectedChar { c ->
            c.copy(
                bodyStyle = style,
                pose = if (c.anim == AnimPreset.NONE) RigAnimator.restPose(c.view, style) else c.pose,
            )
        }
    }

    private fun cancelPresetPreview() {
        presetPreviewJob?.cancel()
        presetPreviewJob = null
    }

    private fun startPresetPreview(anim: AnimPreset) {
        cancelPresetPreview()
        if (anim == AnimPreset.NONE) {
            _uiState.update { it.copy(animTimeSec = it.playheadMs / 1000f) }
            return
        }
        val baseTime = previewTimeForPreset(anim)
        _uiState.update { it.copy(animTimeSec = baseTime) }
        presetPreviewJob = viewModelScope.launch {
            val startMs = System.currentTimeMillis()
            while (System.currentTimeMillis() - startMs < 1400L) {
                if (_uiState.value.isPlaying) return@launch
                val elapsedSec = (System.currentTimeMillis() - startMs) / 1000f
                val boil = ((System.currentTimeMillis() / 160L).toInt() % 5) + 1
                _uiState.update { it.copy(animTimeSec = elapsedSec, boilSeed = boil) }
                delay(16L)
            }
            if (!_uiState.value.isPlaying) {
                _uiState.update { it.copy(animTimeSec = baseTime) }
            }
        }
    }

    fun setAnim(anim: AnimPreset) {
        val st = _uiState.value
        val targetId = st.selectedCharacter?.id ?: return
        val playhead = st.playheadMs
        updateActiveScene { sc ->
            val updatedChars = sc.characters.map { c -> if (c.id == targetId) c.copy(anim = anim) else c }
            val activeCueIdx = sc.cues
                .withIndex()
                .filter { it.value.characterId == targetId && it.value.timeMs <= playhead && it.value.anim != null }
                .maxByOrNull { it.value.timeMs }
                ?.index
            val updatedCues = if (activeCueIdx != null) {
                sc.cues.mapIndexed { idx, cue -> if (idx == activeCueIdx) cue.copy(anim = anim) else cue }
            } else sc.cues
            sc.copy(characters = updatedChars, cues = updatedCues)
        }
        if (!st.isPlaying) startPresetPreview(anim)
    }

    fun resetPose() {
        cancelPresetPreview()
        val st = _uiState.value
        val targetId = st.selectedCharacter?.id ?: return
        val playhead = st.playheadMs
        updateActiveScene { sc ->
            val updatedChars = sc.characters.map { c ->
                if (c.id == targetId) c.copy(anim = AnimPreset.NONE, pose = RigAnimator.restPose(c.view, c.bodyStyle)) else c
            }
            val activeCueIdx = sc.cues
                .withIndex()
                .filter { it.value.characterId == targetId && it.value.timeMs <= playhead && (it.value.anim != null || it.value.pose != null) }
                .maxByOrNull { it.value.timeMs }
                ?.index
            val updatedCues = if (activeCueIdx != null) {
                val targetChar = updatedChars.firstOrNull { it.id == targetId }
                sc.cues.mapIndexed { idx, cue ->
                    if (idx == activeCueIdx && targetChar != null) cue.copy(anim = AnimPreset.NONE, pose = targetChar.pose) else cue
                }
            } else sc.cues
            sc.copy(characters = updatedChars, cues = updatedCues)
        }
    }

    // ---- Library Pose & Ekspresi ----

    fun saveCurrentPose() {
        val st = _uiState.value
        val targetId = st.selectedCharacter?.id ?: return
        val scene = st.effectiveSceneForStage
        val c = scene.characters.firstOrNull { it.id == targetId } ?: return
        val item = capturePose(c, st.animTimeSec * scene.animSpeed * c.animSpeed, nextPoseName(st.savedPoses))
        persistPoses(listOf(item) + st.savedPoses, "${item.name} disimpan")
    }

    fun applySavedPose(item: SavedPose) {
        cancelPresetPreview()
        val st = _uiState.value
        val targetId = st.selectedCharacter?.id ?: return
        val effScene = st.effectiveSceneForStage
        val current = effScene.characters.firstOrNull { it.id == targetId } ?: return
        val posed = applyPoseToCharacter(item, current)
        val playhead = st.playheadMs
        val recordKf = st.autoKeyframe &&
            (playhead > 0L || st.activeScene.cues.any { it.characterId == targetId && it.pose != null })
        recordUndoSnapshot(force = true)
        updateActiveScene { sc ->
            if (recordKf) {
                upsertCharacterKeyframeInScene(sc, playhead, posed, effScene, st.selectedEasing)
            } else {
                val chars = sc.characters.map { c ->
                    if (c.id == targetId) applyPoseToCharacter(item, c) else c
                }
                val activeCueId = sc.cues
                    .filter { it.characterId == targetId && it.timeMs <= playhead && it.pose != null }
                    .maxByOrNull { it.timeMs }
                    ?.id
                val cues = sc.cues.map { cue ->
                    if (cue.id == activeCueId) {
                        cue.copy(
                            anim = AnimPreset.NONE,
                            pose = posed.pose,
                            brow = posed.brow,
                            mouth = posed.mouth,
                            eyeScaleY = posed.eyeScaleY,
                            pupilX = posed.pupilX,
                            pupilY = posed.pupilY,
                        )
                    } else {
                        cue
                    }
                }
                sc.copy(characters = chars, cues = cues)
            }
        }
    }

    fun deleteSavedPose(id: String) {
        persistPoses(_uiState.value.savedPoses.filterNot { it.id == id }, "Pose dihapus")
    }

    private fun persistPoses(poses: List<SavedPose>, toast: String) {
        _uiState.update { it.copy(savedPoses = poses, statusToast = toast) }
        viewModelScope.launch {
            PoseLibraryStore.saveAll(getApplication(), _uiState.value.savedPoses)
        }
    }

    private fun applyFaceCueUpdate(
        brow: BrowMode? = null,
        mouth: MouthShape? = null,
        eyeScaleY: Float? = null,
        pupilX: Float? = null,
        pupilY: Float? = null,
    ) {
        val st = _uiState.value
        val targetId = st.selectedCharacter?.id ?: return
        val playhead = st.playheadMs
        val recordKf = st.autoKeyframe && playhead > 160L
        val easing = st.selectedEasing
        updateActiveScene { sc ->
            applyFaceCueToScene(sc, targetId, playhead, recordKf, easing, brow, mouth, eyeScaleY, pupilX, pupilY)
        }
    }

    fun lookAt(x: Float, y: Float) = applyFaceCueUpdate(pupilX = x, pupilY = y)
    fun setFaceOverride(brow: BrowMode, mouth: MouthShape) = applyFaceCueUpdate(brow = brow, mouth = mouth)
    fun setEyeScaleY(scaleY: Float) = applyFaceCueUpdate(eyeScaleY = scaleY)
    fun toggleAccessory(acc: AccessoryType) = updateSelectedChar { ch -> toggleAccessoryOnChar(ch, acc) }
    fun setHandProp(prop: HandPropType) = updateSelectedChar { it.copy(handProp = prop) }
    fun setPropOnLeftHand(left: Boolean) = updateSelectedChar { it.copy(propOnLeftHand = left) }
    fun setBodyColor(hex: Long) = updateSelectedChar { it.copy(bodyColorHex = hex) }

    fun setCharScale(scale: Float) {
        val clamped = scale.coerceIn(0.45f, 1.8f)
        val st = _uiState.value
        val selected = st.selectedCharacter ?: return
        val shouldRecordKf = st.autoKeyframe && st.activeScene.cues.isNotEmpty()
        updateSelectedChar { it.copy(scale = clamped) }
        if (shouldRecordKf) {
            val ch = st.effectiveSceneForStage.characters.firstOrNull { it.id == selected.id } ?: selected
            upsertKeyframeForCharacter(st.playheadMs, ch.copy(scale = clamped), st.effectiveSceneForStage)
        }
    }

    fun setOutlineEnabled(enabled: Boolean) = updateSelectedChar { it.copy(outlineEnabled = enabled) }
    fun setMeshStrength(value: Float) = updateSelectedChar { it.copy(meshStrength = value.coerceIn(0f, 2f)) }
    fun setOutlineWidth(width: Float) = updateSelectedChar { it.copy(outlineWidth = width.coerceIn(2f, 14f)) }
    fun setWithFeet(withFeet: Boolean) = updateSelectedChar { it.copy(withFeet = withFeet) }
    fun updateCharacterMorph(
        morph: com.example.model.BodyMorph,
        outlineEnabled: Boolean? = null,
        withFeet: Boolean? = null,
        bodyStyle: BodyStyle? = null,
    ) = updateSelectedChar { ch ->
        ch.copy(
            morph = morph,
            outlineEnabled = outlineEnabled ?: ch.outlineEnabled,
            withFeet = withFeet ?: ch.withFeet,
            bodyStyle = bodyStyle ?: ch.bodyStyle,
        )
    }
    fun setShowShadow(show: Boolean) = updateSelectedChar { it.copy(showShadow = show) }
    fun setRoughness(roughness: Float) = updateSelectedChar { it.copy(roughness = roughness.coerceIn(0f, 8f)) }
    fun setLineBoil(enabled: Boolean) = updateSelectedChar { it.copy(lineBoil = enabled) }
    fun setCharName(name: String) {
        val cleaned = name.trim().take(16)
        if (cleaned.isNotEmpty()) updateSelectedChar { it.copy(name = cleaned) }
    }
    fun setAnimSpeed(speed: Float) = updateSelectedChar { it.copy(animSpeed = speed.coerceIn(0.4f, 2.2f)) }
    fun setLipSensitivity(sens: Float) = updateActiveScene { it.copy(lipSensitivity = sens.coerceIn(0.4f, 2.6f)) }
    fun setHeadNod(enabled: Boolean) = updateActiveScene { it.copy(headNodOnTalk = enabled) }

    fun moveCharacter(charId: String, normX: Float, normY: Float) {
        val st = _uiState.value
        val clampedX = normX.coerceIn(0.08f, 0.92f)
        val clampedY = normY.coerceIn(0.35f, 0.98f)
        val shouldRecordKf = st.autoKeyframe && (st.playheadMs > 0L || st.activeScene.cues.any { it.characterId == charId && it.posX != null })
        updateActiveScene { sc ->
            sc.copy(characters = sc.characters.map { c -> if (c.id == charId) c.copy(posX = clampedX, posY = clampedY) else c })
        }
        if (shouldRecordKf) {
            val effScene = st.effectiveSceneForStage
            val target = effScene.characters.firstOrNull { it.id == charId } ?: return
            upsertKeyframeForCharacter(st.playheadMs, target.copy(posX = clampedX, posY = clampedY), effScene)
        }
    }

    fun dragRigHandle(handleId: String, localX: Float, localY: Float) {
        cancelPresetPreview()
        val st = _uiState.value
        val selected = st.selectedCharacter ?: return
        val effScene = st.effectiveSceneForStage
        val c = effScene.characters.firstOrNull { it.id == selected.id } ?: selected
        val updatedPose = computeDraggedPose(c, st.animTimeSec, st.activeScene.animSpeed, handleId, localX, localY)
        updateSelectedChar { it.copy(anim = AnimPreset.NONE, pose = updatedPose) }
        val shouldRecordKf = st.autoKeyframe && (st.playheadMs > 0L || st.activeScene.cues.any { it.characterId == c.id && it.pose != null })
        if (shouldRecordKf) {
            upsertKeyframeForCharacter(st.playheadMs, c.copy(anim = AnimPreset.NONE, pose = updatedPose), effScene)
        }
    }

    fun addCharacter() = addCharacter(BodyStyle.CLASSIC)

    fun addCharacter(bodyStyle: BodyStyle) {
        var added: CharacterState? = null
        _uiState.update { state ->
            val scenes = state.project.scenes.toMutableList()
            if (scenes.isEmpty()) return@update state
            val idx = state.activeSceneIndex.coerceIn(0, scenes.lastIndex)
            val current = scenes[idx].characters
            val newChar = buildNewCharacter(current, bodyStyle)
            added = newChar
            scenes[idx] = scenes[idx].copy(characters = current + newChar)
            state.copy(
                project = state.project.copy(scenes = scenes),
                selectedCharId = newChar.id,
                selectedStickerId = null,
                showHandles = true,
            )
        }
        if (added != null) {
            scheduleAutoSave()
        }
    }

    fun addCharacterFromTemplate(template: CustomCharacterTemplate) {
        recordUndoSnapshot(force = true)
        val sc = _uiState.value.activeScene
        val count = sc.characters.size
        val spawnPositions = listOf(0.50f, 0.28f, 0.72f, 0.38f, 0.62f, 0.20f, 0.80f)
        val newChar = template.character.copy(
            id = UUID.randomUUID().toString(),
            name = template.name.ifBlank { template.character.name },
            posX = spawnPositions[count % spawnPositions.size],
            posY = 0.85f,
            pose = RigAnimator.restPose(template.character.view, template.character.bodyStyle),
        )
        _uiState.update { state ->
            val scenes = state.project.scenes.toMutableList()
            if (scenes.isEmpty()) return@update state
            val idx = state.activeSceneIndex.coerceIn(0, scenes.lastIndex)
            scenes[idx] = scenes[idx].copy(characters = scenes[idx].characters + newChar)
            state.copy(
                project = state.project.copy(scenes = scenes),
                selectedCharId = newChar.id,
                selectedStickerId = null,
                showHandles = true,
            )
        }
        scheduleAutoSave()
    }

    fun moveCharacterLayer(charId: String, delta: Int) {
        updateActiveScene { sc ->
            val idx = sc.characters.indexOfFirst { it.id == charId }
            val target = idx + delta
            if (idx < 0 || target !in sc.characters.indices) return@updateActiveScene sc
            val list = sc.characters.toMutableList()
            val item = list.removeAt(idx)
            list.add(target, item)
            sc.copy(characters = list)
        }
    }

    fun moveStickerLayer(stickerId: String, delta: Int) {
        updateActiveScene { sc ->
            val idx = sc.stickers.indexOfFirst { it.id == stickerId }
            val target = idx + delta
            if (idx < 0 || target !in sc.stickers.indices) return@updateActiveScene sc
            val list = sc.stickers.toMutableList()
            val item = list.removeAt(idx)
            list.add(target, item)
            sc.copy(stickers = list)
        }
    }

    fun removeSelectedCharacter() {
        val sc = _uiState.value.activeScene
        val delId = _uiState.value.selectedCharacter?.id ?: return
        val remaining = sc.characters.filterNot { it.id == delId }
        updateActiveScene { it.copy(characters = remaining) }
        _uiState.update {
            it.copy(
                selectedCharId = remaining.firstOrNull()?.id,
                isEditingCharacter = false,
                showHandles = false,
            )
        }
    }

    // ---- Camera, VFX, Caption, Background ----

    enum class CameraMotionPreset(val label: String) {
        ZOOM_IN("Zoom In"),
        ZOOM_OUT("Zoom Out"),
        PAN_LR("Kiri→Kanan"),
        PAN_RL("Kanan→Kiri"),
        WHIP_ZOOM("Kaget!"),
        TILT_DRAMA("Miring"),
        FLOAT("Melayang"),
        DOLLY_DOWN("Atas→Bawah"),
    }

    fun setCameraMode(enabled: Boolean) {
        if (enabled) cancelCameraPreview()
        _uiState.update {
            it.copy(
                isCameraMode = enabled,
                selectedPropId = if (enabled) null else it.selectedPropId,
                selectedStickerId = if (enabled) null else it.selectedStickerId,
                selectedCaption = if (enabled) false else it.selectedCaption,
                showHandles = if (enabled) false else it.showHandles,
            )
        }
    }

    fun toggleCameraMode() {
        setCameraMode(!_uiState.value.isCameraMode)
    }

    fun transformCameraByStage(
        panDeltaXNorm: Float,
        panDeltaYNorm: Float,
        zoomFactor: Float,
        rotationDeltaDeg: Float,
    ) {
        val eff = _uiState.value.effectiveSceneForStage
        val nextZoom = (eff.camZoom * zoomFactor).coerceIn(0.85f, 2.6f)
        val nextX = (eff.camX - panDeltaXNorm / nextZoom).coerceIn(-0.5f, 0.5f)
        val nextY = (eff.camY - panDeltaYNorm / nextZoom).coerceIn(-0.4f, 0.4f)
        val nextTilt = (eff.camTilt + rotationDeltaDeg).coerceIn(-18f, 18f)
        applyCameraChange(eff.camera, nextZoom, nextX, nextY, nextTilt, forceCue = false)
    }

    fun setCamera(preset: CameraPreset) {
        val t = preset.toTransform()
        applyCameraChange(preset, t.zoom, t.x, t.y, t.tilt, forceCue = false)
    }

    fun focusCameraOnCharacter(charId: String) {
        val ch = _uiState.value.effectiveSceneForStage.characters.firstOrNull { it.id == charId } ?: return
        val targetX = (ch.posX - 0.5f).coerceIn(-0.5f, 0.5f)
        val targetY = ((ch.posY - 0.36f * ch.scale) - 0.5f).coerceIn(-0.4f, 0.4f)
        val preset = if (ch.posX < 0.45f) CameraPreset.CLOSE_LEFT else if (ch.posX > 0.55f) CameraPreset.CLOSE_RIGHT else CameraPreset.ZOOM_ACTIVE
        applyCameraChange(preset, 1.78f, targetX, targetY, 0f, forceCue = false)
    }

    fun focusCameraTwoShot() {
        val chars = _uiState.value.effectiveSceneForStage.characters
        if (chars.size < 2) {
            setCamera(CameraPreset.NORMAL)
            return
        }
        val midX = ((chars[0].posX + chars[1].posX) * 0.5f - 0.5f).coerceIn(-0.5f, 0.5f)
        val midY = (((chars[0].posY + chars[1].posY) * 0.5f - 0.34f) - 0.5f).coerceIn(-0.4f, 0.4f)
        val span = abs(chars[0].posX - chars[1].posX).coerceIn(0.15f, 0.9f)
        val zoom = (0.76f / span).coerceIn(1.05f, 1.65f)
        applyCameraChange(CameraPreset.ZOOM_ACTIVE, zoom, midX, midY, 0f, forceCue = false)
    }

    fun focusCameraTilt(tiltDeg: Float) {
        val eff = _uiState.value.effectiveSceneForStage
        val targetZoom = maxOf(eff.camZoom, 1.24f)
        val preset = if (tiltDeg < 0f) CameraPreset.CLOSE_LEFT else CameraPreset.CLOSE_RIGHT
        applyCameraChange(preset, targetZoom, eff.camX, eff.camY, tiltDeg.coerceIn(-18f, 18f), forceCue = false)
    }

    fun focusCameraDramatic() {
        val st = _uiState.value
        val ch = st.effectiveSceneForStage.characters.firstOrNull { it.id == st.selectedCharId }
            ?: st.effectiveSceneForStage.characters.firstOrNull { it.lipSyncEnabled }
            ?: st.effectiveSceneForStage.characters.firstOrNull()
        val targetX = ((ch?.posX ?: 0.5f) - 0.5f).coerceIn(-0.5f, 0.5f)
        val targetY = (((ch?.posY ?: 0.85f) - 0.38f * (ch?.scale ?: 1f)) - 0.5f).coerceIn(-0.4f, 0.4f)
        applyCameraChange(CameraPreset.DRAMATIC, 2.05f, targetX, targetY, -5.0f, forceCue = false)
    }

    fun applyCameraMotion(motion: CameraMotionPreset) {
        val st = _uiState.value
        val selectedId = st.selectedCharId
        val easing = st.selectedEasing
        updateActiveScene { current -> applyCameraMotionToScene(current, selectedId, motion, easing) }
    }

    fun cancelCameraPreview() {
        cameraPreviewJob?.cancel()
        cameraPreviewJob = null
        if (_uiState.value.isPreviewingCamera) {
            _uiState.update { it.copy(isPreviewingCamera = false) }
        }
    }

    fun previewCameraMotion() {
        if (_uiState.value.isPreviewingCamera) {
            cancelCameraPreview()
            return
        }
        val st = _uiState.value
        if (st.isPlaying) return
        val originalPlayhead = st.playheadMs
        val shotDur = st.activeScene.durationMs.coerceAtLeast(600L)
        val previewWallMs = shotDur.coerceIn(900L, 2600L)
        cameraPreviewJob?.cancel()
        _uiState.update { it.copy(isPreviewingCamera = true, isCameraMode = false) }
        cameraPreviewJob = viewModelScope.launch {
            try {
                val startNs = System.nanoTime()
                while (true) {
                    val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
                    val frac = (elapsedMs.toFloat() / previewWallMs.toFloat()).coerceIn(0f, 1f)
                    val targetPlayhead = (frac * shotDur).toLong()
                    _uiState.update {
                        it.copy(
                            playheadMs = targetPlayhead,
                            animTimeSec = targetPlayhead / 1000f,
                        )
                    }
                    if (frac >= 1f) break
                    delay(16L)
                }
                delay(220L)
            } finally {
                _uiState.update {
                    it.copy(
                        playheadMs = originalPlayhead,
                        animTimeSec = originalPlayhead / 1000f,
                        isPreviewingCamera = false,
                    )
                }
            }
        }
    }

    fun deleteCameraKeyframe(cueId: String) {
        updateActiveScene { sc ->
            val updated = sc.cues.mapNotNull { cue ->
                if (cue.id != cueId) {
                    cue
                } else {
                    val cleared = cue.copy(camera = null, camZoom = null, camX = null, camY = null, camTilt = null)
                    val hasOtherData = cleared.characterId != null ||
                        cleared.posX != null ||
                        cleared.posY != null ||
                        cleared.scale != null ||
                        cleared.pose != null ||
                        cleared.anim != null ||
                        cleared.brow != null ||
                        cleared.mouth != null ||
                        cleared.vfx != null
                    if (hasOtherData) cleared else null
                }
            }
            sc.copy(cues = updated)
        }
    }

    fun setCameraZoom(zoom: Float) {
        val eff = _uiState.value.effectiveSceneForStage
        applyCameraChange(eff.camera, zoom.coerceIn(0.85f, 2.6f), eff.camX, eff.camY, eff.camTilt, forceCue = false)
    }

    fun setCameraX(x: Float) {
        val eff = _uiState.value.effectiveSceneForStage
        applyCameraChange(eff.camera, eff.camZoom, x.coerceIn(-0.5f, 0.5f), eff.camY, eff.camTilt, forceCue = false)
    }

    fun setCameraY(y: Float) {
        val eff = _uiState.value.effectiveSceneForStage
        applyCameraChange(eff.camera, eff.camZoom, eff.camX, y.coerceIn(-0.4f, 0.4f), eff.camTilt, forceCue = false)
    }

    fun setCameraTilt(tilt: Float) {
        val eff = _uiState.value.effectiveSceneForStage
        applyCameraChange(eff.camera, eff.camZoom, eff.camX, eff.camY, tilt.coerceIn(-18f, 18f), forceCue = false)
    }

    fun toggleCamShake() = updateActiveScene { it.copy(camShake = !it.camShake) }
    fun toggleCamPunch() = updateActiveScene { it.copy(camPunch = !it.camPunch) }
    fun toggleCamBlur() = updateActiveScene { it.copy(camBlur = !it.camBlur) }
    fun toggleCamFollow() {
        val selected = _uiState.value.selectedCharId
        updateActiveScene {
            it.copy(camFollowId = if (it.camFollowId == null) selected ?: it.characters.firstOrNull()?.id else null)
        }
    }

    fun resetCamera() {
        cancelCameraPreview()
        updateActiveScene { sc ->
            sc.copy(
                camera = CameraPreset.NORMAL,
                camZoom = 1.0f,
                camX = 0.0f,
                camY = 0.0f,
                camTilt = 0.0f,
                cues = stripCameraFieldsFromCues(sc.cues),
            )
        }
    }

    fun addCameraKeyframeAtPlayhead() {
        val st = _uiState.value
        val eff = st.effectiveSceneForStage
        applyCameraChange(eff.camera, eff.camZoom, eff.camX, eff.camY, eff.camTilt, forceCue = true)
    }

    private fun applyCameraChange(
        preset: CameraPreset,
        zoom: Float,
        x: Float,
        y: Float,
        tilt: Float,
        forceCue: Boolean,
    ) {
        val st = _uiState.value
        val playhead = st.playheadMs
        val easing = st.selectedEasing
        val recordKf = forceCue || (st.autoKeyframe && playhead > 160L)
        updateActiveScene { sc ->
            applyCameraChangeToScene(sc, playhead, easing, recordKf, forceCue, preset, zoom, x, y, tilt)
        }
    }

    fun toggleVfx(vfx: ComicVfx) {
        val st = _uiState.value
        val playhead = st.playheadMs
        if (vfx.isHeadVfx) {
            val targetId = st.selectedCharacter?.id ?: run {
                _uiState.update { it.copy(statusToast = "Tambahkan tokoh dulu untuk efek kepala.") }
                return
            }
            updateActiveScene { sc -> applyHeadVfxToggleToScene(sc, targetId, vfx) }
        } else {
            var turnedOnShake = false
            updateActiveScene { sc ->
                val (updated, shake) = applyScreenVfxToggleToScene(sc, playhead, vfx)
                turnedOnShake = shake
                updated
            }
            if (turnedOnShake && !st.isPlaying) {
                cancelPresetPreview()
                presetPreviewJob = viewModelScope.launch {
                    val startMs = System.currentTimeMillis()
                    while (System.currentTimeMillis() - startMs < 650L) {
                        if (_uiState.value.isPlaying) return@launch
                        _uiState.update { it.copy(animTimeSec = (System.currentTimeMillis() - startMs) / 1000f) }
                        delay(16L)
                    }
                    if (!_uiState.value.isPlaying) {
                        _uiState.update { it.copy(animTimeSec = it.playheadMs / 1000f) }
                    }
                }
            }
        }
    }

    // ---- Free-Floating Comic Stickers ----

    fun selectSticker(id: String?) = _uiState.update {
        it.copy(
            selectedStickerId = id,
            selectedPropId = if (id != null) null else it.selectedPropId,
            selectedCaption = if (id != null) false else it.selectedCaption,
            showHandles = if (id != null) false else it.showHandles,
        )
    }

    fun addSticker(type: StickerType) {
        val st = _uiState.value
        val newSticker = buildNewSticker(st.activeScene, st.selectedCharId, type)
        _uiState.update { state ->
            val scenes = state.project.scenes.toMutableList()
            val cur = scenes.getOrNull(state.activeSceneIndex) ?: return@update state
            scenes[state.activeSceneIndex] = cur.copy(stickers = cur.stickers + newSticker)
            state.copy(
                project = state.project.copy(scenes = scenes),
                selectedStickerId = newSticker.id,
                showHandles = false,
            )
        }
        scheduleAutoSave()
    }

    fun moveSticker(id: String, normX: Float, normY: Float) {
        val clampedX = normX.coerceIn(0.05f, 0.95f)
        val clampedY = normY.coerceIn(0.05f, 0.95f)
        updateActiveScene { sc ->
            sc.copy(stickers = sc.stickers.map { s -> if (s.id == id) s.copy(posX = clampedX, posY = clampedY) else s })
        }
    }

    fun scaleSticker(id: String, scale: Float) {
        val clamped = scale.coerceIn(0.4f, 2.8f)
        updateActiveScene { sc ->
            sc.copy(stickers = sc.stickers.map { s -> if (s.id == id) s.copy(scale = clamped) else s })
        }
    }

    fun rotateSticker(id: String, rotationDeg: Float) {
        val normalized = ((rotationDeg + 180f) % 360f + 360f) % 360f - 180f
        updateActiveScene { sc ->
            sc.copy(stickers = sc.stickers.map { s -> if (s.id == id) s.copy(rotation = normalized) else s })
        }
    }

    fun transformSticker(id: String, scale: Float, rotationDeg: Float) {
        val clampedScale = scale.coerceIn(0.4f, 2.8f)
        val normalizedRot = ((rotationDeg + 180f) % 360f + 360f) % 360f - 180f
        updateActiveScene { sc ->
            sc.copy(stickers = sc.stickers.map { s -> if (s.id == id) s.copy(scale = clampedScale, rotation = normalizedRot) else s })
        }
    }

    fun deleteSticker(id: String) {
        _uiState.update { state ->
            val scenes = state.project.scenes.toMutableList()
            val cur = scenes.getOrNull(state.activeSceneIndex) ?: return@update state
            scenes[state.activeSceneIndex] = cur.copy(stickers = cur.stickers.filterNot { it.id == id })
            state.copy(
                project = state.project.copy(scenes = scenes),
                selectedStickerId = if (state.selectedStickerId == id) null else state.selectedStickerId,
            )
        }
        scheduleAutoSave()
    }

    fun setCaption(text: String) {
        val playhead = _uiState.value.playheadMs
        updateActiveScene { sc -> applyCaptionToScene(sc, playhead, text) }
    }

    fun selectCaption(selected: Boolean) = _uiState.update {
        it.copy(
            selectedCaption = selected,
            selectedPropId = if (selected) null else it.selectedPropId,
            selectedStickerId = if (selected) null else it.selectedStickerId,
            showHandles = if (selected) false else it.showHandles,
            isEditingCharacter = if (selected) false else it.isEditingCharacter,
        )
    }

    fun moveCaption(posX: Float, posY: Float) {
        val cx = posX.coerceIn(0.08f, 0.92f)
        val cy = posY.coerceIn(0.06f, 0.95f)
        updateActiveScene { sc ->
            sc.copy(captionStyle = sc.captionStyle.copy(posX = cx, posY = cy))
        }
    }

    fun updateCaptionStyle(transform: (CaptionStyle) -> CaptionStyle) {
        updateActiveScene { sc ->
            sc.copy(captionStyle = transform(sc.captionStyle))
        }
    }

    fun resetCaptionPosition() {
        updateCaptionStyle { it.copy(posX = 0.5f, posY = 0.87f, scale = 1.0f) }
    }

    private fun cancelCaptionPreview() {
        captionPreviewJob?.cancel()
        captionPreviewJob = null
        if (_uiState.value.captionPreviewTimeSec != null) {
            _uiState.update { it.copy(captionPreviewTimeSec = null) }
        }
    }

    fun previewCaptionAnimation() {
        val st = _uiState.value
        val scene = st.effectiveSceneForStage
        if (scene.caption.isBlank()) {
            _uiState.update { it.copy(statusToast = "Tulis teks dialog dulu untuk melihat animasi.") }
            return
        }
        cancelCaptionPreview()
        val style = scene.captionStyle
        val previewDurMs = when (style.anim) {
            CaptionAnim.STATIC -> 600L
            CaptionAnim.POP_IN -> 1100L
            CaptionAnim.BOUNCE -> 1300L
            CaptionAnim.TYPEWRITER -> {
                val shotDur = scene.durationMs.coerceAtLeast(1000L)
                val typeMs = (minOf(shotDur * 0.68f, maxOf(550f, scene.caption.length * 55f)).coerceAtMost(2600f)).toLong()
                typeMs + 700L
            }
        }
        captionPreviewJob = viewModelScope.launch {
            val startMs = System.currentTimeMillis()
            while (true) {
                if (_uiState.value.isPlaying) {
                    _uiState.update { it.copy(captionPreviewTimeSec = null) }
                    return@launch
                }
                val elapsedMs = System.currentTimeMillis() - startMs
                if (elapsedMs >= previewDurMs) break
                _uiState.update { it.copy(captionPreviewTimeSec = elapsedMs / 1000f) }
                delay(16L)
            }
            _uiState.update { it.copy(captionPreviewTimeSec = null) }
        }
    }

    fun setBackground(preset: BackgroundPreset) {
        updateActiveScene { it.copy(background = preset) }
        loadBgForScene(_uiState.value.activeScene)
    }

    private fun backgroundsDir(): File =
        File(getApplication<Application>().filesDir, "backgrounds").apply { mkdirs() }

    private fun refreshSavedBackgrounds() {
        viewModelScope.launch(Dispatchers.IO) {
            val dir = backgroundsDir()
            val exts = setOf("jpg", "jpeg", "png", "webp")
            val paths = dir.listFiles()
                ?.asSequence()
                ?.filter { it.isFile && it.length() > 0L && it.extension.lowercase() in exts }
                ?.sortedByDescending { it.lastModified() }
                ?.map { it.absolutePath }
                ?.toList()
                ?: emptyList()
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(savedBackgrounds = paths) }
            }
        }
    }

    fun setCustomBackgroundUri(uri: Uri, applyToActiveScene: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val dir = backgroundsDir()
            val mime = ctx.contentResolver.getType(uri)?.lowercase().orEmpty()
            val ext = when {
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                else -> "jpg"
            }
            val outFile = File(dir, "bg_${System.currentTimeMillis()}.$ext")
            val ok = runCatching {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output) }
                } != null
            }.getOrDefault(false)
            if (ok) {
                withContext(Dispatchers.Main) {
                    _uiState.update { state ->
                        val updatedList = (listOf(outFile.absolutePath) + state.savedBackgrounds)
                            .distinct()
                        state.copy(savedBackgrounds = updatedList)
                    }
                    if (applyToActiveScene) {
                        updateActiveScene { sc ->
                            sc.copy(background = BackgroundPreset.GALLERY, customBgUri = outFile.absolutePath)
                        }
                        loadBgForScene(_uiState.value.activeScene)
                    }
                }
            } else {
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(statusToast = "Gagal menambahkan latar.") }
                }
            }
        }
    }

    fun selectSavedBackground(path: String) {
        if (!File(path).exists()) {
            refreshSavedBackgrounds()
            _uiState.update { it.copy(statusToast = "File latar tidak ditemukan.") }
            return
        }
        updateActiveScene { sc ->
            sc.copy(background = BackgroundPreset.GALLERY, customBgUri = path)
        }
        loadBgForScene(_uiState.value.activeScene)
    }

    fun deleteSavedBackground(path: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dirCanonical = backgroundsDir().canonicalFile
            val target = File(path).canonicalFile
            val insideBgDir = target.path.startsWith(dirCanonical.path + File.separator)
            if (insideBgDir && target.exists()) {
                runCatching { target.delete() }
            }

            // Clear dangling references from any other saved projects
            val projectsToFix = _uiState.value.projects.filter { proj ->
                proj.id != _uiState.value.project.id &&
                    proj.scenes.any { it.customBgUri == path }
            }
            projectsToFix.forEach { proj ->
                val cleaned = proj.copy(
                    scenes = proj.scenes.map { sc ->
                        if (sc.customBgUri == path) {
                            sc.copy(background = BackgroundPreset.WARUNG, customBgUri = null)
                        } else {
                            sc
                        }
                    },
                )
                runCatching { repository.saveProject(cleaned) }
            }

            withContext(Dispatchers.Main) {
                var reloadActiveBg = false
                _uiState.update { state ->
                    val remaining = state.savedBackgrounds.filterNot { it == path }
                    val scenes = state.project.scenes.mapIndexed { idx, sc ->
                        if (sc.customBgUri == path) {
                            if (idx == state.activeSceneIndex) reloadActiveBg = true
                            sc.copy(background = BackgroundPreset.WARUNG, customBgUri = null)
                        } else {
                            sc
                        }
                    }
                    state.copy(
                        savedBackgrounds = remaining,
                        project = state.project.copy(scenes = scenes),
                    )
                }
                scheduleAutoSave()
                if (reloadActiveBg) {
                    loadBgForScene(_uiState.value.activeScene)
                }
            }
        }
    }

    // ---- Scenes Management ----

    fun selectScene(index: Int) {
        cancelPresetPreview()
        val st = _uiState.value
        val safeIdx = index.coerceIn(0, st.project.scenes.lastIndex)
        audioEngine.stopPlayback()
        audioEngine.stopBgm()
        audioEngine.stopAllSfx()
        firedSfxIds.clear()
        firedVoiceClipIds.clear()
        val sc = st.project.scenes[safeIdx]
        val firstClipId = sc.effectiveVoiceClips().firstOrNull()?.id
        _uiState.update {
            it.copy(
                activeSceneIndex = safeIdx,
                selectedCharId = sc.characters.firstOrNull()?.id,
                selectedStickerId = null,
                selectedVoiceClipId = firstClipId,
                playheadMs = 0L,
                animTimeSec = 0f,
                boilSeed = 1,
                isPlaying = false,
                isPreviewingAudio = false,
                previewingVoiceClipId = null,
                isPreviewingBgm = false,
                waveformBars = (firstClipId?.let { id -> audioEnvelopes[id]?.waveformBars }
                    ?: audioEnvelopes[sc.id]?.waveformBars) ?: emptyList(),
            )
        }
        loadBgForScene(sc)
    }

    fun selectSceneGroup(groupId: String) {
        val firstIdx = _uiState.value.project.scenes.indexOfFirst { it.sceneGroupId == groupId }
        if (firstIdx >= 0) selectScene(firstIdx)
    }

    fun addSceneGroup() {
        cancelPresetPreview()
        audioEngine.stopPlayback()
        val st = _uiState.value
        val firstShot = buildNewSceneGroupShot(st.activeScene, st.sceneGroups.size + 1)
        _uiState.update { state ->
            val list = state.project.scenes + firstShot
            state.copy(
                project = state.project.copy(scenes = list),
                activeSceneIndex = list.lastIndex,
                selectedCharId = firstShot.characters.firstOrNull()?.id,
                selectedStickerId = null,
                playheadMs = 0L,
                animTimeSec = 0f,
                boilSeed = 1,
                isPlaying = false,
                waveformBars = emptyList(),
            )
        }
        loadBgForScene(firstShot)
        scheduleAutoSave()
    }

    fun renameActiveSceneGroup(name: String) {
        val groupId = _uiState.value.activeSceneGroupId
        val clean = name.take(20)
        _uiState.update { st ->
            val updated = st.project.scenes.map { sc -> if (sc.sceneGroupId == groupId) sc.copy(sceneGroupName = clean) else sc }
            st.copy(project = st.project.copy(scenes = updated))
        }
        scheduleAutoSave()
    }

    fun setActiveSceneGroupTransition(transition: SceneTransition, durationMs: Long? = null) {
        val st = _uiState.value
        val groupId = st.activeSceneGroupId
        val firstIdx = st.project.scenes.indexOfFirst { it.sceneGroupId == groupId }
        if (firstIdx <= 0) return // Scene 1 has no incoming scene transition
        recordUndoSnapshot()
        _uiState.update { state ->
            val scenes = state.project.scenes.toMutableList()
            val cur = scenes.getOrNull(firstIdx) ?: return@update state
            scenes[firstIdx] = cur.copy(
                transitionIn = transition,
                transitionDurationMs = (durationMs ?: cur.transitionDurationMs).coerceIn(200L, 1000L),
            )
            state.copy(project = state.project.copy(scenes = scenes))
        }
        scheduleAutoSave()
    }

    fun previewActiveSceneTransition() {
        val st = _uiState.value
        val firstIdx = st.project.scenes.indexOfFirst { it.sceneGroupId == st.activeSceneGroupId }
        if (firstIdx <= 0) return
        val firstShot = st.project.scenes[firstIdx]
        val transDur = firstShot.transitionDurationMs.coerceIn(200L, 1000L)
        if (firstShot.transitionIn == SceneTransition.NONE) return
        cancelPresetPreview()
        if (st.isPlaying) {
            audioEngine.pausePlayback()
            audioEngine.pauseBgm()
        }
        selectScene(firstIdx)
        presetPreviewJob = viewModelScope.launch {
            val startMs = System.currentTimeMillis()
            val totalMs = transDur + 350L
            while (System.currentTimeMillis() - startMs < totalMs) {
                if (_uiState.value.isPlaying) return@launch
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtMost(totalMs)
                _uiState.update {
                    it.copy(
                        playheadMs = elapsed,
                        animTimeSec = elapsed / 1000f,
                    )
                }
                delay(16L)
            }
            if (!_uiState.value.isPlaying) {
                _uiState.update { it.copy(playheadMs = transDur, animTimeSec = transDur / 1000f) }
            }
        }
    }

    fun deleteActiveSceneGroup() {
        cancelPresetPreview()
        audioEngine.stopPlayback()
        val st = _uiState.value
        if (st.sceneGroups.size <= 1) {
            _uiState.update { it.copy(statusToast = "Minimal 1 scene dalam proyek") }
            return
        }
        val remaining = st.project.scenes.filterNot { it.sceneGroupId == st.activeSceneGroupId }
        if (remaining.isEmpty()) return
        val newIdx = st.activeSceneIndex.coerceAtMost(remaining.lastIndex)
        val firstClipId = remaining[newIdx].effectiveVoiceClips().firstOrNull()?.id
        _uiState.update {
            it.copy(
                project = it.project.copy(scenes = remaining),
                activeSceneIndex = newIdx,
                selectedCharId = remaining[newIdx].characters.firstOrNull()?.id,
                selectedStickerId = null,
                selectedVoiceClipId = firstClipId,
                playheadMs = 0L,
                animTimeSec = 0f,
                isPlaying = false,
                waveformBars = (firstClipId?.let { id -> audioEnvelopes[id]?.waveformBars }
                    ?: audioEnvelopes[remaining[newIdx].id]?.waveformBars) ?: emptyList(),
            )
        }
        loadBgForScene(remaining[newIdx])
        scheduleAutoSave()
    }

    fun addScene() {
        cancelPresetPreview()
        audioEngine.stopPlayback()
        val st = _uiState.value
        val nextShotNum = st.shotsInActiveGroup.size + 1
        val newShot = buildAddedShot(st.activeScene, nextShotNum)
        _uiState.update { state ->
            val list = state.project.scenes.toMutableList()
            val insertAt = (state.activeSceneIndex + 1).coerceAtMost(list.size)
            list.add(insertAt, newShot)
            state.copy(
                project = state.project.copy(scenes = list),
                activeSceneIndex = insertAt,
                selectedCharId = newShot.characters.firstOrNull()?.id,
                selectedStickerId = null,
                playheadMs = 0L,
                animTimeSec = 0f,
                boilSeed = 1,
                isPlaying = false,
                waveformBars = emptyList(),
            )
        }
        loadBgForScene(newShot)
        scheduleAutoSave()
    }

    fun duplicateActiveScene() {
        cancelPresetPreview()
        val copyScene = buildDuplicatedShot(_uiState.value.activeScene)
        _uiState.update { st ->
            val list = st.project.scenes.toMutableList()
            val insertAt = (st.activeSceneIndex + 1).coerceAtMost(list.size)
            list.add(insertAt, copyScene)
            st.copy(
                project = st.project.copy(scenes = list),
                activeSceneIndex = insertAt,
                selectedStickerId = null,
                playheadMs = 0L,
                animTimeSec = 0f,
                isPlaying = false,
            )
        }
        scheduleAutoSave()
    }

    fun renameActiveScene(title: String) = updateActiveScene { it.copy(title = title.take(24)) }

    fun moveActiveScene(delta: Int) {
        val st = _uiState.value
        val curIdx = st.activeSceneIndex
        val targetIdx = curIdx + delta
        if (targetIdx !in st.project.scenes.indices) return
        if (st.project.scenes[targetIdx].sceneGroupId != st.activeSceneGroupId) return
        val list = st.project.scenes.toMutableList()
        val item = list.removeAt(curIdx)
        list.add(targetIdx, item)
        _uiState.update { it.copy(project = it.project.copy(scenes = list), activeSceneIndex = targetIdx) }
        scheduleAutoSave()
    }

    fun deleteScene(index: Int) {
        cancelPresetPreview()
        val st = _uiState.value
        if (st.project.scenes.size <= 1) {
            _uiState.update { it.copy(statusToast = "Minimal 1 shot dalam proyek") }
            return
        }
        val list = st.project.scenes.toMutableList().apply { removeAt(index) }
        val newIdx = index.coerceAtMost(list.lastIndex)
        _uiState.update {
            it.copy(
                project = it.project.copy(scenes = list),
                activeSceneIndex = newIdx,
                selectedCharId = list[newIdx].characters.firstOrNull()?.id,
                selectedStickerId = null,
                playheadMs = 0L,
                animTimeSec = 0f,
                isPlaying = false,
            )
        }
        loadBgForScene(list[newIdx])
        scheduleAutoSave()
    }

    fun setSceneDuration(ms: Long) = updateActiveScene { it.copy(durationMs = ms.coerceIn(800L, 25_000L)) }

    // ---- Dashboard & Projects Management ----

    fun openDashboard() {
        cancelPresetPreview()
        stopPlayback()
        val hasCurrentInDb = _uiState.value.projects.any { it.id == _uiState.value.project.id }
        if (hasCurrentInDb) {
            viewModelScope.launch {
                runCatching { repository.saveProject(_uiState.value.project) }
            }
        }
        refreshSavedBackgrounds()
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.DASHBOARD,
                isToolDrawerOpen = false,
                showProjectsSheet = false,
                selectedStickerId = null,
            )
        }
    }

    fun createNewProject(
        name: String,
        aspectMode: com.example.model.AspectMode = com.example.model.AspectMode.PORTRAIT_9_16,
    ) {
        val cleanName = name.trim().ifBlank { "Episode ${_uiState.value.projects.size + 1}" }
        val newProj = ProjectData(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            aspectMode = aspectMode,
            updatedAt = System.currentTimeMillis(),
            scenes = listOf(
                SceneState(
                    id = UUID.randomUUID().toString(),
                    title = "Scene 1",
                    background = BackgroundPreset.WHITE,
                    characters = emptyList(),
                ),
            ),
        )
        viewModelScope.launch {
            repository.saveProject(newProj)
            loadProjectIntoStudio(newProj)
            _uiState.update {
                it.copy(
                    currentScreen = AppScreen.STUDIO,
                    activeTab = StudioTab.CHAR,
                    isToolDrawerOpen = false,
                    showProjectsSheet = false,
                )
            }
        }
    }

    fun duplicateProject(project: ProjectData) {
        val now = System.currentTimeMillis()
        val copy = project.copy(
            id = UUID.randomUUID().toString(),
            name = "${project.name} (Salinan)",
            updatedAt = now,
            scenes = project.scenes.map { sc ->
                sc.copy(id = UUID.randomUUID().toString())
            },
        )
        viewModelScope.launch {
            repository.saveProject(copy)
        }
    }

    fun openProject(project: ProjectData) {
        cancelPresetPreview()
        stopPlayback()
        loadProjectIntoStudio(project)
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.STUDIO,
                showProjectsSheet = false,
            )
        }
    }

    fun renameCurrentProject(name: String) {
        val clean = name.trim().ifBlank { return }
        _uiState.update { it.copy(project = it.project.copy(name = clean)) }
        scheduleAutoSave()
    }

    fun deleteProject(id: String) {
        viewModelScope.launch {
            repository.deleteProject(id)
            if (_uiState.value.project.id == id) {
                val rest = repository.allProjects.first()
                val next = rest.firstOrNull()
                if (next != null) {
                    loadProjectIntoStudio(next)
                } else {
                    loadProjectIntoStudio(createBlankProject())
                    _uiState.update { it.copy(currentScreen = AppScreen.DASHBOARD) }
                }
            }
        }
    }

    // ---- Video Export ----

    fun openExportOptions() {
        if (_uiState.value.isPlaying) stopPlayback()
        _uiState.update { it.copy(showExportOptionsDialog = true) }
    }

    fun dismissExportOptions() = _uiState.update { it.copy(showExportOptionsDialog = false) }

    fun setExportResolution(resolution: ExportResolution) = _uiState.update {
        it.copy(exportResolution = resolution)
    }

    fun setExportFps(fps: ExportFps) = _uiState.update {
        it.copy(exportFps = fps)
    }

    fun exportVideo() {
        if (_uiState.value.isPlaying) stopPlayback()
        val res = _uiState.value.exportResolution
        val fps = _uiState.value.exportFps
        _uiState.update {
            it.copy(
                showExportOptionsDialog = false,
                exportState = ExportUiState.Running(0f),
            )
        }
        viewModelScope.launch {
            val result = VideoExporter.exportProjectMp4(
                context = getApplication(),
                project = _uiState.value.project,
                audioEnvelopes = audioEnvelopes,
                resolution = res,
                fpsOption = fps,
                onProgress = { p -> _uiState.update { it.copy(exportState = ExportUiState.Running(p)) } },
            )
            result.fold(
                onSuccess = { out -> _uiState.update { it.copy(exportState = ExportUiState.Success(out)) } },
                onFailure = { err -> _uiState.update { it.copy(exportState = ExportUiState.Error(err.message ?: "Gagal export MP4")) } },
            )
        }
    }

    fun dismissExportDialog() = _uiState.update { it.copy(exportState = ExportUiState.Idle) }

    // ---- Custom Characters Library (Dashboard) ----

    fun saveCustomCharacterTemplate(template: CustomCharacterTemplate) {
        val cleanedName = template.name.trim().ifBlank { "Karakter" }.take(20)
        val normalized = template.copy(
            name = cleanedName,
            character = template.character.copy(name = cleanedName),
            createdAt = System.currentTimeMillis(),
        )
        _uiState.update { st ->
            val exists = st.customCharacters.any { it.id == normalized.id }
            val updated = if (exists) {
                st.customCharacters.map { if (it.id == normalized.id) normalized else it }
            } else {
                listOf(normalized) + st.customCharacters
            }
            st.copy(customCharacters = updated)
        }
        viewModelScope.launch {
            CustomCharacterStore.saveAll(getApplication(), _uiState.value.customCharacters)
        }
    }

    fun duplicateCustomCharacterTemplate(template: CustomCharacterTemplate) {
        val copy = template.copy(
            id = UUID.randomUUID().toString(),
            name = "${template.name.take(14)} Copy",
            createdAt = System.currentTimeMillis(),
        )
        _uiState.update { st ->
            st.copy(
                customCharacters = listOf(copy) + st.customCharacters,
            )
        }
        viewModelScope.launch {
            CustomCharacterStore.saveAll(getApplication(), _uiState.value.customCharacters)
        }
    }

    fun deleteCustomCharacterTemplate(id: String) {
        _uiState.update { st ->
            st.copy(
                customCharacters = st.customCharacters.filterNot { it.id == id },
            )
        }
        viewModelScope.launch {
            CustomCharacterStore.saveAll(getApplication(), _uiState.value.customCharacters)
        }
    }

    // ---- Custom Image Stickers (Zero-permission Photo Picker) ----

    fun importCustomImageStickerUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val dir = File(ctx.filesDir, "stickers").apply { mkdirs() }
            val mime = ctx.contentResolver.getType(uri)?.lowercase().orEmpty()
            val ext = when {
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                else -> "jpg"
            }
            val outFile = File(dir, "stk_${System.currentTimeMillis()}.$ext")
            val ok = runCatching {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output) }
                } != null
            }.getOrDefault(false)
            val finalFile = if (ok) com.example.export.GreenScreen.process(outFile) else outFile
            withContext(Dispatchers.Main) {
                if (ok) {
                    recordUndoSnapshot(force = true)
                    val st = _uiState.value
                    val newSticker = buildNewSticker(st.activeScene, st.selectedCharId, StickerType.CUSTOM_IMAGE)
                        .copy(customImagePath = finalFile.absolutePath)
                    _uiState.update { state ->
                        val scenes = state.project.scenes.toMutableList()
                        val cur = scenes.getOrNull(state.activeSceneIndex) ?: return@update state
                        scenes[state.activeSceneIndex] = cur.copy(stickers = cur.stickers + newSticker)
                        state.copy(
                            project = state.project.copy(scenes = scenes),
                            selectedStickerId = newSticker.id,
                            showHandles = false,
                        )
                    }
                    scheduleAutoSave()
                } else {
                    _uiState.update { it.copy(statusToast = "Gagal mengimpor foto stiker.") }
                }
            }
        }
    }

    // ---- Stage Props (built-in vector props + auto-saved gallery images) ----

    fun selectProp(id: String?) = _uiState.update {
        it.copy(
            selectedPropId = id,
            selectedStickerId = if (id != null) null else it.selectedStickerId,
            selectedCaption = if (id != null) false else it.selectedCaption,
            showHandles = if (id != null) false else it.showHandles,
            isEditingCharacter = if (id != null) false else it.isEditingCharacter,
        )
    }

    fun addStageProp(type: StagePropType) {
        val st = _uiState.value
        val stagger = (st.activeScene.props.size % 4) * 0.045f
        val newProp = StagePropItem(
            type = type,
            label = type.label,
            posX = (0.50f + (if (st.activeScene.props.size % 2 == 0) stagger else -stagger)).coerceIn(0.15f, 0.85f),
            posY = (if (type.defaultBehind) 0.56f else 0.68f),
            scale = 1.0f,
            behindCharacters = type.defaultBehind,
        )
        recordUndoSnapshot(force = true)
        _uiState.update { state ->
            val scenes = state.project.scenes.toMutableList()
            val cur = scenes.getOrNull(state.activeSceneIndex) ?: return@update state
            scenes[state.activeSceneIndex] = cur.copy(props = cur.props + newProp)
            state.copy(
                project = state.project.copy(scenes = scenes),
                selectedPropId = newProp.id,
                selectedStickerId = null,
                selectedCaption = false,
                showHandles = false,
            )
        }
        scheduleAutoSave()
    }

    fun addSavedProp(item: SavedPropItem) {
        val st = _uiState.value
        val stagger = (st.activeScene.props.size % 4) * 0.045f
        val newProp = StagePropItem(
            type = StagePropType.CUSTOM_IMAGE,
            label = item.name,
            posX = (0.50f + (if (st.activeScene.props.size % 2 == 0) stagger else -stagger)).coerceIn(0.15f, 0.85f),
            posY = 0.64f,
            scale = 1.0f,
            behindCharacters = false,
            customImagePath = item.path,
        )
        recordUndoSnapshot(force = true)
        _uiState.update { state ->
            val scenes = state.project.scenes.toMutableList()
            val cur = scenes.getOrNull(state.activeSceneIndex) ?: return@update state
            scenes[state.activeSceneIndex] = cur.copy(props = cur.props + newProp)
            state.copy(
                project = state.project.copy(scenes = scenes),
                selectedPropId = newProp.id,
                selectedStickerId = null,
                selectedCaption = false,
                showHandles = false,
            )
        }
        scheduleAutoSave()
    }

    fun importCustomPropUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val dir = File(ctx.filesDir, "prop_images").apply { mkdirs() }
            val mime = ctx.contentResolver.getType(uri)?.lowercase().orEmpty()
            val ext = when {
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                else -> "jpg"
            }
            val queriedName = runCatching {
                ctx.contentResolver.query(
                    uri,
                    arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            }.getOrNull()
            val displayName = queriedName
                ?.substringBeforeLast('.')
                ?.take(22)
                ?.ifBlank { null }
                ?: "Properti ${_uiState.value.propLibrary.size + 1}"
            val outFile = File(dir, "prop_${System.currentTimeMillis()}.$ext")
            val ok = runCatching {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output) }
                } != null
            }.getOrDefault(false)
            if (ok) {
                val saved = SavedPropItem(name = displayName, path = outFile.absolutePath)
                val nextLib = listOf(saved) + _uiState.value.propLibrary
                PropLibraryStore.saveAll(ctx, nextLib)
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(propLibrary = nextLib) }
                    addSavedProp(saved)
                }
            } else {
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(statusToast = "Gagal mengimpor gambar properti.") }
                }
            }
        }
    }

    fun deleteSavedProp(item: SavedPropItem) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val nextLib = _uiState.value.propLibrary.filterNot { it.id == item.id }
            PropLibraryStore.saveAll(ctx, nextLib)
            PropLibraryStore.deletePropFile(item.path)
            _uiState.update { state ->
                val scenes = state.project.scenes.map { sc ->
                    sc.copy(props = sc.props.filterNot { it.customImagePath == item.path })
                }
                val stillExists = scenes.getOrNull(state.activeSceneIndex)?.props?.any { it.id == state.selectedPropId } == true
                state.copy(
                    propLibrary = nextLib,
                    project = state.project.copy(scenes = scenes),
                    selectedPropId = if (stillExists) state.selectedPropId else null,
                )
            }
            scheduleAutoSave()
        }
    }

    fun moveProp(id: String, normX: Float, normY: Float) {
        val cx = normX.coerceIn(0.05f, 0.95f)
        val cy = normY.coerceIn(0.05f, 0.95f)
        updateActiveScene { sc ->
            sc.copy(props = sc.props.map { p -> if (p.id == id) p.copy(posX = cx, posY = cy) else p })
        }
    }

    fun scaleProp(id: String, scale: Float) {
        val clamped = scale.coerceIn(0.35f, 3.0f)
        updateActiveScene { sc ->
            sc.copy(props = sc.props.map { p -> if (p.id == id) p.copy(scale = clamped) else p })
        }
    }

    fun rotateProp(id: String, rotationDeg: Float) {
        val norm = ((rotationDeg + 180f) % 360f + 360f) % 360f - 180f
        updateActiveScene { sc ->
            sc.copy(props = sc.props.map { p -> if (p.id == id) p.copy(rotation = norm) else p })
        }
    }

    fun transformProp(id: String, scale: Float, rotationDeg: Float) {
        val clampedScale = scale.coerceIn(0.35f, 3.0f)
        val normRot = ((rotationDeg + 180f) % 360f + 360f) % 360f - 180f
        updateActiveScene { sc ->
            sc.copy(props = sc.props.map { p -> if (p.id == id) p.copy(scale = clampedScale, rotation = normRot) else p })
        }
    }

    fun setPropOpacity(id: String, opacity: Float) {
        val clamped = opacity.coerceIn(0.15f, 1.0f)
        updateActiveScene { sc ->
            sc.copy(props = sc.props.map { p -> if (p.id == id) p.copy(opacity = clamped) else p })
        }
    }

    fun togglePropFlip(id: String) {
        updateActiveScene { sc ->
            sc.copy(props = sc.props.map { p -> if (p.id == id) p.copy(flipX = !p.flipX) else p })
        }
    }

    fun togglePropBehind(id: String) {
        updateActiveScene { sc ->
            sc.copy(props = sc.props.map { p -> if (p.id == id) p.copy(behindCharacters = !p.behindCharacters) else p })
        }
    }

    fun duplicateProp(id: String) {
        val cur = _uiState.value.activeScene.props.firstOrNull { it.id == id } ?: return
        val copy = cur.copy(
            id = UUID.randomUUID().toString(),
            posX = (cur.posX + 0.06f).coerceIn(0.08f, 0.92f),
            posY = (cur.posY + 0.03f).coerceIn(0.08f, 0.92f),
        )
        recordUndoSnapshot(force = true)
        _uiState.update { state ->
            val scenes = state.project.scenes.toMutableList()
            val sc = scenes.getOrNull(state.activeSceneIndex) ?: return@update state
            scenes[state.activeSceneIndex] = sc.copy(props = sc.props + copy)
            state.copy(
                project = state.project.copy(scenes = scenes),
                selectedPropId = copy.id,
            )
        }
        scheduleAutoSave()
    }

    fun deleteProp(id: String) {
        recordUndoSnapshot(force = true)
        _uiState.update { state ->
            val scenes = state.project.scenes.toMutableList()
            val sc = scenes.getOrNull(state.activeSceneIndex) ?: return@update state
            scenes[state.activeSceneIndex] = sc.copy(props = sc.props.filterNot { it.id == id })
            state.copy(
                project = state.project.copy(scenes = scenes),
                selectedPropId = if (state.selectedPropId == id) null else state.selectedPropId,
            )
        }
        scheduleAutoSave()
    }

    // ---- Project Backup (.kocak ZIP) ----

    fun exportProjectBackup(outputUri: Uri, targetProject: ProjectData = _uiState.value.project) {
        viewModelScope.launch {
            val res = ProjectBackupManager.exportProjectZip(getApplication(), targetProject, outputUri)
            res.fold(
                onSuccess = {
                    _uiState.update { it.copy(statusToast = "Backup '${targetProject.name}.kocak' tersimpan!") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusToast = err.message ?: "Gagal export backup.") }
                },
            )
        }
    }

    fun importProjectBackup(inputUri: Uri) {
        viewModelScope.launch {
            val res = ProjectBackupManager.importProjectZip(getApplication(), inputUri)
            res.fold(
                onSuccess = { imported ->
                    repository.saveProject(imported)
                    loadProjectIntoStudio(imported)
                    _uiState.update {
                        it.copy(
                            currentScreen = AppScreen.STUDIO,
                            statusToast = "Proyek '${imported.name}' berhasil diimpor!",
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusToast = err.message ?: "File backup tidak valid.") }
                },
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelPresetPreview()
        audioEngine.release()
    }
}
