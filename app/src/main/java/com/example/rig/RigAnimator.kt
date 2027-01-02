package com.example.rig

import com.example.model.AnimPreset
import com.example.model.BodyStyle
import com.example.model.BrowMode
import com.example.model.CharacterState
import com.example.model.MouthShape
import com.example.model.RigPose
import com.example.model.RigView
import com.example.model.Vec2
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object RigAnimator {
    private val talkSeq = listOf(
        MouthShape.A, MouthShape.E, MouthShape.O, MouthShape.IDLE,
        MouthShape.A, MouthShape.E, MouthShape.A, MouthShape.O, MouthShape.IDLE,
    )

    fun restPose(view: RigView, bodyStyle: BodyStyle = BodyStyle.CLASSIC): RigPose =
        when (bodyStyle) {
            // Semua bentuk memakai pose diam yang sama; sendi digeser saat digambar.
            else -> if (view.is34) {
                RigPose(
                    lean = 0f,
                    squash = 0f,
                    bodyX = 0f,
                    bodyY = 0f,
                    armL = Vec2(168f, 294f),
                    armR = Vec2(484f, 256f),
                    legL = Vec2(274f, 550f),
                    legR = Vec2(340f, 532f),
                )
            } else {
                RigPose(
                    lean = 0f,
                    squash = 0f,
                    bodyX = 0f,
                    bodyY = 0f,
                    armL = Vec2(44f, 256f),
                    armR = Vec2(556f, 256f),
                    legL = Vec2(246f, 548f),
                    legR = Vec2(354f, 548f),
                )
            }
        }

    /** Pose satu frame; saat berganti animasi, pose lama dan baru dicampur. */
    fun evaluate(
        character: CharacterState,
        timeSec: Float,
        audioMouth: MouthShape? = null,
        audioNodY: Float = 0f,
        isBlinking: Boolean = false,
        forceLipSync: Boolean = false,
    ): EvaluatedFrame {
        val from = evaluateOne(character, timeSec, audioMouth, audioNodY, isBlinking, forceLipSync)
        val target = character.blendTo ?: return from
        val to = evaluateOne(character.copy(anim = target), timeSec, audioMouth, audioNodY, isBlinking, forceLipSync)
        return from.copy(pose = KeyframeEvaluator.lerpPose(from.pose, to.pose, character.blendT))
    }

    data class EvaluatedFrame(
        val pose: RigPose,
        val eyeScaleY: Float,
        val brow: BrowMode,
        val mouth: MouthShape,
        val pupilX: Float,
        val pupilY: Float,
        val pupilScale: Float,
        val headNodY: Float,
    )

    private fun evaluateOne(
        character: CharacterState,
        timeSec: Float,
        audioMouth: MouthShape? = null,
        audioNodY: Float = 0f,
        isBlinking: Boolean = false,
        forceLipSync: Boolean = false,
    ): EvaluatedFrame {
        val t = timeSec
        val m34 = character.view.is34
        val r = restPose(character.view, character.bodyStyle)
        val lipActive = forceLipSync || character.lipSyncEnabled
        val lipMouth = if (lipActive) audioMouth else null

        var pose = character.pose
        var eyeSY = character.eyeScaleY
        var brow = character.brow
        var mouth = lipMouth ?: character.mouth
        var pX = character.pupilX
        var pY = character.pupilY
        var pScale = character.pupilScale

        when (character.anim) {
            AnimPreset.NONE -> {
                if (lipMouth != null) mouth = lipMouth
            }

            AnimPreset.IDLE -> {
                val b = sin(t * 2.8f)
                pose = RigPose(
                    lean = 0f,
                    squash = b * 8f,
                    armL = Vec2(r.armL.x + 2f, r.armL.y + b * 12f),
                    armR = Vec2(r.armR.x - 2f, r.armR.y + b * 12f),
                    legL = r.legL,
                    legR = r.legR,
                )
                eyeSY = 1f
                brow = BrowMode.NORMAL
                mouth = lipMouth ?: MouthShape.IDLE
            }

            AnimPreset.TALK -> {
                val nod = sin(t * 5.2f)
                val gest = sin(t * 3.8f)
                pose = RigPose(
                    lean = sin(t * 2.2f) * 8f,
                    squash = nod * 6f,
                    armL = if (m34) {
                        Vec2(288f + gest * 58f, 278f - max(0f, gest) * 48f)
                    } else {
                        Vec2(86f + gest * 18f, 270f - max(0f, gest) * 58f)
                    },
                    armR = if (m34) {
                        Vec2(472f - gest * 22f, 244f - max(0f, -gest) * 46f)
                    } else {
                        Vec2(514f - gest * 18f, 270f - max(0f, -gest) * 62f)
                    },
                    legL = r.legL,
                    legR = r.legR,
                )
                eyeSY = 1f
                brow = if (sin(t * 2.1f) > 0.4f) BrowMode.SHOCK else BrowMode.NORMAL
                mouth = lipMouth ?: talkSeq[(t * 7f).toInt().coerceAtLeast(0) % talkSeq.size]
                pX = sin(t * 1.4f) * 2f
                pY = 0f
                pScale = 1f
            }

            AnimPreset.WAVE -> {
                val w = sin(t * 7.8f)
                pose = RigPose(
                    lean = (if (m34) 8f else -10f) + w * 4f,
                    squash = sin(t * 3.5f) * 5f,
                    armL = Vec2(r.armL.x + 12f, r.armL.y + 24f + sin(t * 3.5f) * 8f),
                    armR = Vec2((if (m34) 462f else 488f) + w * 38f, 98f + abs(w) * 14f),
                    legL = r.legL,
                    legR = r.legR,
                )
                eyeSY = 1f
                brow = BrowMode.NORMAL
                mouth = lipMouth ?: MouthShape.A
            }

            AnimPreset.WALK -> {
                val s = sin(t * 6.5f)
                val c = cos(t * 6.5f)
                pose = RigPose(
                    lean = (if (m34) 10f else 0f) + s * 8f,
                    squash = abs(s) * 12f - 6f,
                    armL = if (m34) Vec2(278f + s * 84f, 318f - abs(s) * 26f) else Vec2(96f + s * 42f, 318f - abs(s) * 16f),
                    armR = if (m34) Vec2(422f - s * 54f, 300f - abs(s) * 18f) else Vec2(504f + s * 42f, 318f - abs(s) * 16f),
                    legL = if (m34) Vec2(276f + s * 50f, r.legL.y - max(0f, c) * 44f) else Vec2(246f - s * 32f, 548f - max(0f, c) * 48f),
                    legR = if (m34) Vec2(334f - s * 46f, r.legR.y - max(0f, -c) * 42f) else Vec2(354f + s * 32f, 548f - max(0f, -c) * 48f),
                )
                eyeSY = 1f
                brow = BrowMode.NORMAL
                mouth = lipMouth ?: MouthShape.IDLE
            }

            AnimPreset.RUN -> {
                val s = sin(t * 14f)
                val c = cos(t * 14f)
                pose = RigPose(
                    bodyX = s * 6f,
                    bodyY = -abs(s) * 20f,
                    lean = (if (m34) 34f else 22f) + s * 8f,
                    squash = abs(c) * 16f - 8f,
                    armL = Vec2((if (m34) 274f else 112f) + s * 88f, 224f + c * 48f),
                    armR = Vec2((if (m34) 464f else 488f) - s * 58f, 192f - c * 48f),
                    legL = Vec2(r.legL.x + s * 60f, r.legL.y - max(0f, c) * 60f),
                    legR = Vec2(r.legR.x - s * 58f, r.legR.y - max(0f, -c) * 56f),
                )
                eyeSY = 1.06f
                brow = BrowMode.SHOCK
                pX = 2f; pY = -2f; pScale = 0.72f
                mouth = lipMouth ?: if (s > 0f) MouthShape.SCREAM else MouthShape.O
            }

            AnimPreset.JUMP -> {
                val p = (t % 1.2f) / 1.2f
                val baseLean = if (m34) 10f else 0f
                if (p < 0.22f) {
                    val k = p / 0.22f
                    pose = RigPose(
                        lean = baseLean,
                        squash = 36f * sin(k * Math.PI.toFloat() * 0.5f),
                        armL = Vec2(r.armL.x + 28f, 315f + k * 25f),
                        armR = Vec2(r.armR.x - 20f, 310f + k * 25f),
                        legL = r.legL, legR = r.legR,
                    )
                    brow = BrowMode.NORMAL
                    mouth = lipMouth ?: MouthShape.IDLE
                } else if (p < 0.72f) {
                    val k = (p - 0.22f) / 0.5f
                    val arc = sin(k * Math.PI.toFloat())
                    pose = RigPose(
                        lean = baseLean,
                        bodyY = -arc * 68f,
                        squash = -18f * arc,
                        armL = Vec2(r.armL.x + 42f, 122f - arc * 22f),
                        armR = Vec2(r.armR.x - 24f, 122f - arc * 22f),
                        legL = Vec2(r.legL.x - 8f, r.legL.y - 26f + (1f - arc) * 26f),
                        legR = Vec2(r.legR.x + 8f, r.legR.y - 22f + (1f - arc) * 22f),
                    )
                    brow = BrowMode.SHOCK
                    mouth = lipMouth ?: MouthShape.A
                } else {
                    val k = (p - 0.72f) / 0.28f
                    val bounce = sin(k * Math.PI.toFloat()) * (1f - k * 0.5f)
                    pose = RigPose(
                        lean = baseLean,
                        squash = bounce * 32f,
                        armL = Vec2(r.armL.x + 12f, 260f + bounce * 55f),
                        armR = Vec2(r.armR.x - 10f, 255f + bounce * 55f),
                        legL = r.legL, legR = r.legR,
                    )
                    brow = BrowMode.NORMAL
                    mouth = lipMouth ?: MouthShape.IDLE
                }
                eyeSY = 1f
            }

            AnimPreset.ANGRY -> {
                val shake = sin(t * 48f) * 6f
                val pump = sin(t * 11f)
                pose = RigPose(
                    bodyX = shake,
                    lean = (if (m34) 16f else 0f) + sin(t * 24f) * 5f,
                    squash = 14f + pump * 8f,
                    armL = Vec2((if (m34) 302f else 105f) + pump * 26f, 248f - abs(pump) * 34f),
                    armR = Vec2((if (m34) 470f else 495f) - pump * 22f, 230f - abs(pump) * 34f),
                    legL = Vec2(r.legL.x - 10f, r.legL.y),
                    legR = Vec2(r.legR.x + 10f, r.legR.y),
                )
                eyeSY = 0.85f
                brow = BrowMode.ANGRY
                pX = 0f; pY = 1f; pScale = 0.85f
                mouth = lipMouth ?: if (sin(t * 10f) > 0f) MouthShape.SCREAM else MouthShape.E
            }

            AnimPreset.SHOCK -> {
                val trem = sin(t * 55f) * 4f
                val pulse = abs(sin(t * 4f))
                pose = RigPose(
                    bodyX = trem,
                    bodyY = -10f * (1f - min(1f, t * 2f)),
                    lean = -12f + trem * 0.4f,
                    squash = -16f - pulse * 4f,
                    armL = Vec2((if (m34) 200f else 106f) + trem, 122f + pulse * 10f),
                    armR = Vec2((if (m34) 452f else 496f) + trem, 122f + pulse * 10f),
                    legL = r.legL, legR = r.legR,
                )
                eyeSY = 1.08f
                brow = BrowMode.SHOCK
                pX = 0f; pY = 0f; pScale = 0.62f
                mouth = lipMouth ?: MouthShape.O
            }

            AnimPreset.SAD -> {
                val sigh = sin(t * 1.9f)
                pose = RigPose(
                    lean = if (m34) 10f else -6f,
                    squash = 26f + sigh * 6f,
                    armL = Vec2(if (m34) 255f else 125f, 365f + sigh * 6f),
                    armR = Vec2(if (m34) 430f else 475f, 358f + sigh * 6f),
                    legL = r.legL, legR = r.legR,
                )
                eyeSY = 0.62f
                brow = BrowMode.SAD
                pX = 0f; pY = 6f; pScale = 1f
                mouth = lipMouth ?: MouthShape.SAD
            }

            AnimPreset.THINK -> {
                val sway = sin(t * 2.1f)
                pose = RigPose(
                    lean = -4f + sway * 5f,
                    squash = 4f,
                    armL = Vec2((if (m34) 336f else 245f) + sway * 4f, 204f),
                    armR = Vec2(if (m34) 440f else 416f, 332f),
                    legL = r.legL, legR = r.legR,
                )
                eyeSY = 0.78f
                brow = BrowMode.SUSPECT
                pX = if (sin(t * 1.3f) > 0f) 3f else -3f
                pY = -6f
                pScale = 0.92f
                mouth = lipMouth ?: MouthShape.SMIRK
            }

            AnimPreset.LAUGH -> {
                val s = sin(t * 16f)
                val h = abs(s)
                pose = RigPose(
                    bodyY = -h * 10f,
                    lean = sin(t * 5f) * 14f,
                    squash = h * 20f - 4f,
                    armL = Vec2(if (m34) 310f else 185f, 325f + s * 10f),
                    armR = Vec2(if (m34) 426f else 415f, 320f - s * 10f),
                    legL = r.legL, legR = r.legR,
                )
                eyeSY = 0.35f
                brow = BrowMode.SHOCK
                mouth = lipMouth ?: if (s > -0.2f) MouthShape.SCREAM else MouthShape.E
            }

            AnimPreset.DANCE -> {
                val s = sin(t * 7f)
                val bounce = abs(s)
                pose = RigPose(
                    lean = s * 32f,
                    squash = bounce * 24f - 8f,
                    armL = Vec2(r.armL.x + 32f + s * 28f, 158f + s * 72f),
                    armR = Vec2(r.armR.x - 18f + s * 20f, 158f - s * 72f),
                    legL = Vec2(r.legL.x + s * 12f, r.legL.y - if (s > 0f) s * 20f else 0f),
                    legR = Vec2(r.legR.x + s * 12f, r.legR.y - if (s < 0f) -s * 20f else 0f),
                )
                eyeSY = 1f
                brow = BrowMode.NORMAL
                mouth = lipMouth ?: if (sin(t * 3.5f) > 0f) MouthShape.A else MouthShape.SMIRK
            }

            AnimPreset.DIZZY -> {
                val a = t * 5.2f
                pose = RigPose(
                    bodyX = sin(a) * 6f,
                    lean = sin(a) * 32f,
                    squash = 10f + cos(a * 2f) * 10f,
                    armL = Vec2(r.armL.x + 34f + cos(a) * 26f, 280f + sin(a) * 26f),
                    armR = Vec2(r.armR.x - 24f - cos(a) * 26f, 274f - sin(a) * 26f),
                    legL = Vec2(r.legL.x + sin(a * 0.5f) * 8f, r.legL.y),
                    legR = r.legR,
                )
                eyeSY = 0.92f
                brow = BrowMode.SAD
                pX = cos(a * 1.6f) * 5f
                pY = sin(a * 1.6f) * 6f
                pScale = 0.88f
                mouth = lipMouth ?: MouthShape.O
            }

            else -> {
                val extra = evaluateExtraAnim(
                    anim = character.anim,
                    t = t,
                    m34 = m34,
                    r = r,
                    lipMouth = lipMouth,
                    baseEyeSY = eyeSY,
                    baseBrow = brow,
                    baseMouth = mouth,
                    basePX = pX,
                    basePY = pY,
                    basePScale = pScale,
                )
                if (extra != null) {
                    pose = extra.pose
                    eyeSY = extra.eyeScaleY
                    brow = extra.brow
                    mouth = extra.mouth
                    pX = extra.pupilX
                    pY = extra.pupilY
                    pScale = extra.pupilScale
                }
            }
        }

        // Apply explicit user Wajah overrides so Alis, Mulut, Pupil & Kedip ALWAYS react immediately
        // even when a procedural animation preset is active!
        if (character.brow != BrowMode.NORMAL) {
            brow = character.brow
        }
        if (lipMouth == null && character.mouth != MouthShape.IDLE) {
            mouth = character.mouth
        }
        if (character.pupilX != 0f || character.pupilY != 0f) {
            pX = character.pupilX
            pY = character.pupilY
        }
        val explicitEyeOverride = character.eyeScaleY < 0.85f || character.eyeScaleY > 1.12f
        if (explicitEyeOverride) {
            eyeSY = character.eyeScaleY
        }

        val noBlinkAnim = character.anim == AnimPreset.SHOCK ||
            character.anim == AnimPreset.DIZZY ||
            character.anim == AnimPreset.SHIVER ||
            character.anim == AnimPreset.PANIC ||
            character.anim == AnimPreset.SLIP
        val finalEyeSY = if (explicitEyeOverride) {
            character.eyeScaleY
        } else if (isBlinking && eyeSY >= 0.7f && !noBlinkAnim) {
            0.08f
        } else {
            eyeSY
        }

        return EvaluatedFrame(
            pose = pose,
            eyeScaleY = finalEyeSY,
            brow = brow,
            mouth = mouth,
            pupilX = pX,
            pupilY = pY,
            pupilScale = pScale,
            headNodY = if (forceLipSync || character.lipSyncEnabled) audioNodY else 0f,
        )
    }

    fun solveLipSyncMouth(vol: Float, zcr: Float, anim: AnimPreset): MouthShape {
        return when {
            vol < 0.14f -> if (anim == AnimPreset.SAD || anim == AnimPreset.CRY) MouthShape.SAD else MouthShape.IDLE
            vol > 0.78f && (
                anim == AnimPreset.ANGRY || anim == AnimPreset.RUN || anim == AnimPreset.LAUGH ||
                    anim == AnimPreset.PANIC || anim == AnimPreset.STOMP || anim == AnimPreset.SLIP
                ) -> MouthShape.SCREAM
            vol > 0.50f -> if (zcr > 0.14f) MouthShape.E else MouthShape.A
            vol > 0.28f -> if (zcr > 0.11f) MouthShape.E else MouthShape.O
            else -> MouthShape.O
        }
    }
}
