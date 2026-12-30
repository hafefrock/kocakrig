package com.example.rig

import com.example.model.AnimPreset
import com.example.model.CharacterState
import com.example.model.KeyframeEasing
import com.example.model.RigPose
import com.example.model.SceneState
import com.example.model.TimelineCue
import com.example.model.Vec2
import kotlin.math.cos
import kotlin.math.pow

/**
 * Alight Motion-style Keyframe Evaluator shared identically by BOTH:
 * 1) Live Jetpack Compose StageViewport preview (and timeline scrubbing!)
 * 2) Offscreen MediaCodec H.264 MP4 VideoExporter
 */
object KeyframeEvaluator {

    private const val BLEND_MS = 200L

    fun applyEasing(u: Float, easing: KeyframeEasing): Float {
        val t = u.coerceIn(0f, 1f)
        return when (easing) {
            KeyframeEasing.SNAP -> if (t >= 1f) 1f else 0f
            KeyframeEasing.LINEAR -> t
            KeyframeEasing.EASE_IN -> t * t * t
            KeyframeEasing.EASE_OUT -> 1f - (1f - t).pow(3)
            KeyframeEasing.EASE_IN_OUT -> {
                if (t < 0.5f) {
                    2f * t * t
                } else {
                    1f - (-2f * t + 2f).pow(2) / 2f
                }
            }
            KeyframeEasing.OVERSHOOT -> {
                // Playful cartoon overshoot (easeOutBack)
                val c1 = 1.70158f
                val c3 = c1 + 1f
                1f + c3 * (t - 1f).pow(3) + c1 * (t - 1f).pow(2)
            }
            KeyframeEasing.BOUNCE -> {
                // Classic easeOutBounce
                val n1 = 7.5625f
                val d1 = 2.75f
                when {
                    t < 1f / d1 -> n1 * t * t
                    t < 2f / d1 -> {
                        val u1 = t - 1.5f / d1
                        n1 * u1 * u1 + 0.75f
                    }
                    t < 2.5f / d1 -> {
                        val u2 = t - 2.25f / d1
                        n1 * u2 * u2 + 0.9375f
                    }
                    else -> {
                        val u3 = t - 2.625f / d1
                        n1 * u3 * u3 + 0.984375f
                    }
                }
            }
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun lerpVec(a: Vec2, b: Vec2, t: Float): Vec2 = Vec2(
        x = lerp(a.x, b.x, t),
        y = lerp(a.y, b.y, t),
    )

    internal fun lerpPose(a: RigPose, b: RigPose, t: Float): RigPose = RigPose(
        lean = lerp(a.lean, b.lean, t),
        squash = lerp(a.squash, b.squash, t),
        bodyX = lerp(a.bodyX, b.bodyX, t),
        bodyY = lerp(a.bodyY, b.bodyY, t),
        armL = lerpVec(a.armL, b.armL, t),
        armR = lerpVec(a.armR, b.armR, t),
        legL = lerpVec(a.legL, b.legL, t),
        legR = lerpVec(a.legR, b.legR, t),
    )

    fun evaluateSceneAtTime(scene: SceneState, timeMs: Long): SceneState {
        if (scene.cues.isEmpty()) return scene

        val sortedAll = scene.cues.sortedBy { it.timeMs }
        val activeGlobal = sortedAll.filter { it.timeMs <= timeMs }

        // Discrete scene-level properties snap at cue timestamps
        var cam = scene.camera
        var vfx = scene.activeVfx
        var caption = scene.caption
        var captionStart = 0f
        for (cue in activeGlobal) {
            if (cue.camera != null) cam = cue.camera
            if (cue.vfx != null) vfx = cue.vfx
            if (cue.caption != null) {
                caption = cue.caption
                captionStart = if (cue.id.startsWith("sub_")) cue.timeMs / 1000f else 0f
            }
        }

        // Smooth Alight Motion-style camera interpolation across keyframes
        val camZoom = interpolateFloat(sortedAll, timeMs, scene.camZoom) { it.camZoom ?: it.camera?.toTransform()?.zoom }
        val camX = interpolateFloat(sortedAll, timeMs, scene.camX) { it.camX ?: it.camera?.toTransform()?.x }
        val camY = interpolateFloat(sortedAll, timeMs, scene.camY) { it.camY ?: it.camera?.toTransform()?.y }
        val camTilt = interpolateFloat(sortedAll, timeMs, scene.camTilt) { it.camTilt ?: it.camera?.toTransform()?.tilt }

        // Per-character interpolation for transform (posX, posY, scale) & manual RigPose
        val evaluatedChars = scene.characters.map { baseChar ->
            evaluateCharacterAtTime(baseChar, sortedAll.filter { it.characterId == baseChar.id }, timeMs)
        }

        return scene.copy(
            camera = cam,
            camZoom = camZoom,
            camX = camX,
            camY = camY,
            camTilt = camTilt,
            activeVfx = vfx,
            caption = caption,
            captionStartSec = captionStart,
            characters = evaluatedChars,
        )
    }

    private fun evaluateCharacterAtTime(
        base: CharacterState,
        charCues: List<TimelineCue>,
        timeMs: Long,
    ): CharacterState {
        if (charCues.isEmpty()) return base

        var c = base.copy(blendTo = null, blendT = 0f)
        // Discrete properties up to current time
        for (cue in charCues) {
            if (cue.timeMs <= timeMs) {
                if (cue.anim != null) c = c.copy(anim = cue.anim)
                if (cue.brow != null) c = c.copy(brow = cue.brow)
                if (cue.mouth != null) c = c.copy(mouth = cue.mouth)
                if (cue.eyeScaleY != null) c = c.copy(eyeScaleY = cue.eyeScaleY)
                if (cue.pupilX != null) c = c.copy(pupilX = cue.pupilX)
                if (cue.pupilY != null) c = c.copy(pupilY = cue.pupilY)
            }
        }

        // Perpindahan selesai tepat di waktu cue, jadi cue menampilkan animasi barunya
        val next = charCues.firstOrNull { it.anim != null && it.timeMs > timeMs }
        if (next != null && next.anim != c.anim) {
            val left = next.timeMs - timeMs
            if (left < BLEND_MS) {
                val u = 1f - left.toFloat() / BLEND_MS
                c = c.copy(blendTo = next.anim, blendT = u * u * (3f - 2f * u))
            }
        }

        // Interpolate posX
        val posX = interpolateFloat(charCues, timeMs, base.posX) { it.posX }
        val posY = interpolateFloat(charCues, timeMs, base.posY) { it.posY }
        val scale = interpolateFloat(charCues, timeMs, base.scale) { it.scale }

        // Interpolate manual RigPose keyframes
        val poseCues = charCues.filter { it.pose != null }
        val interpolatedPose = if (poseCues.isNotEmpty()) {
            val prev = poseCues.lastOrNull { it.timeMs <= timeMs }
            val next = poseCues.firstOrNull { it.timeMs > timeMs }
            when {
                prev == null && next != null -> next.pose!!
                prev != null && next == null -> prev.pose!!
                prev != null && next != null -> {
                    val span = (next.timeMs - prev.timeMs).coerceAtLeast(1L).toFloat()
                    val rawU = ((timeMs - prev.timeMs).toFloat() / span).coerceIn(0f, 1f)
                    val easedT = applyEasing(rawU, next.easing)
                    lerpPose(prev.pose!!, next.pose!!, easedT)
                }
                else -> base.pose
            }
        } else {
            base.pose
        }

        // If user has manual pose keyframes at or surrounding this time and no explicit anim override overrides to non-NONE
        val hasActiveManualPose = poseCues.isNotEmpty() && c.anim == AnimPreset.NONE

        return c.copy(
            posX = posX,
            posY = posY,
            scale = scale,
            pose = if (hasActiveManualPose || poseCues.isNotEmpty()) interpolatedPose else c.pose,
        )
    }

    private fun interpolateFloat(
        cues: List<TimelineCue>,
        timeMs: Long,
        fallback: Float,
        selector: (TimelineCue) -> Float?,
    ): Float {
        val filtered = cues.filter { selector(it) != null }
        if (filtered.isEmpty()) return fallback
        val prev = filtered.lastOrNull { it.timeMs <= timeMs }
        val next = filtered.firstOrNull { it.timeMs > timeMs }
        return when {
            prev == null && next != null -> selector(next) ?: fallback
            prev != null && next == null -> selector(prev) ?: fallback
            prev != null && next != null -> {
                val a = selector(prev) ?: fallback
                val b = selector(next) ?: fallback
                val span = (next.timeMs - prev.timeMs).coerceAtLeast(1L).toFloat()
                val rawU = ((timeMs - prev.timeMs).toFloat() / span).coerceIn(0f, 1f)
                lerp(a, b, applyEasing(rawU, next.easing))
            }
            else -> fallback
        }
    }
}
