package com.example.ui

import com.example.model.AnimPreset
import com.example.model.BrowMode
import com.example.model.CameraPreset
import com.example.model.CharacterState
import com.example.model.ComicVfx
import com.example.model.KeyframeEasing
import com.example.model.MouthShape
import com.example.model.SceneState
import com.example.model.TimelineCue
import com.example.model.Vec2
import com.example.rig.RigAnimator
import java.util.UUID
import kotlin.math.abs

internal fun applyDemoMotionToScene(sc: SceneState, ch: CharacterState): SceneState {
    val rest = RigAnimator.restPose(ch.view)
    val waveUpPose = rest.copy(
        lean = 18f,
        squash = -12f,
        armL = Vec2(if (ch.view.is34) 320f else 110f, 250f),
        armR = Vec2(510f, 110f),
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
    val otherCues = sc.cues.filterNot { it.characterId == ch.id }
    return sc.copy(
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

internal fun upsertCharacterKeyframeInScene(
    sc: SceneState,
    timeMs: Long,
    char: CharacterState,
    snapshotScene: SceneState,
    easing: KeyframeEasing,
): SceneState {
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
                caption = sc.caption.ifBlank { null }.takeIf { sc.cues.none { it.id.startsWith(SUBTITLE_CUE) } },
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
        it.characterId == char.id && abs(it.timeMs - timeMs) <= 160L
    }
    val prevCue = if (existingIdx >= 0) updated[existingIdx] else null
    val kf = TimelineCue(
        id = prevCue?.id ?: UUID.randomUUID().toString(),
        timeMs = prevCue?.timeMs ?: timeMs,
        characterId = char.id,
        anim = char.anim,
        brow = char.brow,
        mouth = char.mouth,
        camera = snapshotScene.camera,
        vfx = snapshotScene.activeVfx,
        caption = snapshotScene.caption.ifBlank { null }.takeIf { snapshotScene.cues.none { it.id.startsWith(SUBTITLE_CUE) } },
        posX = char.posX,
        posY = char.posY,
        scale = char.scale,
        pose = char.pose,
        camZoom = prevCue?.camZoom ?: snapshotScene.camZoom,
        camX = prevCue?.camX ?: snapshotScene.camX,
        camY = prevCue?.camY ?: snapshotScene.camY,
        camTilt = prevCue?.camTilt ?: snapshotScene.camTilt,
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
    return sc.copy(cues = updated.sortedBy { it.timeMs })
}

internal fun applyFaceCueToScene(
    sc: SceneState,
    targetId: String,
    playhead: Long,
    recordKf: Boolean,
    easing: KeyframeEasing,
    brow: BrowMode?,
    mouth: MouthShape?,
    eyeScaleY: Float?,
    pupilX: Float?,
    pupilY: Float?,
): SceneState {
    val prevChar = sc.characters.firstOrNull { it.id == targetId } ?: return sc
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
            it.characterId == targetId && abs(it.timeMs - playhead) <= 160L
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
    return sc.copy(characters = updatedChars, cues = updatedCues.sortedBy { it.timeMs })
}

internal fun stripCameraFieldsFromCues(cues: List<TimelineCue>): List<TimelineCue> =
    cues.mapNotNull { cue ->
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

internal fun applyCameraMotionToScene(
    current: SceneState,
    selectedCharId: String?,
    motion: StudioViewModel.CameraMotionPreset,
    easing: KeyframeEasing = KeyframeEasing.EASE_IN_OUT,
): SceneState {
    val endMs = (current.durationMs - 100L).coerceAtLeast(300L)
    val targetChar = current.characters.firstOrNull { it.id == selectedCharId }
        ?: current.characters.firstOrNull { it.lipSyncEnabled }
        ?: current.characters.firstOrNull()
    val focusX = ((targetChar?.posX ?: 0.5f) - 0.5f).coerceIn(-0.5f, 0.5f)
    val focusY = (((targetChar?.posY ?: 0.85f) - 0.35f * (targetChar?.scale ?: 1f)) - 0.5f).coerceIn(-0.4f, 0.4f)

    data class CamKey(val zoom: Float, val x: Float, val y: Float, val tilt: Float = 0f)

    val (startCam, endCam, defaultEasing) = when (motion) {
        StudioViewModel.CameraMotionPreset.ZOOM_IN ->
            Triple(CamKey(1.0f, 0f, 0f), CamKey(1.75f, focusX, focusY), easing)
        StudioViewModel.CameraMotionPreset.ZOOM_OUT ->
            Triple(CamKey(1.75f, focusX, focusY), CamKey(1.0f, 0f, 0f), easing)
        StudioViewModel.CameraMotionPreset.PAN_LR ->
            Triple(CamKey(1.38f, -0.24f, focusY * 0.55f), CamKey(1.38f, 0.24f, focusY * 0.55f), easing)
        StudioViewModel.CameraMotionPreset.PAN_RL ->
            Triple(CamKey(1.38f, 0.24f, focusY * 0.55f), CamKey(1.38f, -0.24f, focusY * 0.55f), easing)
        StudioViewModel.CameraMotionPreset.WHIP_ZOOM ->
            Triple(CamKey(1.02f, 0f, 0f, 0f), CamKey(2.05f, focusX, focusY, -4.5f), KeyframeEasing.EASE_OUT)
        StudioViewModel.CameraMotionPreset.TILT_DRAMA ->
            Triple(CamKey(1.18f, focusX * 0.4f, focusY * 0.3f, 2f), CamKey(1.62f, focusX, focusY, -8f), easing)
        StudioViewModel.CameraMotionPreset.FLOAT ->
            Triple(CamKey(1.12f, -0.06f, -0.03f, -1.5f), CamKey(1.26f, 0.06f, 0.04f, 1.5f), KeyframeEasing.EASE_IN_OUT)
        StudioViewModel.CameraMotionPreset.DOLLY_DOWN ->
            Triple(CamKey(1.42f, 0f, -0.24f), CamKey(1.42f, 0f, 0.14f), easing)
    }

    val keptCues = stripCameraFieldsFromCues(current.cues).toMutableList()
    keptCues.add(
        TimelineCue(
            id = UUID.randomUUID().toString(),
            timeMs = 0L,
            camera = if (startCam.zoom <= 1.05f) CameraPreset.NORMAL else CameraPreset.ZOOM_ACTIVE,
            camZoom = startCam.zoom,
            camX = startCam.x,
            camY = startCam.y,
            camTilt = startCam.tilt,
            easing = defaultEasing,
        ),
    )
    keptCues.add(
        TimelineCue(
            id = UUID.randomUUID().toString(),
            timeMs = endMs,
            camera = if (endCam.zoom <= 1.05f) CameraPreset.NORMAL else CameraPreset.ZOOM_ACTIVE,
            camZoom = endCam.zoom,
            camX = endCam.x,
            camY = endCam.y,
            camTilt = endCam.tilt,
            easing = defaultEasing,
        ),
    )
    return current.copy(
        camera = if (startCam.zoom <= 1.05f) CameraPreset.NORMAL else CameraPreset.ZOOM_ACTIVE,
        camZoom = startCam.zoom,
        camX = startCam.x,
        camY = startCam.y,
        camTilt = startCam.tilt,
        cues = keptCues.sortedBy { it.timeMs },
    )
}

internal fun applyCameraChangeToScene(
    sc: SceneState,
    playhead: Long,
    easing: KeyframeEasing,
    recordKf: Boolean,
    forceCue: Boolean,
    preset: CameraPreset,
    zoom: Float,
    x: Float,
    y: Float,
    tilt: Float,
): SceneState {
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
                abs(it.timeMs - playhead) <= 160L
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
    return sc.copy(
        camera = preset,
        camZoom = zoom,
        camX = x,
        camY = y,
        camTilt = tilt,
        cues = updated.sortedBy { it.timeMs },
    )
}

internal fun applyHeadVfxToggleToScene(sc: SceneState, targetId: String, vfx: ComicVfx): SceneState {
    val targetChar = sc.characters.firstOrNull { it.id == targetId } ?: return sc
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
    return sc.copy(characters = updatedChars, activeVfx = cleanedScreenVfx, cues = updatedCues)
}

internal fun applyScreenVfxToggleToScene(
    sc: SceneState,
    playhead: Long,
    vfx: ComicVfx,
): Pair<SceneState, Boolean> {
    var turnedOnShake = false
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
    return sc.copy(activeVfx = list, cues = updatedCues) to turnedOnShake
}
