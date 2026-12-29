package com.example.rig

import com.example.model.AnimPreset
import com.example.model.BrowMode
import com.example.model.MouthShape
import com.example.model.RigPose
import com.example.model.Vec2
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

internal data class ExtraAnimResult(
    val pose: RigPose,
    val eyeScaleY: Float,
    val brow: BrowMode,
    val mouth: MouthShape,
    val pupilX: Float,
    val pupilY: Float,
    val pupilScale: Float,
)

/**
 * Evaluates extended comedy, action, and slapstick animation presets.
 * Returns null if [anim] is handled directly in [RigAnimator].
 */
internal fun evaluateExtraAnim(
    anim: AnimPreset,
    t: Float,
    m34: Boolean,
    r: RigPose,
    lipMouth: MouthShape?,
    baseEyeSY: Float,
    baseBrow: BrowMode,
    baseMouth: MouthShape,
    basePX: Float,
    basePY: Float,
    basePScale: Float,
): ExtraAnimResult? {
    var pose = r
    var eyeSY = baseEyeSY
    var brow = baseBrow
    var mouth = lipMouth ?: baseMouth
    var pX = basePX
    var pY = basePY
    var pScale = basePScale

    when (anim) {
        AnimPreset.SNEAK -> {
            val s = sin(t * 3.8f)
            val c = cos(t * 3.8f)
            pose = RigPose(
                bodyY = 12f + abs(s) * 6f,
                lean = (if (m34) 22f else 8f) + s * 6f,
                squash = 24f + abs(s) * 10f,
                armL = Vec2((if (m34) 248f else 132f) + s * 34f, 294f - abs(s) * 16f),
                armR = Vec2((if (m34) 456f else 468f) - s * 34f, 286f - abs(s) * 16f),
                legL = Vec2(r.legL.x + s * 36f, r.legL.y - max(0f, c) * 34f),
                legR = Vec2(r.legR.x - s * 36f, r.legR.y - max(0f, -c) * 34f),
            )
            eyeSY = 0.72f
            brow = BrowMode.SUSPECT
            pX = sin(t * 1.9f) * 8f
            pY = -2f
            pScale = 0.9f
            mouth = lipMouth ?: MouthShape.SMIRK
        }

        AnimPreset.STOMP -> {
            val s = sin(t * 5.8f)
            val impact = max(0f, -abs(s) + 0.35f) / 0.35f
            pose = RigPose(
                bodyY = impact * 6f,
                lean = (if (m34) 14f else 0f) + s * 10f,
                squash = impact * 28f - 4f,
                armL = Vec2((if (m34) 268f else 98f) + s * 32f, 260f + impact * 26f),
                armR = Vec2((if (m34) 458f else 502f) - s * 32f, 252f + impact * 26f),
                legL = Vec2(r.legL.x - 10f, r.legL.y - max(0f, s) * 68f),
                legR = Vec2(r.legR.x + 10f, r.legR.y - max(0f, -s) * 68f),
            )
            eyeSY = 0.84f
            brow = BrowMode.ANGRY
            pX = 0f; pY = 2f; pScale = 0.88f
            mouth = lipMouth ?: if (impact > 0.3f) MouthShape.SCREAM else MouthShape.E
        }

        AnimPreset.CLAP -> {
            val beat = sin(t * 11.5f)
            val clap = (beat + 1f) * 0.5f // 0 = spread, 1 = meet
            val bounce = max(0f, beat)
            pose = RigPose(
                bodyY = -bounce * 8f,
                lean = sin(t * 5.7f) * 6f,
                squash = bounce * 10f - 4f,
                armL = Vec2(
                    (if (m34) 290f else 172f) + clap * (if (m34) 76f else 112f),
                    246f - bounce * 12f,
                ),
                armR = Vec2(
                    (if (m34) 462f else 428f) - clap * (if (m34) 68f else 112f),
                    242f - bounce * 12f,
                ),
                legL = r.legL,
                legR = r.legR,
            )
            eyeSY = 0.92f
            brow = BrowMode.NORMAL
            mouth = lipMouth ?: if (bounce > 0.45f) MouthShape.A else MouthShape.SMIRK
        }

        AnimPreset.NOD -> {
            val nod = sin(t * 6.8f)
            val down = max(0f, nod)
            pose = RigPose(
                bodyY = down * 8f,
                lean = (if (m34) 10f else 0f) + nod * 7f,
                squash = down * 22f - 4f,
                armL = Vec2(r.armL.x + 18f, r.armL.y + 18f + down * 14f),
                armR = Vec2(r.armR.x - 16f, r.armR.y + 16f + down * 14f),
                legL = r.legL,
                legR = r.legR,
            )
            eyeSY = if (down > 0.7f) 0.72f else 1f
            brow = BrowMode.NORMAL
            pY = down * 4f
            mouth = lipMouth ?: MouthShape.SMIRK
        }

        AnimPreset.POINT -> {
            val pulse = sin(t * 7.2f)
            val jab = max(0f, pulse)
            pose = RigPose(
                lean = (if (m34) 18f else 12f) + jab * 6f,
                squash = jab * 6f,
                armL = Vec2(r.armL.x + 28f, r.armL.y + 42f),
                armR = Vec2(
                    (if (m34) 510f else 544f) + jab * 28f,
                    196f - abs(pulse) * 14f,
                ),
                legL = Vec2(r.legL.x - 14f, r.legL.y),
                legR = Vec2(r.legR.x + 14f, r.legR.y),
            )
            eyeSY = 0.94f
            brow = BrowMode.ANGRY
            pX = 6f; pY = -1f; pScale = 0.92f
            mouth = lipMouth ?: if (jab > 0.35f) MouthShape.A else MouthShape.E
        }

        AnimPreset.CRY -> {
            val sob = sin(t * 13.5f)
            val heave = sin(t * 3.4f)
            pose = RigPose(
                bodyX = sob * 3f,
                bodyY = abs(sob) * 5f,
                lean = (if (m34) 8f else -4f) + heave * 5f,
                squash = 26f + abs(sob) * 12f,
                armL = Vec2((if (m34) 288f else 222f) + sob * 6f, 186f + heave * 12f),
                armR = Vec2((if (m34) 412f else 378f) - sob * 6f, 186f - heave * 12f),
                legL = r.legL,
                legR = r.legR,
            )
            eyeSY = 0.16f
            brow = BrowMode.SAD
            pY = 5f
            mouth = lipMouth ?: if (sob > 0.1f) MouthShape.SCREAM else MouthShape.SAD
        }

        AnimPreset.SHY -> {
            val sway = sin(t * 2.8f)
            pose = RigPose(
                lean = sway * 12f,
                squash = 14f + abs(sway) * 6f,
                armL = Vec2((if (m34) 298f else 214f) + sway * 8f, 292f + sin(t * 5.6f) * 8f),
                armR = Vec2((if (m34) 418f else 386f) + sway * 8f, 292f - sin(t * 5.6f) * 8f),
                legL = Vec2(r.legL.x + 12f, r.legL.y),
                legR = Vec2(r.legR.x - 12f, r.legR.y),
            )
            eyeSY = 0.80f
            brow = BrowMode.SAD
            pX = -5f + sway * 3f
            pY = -2f
            pScale = 1.05f
            mouth = lipMouth ?: MouthShape.SMIRK
        }

        AnimPreset.SHIVER -> {
            val vib = sin(t * 56f) * 7f
            val vib2 = cos(t * 48f) * 3f
            pose = RigPose(
                bodyX = vib,
                bodyY = vib2,
                lean = vib * 0.6f,
                squash = 20f + abs(vib) * 0.8f,
                armL = Vec2((if (m34) 308f else 228f) + vib, 298f + vib2),
                armR = Vec2((if (m34) 408f else 372f) + vib, 298f - vib2),
                legL = Vec2(r.legL.x + vib * 0.5f, r.legL.y),
                legR = Vec2(r.legR.x + vib * 0.5f, r.legR.y),
            )
            eyeSY = 1.12f
            brow = BrowMode.SAD
            pX = vib * 0.35f; pY = 0f; pScale = 0.64f
            mouth = lipMouth ?: if (sin(t * 28f) > 0f) MouthShape.E else MouthShape.O
        }

        AnimPreset.FACEPALM -> {
            val p = sin(t * 2.2f)
            val slump = (p * 0.5f + 0.5f)
            pose = RigPose(
                bodyY = 6f + slump * 8f,
                lean = -10f - slump * 8f,
                squash = 18f + slump * 12f,
                armL = Vec2(r.armL.x + 24f, r.armL.y + 42f),
                armR = Vec2(if (m34) 354f else 318f, 152f + slump * 10f),
                legL = r.legL,
                legR = r.legR,
            )
            eyeSY = 0.24f
            brow = BrowMode.SAD
            pY = 5f
            mouth = lipMouth ?: MouthShape.SAD
        }

        AnimPreset.SHRUG -> {
            val s = sin(t * 3.4f)
            val lift = (s * 0.5f + 0.5f)
            pose = RigPose(
                lean = sin(t * 1.7f) * 6f,
                squash = 10f + lift * 12f,
                armL = Vec2((if (m34) 172f else 92f) - lift * 18f, 224f - lift * 48f),
                armR = Vec2((if (m34) 476f else 508f) + lift * 18f, 218f - lift * 48f),
                legL = r.legL,
                legR = r.legR,
            )
            eyeSY = 0.88f
            brow = BrowMode.SUSPECT
            pX = 3f; pY = -4f
            mouth = lipMouth ?: MouthShape.SMIRK
        }

        AnimPreset.SLEEPY -> {
            val cycle = (t % 2.4f) / 2.4f
            val droop: Float
            val wake: Boolean
            if (cycle < 0.78f) {
                droop = cycle / 0.78f
                wake = false
            } else {
                val k = (cycle - 0.78f) / 0.22f
                droop = (1f - k * 2.2f).coerceAtLeast(0f)
                wake = k < 0.55f
            }
            pose = RigPose(
                bodyY = droop * 14f,
                lean = droop * 22f,
                squash = droop * 26f - (if (wake) 10f else 0f),
                armL = Vec2(r.armL.x + 18f, r.armL.y + 38f + droop * 34f),
                armR = Vec2(r.armR.x - 16f, r.armR.y + 36f + droop * 34f),
                legL = r.legL,
                legR = r.legR,
            )
            eyeSY = if (wake) 1.08f else (0.75f - droop * 0.65f).coerceAtLeast(0.08f)
            brow = if (wake) BrowMode.SHOCK else BrowMode.NORMAL
            pY = droop * 5f
            mouth = lipMouth ?: if (wake) MouthShape.O else MouthShape.IDLE
        }

        AnimPreset.DAB -> {
            val bob = sin(t * 6.5f)
            val snap = abs(bob)
            pose = RigPose(
                lean = -22f - snap * 8f,
                squash = snap * 16f - 4f,
                armL = Vec2((if (m34) 416f else 390f) + bob * 10f, 174f + snap * 14f),
                armR = Vec2((if (m34) 552f else 570f), 84f - snap * 22f),
                legL = Vec2(r.legL.x - 22f, r.legL.y),
                legR = Vec2(r.legR.x + 22f, r.legR.y),
            )
            eyeSY = 0.55f
            brow = BrowMode.SUSPECT
            pX = -4f; pY = 3f
            mouth = lipMouth ?: MouthShape.SMIRK
        }

        AnimPreset.FLEX -> {
            val p = sin(t * 5.2f)
            val puff = (p * 0.5f + 0.5f)
            pose = RigPose(
                bodyY = -puff * 6f,
                lean = sin(t * 2.6f) * 6f,
                squash = -12f - puff * 10f,
                armL = Vec2((if (m34) 170f else 118f) - puff * 10f, 134f - puff * 18f),
                armR = Vec2((if (m34) 486f else 482f) + puff * 10f, 130f - puff * 18f),
                legL = Vec2(r.legL.x - 26f, r.legL.y),
                legR = Vec2(r.legR.x + 26f, r.legR.y),
            )
            eyeSY = 0.88f
            brow = BrowMode.ANGRY
            pY = -1f
            mouth = lipMouth ?: MouthShape.SMIRK
        }

        AnimPreset.BOW -> {
            val cycle = (t % 2.2f) / 2.2f
            val bend = sin(cycle * Math.PI.toFloat()).coerceIn(0f, 1f)
            pose = RigPose(
                bodyY = bend * 20f,
                lean = bend * 38f,
                squash = bend * 28f,
                armL = Vec2(r.armL.x + 28f + bend * 32f, 290f + bend * 78f),
                armR = Vec2(r.armR.x - 22f - bend * 30f, 290f + bend * 74f),
                legL = r.legL,
                legR = r.legR,
            )
            eyeSY = (1f - bend * 0.72f).coerceAtLeast(0.2f)
            brow = BrowMode.NORMAL
            pY = bend * 6f
            mouth = lipMouth ?: MouthShape.SMIRK
        }

        AnimPreset.PANIC -> {
            val w = sin(t * 19f)
            val hop = abs(sin(t * 12f))
            pose = RigPose(
                bodyX = sin(t * 27f) * 8f,
                bodyY = -hop * 22f,
                lean = w * 18f,
                squash = hop * 18f - 10f,
                armL = Vec2((if (m34) 172f else 98f) + w * 48f, 92f + abs(w) * 32f),
                armR = Vec2((if (m34) 476f else 502f) - w * 48f, 92f + abs(cos(t * 19f)) * 32f),
                legL = Vec2(r.legL.x - 16f + w * 18f, r.legL.y - max(0f, w) * 38f),
                legR = Vec2(r.legR.x + 16f - w * 18f, r.legR.y - max(0f, -w) * 38f),
            )
            eyeSY = 1.18f
            brow = BrowMode.SHOCK
            pX = w * 4f; pY = -2f; pScale = 0.58f
            mouth = lipMouth ?: MouthShape.SCREAM
        }

        AnimPreset.SLIP -> {
            val a = t * 11f
            val s = sin(a)
            val c = cos(a)
            pose = RigPose(
                bodyX = s * 10f,
                bodyY = -12f + abs(c) * 18f,
                lean = -28f + s * 14f,
                squash = -10f + abs(s) * 14f,
                armL = Vec2((if (m34) 150f else 84f) + c * 62f, 150f + s * 56f),
                armR = Vec2((if (m34) 496f else 516f) - c * 62f, 146f - s * 56f),
                legL = Vec2(r.legL.x + 42f + s * 16f, r.legL.y - 54f - abs(s) * 18f),
                legR = Vec2(r.legR.x - 12f, r.legR.y - 16f),
            )
            eyeSY = 1.16f
            brow = BrowMode.SHOCK
            pX = -4f; pY = -3f; pScale = 0.60f
            mouth = lipMouth ?: if (s > -0.1f) MouthShape.SCREAM else MouthShape.O
        }

        else -> return null
    }

    return ExtraAnimResult(
        pose = pose,
        eyeScaleY = eyeSY,
        brow = brow,
        mouth = mouth,
        pupilX = pX,
        pupilY = pY,
        pupilScale = pScale,
    )
}
