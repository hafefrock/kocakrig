package com.example.ui

import com.example.model.AnimPreset
import com.example.model.BackgroundPreset
import com.example.model.BrowMode
import com.example.model.CameraPreset
import com.example.model.MouthShape
import com.example.model.SceneState
import java.util.UUID

internal fun previewTimeForPreset(anim: AnimPreset): Float = when (anim) {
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
    AnimPreset.SNEAK -> 0.38f
    AnimPreset.STOMP -> 0.27f
    AnimPreset.CLAP -> 0.14f
    AnimPreset.NOD -> 0.22f
    AnimPreset.POINT -> 0.20f
    AnimPreset.CRY -> 0.14f
    AnimPreset.SHY -> 0.42f
    AnimPreset.SHIVER -> 0.08f
    AnimPreset.FACEPALM -> 0.65f
    AnimPreset.SHRUG -> 0.45f
    AnimPreset.SLEEPY -> 1.55f
    AnimPreset.DAB -> 0.24f
    AnimPreset.FLEX -> 0.30f
    AnimPreset.BOW -> 1.10f
    AnimPreset.PANIC -> 0.10f
    AnimPreset.SLIP -> 0.14f
}

internal fun applyCaptionToScene(sc: SceneState, playhead: Long, text: String): SceneState {
    val activeCueIdx = sc.cues
        .withIndex()
        .filter { it.value.timeMs <= playhead && it.value.caption != null }
        .maxByOrNull { it.value.timeMs }
        ?.index
    val updatedCues = if (activeCueIdx != null) {
        sc.cues.mapIndexed { idx, cue -> if (idx == activeCueIdx) cue.copy(caption = text) else cue }
    } else sc.cues
    val isSubtitle = activeCueIdx != null && sc.cues[activeCueIdx].id.startsWith(SUBTITLE_CUE)
    val full = if (isSubtitle) {
        updatedCues.filter { it.id.startsWith(SUBTITLE_CUE) }.sortedBy { it.timeMs }
            .mapNotNull { it.caption?.ifBlank { null } }.joinToString(" ")
    } else text
    return sc.copy(caption = full, cues = updatedCues)
}

internal fun buildNewSceneGroupShot(current: SceneState, nextSceneNum: Int): SceneState {
    val newGroupId = "group_${UUID.randomUUID().toString().take(8)}"
    val newGroupName = "Scene $nextSceneNum"
    return SceneState(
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
}

internal fun buildAddedShot(current: SceneState, nextShotNum: Int): SceneState =
    current.copy(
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
        voiceClips = emptyList(),
        caption = "",
        durationMs = 2000L,
        characters = current.characters.map {
            it.copy(anim = AnimPreset.IDLE, brow = BrowMode.NORMAL, mouth = MouthShape.IDLE)
        },
    )

internal fun buildDuplicatedShot(current: SceneState): SceneState =
    current.copy(
        id = UUID.randomUUID().toString(),
        title = "${current.title} (Salin)",
        cues = current.cues.map { it.copy(id = UUID.randomUUID().toString()) },
        voiceClips = current.voiceClips.map { it.copy(id = UUID.randomUUID().toString()) },
    )
