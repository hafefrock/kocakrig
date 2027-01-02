package com.example.ui

import android.graphics.Bitmap
import com.example.export.ExportResult
import com.example.model.CharacterState
import com.example.model.ExportFps
import com.example.model.ExportResolution
import com.example.model.KeyframeEasing
import com.example.model.MouthShape
import com.example.model.ProjectData
import com.example.model.SavedAudioItem
import com.example.model.SavedPropItem
import com.example.model.SceneGroupSummary
import com.example.model.SceneState
import com.example.model.SceneTransition
import com.example.model.StudioTab
import com.example.model.VoiceClip
import com.example.model.createBlankProject
import com.example.rig.KeyframeEvaluator
import kotlin.math.abs

enum class AppScreen {
    GAMBAR,
    DASHBOARD,
    STUDIO,
}

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Running(val progress: Float) : ExportUiState
    data class Success(val result: ExportResult) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

data class StudioUiState(
    val currentScreen: AppScreen = AppScreen.DASHBOARD,
    val projects: List<ProjectData> = emptyList(),
    val project: ProjectData = createBlankProject(),
    val activeSceneIndex: Int = 0,
    val selectedCharId: String? = null,
    val selectedPropId: String? = null,
    val selectedStickerId: String? = null,
    val selectedVoiceClipId: String? = null,
    val dialogTargetAll: Boolean = false,
    val selectedCaption: Boolean = false,
    val captionPreviewTimeSec: Float? = null,
    val activeTab: StudioTab = StudioTab.ANIM,
    val audioSubTab: Int = 0,
    val isToolDrawerOpen: Boolean = false,
    val isEditingCharacter: Boolean = false,
    val isCameraMode: Boolean = false,
    val isPreviewingCamera: Boolean = false,
    val showHandles: Boolean = false,
    val autoKeyframe: Boolean = true,
    val selectedEasing: KeyframeEasing = KeyframeEasing.EASE_IN_OUT,
    val isPlaying: Boolean = false,
    val playheadMs: Long = 0L,
    val animTimeSec: Float = 0f,
    val boilSeed: Int = 1,
    val isRecording: Boolean = false,
    val isPreviewingAudio: Boolean = false,
    val previewingVoiceClipId: String? = null,
    val isPreviewingBgm: Boolean = false,
    val savedSfxLibrary: List<SavedAudioItem> = emptyList(),
    val savedBgmLibrary: List<SavedAudioItem> = emptyList(),
    val lastPlayedSfxId: String? = null,
    val liveMicLevel: Float = 0f,
    val liveMouth: MouthShape? = null,
    val liveNodY: Float = 0f,
    val liveCharMouths: Map<String, MouthShape> = emptyMap(),
    val liveCharNodYs: Map<String, Float> = emptyMap(),
    val waveformBars: List<Float> = emptyList(),
    val waveformMap: Map<String, List<Float>> = emptyMap(),
    val voiceWaveformMap: Map<String, List<Float>> = emptyMap(),
    val customCharacters: List<com.example.model.CustomCharacterTemplate> = emptyList(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val showProjectsSheet: Boolean = false,
    val showGuideSheet: Boolean = false,
    val showExportOptionsDialog: Boolean = false,
    val exportResolution: ExportResolution = ExportResolution.HD_720P,
    val exportFps: ExportFps = ExportFps.FPS_24,
    val exportState: ExportUiState = ExportUiState.Idle,
    val statusToast: String? = null,
    val bgBitmap: Bitmap? = null,
    val prevBgBitmap: Bitmap? = null,
    val savedBackgrounds: List<String> = emptyList(),
    val propLibrary: List<SavedPropItem> = emptyList(),
    val brush: com.example.model.BrushSettings = com.example.model.BrushSettings(),
    val savedPoses: List<com.example.model.SavedPose> = emptyList(),
) {
    val activeScene: SceneState
        get() = project.scenes.getOrNull(activeSceneIndex) ?: project.scenes.first()

    val selectedCharacter: CharacterState?
        get() = activeScene.characters.firstOrNull { it.id == selectedCharId }
            ?: activeScene.characters.firstOrNull()

    val selectedVoiceClip: VoiceClip?
        get() {
            val clips = activeScene.effectiveVoiceClips()
            return clips.firstOrNull { it.id == selectedVoiceClipId } ?: clips.firstOrNull()
        }

    val effectiveSceneForStage: SceneState
        get() = KeyframeEvaluator.evaluateSceneAtTime(activeScene, playheadMs)

    val hasKeyframeAtPlayhead: Boolean
        get() {
            val charId = selectedCharacter?.id ?: return false
            return activeScene.cues.any {
                (it.characterId == null || it.characterId == charId) &&
                    abs(it.timeMs - playheadMs) <= 160L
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
                            transitionIn = shot.transitionIn,
                            transitionDurationMs = shot.transitionDurationMs,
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

    /** True only on the very first shot of a Scene that follows another Scene. */
    val isFirstShotOfLaterScene: Boolean
        get() {
            val prev = project.scenes.getOrNull(activeSceneIndex - 1) ?: return false
            return prev.sceneGroupId != activeScene.sceneGroupId
        }

    val prevSceneEndSnapshot: SceneState?
        get() {
            if (!isFirstShotOfLaterScene) return null
            val prev = project.scenes.getOrNull(activeSceneIndex - 1) ?: return null
            return KeyframeEvaluator.evaluateSceneAtTime(prev, prev.durationMs.coerceAtLeast(500L))
        }

    val activeTransitionType: SceneTransition
        get() = if (isFirstShotOfLaterScene) activeScene.transitionIn else SceneTransition.NONE

    val activeTransitionProgress: Float
        get() {
            val trans = activeTransitionType
            if (trans == SceneTransition.NONE) return 1f
            val dur = activeScene.transitionDurationMs.coerceIn(150L, 1200L)
            return if (playheadMs < dur) (playheadMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 1f
        }

    val prevSceneEndTimeSec: Float
        get() = project.scenes.getOrNull(activeSceneIndex - 1)?.durationMs?.coerceAtLeast(500L)?.div(1000f) ?: 0f

    /** Pair of (globalShotIndex, SceneState) belonging to the active Scene group. */
    val shotsInActiveGroup: List<Pair<Int, SceneState>>
        get() = project.scenes.mapIndexedNotNull { idx, shot ->
            if (shot.sceneGroupId == activeSceneGroupId) idx to shot else null
        }

    val localShotIndexInGroup: Int
        get() = shotsInActiveGroup.indexOfFirst { it.first == activeSceneIndex }.coerceAtLeast(0)
}

fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    val tenths = (ms % 1000L) / 100L
    return "%02d:%02d.%d".format(min, sec, tenths)
}
