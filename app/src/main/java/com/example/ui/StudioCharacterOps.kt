package com.example.ui

import com.example.model.AccessoryType
import com.example.model.AnimPreset
import com.example.model.BodyStyle
import com.example.model.CharacterState
import com.example.model.HandPropType
import com.example.model.RigPose
import com.example.model.RigView
import com.example.model.SceneState
import com.example.model.StickerOverlay
import com.example.model.StickerType
import com.example.model.Vec2
import com.example.rig.RigAnimator
import kotlinx.coroutines.flow.update
import java.util.UUID

internal fun toggleAccessoryOnChar(ch: CharacterState, acc: AccessoryType): CharacterState =
    when {
        acc == AccessoryType.NONE -> ch.copy(accessory = AccessoryType.NONE, extraAccessories = emptyList())
        acc.isHeadSlot -> {
            // Preserve any legacy face accessory stored in `accessory` when switching head slot
            val migratedExtras = ch.extraAccessories.toMutableList()
            val currentHead = if (ch.accessory.isHeadSlot) ch.accessory else {
                if (ch.accessory != AccessoryType.NONE && !migratedExtras.contains(ch.accessory)) {
                    migratedExtras.add(ch.accessory)
                }
                AccessoryType.NONE
            }
            val newHead = if (currentHead == acc) AccessoryType.NONE else acc
            ch.copy(accessory = newHead, extraAccessories = migratedExtras)
        }
        else -> {
            // Face accessory (Glasses, Mustache): stackable on top of any head slot
            if (ch.accessory == acc) {
                ch.copy(accessory = AccessoryType.NONE)
            } else {
                val nextExtras = ch.extraAccessories.toMutableList()
                if (nextExtras.contains(acc)) nextExtras.remove(acc) else nextExtras.add(acc)
                ch.copy(extraAccessories = nextExtras)
            }
        }
    }

internal fun computeDraggedPose(
    c: CharacterState,
    animTimeSec: Float,
    sceneAnimSpeed: Float,
    handleId: String,
    localX: Float,
    localY: Float,
): RigPose {
    val mode34 = c.view.is34
    val basePose = if (c.anim == AnimPreset.NONE) {
        c.pose
    } else {
        RigAnimator.evaluate(c, animTimeSec * sceneAnimSpeed * c.animSpeed).pose
    }
    return when (handleId) {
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
}

internal fun buildNewCharacter(
    existingCharacters: List<CharacterState>,
    bodyStyle: BodyStyle = BodyStyle.CLASSIC,
): CharacterState {
    val existingNames = existingCharacters.map { it.name }.toSet()
    var num = 1
    while ("Tokoh $num" in existingNames) num++
    val colors = listOf(0xFFFFFE22L, 0xFF38BDF8L, 0xFFFB7185L, 0xFF4ADE80L, 0xFFC084FCL, 0xFFFB923CL, 0xFFF8FAFCL, 0xFFFDE68AL)
    val spawnPositions = listOf(0.50f, 0.28f, 0.72f, 0.38f, 0.62f, 0.20f, 0.80f)
    val count = existingCharacters.size
    val view = if (count % 2 == 1) RigView.THREE_QUARTER_LEFT else RigView.THREE_QUARTER_RIGHT
    return CharacterState(
        id = UUID.randomUUID().toString(),
        name = "Tokoh $num",
        bodyColorHex = com.example.rig.presetFor(bodyStyle)?.color ?: colors[count % colors.size],
        bodyStyle = bodyStyle,
        view = view,
        posX = spawnPositions[count % spawnPositions.size],
        posY = 0.85f,
        scale = 0.88f,
        accessory = AccessoryType.NONE,
        extraAccessories = emptyList(),
        handProp = HandPropType.NONE,
        pose = RigAnimator.restPose(view, bodyStyle),
    )
}

internal fun buildNewSticker(scene: SceneState, selectedCharId: String?, type: StickerType): StickerOverlay {
    val ch = scene.characters.firstOrNull { it.id == selectedCharId } ?: scene.characters.firstOrNull()
    val stagger = (scene.stickers.size % 4) * 0.055f
    val baseX = (ch?.posX ?: 0.5f) + 0.14f + (stagger * 0.6f)
    val baseY = (ch?.posY ?: 0.85f) - 0.52f + stagger
    val spawnX = if (baseX > 0.85f) {
        ((ch?.posX ?: 0.5f) - 0.16f - stagger * 0.4f).coerceIn(0.15f, 0.85f)
    } else {
        baseX.coerceIn(0.15f, 0.85f)
    }
    val spawnY = baseY.coerceIn(0.16f, 0.72f)
    return StickerOverlay(
        id = "stk_${UUID.randomUUID().toString().take(8)}",
        type = type,
        posX = spawnX,
        posY = spawnY,
        scale = 1.0f,
        rotation = 0f,
    )
}

fun StudioViewModel.duplicateCharacter(charId: String) {
    var createdId: String? = null
    updateActiveScene { scene ->
        val source = scene.characters.firstOrNull { it.id == charId } ?: return@updateActiveScene scene
        val existingNames = scene.characters.map { it.name }.toSet()
        val baseName = source.name.replace(Regex("""\s+\d+$"""), "").ifBlank { "Tokoh" }
        var suffix = 2
        while ("$baseName $suffix" in existingNames) suffix++
        val offsetX = if (source.posX > 0.78f) -0.10f else 0.10f
        val newId = UUID.randomUUID().toString()
        createdId = newId
        val clone = source.copy(
            id = newId,
            name = "$baseName $suffix",
            posX = (source.posX + offsetX).coerceIn(0.12f, 0.88f),
        )
        scene.copy(characters = scene.characters + clone)
    }
    createdId?.let { newId ->
        _uiState.update {
            it.copy(
                selectedCharId = newId,
                selectedPropId = null,
                selectedStickerId = null,
                selectedCaption = false,
                isEditingCharacter = true,
                showHandles = true,
                statusToast = "Tokoh diduplikat",
            )
        }
    }
}

fun StudioViewModel.toggleSelectedCharLipSync() {
    updateActiveScene { scene ->
        val targetId = _uiState.value.selectedCharId ?: scene.characters.firstOrNull()?.id ?: return@updateActiveScene scene
        scene.copy(
            characters = scene.characters.map { c ->
                if (c.id == targetId) c.copy(lipSyncEnabled = !c.lipSyncEnabled) else c
            },
        )
    }
}

fun StudioViewModel.setCharLineColor(hex: Long) {
    updateActiveScene { scene ->
        val targetId = _uiState.value.selectedCharId ?: scene.characters.firstOrNull()?.id ?: return@updateActiveScene scene
        scene.copy(
            characters = scene.characters.map { c ->
                if (c.id == targetId) c.copy(lineColorHex = hex) else c
            },
        )
    }
}

fun StudioViewModel.clearHeadFaceAccessories() {
    updateActiveScene { scene ->
        val targetId = _uiState.value.selectedCharId ?: scene.characters.firstOrNull()?.id ?: return@updateActiveScene scene
        scene.copy(
            characters = scene.characters.map { c ->
                if (c.id == targetId) c.copy(accessory = AccessoryType.NONE, extraAccessories = emptyList()) else c
            },
        )
    }
}

