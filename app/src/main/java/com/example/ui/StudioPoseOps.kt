package com.example.ui

import com.example.model.AnimPreset
import com.example.model.CharacterState
import com.example.model.RigPose
import com.example.model.SavedPose
import com.example.model.Vec2
import com.example.rig.RigAnimator

/** Ambil pose + ekspresi yang sedang tampak di panggung (termasuk hasil preset animasi). */
internal fun capturePose(c: CharacterState, timeSec: Float, name: String): SavedPose {
    val frame = if (c.anim == AnimPreset.NONE) null else RigAnimator.evaluate(c, timeSec)
    return SavedPose(
        name = name,
        pose = frame?.pose ?: c.pose,
        view = c.view,
        bodyStyle = c.bodyStyle,
        brow = frame?.brow ?: c.brow,
        mouth = frame?.mouth ?: c.mouth,
        eyeScaleY = frame?.eyeScaleY ?: c.eyeScaleY,
        pupilX = frame?.pupilX ?: c.pupilX,
        pupilY = frame?.pupilY ?: c.pupilY,
    )
}

/**
 * Sesuaikan pose dengan arah hadap / bentuk badan tokoh tujuan: yang dipindahkan adalah
 * selisih terhadap pose diam, sehingga pose Depan tetap wajar di tokoh 3/4 (dan sebaliknya).
 */
internal fun adaptPose(saved: SavedPose, target: CharacterState): RigPose {
    val from = RigAnimator.restPose(saved.view, saved.bodyStyle)
    val to = RigAnimator.restPose(target.view, target.bodyStyle)
    fun move(p: Vec2, a: Vec2, b: Vec2) = Vec2(b.x + (p.x - a.x), b.y + (p.y - a.y))
    return saved.pose.copy(
        armL = move(saved.pose.armL, from.armL, to.armL),
        armR = move(saved.pose.armR, from.armR, to.armR),
        legL = move(saved.pose.legL, from.legL, to.legL),
        legR = move(saved.pose.legR, from.legR, to.legR),
    )
}

internal fun applyPoseToCharacter(saved: SavedPose, c: CharacterState): CharacterState =
    c.copy(
        anim = AnimPreset.NONE,
        pose = adaptPose(saved, c),
        brow = saved.brow,
        mouth = saved.mouth,
        eyeScaleY = saved.eyeScaleY,
        pupilX = saved.pupilX,
        pupilY = saved.pupilY,
    )

internal fun nextPoseName(existing: List<SavedPose>): String {
    val used = existing.map { it.name }.toSet()
    var n = 1
    while ("Pose $n" in used) n++
    return "Pose $n"
}
