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
import com.example.data.ProjectRepository
import com.example.export.ExportResult
import com.example.export.VideoExporter
import com.example.model.AccessoryType
import com.example.model.AnimPreset
import com.example.model.AspectMode
import com.example.model.BackgroundPreset
import com.example.model.BrowMode
import com.example.model.CameraPreset
import com.example.model.CharacterState
import com.example.model.ComicVfx
import com.example.model.HandPropType
import com.example.model.KeyframeEasing
import com.example.model.MouthShape
import com.example.model.ProjectData
import com.example.model.RigPose
import com.example.model.RigView
import com.example.model.SceneGroupSummary
import com.example.model.SceneState
import com.example.model.StickerOverlay
import com.example.model.StickerType
import com.example.model.StudioTab
import com.example.model.TimelineCue
import com.example.model.Vec2
import com.example.model.createStarterProject
import com.example.rig.CharacterCanvasRenderer
import com.example.rig.KeyframeEvaluator
import com.example.rig.RigAnimator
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
import kotlin.math.sin

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Running(val progress: Float) : ExportUiState
    data class Success(val result: ExportResult) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

data class StudioUiState(
    val projects: List<ProjectData> = emptyList(),
    val project: ProjectData = createStarterProject(),
    val activeSceneIndex: Int = 0,
    val selectedCharId: String? = "char_budi",
    val selectedStickerId: String? = null,
    val activeTab: StudioTab = StudioTab.ANIM,
    val isToolDrawerOpen: Boolean = false,
    val showHandles: Boolean = true,
    val autoKeyframe: Boolean = true,
    val selectedEasing: KeyframeEasing = KeyframeEasing.EASE_IN_OUT,
    val isPlaying: Boolean = false,
    val playheadMs: Long = 0L,
    val animTimeSec: Float = 0f,
    val boilSeed: Int = 1,
    val isRecording: Boolean = false,
    val isPreviewingAudio: Boolean = false,
    val liveMicLevel: Float = 0f,
    val liveMouth: MouthShape? = null,
    val liveNodY: Float = 0f,
    val waveformBars: List<Float> = emptyList(),
    val showProjectsSheet: Boolean = false,
    val showGuideSheet: Boolean = false,
    val showLiveTip: Boolean = true,
    val exportState: ExportUiState = ExportUiState.Idle,
    val statusToast: String? = null,
    val bgBitmap: Bitmap? = null,
) {
    val activeScene: SceneState
        get() = project.scenes.getOrNull(activeSceneIndex) ?: project.scenes.first()

    val selectedCharacter: CharacterState
        get() = activeScene.characters.firstOrNull { it.id == selectedCharId }
            ?: activeScene.characters.first()

    val effectiveSceneForStage: SceneState
        get() = KeyframeEvaluator.evaluateSceneAtTime(activeScene, playheadMs)

    val hasKeyframeAtPlayhead: Boolean
        get() {
            val charId = selectedCharacter.id
            return activeScene.cues.any {
                (it.characterId == null || it.characterId == charId) &&
                    kotlin.math.abs(it.timeMs - playheadMs) <= 160L
            }
        }

    val totalProjectDurationMs: Long
        get() = project.scenes.sumOf { it.durationMs.coerceAtLeast(500L) }

    val globalPlayheadMs: Long
        get() {
            val safeIdx = activeSceneIndex.coerceIn(0, project.scenes.lastIndex)
            val before = project.scenes.take(safeIdx).sumOf { it.durationMs.coerceAtLeast(500L) }
            return before + playheadMs.coerceAtMost(activeScene.durationMs)
        }

    val sceneGroups: List<SceneGroupSummary>
        get() {
            val result = mutableListOf<SceneGroupSummary>()
            project.scenes.forEachIndexed { idx, shot ->
                val last = result.lastOrNull()
                if (last != null && last.id == shot.sceneGroupId) {
                    result[result.lastIndex] = last.copy(
                        shotCount = last.shotCount + 1,
                        totalDurationMs = last.totalDurationMs + shot.durationMs,
                    )
                } else {
                    result.add(
                        SceneGroupSummary(
                            id = shot.sceneGroupId,
                            name = shot.sceneGroupName,
                            firstShotIndex = idx,
                            shotCount = 1,
                            totalDurationMs = shot.durationMs,
                        ),
                    )
                }
            }
            return result
        }

    val activeSceneGroupId: String
        get() = activeScene.sceneGroupId

    val activeSceneGroupIndex: Int
        get() = sceneGroups.indexOfFirst { it.id == activeSceneGroupId }.coerceAtLeast(0)

    /** Pair of (globalShotIndex, SceneState) belonging to the active Scene group. */
    val shotsInActiveGroup: List<Pair<Int, SceneState>>
        get() = project.scenes.mapIndexedNotNull { idx, shot ->
            if (shot.sceneGroupId == activeSceneGroupId) idx to shot else null
        }

    val localShotIndexInGroup: Int
        get() = shotsInActiveGroup.indexOfFirst { it.first == activeSceneIndex }.coerceAtLeast(0)
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ProjectRepository(AppDatabase.getInstance(application).projectDao())
    private val audioEngine = AudioEngine(application)

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val audioEnvelopes = mutableMapOf<String, AudioEnvelope>()
    private var tickJob: Job? = null
    private var saveJob: Job? = null
    private var presetPreviewJob: Job? = null
    private var lastBoilMs = 0L
    private var lastMouthSwitchMs = 0L
    private var lastLipMouth: MouthShape = MouthShape.IDLE

    init {
        viewModelScope.launch {
            val existing = repository.allProjects.first()
            if (existing.isEmpty()) {
                val starter = createStarterProject()
                repository.saveProject(starter)
                loadProjectIntoStudio(starter)
            } else {
                loadProjectIntoStudio(existing.first())
            }
        }
        viewModelScope.launch {
            repository.allProjects.collect { list ->
                _uiState.update { it.copy(projects = list) }
            }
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

                _uiState.update { state ->
                    if (!state.isPlaying) {
                        // Paused: keep character, VFX, camera shake, blinking & line boil completely frozen!
                        return@update if (!state.isRecording && (state.liveMouth != null || state.liveNodY != 0f || state.liveMicLevel != 0f)) {
                            state.copy(liveMouth = null, liveNodY = 0f, liveMicLevel = 0f)
                        } else {
                            state
                        }
                    }

                    val scene = state.activeScene
                    val audioPath = scene.audioPath
                    var newPlayhead = if (!audioPath.isNullOrBlank() && audioEngine.isPlaying()) {
                        audioEngine.getCurrentPositionMs().coerceAtLeast(state.playheadMs)
                    } else {
                        state.playheadMs + (dt * 1000f).toLong()
                    }
                    var newSceneIdx = state.activeSceneIndex
                    var newMouth = state.liveMouth
                    var newNodY = state.liveNodY
                    var newLevel = state.liveMicLevel

                    // Decode lip-sync mouth from envelope
                    val env = audioEnvelopes[scene.id]
                    if (env != null && env.rms.isNotEmpty()) {
                        val idx = ((newPlayhead * 20L) / 1000L).toInt().coerceIn(0, env.rms.lastIndex)
                        val vol = (env.rms[idx] * scene.lipSensitivity).coerceIn(0f, 1f)
                        val zcr = env.zcr[idx]
                        newLevel = vol
                        newNodY = if (scene.headNodOnTalk) vol * 6f * sin((newPlayhead / 1000f) * 9f) else 0f
                        if (nowMs - lastMouthSwitchMs >= 75L) {
                            val nextM = RigAnimator.solveLipSyncMouth(vol, zcr, state.selectedCharacter.anim)
                            if (nextM != lastLipMouth) {
                                lastLipMouth = nextM
                                lastMouthSwitchMs = nowMs
                            }
                        }
                        newMouth = lastLipMouth
                    }

                    if (newPlayhead >= scene.durationMs) {
                        if (newSceneIdx < state.project.scenes.lastIndex) {
                            newSceneIdx++
                            newPlayhead = 0L
                            val nextScene = state.project.scenes[newSceneIdx]
                            loadBgForScene(nextScene)
                            nextScene.audioPath?.let { p ->
                                audioEngine.playFile(p, 0L)
                            } ?: audioEngine.stopPlayback()
                        } else {
                            newPlayhead = 0L
                            newSceneIdx = 0
                            val firstScene = state.project.scenes.first()
                            loadBgForScene(firstScene)
                            firstScene.audioPath?.let { p ->
                                audioEngine.playFile(p, 0L)
                            } ?: audioEngine.stopPlayback()
                        }
                    }

                    val newBoil = if (nowMs - lastBoilMs >= 160L && state.selectedCharacter.lineBoil) {
                        lastBoilMs = nowMs
                        (state.boilSeed % 5) + 1
                    } else state.boilSeed

                    state.copy(
                        animTimeSec = newPlayhead / 1000f,
                        boilSeed = newBoil,
                        playheadMs = newPlayhead,
                        activeSceneIndex = newSceneIdx,
                        liveMouth = newMouth,
                        liveNodY = newNodY,
                        liveMicLevel = newLevel,
                    )
                }
            }
        }
    }

    private fun loadProjectIntoStudio(project: ProjectData) {
        val safeScene = project.scenes.firstOrNull() ?: SceneState()
        _uiState.update {
            it.copy(
                project = project,
                activeSceneIndex = 0,
                selectedCharId = safeScene.characters.firstOrNull()?.id,
                playheadMs = 0L,
                animTimeSec = 0f,
                boilSeed = 1,
                isPlaying = false,
                waveformBars = audioEnvelopes[safeScene.id]?.waveformBars ?: emptyList(),
            )
        }
        loadBgForScene(safeScene)
        // Analyze audio envelopes for all scenes that have audio files
        viewModelScope.launch {
            for (sc in project.scenes) {
                sc.audioPath?.let { p ->
                    val env = audioEngine.analyzeAudioFile(p)
                    audioEnvelopes[sc.id] = env
                    if (sc.id == _uiState.value.activeScene.id) {
                        _uiState.update { st -> st.copy(waveformBars = env.waveformBars) }
                    }
                }
            }
        }
    }

    private fun loadBgForScene(scene: SceneState) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val bmp: Bitmap? = when {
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
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(bgBitmap = bmp) }
            }
        }
    }

    private fun scheduleAutoSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(450L)
            repository.saveProject(_uiState.value.project)
        }
    }

    private fun updateActiveScene(transform: (SceneState) -> SceneState) {
        _uiState.update { state ->
            val scenes = state.project.scenes.toMutableList()
            val idx = state.activeSceneIndex.coerceIn(0, scenes.lastIndex)
            scenes[idx] = transform(scenes[idx])
            state.copy(project = state.project.copy(scenes = scenes))
        }
        scheduleAutoSave()
    }

    private fun updateSelectedChar(transform: (CharacterState) -> CharacterState) {
        updateActiveScene { scene ->
            val targetId = _uiState.value.selectedCharId ?: scene.characters.first().id
            val updatedChars = scene.characters.map { c -> if (c.id == targetId) transform(c) else c }
            scene.copy(characters = updatedChars)
        }
    }

    // ---- Top bar & navigation ----

    fun setTab(tab: StudioTab) = _uiState.update { it.copy(activeTab = tab, isToolDrawerOpen = true) }
    fun toggleTab(tab: StudioTab) = _uiState.update {
        if (it.activeTab == tab && it.isToolDrawerOpen) {
            it.copy(isToolDrawerOpen = false)
        } else {
            it.copy(activeTab = tab, isToolDrawerOpen = true)
        }
    }
    fun closeToolDrawer() = _uiState.update { it.copy(isToolDrawerOpen = false) }
    fun toggleHandles() = _uiState.update { it.copy(showHandles = !it.showHandles) }
    fun setShowHandles(show: Boolean) = _uiState.update { it.copy(showHandles = show) }
    fun setShowProjectsSheet(show: Boolean) = _uiState.update { it.copy(showProjectsSheet = show) }
    fun setShowGuideSheet(show: Boolean) = _uiState.update { it.copy(showGuideSheet = show) }
    fun dismissLiveTip() = _uiState.update { it.copy(showLiveTip = false) }
    fun dismissToast() = _uiState.update { it.copy(statusToast = null) }

    fun createDemoMotionKeyframes() {
        val st = _uiState.value
        val ch = st.selectedCharacter
        val rest = RigAnimator.restPose(ch.view)
        val waveUpPose = rest.copy(
            lean = 18f,
            squash = -12f,
            armL = Vec2(if (ch.view.is34) 320f else 110f, 250f),
            armR = Vec2(if (ch.view.is34) 510f else 510f, 110f),
        )
        val kfStart = TimelineCue(
            id = UUID.randomUUID().toString(),
            timeMs = 0L,
            characterId = ch.id,
            anim = AnimPreset.NONE,
            brow = BrowMode.NORMAL,
            mouth = MouthShape.IDLE,
            posX = ch.posX,
            posY = ch.posY,
            scale = ch.scale,
            pose = rest,
            easing = KeyframeEasing.EASE_IN_OUT,
        )
        val kfMid = TimelineCue(
            id = UUID.randomUUID().toString(),
            timeMs = 1100L,
            characterId = ch.id,
            anim = AnimPreset.NONE,
            brow = BrowMode.SHOCK,
            mouth = MouthShape.A,
            posX = (ch.posX + 0.08f).coerceAtMost(0.82f),
            posY = ch.posY,
            scale = ch.scale,
            pose = waveUpPose,
            easing = KeyframeEasing.BOUNCE,
        )
        val kfBack = TimelineCue(
            id = UUID.randomUUID().toString(),
            timeMs = 2200L,
            characterId = ch.id,
            anim = AnimPreset.NONE,
            brow = BrowMode.NORMAL,
            mouth = MouthShape.SMIRK,
            posX = ch.posX,
            posY = ch.posY,
            scale = ch.scale,
            pose = rest,
            easing = KeyframeEasing.EASE_IN_OUT,
        )
        updateActiveScene { sc ->
            val otherCues = sc.cues.filterNot { it.characterId == ch.id }
            sc.copy(
                camera = CameraPreset.NORMAL,
                camZoom = 1.0f,
                camX = 0.0f,
                camY = 0.0f,
                camTilt = 0.0f,
                characters = sc.characters.map {
                    if (it.id == ch.id) it.copy(anim = AnimPreset.NONE, pose = rest) else it
                },
                cues = (otherCues + listOf(kfStart, kfMid, kfBack)).sortedBy { it.timeMs },
            )
        }
        _uiState.update {
            it.copy(
                activeTab = StudioTab.ANIM,
                isToolDrawerOpen = false,
                playheadMs = 0L,
                animTimeSec = 0f,
                boilSeed = 1,
                isPlaying = true,
                statusToast = "3 contoh Keyframe ◆ dibuat! Lihat gerak tangannya.",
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
        val state = _uiState.value
        if (state.isRecording) stopRecording()
        if (state.isPlaying) {
            audioEngine.pausePlayback()
            _uiState.update { it.copy(isPlaying = false, isPreviewingAudio = false, liveMouth = null, liveNodY = 0f, liveMicLevel = 0f) }
        } else {
            state.activeScene.audioPath?.let { path ->
                audioEngine.playFile(path, state.playheadMs)
            }
            _uiState.update { it.copy(isPlaying = true, isPreviewingAudio = false, animTimeSec = state.playheadMs / 1000f) }
        }
    }

    fun stopPlayback() {
        cancelPresetPreview()
        audioEngine.stopPlayback()
        _uiState.update {
            it.copy(
                isPlaying = false,
                isPreviewingAudio = false,
                playheadMs = 0L,
                animTimeSec = 0f,
                boilSeed = 1,
                liveMouth = null,
                liveNodY = 0f,
                liveMicLevel = 0f,
            )
        }
    }

    fun seekTo(ms: Long) {
        cancelPresetPreview()
        val clamped = ms.coerceIn(0L, _uiState.value.activeScene.durationMs)
        _uiState.update {
            it.copy(
                playheadMs = clamped,
                animTimeSec = clamped / 1000f,
                boilSeed = ((clamped / 160L).toInt() % 5) + 1,
            )
        }
        if (_uiState.value.isPlaying) {
            _uiState.value.activeScene.audioPath?.let { path ->
                audioEngine.playFile(path, clamped)
            }
        }
    }

    fun toggleAutoKeyframe() {
        _uiState.update {
            val next = !it.autoKeyframe
            it.copy(
                autoKeyframe = next,
                statusToast = if (next) "Auto Keyframe AKTIF" else "Auto Keyframe NONAKTIF",
            )
        }
    }

    fun setSelectedEasing(easing: KeyframeEasing) {
        _uiState.update { it.copy(selectedEasing = easing) }
        // Also update the keyframe right at the current playhead if one exists
        val st = _uiState.value
        val chId = st.selectedCharacter.id
        val near = st.activeScene.cues.firstOrNull {
            it.characterId == chId && kotlin.math.abs(it.timeMs - st.playheadMs) <= 160L
        }
        if (near != null) {
            updateActiveScene { sc ->
                sc.copy(cues = sc.cues.map { if (it.id == near.id) it.copy(easing = easing) else it })
            }
        }
    }

    fun toggleKeyframeAtPlayhead() {
        val st = _uiState.value
        val chId = st.selectedCharacter.id
        val existing = st.activeScene.cues.firstOrNull {
            (it.characterId == null || it.characterId == chId) &&
                kotlin.math.abs(it.timeMs - st.playheadMs) <= 160L
        }
        if (existing != null) {
            removeCue(existing.id)
            _uiState.update { it.copy(statusToast = "Keyframe dihapus") }
        } else {
            addCueAtPlayhead()
        }
    }

    fun jumpPrevKeyframe() {
        val st = _uiState.value
        val prev = st.activeScene.cues
            .filter { it.timeMs < st.playheadMs - 100L }
            .maxByOrNull { it.timeMs }
        if (prev != null) seekTo(prev.timeMs) else seekTo(0L)
    }

    fun jumpNextKeyframe() {
        val st = _uiState.value
        val next = st.activeScene.cues
            .filter { it.timeMs > st.playheadMs + 100L }
            .minByOrNull { it.timeMs }
        if (next != null) seekTo(next.timeMs) else seekTo(st.activeScene.durationMs)
    }

    fun addCueAtPlayhead() {
        val st = _uiState.value
        val effScene = st.effectiveSceneForStage
        val ch = effScene.characters.firstOrNull { it.id == st.selectedCharacter.id } ?: st.selectedCharacter
        val basePose = if (ch.anim == AnimPreset.NONE) {
            ch.pose
        } else {
            RigAnimator.evaluate(ch, st.animTimeSec * st.activeScene.animSpeed * ch.animSpeed).pose
        }
        upsertKeyframeForCharacter(
            timeMs = st.playheadMs,
            char = ch.copy(pose = basePose),
            scene = effScene,
            easing = st.selectedEasing,
        )
        _uiState.update { it.copy(statusToast = "Keyframe ◆ disimpan di ${formatTimeMs(st.playheadMs)}") }
    }

    private fun upsertKeyframeForCharacter(
        timeMs: Long,
        char: CharacterState,
        scene: SceneState,
        easing: KeyframeEasing = _uiState.value.selectedEasing,
    ) {
        updateActiveScene { sc ->
            val updated = sc.cues.toMutableList()
            val prevBase = sc.characters.firstOrNull { it.id == char.id } ?: char
            val hasAnyPoseKfForChar = updated.any { it.characterId == char.id && it.pose != null }

            // Pin starting anchor keyframe at 0.0s so the rig smoothly tweens from its initial pose to timeMs
            if (!hasAnyPoseKfForChar && timeMs > 160L) {
                val basePose = if (prevBase.anim == AnimPreset.NONE) {
                    prevBase.pose
                } else {
                    RigAnimator.evaluate(prevBase, 0f).pose
                }
                updated.add(
                    TimelineCue(
                        id = UUID.randomUUID().toString(),
                        timeMs = 0L,
                        characterId = char.id,
                        anim = AnimPreset.NONE,
                        brow = prevBase.brow,
                        mouth = prevBase.mouth,
                        camera = sc.camera,
                        vfx = sc.activeVfx,
                        caption = sc.caption.ifBlank { null },
                        posX = prevBase.posX,
                        posY = prevBase.posY,
                        scale = prevBase.scale,
                        pose = basePose,
                        eyeScaleY = prevBase.eyeScaleY,
                        pupilX = prevBase.pupilX,
                        pupilY = prevBase.pupilY,
                        easing = easing,
                    ),
                )
            }

            val existingIdx = updated.indexOfFirst {
                it.characterId == char.id && kotlin.math.abs(it.timeMs - timeMs) <= 160L
            }
            val prevCue = if (existingIdx >= 0) updated[existingIdx] else null
            val kf = TimelineCue(
                id = prevCue?.id ?: UUID.randomUUID().toString(),
                timeMs = prevCue?.timeMs ?: timeMs,
                characterId = char.id,
                anim = char.anim,
                brow = char.brow,
                mouth = char.mouth,
                camera = scene.camera,
                vfx = scene.activeVfx,
                caption = scene.caption.ifBlank { null },
                posX = char.posX,
                posY = char.posY,
                scale = char.scale,
                pose = char.pose,
                camZoom = prevCue?.camZoom ?: scene.camZoom,
                camX = prevCue?.camX ?: scene.camX,
                camY = prevCue?.camY ?: scene.camY,
                camTilt = prevCue?.camTilt ?: scene.camTilt,
                eyeScaleY = char.eyeScaleY,
                pupilX = char.pupilX,
                pupilY = char.pupilY,
                easing = prevCue?.easing ?: easing,
            )
            if (existingIdx >= 0) {
                updated[existingIdx] = kf
            } else {
                updated.add(kf)
            }
            sc.copy(cues = updated.sortedBy { it.timeMs })
        }
    }

    fun removeCue(cueId: String) {
        updateActiveScene { sc -> sc.copy(cues = sc.cues.filterNot { it.id == cueId }) }
    }

    // ---- Audio Upload & Live Mic Recording ----

    fun importAudioUri(uri: Uri) {
        val sceneId = _uiState.value.activeScene.id
        viewModelScope.launch {
            _uiState.update { it.copy(statusToast = "Memproses audio...") }
            val copied = audioEngine.copyAudioUriToInternal(uri, sceneId)
            if (copied == null) {
                _uiState.update { it.copy(statusToast = "Gagal membuka file audio") }
                return@launch
            }
            val (file, name) = copied
            val env = audioEngine.analyzeAudioFile(file.absolutePath)
            audioEnvelopes[sceneId] = env
            updateActiveScene { sc ->
                sc.copy(
                    audioPath = file.absolutePath,
                    audioName = name,
                    audioDurationMs = env.durationMs,
                    durationMs = env.durationMs.coerceIn(1500L, 120_000L),
                )
            }
            _uiState.update {
                it.copy(
                    waveformBars = env.waveformBars,
                    playheadMs = 0L,
                    statusToast = "Audio siap! ($name)",
                )
            }
        }
    }

    fun clearAudio() {
        val sceneId = _uiState.value.activeScene.id
        audioEngine.stopPlayback()
        audioEnvelopes.remove(sceneId)
        updateActiveScene { sc ->
            sc.copy(audioPath = null, audioName = null, audioDurationMs = 0L)
        }
        _uiState.update { it.copy(waveformBars = emptyList(), isPreviewingAudio = false, liveMouth = null, liveMicLevel = 0f) }
    }

    fun toggleAudioPreview() {
        val st = _uiState.value
        val path = st.activeScene.audioPath ?: return
        if (st.isRecording) return
        if (st.isPreviewingAudio) {
            audioEngine.stopPlayback()
            _uiState.update { it.copy(isPreviewingAudio = false) }
            return
        }
        if (st.isPlaying) {
            audioEngine.pausePlayback()
        }
        _uiState.update { it.copy(isPlaying = false, isPreviewingAudio = true) }
        audioEngine.playFile(path, 0L) {
            _uiState.update { it.copy(isPreviewingAudio = false) }
        }
    }

    fun setSpeakerMode(charId: String?) {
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
                _uiState.update { it.copy(isPreviewingAudio = false) }
            }
            val sceneId = _uiState.value.activeScene.id
            val started = audioEngine.startRecording(sceneId) { rms, zcr ->
                val sens = _uiState.value.activeScene.lipSensitivity
                val vol = (rms * sens).coerceIn(0f, 1f)
                val anim = _uiState.value.selectedCharacter.anim
                val mouth = RigAnimator.solveLipSyncMouth(vol, zcr, anim)
                val nodY = if (_uiState.value.activeScene.headNodOnTalk) vol * 6f else 0f
                _uiState.update {
                    it.copy(
                        liveMicLevel = vol,
                        liveMouth = mouth,
                        liveNodY = nodY,
                    )
                }
            }
            if (started) {
                _uiState.update { it.copy(isRecording = true, statusToast = "Merekam dubbing... Bicara sekarang!") }
            } else {
                _uiState.update { it.copy(statusToast = "Tidak bisa akses mikrofon") }
            }
        }
    }

    fun stopRecording() {
        val sceneId = _uiState.value.activeScene.id
        val file = audioEngine.stopRecording()
        _uiState.update { it.copy(isRecording = false, liveMicLevel = 0f, liveMouth = null, liveNodY = 0f) }
        if (file != null) {
            viewModelScope.launch {
                val env = audioEngine.analyzeAudioFile(file.absolutePath)
                audioEnvelopes[sceneId] = env
                updateActiveScene { sc ->
                    sc.copy(
                        audioPath = file.absolutePath,
                        audioName = "Rekaman Dubbing",
                        audioDurationMs = env.durationMs,
                        durationMs = env.durationMs.coerceIn(1500L, 120_000L),
                    )
                }
                _uiState.update {
                    it.copy(waveformBars = env.waveformBars, statusToast = "Rekaman tersimpan! Tekan Putar.")
                }
            }
        }
    }

    // ---- Rig, Character, Face Controls ----

    fun selectCharacter(id: String) = _uiState.update { it.copy(selectedCharId = id, selectedStickerId = null) }

    fun setView(view: RigView) {
        updateSelectedChar { c ->
            c.copy(view = view, pose = if (c.anim == AnimPreset.NONE) RigAnimator.restPose(view) else c.pose)
        }
    }

    private fun previewTimeForPreset(anim: AnimPreset): Float = when (anim) {
        AnimPreset.NONE -> 0f
        AnimPreset.JUMP -> 0.56f
        AnimPreset.WAVE -> 0.20f
        AnimPreset.TALK -> 0.30f
        AnimPreset.WALK -> 0.26f
        AnimPreset.RUN -> 0.14f
        AnimPreset.ANGRY -> 0.22f
        AnimPreset.SHOCK -> 0.12f
        AnimPreset.SAD -> 0.20f
        AnimPreset.THINK -> 0.30f
        AnimPreset.LAUGH -> 0.18f
        AnimPreset.DANCE -> 0.22f
        AnimPreset.DIZZY -> 0.30f
        AnimPreset.IDLE -> 0.45f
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
            val previewDurationMs = 1400L
            while (System.currentTimeMillis() - startMs < previewDurationMs) {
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
        val targetId = st.selectedCharacter.id
        val playhead = st.playheadMs
        updateActiveScene { sc ->
            val updatedChars = sc.characters.map { c -> if (c.id == targetId) c.copy(anim = anim) else c }
            // Also update the active keyframe cue controlling playheadMs so the user sees the new animation immediately!
            val activeCueIdx = sc.cues
                .withIndex()
                .filter { it.value.characterId == targetId && it.value.timeMs <= playhead && it.value.anim != null }
                .maxByOrNull { it.value.timeMs }
                ?.index
            val updatedCues = if (activeCueIdx != null) {
                sc.cues.mapIndexed { idx, cue -> if (idx == activeCueIdx) cue.copy(anim = anim) else cue }
            } else {
                sc.cues
            }
            sc.copy(characters = updatedChars, cues = updatedCues)
        }
        // When paused, play a quick 1.4s preview so the user clearly sees the motion, then stop cleanly!
        if (!st.isPlaying) {
            startPresetPreview(anim)
        }
    }

    fun resetPose() {
        cancelPresetPreview()
        val st = _uiState.value
        val targetId = st.selectedCharacter.id
        val playhead = st.playheadMs
        updateActiveScene { sc ->
            val updatedChars = sc.characters.map { c ->
                if (c.id == targetId) {
                    c.copy(
                        anim = AnimPreset.NONE,
                        pose = RigAnimator.restPose(c.view),
                    )
                } else c
            }
            // Only update the active cue controlling the playhead — preserve Wajah and other keyframes!
            val activeCueIdx = sc.cues
                .withIndex()
                .filter { it.value.characterId == targetId && it.value.timeMs <= playhead && (it.value.anim != null || it.value.pose != null) }
                .maxByOrNull { it.value.timeMs }
                ?.index
            val updatedCues = if (activeCueIdx != null) {
                val targetChar = updatedChars.firstOrNull { it.id == targetId }
                sc.cues.mapIndexed { idx, cue ->
                    if (idx == activeCueIdx && targetChar != null) {
                        cue.copy(anim = AnimPreset.NONE, pose = targetChar.pose)
                    } else cue
                }
            } else sc.cues
            sc.copy(characters = updatedChars, cues = updatedCues)
        }
        _uiState.update { it.copy(statusToast = "Pose badan direset") }
    }

    private fun applyFaceCueUpdate(
        brow: BrowMode? = null,
        mouth: MouthShape? = null,
        eyeScaleY: Float? = null,
        pupilX: Float? = null,
        pupilY: Float? = null,
    ) {
        val st = _uiState.value
        val targetId = st.selectedCharacter.id
        val playhead = st.playheadMs
        val recordKf = st.autoKeyframe && playhead > 160L
        val easing = st.selectedEasing
        updateActiveScene { sc ->
            val prevChar = sc.characters.firstOrNull { it.id == targetId } ?: return@updateActiveScene sc
            val newChar = prevChar.copy(
                brow = brow ?: prevChar.brow,
                mouth = mouth ?: prevChar.mouth,
                eyeScaleY = eyeScaleY ?: prevChar.eyeScaleY,
                pupilX = pupilX ?: prevChar.pupilX,
                pupilY = pupilY ?: prevChar.pupilY,
            )
            val updatedChars = if (recordKf) {
                sc.characters
            } else {
                sc.characters.map { c -> if (c.id == targetId) newChar else c }
            }
            val updatedCues = sc.cues.toMutableList()
            if (recordKf) {
                val hasFaceAnchor = updatedCues.any {
                    it.characterId == targetId && (it.brow != null || it.mouth != null || it.eyeScaleY != null || it.pupilX != null)
                }
                if (!hasFaceAnchor) {
                    updatedCues.add(
                        TimelineCue(
                            id = UUID.randomUUID().toString(),
                            timeMs = 0L,
                            characterId = targetId,
                            brow = prevChar.brow,
                            mouth = prevChar.mouth,
                            eyeScaleY = prevChar.eyeScaleY,
                            pupilX = prevChar.pupilX,
                            pupilY = prevChar.pupilY,
                            easing = easing,
                        ),
                    )
                }
                val nearIdx = updatedCues.indexOfFirst {
                    it.characterId == targetId && kotlin.math.abs(it.timeMs - playhead) <= 160L
                }
                if (nearIdx >= 0) {
                    val prev = updatedCues[nearIdx]
                    updatedCues[nearIdx] = prev.copy(
                        brow = brow ?: prev.brow,
                        mouth = mouth ?: prev.mouth,
                        eyeScaleY = eyeScaleY ?: prev.eyeScaleY,
                        pupilX = pupilX ?: prev.pupilX,
                        pupilY = pupilY ?: prev.pupilY,
                    )
                } else {
                    updatedCues.add(
                        TimelineCue(
                            id = UUID.randomUUID().toString(),
                            timeMs = playhead,
                            characterId = targetId,
                            brow = brow,
                            mouth = mouth,
                            eyeScaleY = eyeScaleY,
                            pupilX = pupilX,
                            pupilY = pupilY,
                            easing = easing,
                        ),
                    )
                }
            } else {
                val activeCueIdx = updatedCues
                    .withIndex()
                    .filter {
                        it.value.characterId == targetId &&
                            it.value.timeMs <= playhead &&
                            (it.value.brow != null || it.value.mouth != null || it.value.eyeScaleY != null || it.value.pupilX != null || it.value.pupilY != null)
                    }
                    .maxByOrNull { it.value.timeMs }
                    ?.index
                if (activeCueIdx != null) {
                    val prev = updatedCues[activeCueIdx]
                    updatedCues[activeCueIdx] = prev.copy(
                        brow = brow ?: prev.brow,
                        mouth = mouth ?: prev.mouth,
                        eyeScaleY = eyeScaleY ?: prev.eyeScaleY,
                        pupilX = pupilX ?: prev.pupilX,
                        pupilY = pupilY ?: prev.pupilY,
                    )
                }
            }
            sc.copy(characters = updatedChars, cues = updatedCues.sortedBy { it.timeMs })
        }
    }

    fun lookAt(x: Float, y: Float) = applyFaceCueUpdate(pupilX = x, pupilY = y)

    fun setBrow(brow: BrowMode) = applyFaceCueUpdate(brow = brow)

    fun setMouth(mouth: MouthShape) = applyFaceCueUpdate(mouth = mouth)

    fun setFaceOverride(brow: BrowMode, mouth: MouthShape) = applyFaceCueUpdate(brow = brow, mouth = mouth)

    fun setEyeScaleY(scaleY: Float) = applyFaceCueUpdate(eyeScaleY = scaleY)
    fun setAccessory(acc: AccessoryType) = updateSelectedChar { it.copy(accessory = acc) }
    fun setHandProp(prop: HandPropType) = updateSelectedChar { it.copy(handProp = prop) }
    fun setBodyColor(hex: Long) = updateSelectedChar { it.copy(bodyColorHex = hex) }
    fun setCharScale(scale: Float) {
        val clamped = scale.coerceIn(0.45f, 1.8f)
        val st = _uiState.value
        val shouldRecordKf = st.autoKeyframe && st.activeScene.cues.isNotEmpty()
        updateSelectedChar { it.copy(scale = clamped) }
        if (shouldRecordKf) {
            val ch = st.effectiveSceneForStage.characters.firstOrNull { it.id == st.selectedCharacter.id } ?: st.selectedCharacter
            upsertKeyframeForCharacter(st.playheadMs, ch.copy(scale = clamped), st.effectiveSceneForStage)
        }
    }
    fun setOutlineEnabled(enabled: Boolean) = updateSelectedChar { it.copy(outlineEnabled = enabled) }
    fun setOutlineWidth(width: Float) = updateSelectedChar { it.copy(outlineWidth = width.coerceIn(2f, 14f)) }
    fun setWithFeet(withFeet: Boolean) = updateSelectedChar { it.copy(withFeet = withFeet) }
    fun setShowShadow(show: Boolean) = updateSelectedChar { it.copy(showShadow = show) }
    fun setRoughness(roughness: Float) = updateSelectedChar { it.copy(roughness = roughness.coerceIn(0f, 8f)) }
    fun setLineBoil(enabled: Boolean) = updateSelectedChar { it.copy(lineBoil = enabled) }
    fun setLipSyncEnabled(enabled: Boolean) = updateSelectedChar { it.copy(lipSyncEnabled = enabled) }
    fun setCharName(name: String) = updateSelectedChar { it.copy(name = name) }

    fun setAnimSpeed(speed: Float) = updateSelectedChar { it.copy(animSpeed = speed.coerceIn(0.4f, 2.2f)) }
    fun setLipSensitivity(sens: Float) = updateActiveScene { it.copy(lipSensitivity = sens.coerceIn(0.4f, 2.6f)) }
    fun setHeadNod(enabled: Boolean) = updateActiveScene { it.copy(headNodOnTalk = enabled) }

    fun moveCharacter(charId: String, normX: Float, normY: Float) {
        val st = _uiState.value
        val clampedX = normX.coerceIn(0.08f, 0.92f)
        val clampedY = normY.coerceIn(0.35f, 0.98f)
        val shouldRecordKf = st.autoKeyframe && (st.playheadMs > 0L || st.activeScene.cues.any { it.characterId == charId && it.posX != null })

        updateActiveScene { sc ->
            sc.copy(
                characters = sc.characters.map { c ->
                    if (c.id == charId) c.copy(posX = clampedX, posY = clampedY)
                    else c
                },
            )
        }
        if (shouldRecordKf) {
            val effScene = st.effectiveSceneForStage
            val target = effScene.characters.firstOrNull { it.id == charId } ?: return
            upsertKeyframeForCharacter(
                timeMs = st.playheadMs,
                char = target.copy(posX = clampedX, posY = clampedY),
                scene = effScene,
            )
        }
    }

    fun dragRigHandle(handleId: String, localX: Float, localY: Float) {
        cancelPresetPreview()
        val st = _uiState.value
        val effScene = st.effectiveSceneForStage
        val c = effScene.characters.firstOrNull { it.id == st.selectedCharacter.id } ?: st.selectedCharacter
        val mode34 = c.view.is34
        val basePose = if (c.anim == AnimPreset.NONE) {
            c.pose
        } else {
            RigAnimator.evaluate(c, st.animTimeSec * st.activeScene.animSpeed * c.animSpeed).pose
        }
        val updatedPose: RigPose = when (handleId) {
            "head" -> basePose.copy(
                lean = (localX - (if (mode34) 316f else 300f)).coerceIn(-75f, 75f),
                squash = (localY - 58f).coerceIn(-35f, 48f),
            )
            "armL" -> basePose.copy(armL = Vec2(localX.coerceIn(20f, 580f), localY.coerceIn(0f, 590f)))
            "armR" -> basePose.copy(armR = Vec2(localX.coerceIn(20f, 580f), localY.coerceIn(0f, 590f)))
            "legL" -> basePose.copy(legL = Vec2(localX.coerceIn(20f, 580f), localY.coerceIn(200f, 590f)))
            "legR" -> basePose.copy(legR = Vec2(localX.coerceIn(20f, 580f), localY.coerceIn(200f, 590f)))
            else -> basePose
        }
        val updatedChar = c.copy(anim = AnimPreset.NONE, pose = updatedPose)

        updateSelectedChar { it.copy(anim = AnimPreset.NONE, pose = updatedPose) }

        val shouldRecordKf = st.autoKeyframe && (st.playheadMs > 0L || st.activeScene.cues.any { it.characterId == c.id && it.pose != null })
        if (shouldRecordKf) {
            upsertKeyframeForCharacter(
                timeMs = st.playheadMs,
                char = updatedChar,
                scene = effScene,
            )
        }
    }

    fun addCharacter() {
        val current = _uiState.value.activeScene.characters
        if (current.size >= 3) {
            _uiState.update { it.copy(statusToast = "Maksimal 3 karakter per scene") }
            return
        }
        val names = listOf("Budi", "Asep", "Udin")
        val colors = listOf(0xFFFFFE22L, 0xFF38BDF8L, 0xFFFB7185L)
        val idx = current.size
        val newChar = CharacterState(
            id = UUID.randomUUID().toString(),
            name = names.getOrElse(idx) { "Tokoh ${idx + 1}" },
            bodyColorHex = colors.getOrElse(idx) { 0xFF4ADE80L },
            view = if (idx % 2 == 1) RigView.THREE_QUARTER_LEFT else RigView.THREE_QUARTER_RIGHT,
            posX = when (idx) { 0 -> 0.50f; 1 -> 0.72f; else -> 0.50f },
            posY = 0.85f,
            scale = 0.88f,
            accessory = if (idx == 2) AccessoryType.HAIR else AccessoryType.NONE,
            pose = RigAnimator.restPose(if (idx % 2 == 1) RigView.THREE_QUARTER_LEFT else RigView.THREE_QUARTER_RIGHT),
        )
        updateActiveScene { sc -> sc.copy(characters = sc.characters + newChar) }
        _uiState.update { it.copy(selectedCharId = newChar.id) }
    }

    fun removeSelectedCharacter() {
        val sc = _uiState.value.activeScene
        if (sc.characters.size <= 1) {
            _uiState.update { it.copy(statusToast = "Minimal 1 karakter di panggung") }
            return
        }
        val delId = _uiState.value.selectedCharacter.id
        val remaining = sc.characters.filterNot { it.id == delId }
        updateActiveScene { it.copy(characters = remaining) }
        _uiState.update { it.copy(selectedCharId = remaining.first().id) }
    }

    // ---- Camera, VFX, Caption, Background ----

    enum class CameraMotionPreset(val label: String) {
        ZOOM_IN("Zoom In"),
        ZOOM_OUT("Zoom Out"),
        PAN_LR("Pan Kiri→Kanan"),
    }

    fun setCamera(preset: CameraPreset) {
        val t = preset.toTransform()
        applyCameraChange(preset, t.zoom, t.x, t.y, t.tilt, forceCue = false)
    }

    fun focusCameraOnCharacter(charId: String) {
        val st = _uiState.value
        val ch = st.effectiveSceneForStage.characters.firstOrNull { it.id == charId } ?: return
        val targetX = (ch.posX - 0.5f).coerceIn(-0.5f, 0.5f)
        val targetY = ((ch.posY - 0.36f * ch.scale) - 0.5f).coerceIn(-0.4f, 0.4f)
        val preset = if (ch.posX < 0.45f) CameraPreset.CLOSE_LEFT else if (ch.posX > 0.55f) CameraPreset.CLOSE_RIGHT else CameraPreset.ZOOM_ACTIVE
        applyCameraChange(preset, 1.78f, targetX, targetY, 0f, forceCue = false)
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
        val sc = st.activeScene
        val endMs = (sc.durationMs - 100L).coerceAtLeast(300L)
        val targetChar = sc.characters.firstOrNull { it.id == st.selectedCharId }
            ?: sc.characters.firstOrNull { it.lipSyncEnabled }
            ?: sc.characters.firstOrNull()
        val focusX = ((targetChar?.posX ?: 0.5f) - 0.5f).coerceIn(-0.5f, 0.5f)
        val focusY = (((targetChar?.posY ?: 0.85f) - 0.35f * (targetChar?.scale ?: 1f)) - 0.5f).coerceIn(-0.4f, 0.4f)

        val (startCam, endCam) = when (motion) {
            CameraMotionPreset.ZOOM_IN ->
                Triple(1.0f, 0f, 0f) to Triple(1.75f, focusX, focusY)
            CameraMotionPreset.ZOOM_OUT ->
                Triple(1.75f, focusX, focusY) to Triple(1.0f, 0f, 0f)
            CameraMotionPreset.PAN_LR ->
                Triple(1.35f, -0.22f, focusY * 0.6f) to Triple(1.35f, 0.22f, focusY * 0.6f)
        }

        val easing = KeyframeEasing.EASE_IN_OUT
        updateActiveScene { current ->
            val keptCues = stripCameraFieldsFromCues(current.cues).toMutableList()
            keptCues.add(
                TimelineCue(
                    id = UUID.randomUUID().toString(),
                    timeMs = 0L,
                    camera = if (startCam.first <= 1.05f) CameraPreset.NORMAL else CameraPreset.ZOOM_ACTIVE,
                    camZoom = startCam.first,
                    camX = startCam.second,
                    camY = startCam.third,
                    camTilt = 0f,
                    easing = easing,
                ),
            )
            keptCues.add(
                TimelineCue(
                    id = UUID.randomUUID().toString(),
                    timeMs = endMs,
                    camera = if (endCam.first <= 1.05f) CameraPreset.NORMAL else CameraPreset.ZOOM_ACTIVE,
                    camZoom = endCam.first,
                    camX = endCam.second,
                    camY = endCam.third,
                    camTilt = 0f,
                    easing = easing,
                ),
            )
            current.copy(
                camera = if (startCam.first <= 1.05f) CameraPreset.NORMAL else CameraPreset.ZOOM_ACTIVE,
                camZoom = startCam.first,
                camX = startCam.second,
                camY = startCam.third,
                camTilt = 0f,
                cues = keptCues.sortedBy { it.timeMs },
            )
        }
        _uiState.update { it.copy(statusToast = "Gerak '${motion.label}' aktif — tekan Putar!") }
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

    fun resetCamera() {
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
        _uiState.update { it.copy(statusToast = "Kamera & keyframe kamera direset") }
    }

    private fun stripCameraFieldsFromCues(cues: List<TimelineCue>): List<TimelineCue> {
        return cues.mapNotNull { cue ->
            if (cue.camera == null && cue.camZoom == null && cue.camX == null && cue.camY == null && cue.camTilt == null) {
                cue
            } else {
                val cleared = cue.copy(camera = null, camZoom = null, camX = null, camY = null, camTilt = null)
                val stillHasData = cleared.characterId != null ||
                    cleared.posX != null ||
                    cleared.posY != null ||
                    cleared.scale != null ||
                    cleared.pose != null ||
                    cleared.eyeScaleY != null ||
                    cleared.pupilX != null ||
                    cleared.pupilY != null ||
                    cleared.vfx != null ||
                    cleared.caption != null
                if (stillHasData) cleared else null
            }
        }
    }

    fun addCameraKeyframeAtPlayhead() {
        val st = _uiState.value
        val eff = st.effectiveSceneForStage
        applyCameraChange(eff.camera, eff.camZoom, eff.camX, eff.camY, eff.camTilt, forceCue = true)
        _uiState.update { it.copy(statusToast = "Keyframe kamera ◆ disimpan di ${formatTimeMs(st.playheadMs)}") }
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
            val updated = sc.cues.toMutableList()
            val hasCamKf = updated.any { it.characterId == null && (it.camZoom != null || it.camera != null) }
            if (recordKf && !hasCamKf && playhead > 160L) {
                updated.add(
                    TimelineCue(
                        id = UUID.randomUUID().toString(),
                        timeMs = 0L,
                        camera = sc.camera,
                        camZoom = sc.camZoom,
                        camX = sc.camX,
                        camY = sc.camY,
                        camTilt = sc.camTilt,
                        easing = easing,
                    ),
                )
            }
            if (recordKf) {
                // Only match global camera cues so we never overwrite character pose keyframes!
                val nearIdx = updated.indexOfFirst {
                    it.characterId == null &&
                        (it.camZoom != null || it.camera != null) &&
                        kotlin.math.abs(it.timeMs - playhead) <= 160L
                }
                if (nearIdx >= 0) {
                    val prev = updated[nearIdx]
                    updated[nearIdx] = prev.copy(
                        camera = preset,
                        camZoom = zoom,
                        camX = x,
                        camY = y,
                        camTilt = tilt,
                        easing = if (forceCue) easing else prev.easing,
                    )
                } else {
                    updated.add(
                        TimelineCue(
                            id = UUID.randomUUID().toString(),
                            timeMs = playhead,
                            camera = preset,
                            camZoom = zoom,
                            camX = x,
                            camY = y,
                            camTilt = tilt,
                            easing = easing,
                        ),
                    )
                }
            } else {
                // At 0.0s or manual mode: update latest active camera cue controlling playhead so change shows immediately
                val activeCamIdx = updated
                    .withIndex()
                    .filter { it.value.characterId == null && it.value.timeMs <= playhead && (it.value.camZoom != null || it.value.camera != null) }
                    .maxByOrNull { it.value.timeMs }
                    ?.index
                if (activeCamIdx != null) {
                    updated[activeCamIdx] = updated[activeCamIdx].copy(
                        camera = preset,
                        camZoom = zoom,
                        camX = x,
                        camY = y,
                        camTilt = tilt,
                    )
                }
            }
            sc.copy(
                camera = preset,
                camZoom = zoom,
                camX = x,
                camY = y,
                camTilt = tilt,
                cues = updated.sortedBy { it.timeMs },
            )
        }
    }

    fun toggleVfx(vfx: ComicVfx) {
        val st = _uiState.value
        val playhead = st.playheadMs
        val targetId = st.selectedCharacter.id
        var turnedOnShake = false

        if (vfx.isHeadVfx) {
            updateActiveScene { sc ->
                val targetChar = sc.characters.firstOrNull { it.id == targetId } ?: return@updateActiveScene sc
                val baseList = if (targetChar.headVfx.isNotEmpty()) {
                    targetChar.headVfx
                } else {
                    sc.activeVfx.filter { it.isHeadVfx }
                }
                val updatedHead = baseList.toMutableList()
                if (updatedHead.contains(vfx)) updatedHead.remove(vfx) else updatedHead.add(vfx)
                val updatedChars = sc.characters.map { c ->
                    if (c.id == targetId) c.copy(headVfx = updatedHead) else c
                }
                // Strip legacy head VFX from scene.activeVfx so symbols stay strictly on the target character
                val cleanedScreenVfx = sc.activeVfx.filterNot { it.isHeadVfx }
                val updatedCues = sc.cues.map { cue ->
                    if (cue.vfx != null) cue.copy(vfx = cue.vfx.filterNot { it.isHeadVfx }) else cue
                }
                sc.copy(characters = updatedChars, activeVfx = cleanedScreenVfx, cues = updatedCues)
            }
        } else {
            updateActiveScene { sc ->
                val currentList = sc.cues
                    .filter { it.timeMs <= playhead && it.vfx != null }
                    .maxByOrNull { it.timeMs }
                    ?.vfx ?: sc.activeVfx
                val list = currentList.toMutableList()
                if (list.contains(vfx)) {
                    list.remove(vfx)
                } else {
                    list.add(vfx)
                    if (vfx == ComicVfx.SHAKE) turnedOnShake = true
                }
                val activeCueIdx = sc.cues
                    .withIndex()
                    .filter { it.value.timeMs <= playhead && it.value.vfx != null }
                    .maxByOrNull { it.value.timeMs }
                    ?.index
                val updatedCues = if (activeCueIdx != null) {
                    sc.cues.mapIndexed { idx, cue -> if (idx == activeCueIdx) cue.copy(vfx = list) else cue }
                } else sc.cues
                sc.copy(activeVfx = list, cues = updatedCues)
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

    fun selectSticker(id: String?) = _uiState.update { it.copy(selectedStickerId = id) }

    fun addSticker(type: StickerType) {
        val st = _uiState.value
        val sc = st.activeScene
        val ch = sc.characters.firstOrNull { it.id == st.selectedCharId } ?: sc.characters.firstOrNull()
        val stagger = (sc.stickers.size % 4) * 0.055f
        val baseX = (ch?.posX ?: 0.5f) + 0.14f + (stagger * 0.6f)
        val baseY = (ch?.posY ?: 0.85f) - 0.52f + stagger
        val spawnX = if (baseX > 0.85f) ((ch?.posX ?: 0.5f) - 0.16f - stagger * 0.4f).coerceIn(0.15f, 0.85f) else baseX.coerceIn(0.15f, 0.85f)
        val spawnY = baseY.coerceIn(0.16f, 0.72f)
        val newSticker = StickerOverlay(
            id = "stk_${UUID.randomUUID().toString().take(8)}",
            type = type,
            posX = spawnX,
            posY = spawnY,
            scale = 1.0f,
            rotation = 0f,
        )
        _uiState.update { state ->
            val scenes = state.project.scenes.toMutableList()
            val cur = scenes.getOrNull(state.activeSceneIndex) ?: return@update state
            scenes[state.activeSceneIndex] = cur.copy(stickers = cur.stickers + newSticker)
            state.copy(
                project = state.project.copy(scenes = scenes),
                selectedStickerId = newSticker.id,
            )
        }
        scheduleAutoSave()
    }

    fun moveSticker(id: String, normX: Float, normY: Float) {
        val clampedX = normX.coerceIn(0.05f, 0.95f)
        val clampedY = normY.coerceIn(0.05f, 0.95f)
        updateActiveScene { sc ->
            sc.copy(
                stickers = sc.stickers.map { s ->
                    if (s.id == id) s.copy(posX = clampedX, posY = clampedY) else s
                },
            )
        }
    }

    fun scaleSticker(id: String, scale: Float) {
        val clamped = scale.coerceIn(0.4f, 2.8f)
        updateActiveScene { sc ->
            sc.copy(
                stickers = sc.stickers.map { s ->
                    if (s.id == id) s.copy(scale = clamped) else s
                },
            )
        }
    }

    fun rotateSticker(id: String, rotationDeg: Float) {
        val normalized = ((rotationDeg + 180f) % 360f + 360f) % 360f - 180f
        updateActiveScene { sc ->
            sc.copy(
                stickers = sc.stickers.map { s ->
                    if (s.id == id) s.copy(rotation = normalized) else s
                },
            )
        }
    }

    fun transformSticker(id: String, scale: Float, rotationDeg: Float) {
        val clampedScale = scale.coerceIn(0.4f, 2.8f)
        val normalizedRot = ((rotationDeg + 180f) % 360f + 360f) % 360f - 180f
        updateActiveScene { sc ->
            sc.copy(
                stickers = sc.stickers.map { s ->
                    if (s.id == id) s.copy(scale = clampedScale, rotation = normalizedRot) else s
                },
            )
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
        updateActiveScene { sc ->
            val activeCueIdx = sc.cues
                .withIndex()
                .filter { it.value.timeMs <= playhead && it.value.caption != null }
                .maxByOrNull { it.value.timeMs }
                ?.index
            val updatedCues = if (activeCueIdx != null) {
                sc.cues.mapIndexed { idx, cue -> if (idx == activeCueIdx) cue.copy(caption = text) else cue }
            } else sc.cues
            sc.copy(caption = text, cues = updatedCues)
        }
    }

    fun setBackground(preset: BackgroundPreset) {
        updateActiveScene { it.copy(background = preset) }
        loadBgForScene(_uiState.value.activeScene)
    }

    fun setCustomBackgroundUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val dir = File(ctx.filesDir, "backgrounds").apply { mkdirs() }
            val outFile = File(dir, "bg_${System.currentTimeMillis()}.jpg")
            val ok = runCatching {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output) }
                } != null
            }.getOrDefault(false)
            if (ok) {
                withContext(Dispatchers.Main) {
                    updateActiveScene { sc ->
                        sc.copy(background = BackgroundPreset.GALLERY, customBgUri = outFile.absolutePath)
                    }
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
        val sc = st.project.scenes[safeIdx]
        _uiState.update {
            it.copy(
                activeSceneIndex = safeIdx,
                selectedCharId = sc.characters.firstOrNull()?.id,
                selectedStickerId = null,
                playheadMs = 0L,
                animTimeSec = 0f,
                boilSeed = 1,
                isPlaying = false,
                isPreviewingAudio = false,
                waveformBars = audioEnvelopes[sc.id]?.waveformBars ?: emptyList(),
            )
        }
        loadBgForScene(sc)
    }

    fun selectSceneGroup(groupId: String) {
        val st = _uiState.value
        val firstIdx = st.project.scenes.indexOfFirst { it.sceneGroupId == groupId }
        if (firstIdx >= 0) selectScene(firstIdx)
    }

    fun addSceneGroup() {
        cancelPresetPreview()
        audioEngine.stopPlayback()
        val st = _uiState.value
        val current = st.activeScene
        val nextSceneNum = st.sceneGroups.size + 1
        val newGroupId = "group_${UUID.randomUUID().toString().take(8)}"
        val newGroupName = "Scene $nextSceneNum"
        val firstShot = SceneState(
            id = UUID.randomUUID().toString(),
            sceneGroupId = newGroupId,
            sceneGroupName = newGroupName,
            title = "Shot 1",
            durationMs = 2000L,
            background = when (nextSceneNum % 3) {
                0 -> BackgroundPreset.JALAN
                2 -> BackgroundPreset.KAMAR
                else -> BackgroundPreset.WARUNG
            },
            camera = CameraPreset.NORMAL,
            camZoom = 1.0f,
            camX = 0.0f,
            camY = 0.0f,
            camTilt = 0.0f,
            characters = current.characters.map {
                it.copy(anim = AnimPreset.IDLE, brow = BrowMode.NORMAL, mouth = MouthShape.IDLE)
            },
        )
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
                statusToast = "$newGroupName dibuat — silakan isi Shot-nya!",
            )
        }
        loadBgForScene(firstShot)
        scheduleAutoSave()
    }

    fun renameActiveSceneGroup(name: String) {
        val groupId = _uiState.value.activeSceneGroupId
        val clean = name.take(20)
        _uiState.update { st ->
            val updated = st.project.scenes.map { sc ->
                if (sc.sceneGroupId == groupId) sc.copy(sceneGroupName = clean) else sc
            }
            st.copy(project = st.project.copy(scenes = updated))
        }
        scheduleAutoSave()
    }

    fun deleteActiveSceneGroup() {
        cancelPresetPreview()
        audioEngine.stopPlayback()
        val st = _uiState.value
        if (st.sceneGroups.size <= 1) {
            _uiState.update { it.copy(statusToast = "Minimal 1 scene dalam proyek") }
            return
        }
        val groupId = st.activeSceneGroupId
        val remaining = st.project.scenes.filterNot { it.sceneGroupId == groupId }
        if (remaining.isEmpty()) return
        val newIdx = st.activeSceneIndex.coerceAtMost(remaining.lastIndex)
        _uiState.update {
            it.copy(
                project = it.project.copy(scenes = remaining),
                activeSceneIndex = newIdx,
                selectedCharId = remaining[newIdx].characters.firstOrNull()?.id,
                selectedStickerId = null,
                playheadMs = 0L,
                animTimeSec = 0f,
                isPlaying = false,
                waveformBars = audioEnvelopes[remaining[newIdx].id]?.waveformBars ?: emptyList(),
                statusToast = "Scene dihapus",
            )
        }
        loadBgForScene(remaining[newIdx])
        scheduleAutoSave()
    }

    fun addScene() {
        cancelPresetPreview()
        audioEngine.stopPlayback()
        val st = _uiState.value
        val current = st.activeScene
        val groupShots = st.shotsInActiveGroup
        val nextShotNum = groupShots.size + 1
        val newShot = current.copy(
            id = UUID.randomUUID().toString(),
            sceneGroupId = current.sceneGroupId,
            sceneGroupName = current.sceneGroupName,
            title = "Shot $nextShotNum",
            cues = emptyList(),
            camera = CameraPreset.NORMAL,
            camZoom = 1.0f,
            camX = 0.0f,
            camY = 0.0f,
            camTilt = 0.0f,
            activeVfx = emptyList(),
            audioPath = null,
            audioName = null,
            audioDurationMs = 0L,
            caption = "",
            durationMs = 2000L,
            characters = current.characters.map { it.copy(anim = AnimPreset.IDLE, brow = BrowMode.NORMAL, mouth = MouthShape.IDLE) },
        )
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
                statusToast = "Shot $nextShotNum ditambah ke ${current.sceneGroupName}!",
            )
        }
        loadBgForScene(newShot)
        scheduleAutoSave()
    }

    fun duplicateActiveScene() {
        cancelPresetPreview()
        val current = _uiState.value.activeScene
        val copyScene = current.copy(
            id = UUID.randomUUID().toString(),
            title = "${current.title} (Salin)",
            cues = current.cues.map { it.copy(id = UUID.randomUUID().toString()) },
        )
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
                statusToast = "Shot diduplikat!",
            )
        }
        scheduleAutoSave()
    }

    fun renameActiveScene(title: String) {
        updateActiveScene { it.copy(title = title.take(24)) }
    }

    fun moveActiveScene(delta: Int) {
        val st = _uiState.value
        val curIdx = st.activeSceneIndex
        val targetIdx = curIdx + delta
        if (targetIdx !in st.project.scenes.indices) return
        // Keep reordering inside the active Scene group so scenes never scramble!
        if (st.project.scenes[targetIdx].sceneGroupId != st.activeSceneGroupId) return
        val list = st.project.scenes.toMutableList()
        val item = list.removeAt(curIdx)
        list.add(targetIdx, item)
        _uiState.update {
            it.copy(
                project = it.project.copy(scenes = list),
                activeSceneIndex = targetIdx,
            )
        }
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

    // ---- Projects Management ----

    fun loadSampleFilmProject() {
        cancelPresetPreview()
        audioEngine.stopPlayback()
        val sample = createStarterProject().copy(id = UUID.randomUUID().toString(), updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveProject(sample)
            loadProjectIntoStudio(sample)
            _uiState.update { it.copy(showProjectsSheet = false, statusToast = "Contoh 2 Scene (5 Shot) dimuat!") }
        }
    }

    fun createNewProject(name: String) {
        val cleanName = name.trim().ifBlank { "Episode Baru" }
        val newProj = ProjectData(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            scenes = listOf(
                SceneState(
                    id = UUID.randomUUID().toString(),
                    title = "Scene 1",
                    background = BackgroundPreset.KAMAR,
                    characters = listOf(CharacterState(id = UUID.randomUUID().toString(), name = "Budi", posX = 0.5f, posY = 0.85f)),
                ),
            ),
        )
        viewModelScope.launch {
            repository.saveProject(newProj)
            loadProjectIntoStudio(newProj)
            _uiState.update { it.copy(showProjectsSheet = false, statusToast = "Proyek '$cleanName' dibuat!") }
        }
    }

    fun openProject(project: ProjectData) {
        stopPlayback()
        loadProjectIntoStudio(project)
        _uiState.update { it.copy(showProjectsSheet = false) }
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
                val next = rest.firstOrNull() ?: createStarterProject().also { repository.saveProject(it) }
                loadProjectIntoStudio(next)
            }
        }
    }

    // ---- Video Export ----

    fun exportVideo() {
        if (_uiState.value.isPlaying) stopPlayback()
        _uiState.update { it.copy(exportState = ExportUiState.Running(0f)) }
        viewModelScope.launch {
            val result = VideoExporter.exportProjectMp4(
                context = getApplication(),
                project = _uiState.value.project,
                audioEnvelopes = audioEnvelopes,
                onProgress = { p -> _uiState.update { it.copy(exportState = ExportUiState.Running(p)) } },
            )
            result.fold(
                onSuccess = { res -> _uiState.update { it.copy(exportState = ExportUiState.Success(res)) } },
                onFailure = { err -> _uiState.update { it.copy(exportState = ExportUiState.Error(err.message ?: "Gagal export MP4")) } },
            )
        }
    }

    fun dismissExportDialog() = _uiState.update { it.copy(exportState = ExportUiState.Idle) }

    override fun onCleared() {
        super.onCleared()
        cancelPresetPreview()
        audioEngine.release()
    }
}

fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    val tenths = (ms % 1000L) / 100L
    return "%02d:%02d.%d".format(min, sec, tenths)
}
