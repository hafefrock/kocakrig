package com.example.ui

import com.example.model.AccessoryType
import com.example.model.AnimPreset
import com.example.model.CharacterState
import com.example.model.RigPose
import com.example.model.RigView
import com.example.model.SceneState
import com.example.model.StickerOverlay
import com.example.model.StickerType
import com.example.model.Vec2
import com.example.rig.RigAnimator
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

internal fun buildNewCharacter(existingCount: Int): CharacterState {
    val names = listOf("Budi", "Asep", "Udin")
    val colors = listOf(0xFFFFFE22L, 0xFF38BDF8L, 0xFFFB7185L)
    val view = if (existingCount % 2 == 1) RigView.THREE_QUARTER_LEFT else RigView.THREE_QUARTER_RIGHT
    return CharacterState(
        id = UUID.randomUUID().toString(),
        name = names.getOrElse(existingCount) { "Tokoh ${existingCount + 1}" },
        bodyColorHex = colors.getOrElse(existingCount) { 0xFF4ADE80L },
        view = view,
        posX = when (existingCount) {
            0 -> 0.50f
            1 -> 0.72f
            else -> 0.50f
        },
        posY = 0.85f,
        scale = 0.88f,
        accessory = if (existingCount == 2) AccessoryType.HAIR else AccessoryType.NONE,
        pose = RigAnimator.restPose(view),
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
