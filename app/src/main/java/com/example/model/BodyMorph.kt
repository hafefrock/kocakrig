package com.example.model

import com.squareup.moshi.JsonClass
import kotlin.math.abs
import kotlin.random.Random

/**
 * Ear/horn/antenna style drawn seamlessly onto the character silhouette.
 * [DEFAULT] preserves the exact original Classic ears or Alien antennae.
 */
enum class EarStyle(val label: String) {
    DEFAULT("Bawaan"),
    NONE("Polos"),
    ROUND("Bulat"),
    LONG("Kelinci"),
    POINTY("Runcing"),
    HORNS("Tanduk"),
    ANTENNA("Antena"),
}

/**
 * Ten draggable sculpt handles distributed around the character's torso silhouette.
 * Coordinates are offsets in rig-local space (600x660 canvas).
 */
enum class SculptHandle(
    val label: String,
    val baseX: Float,
    val baseY: Float,
    val mirror: SculptHandle? = null,
) {
    TOP("Atas", 300f, 58f),
    CHEEK_L("Pipi Kiri", 220f, 136f),
    CHEEK_R("Pipi Kanan", 380f, 136f),
    SHOULDER_L("Bahu Kiri", 212f, 224f),
    SHOULDER_R("Bahu Kanan", 388f, 224f),
    BELLY_L("Perut Kiri", 184f, 326f),
    BELLY_R("Perut Kanan", 416f, 326f),
    HIP_L("Pinggul Kiri", 204f, 408f),
    HIP_R("Pinggul Kanan", 396f, 408f),
    BOTTOM("Bawah", 300f, 442f);

    fun mirrorHandle(): SculptHandle? = when (this) {
        CHEEK_L -> CHEEK_R
        CHEEK_R -> CHEEK_L
        SHOULDER_L -> SHOULDER_R
        SHOULDER_R -> SHOULDER_L
        BELLY_L -> BELLY_R
        BELLY_R -> BELLY_L
        HIP_L -> HIP_R
        HIP_R -> HIP_L
        else -> null
    }
}

@JsonClass(generateAdapter = true)
data class BodySculpt(
    val top: Vec2 = Vec2(0f, 0f),
    val cheekL: Vec2 = Vec2(0f, 0f),
    val cheekR: Vec2 = Vec2(0f, 0f),
    val shoulderL: Vec2 = Vec2(0f, 0f),
    val shoulderR: Vec2 = Vec2(0f, 0f),
    val bellyL: Vec2 = Vec2(0f, 0f),
    val bellyR: Vec2 = Vec2(0f, 0f),
    val hipL: Vec2 = Vec2(0f, 0f),
    val hipR: Vec2 = Vec2(0f, 0f),
    val bottom: Vec2 = Vec2(0f, 0f),
) {
    val isZero: Boolean
        get() = listOf(top, cheekL, cheekR, shoulderL, shoulderR, bellyL, bellyR, hipL, hipR, bottom)
            .all { abs(it.x) < 0.5f && abs(it.y) < 0.5f }

    fun get(handle: SculptHandle): Vec2 = when (handle) {
        SculptHandle.TOP -> top
        SculptHandle.CHEEK_L -> cheekL
        SculptHandle.CHEEK_R -> cheekR
        SculptHandle.SHOULDER_L -> shoulderL
        SculptHandle.SHOULDER_R -> shoulderR
        SculptHandle.BELLY_L -> bellyL
        SculptHandle.BELLY_R -> bellyR
        SculptHandle.HIP_L -> hipL
        SculptHandle.HIP_R -> hipR
        SculptHandle.BOTTOM -> bottom
    }

    fun with(handle: SculptHandle, delta: Vec2, symmetry: Boolean): BodySculpt {
        val clamped = Vec2(delta.x.coerceIn(-95f, 95f), delta.y.coerceIn(-85f, 85f))
        val single = when (handle) {
            SculptHandle.TOP -> copy(top = if (symmetry) Vec2(0f, clamped.y) else clamped)
            SculptHandle.CHEEK_L -> copy(cheekL = clamped)
            SculptHandle.CHEEK_R -> copy(cheekR = clamped)
            SculptHandle.SHOULDER_L -> copy(shoulderL = clamped)
            SculptHandle.SHOULDER_R -> copy(shoulderR = clamped)
            SculptHandle.BELLY_L -> copy(bellyL = clamped)
            SculptHandle.BELLY_R -> copy(bellyR = clamped)
            SculptHandle.HIP_L -> copy(hipL = clamped)
            SculptHandle.HIP_R -> copy(hipR = clamped)
            SculptHandle.BOTTOM -> copy(bottom = if (symmetry) Vec2(0f, clamped.y) else clamped)
        }
        if (!symmetry) return single
        val partner = handle.mirrorHandle() ?: return single
        val mirrored = Vec2(-clamped.x, clamped.y)
        return when (partner) {
            SculptHandle.CHEEK_L -> single.copy(cheekL = mirrored)
            SculptHandle.CHEEK_R -> single.copy(cheekR = mirrored)
            SculptHandle.SHOULDER_L -> single.copy(shoulderL = mirrored)
            SculptHandle.SHOULDER_R -> single.copy(shoulderR = mirrored)
            SculptHandle.BELLY_L -> single.copy(bellyL = mirrored)
            SculptHandle.BELLY_R -> single.copy(bellyR = mirrored)
            SculptHandle.HIP_L -> single.copy(hipL = mirrored)
            SculptHandle.HIP_R -> single.copy(hipR = mirrored)
            else -> single
        }
    }
}

/**
 * Complete freeform body reshaping configuration for a character:
 * 1) Parametric proportion sliders
 * 2) Direct sculpt handle offsets
 * 3) Optional freehand closed silhouette outline (in 600x660 rig coordinates)
 * 4) Ear/horn/antenna style
 */
@JsonClass(generateAdapter = true)
data class BodyMorph(
    val earStyle: EarStyle = EarStyle.DEFAULT,
    val headScaleX: Float = 1.0f,
    val headScaleY: Float = 1.0f,
    val shoulderWidth: Float = 1.0f,
    val bellyWidth: Float = 1.0f,
    val torsoHeight: Float = 1.0f,
    val armThickness: Float = 1.0f,
    val armLength: Float = 1.0f,
    val legThickness: Float = 1.0f,
    val legLength: Float = 1.0f,
    val sculpt: BodySculpt = BodySculpt(),
    val customOutline: List<Vec2> = emptyList(),
) {
    val hasCustomOutline: Boolean
        get() = customOutline.size >= 6

    val isProportionDefault: Boolean
        get() = abs(headScaleX - 1f) < 0.01f &&
            abs(headScaleY - 1f) < 0.01f &&
            abs(shoulderWidth - 1f) < 0.01f &&
            abs(bellyWidth - 1f) < 0.01f &&
            abs(torsoHeight - 1f) < 0.01f &&
            abs(armThickness - 1f) < 0.01f &&
            abs(armLength - 1f) < 0.01f &&
            abs(legThickness - 1f) < 0.01f &&
            abs(legLength - 1f) < 0.01f

    val isNeutral: Boolean
        get() = earStyle == EarStyle.DEFAULT &&
            isProportionDefault &&
            sculpt.isZero &&
            !hasCustomOutline

    val isTorsoNeutral: Boolean
        get() = earStyle == EarStyle.DEFAULT &&
            abs(headScaleX - 1f) < 0.01f &&
            abs(headScaleY - 1f) < 0.01f &&
            abs(shoulderWidth - 1f) < 0.01f &&
            abs(bellyWidth - 1f) < 0.01f &&
            abs(torsoHeight - 1f) < 0.01f &&
            sculpt.isZero &&
            !hasCustomOutline
}

/**
 * Quick 1-tap starting silhouettes users can further sculpt or tweak freely.
 */
enum class BodyShapePreset(val label: String) {
    NORMAL("Normal"),
    ROUND("Bulat"),
    BOX("Kotak"),
    PEAR("Pir"),
    CHIBI("Cebol"),
    TALL("Tinggi"),
    BUFF("Kekar"),
    POTATO("Kentang");

    fun toMorph(keepEars: EarStyle = EarStyle.DEFAULT): BodyMorph = when (this) {
        NORMAL -> BodyMorph(earStyle = keepEars)
        ROUND -> BodyMorph(
            earStyle = if (keepEars == EarStyle.DEFAULT) EarStyle.NONE else keepEars,
            headScaleX = 1.24f,
            headScaleY = 1.12f,
            shoulderWidth = 1.28f,
            bellyWidth = 1.32f,
            torsoHeight = 0.90f,
            armThickness = 0.90f,
            legThickness = 0.92f,
            sculpt = BodySculpt(
                top = Vec2(0f, 18f),
                cheekL = Vec2(-34f, -8f),
                cheekR = Vec2(34f, -8f),
                shoulderL = Vec2(-36f, -6f),
                shoulderR = Vec2(36f, -6f),
                bellyL = Vec2(-22f, 0f),
                bellyR = Vec2(22f, 0f),
                hipL = Vec2(22f, -14f),
                hipR = Vec2(-22f, -14f),
                bottom = Vec2(0f, -18f),
            ),
        )
        BOX -> BodyMorph(
            earStyle = if (keepEars == EarStyle.DEFAULT) EarStyle.NONE else keepEars,
            headScaleX = 1.18f,
            headScaleY = 1.0f,
            shoulderWidth = 1.22f,
            bellyWidth = 0.96f,
            torsoHeight = 1.02f,
            armThickness = 0.95f,
            legThickness = 1.05f,
            sculpt = BodySculpt(
                top = Vec2(0f, 22f),
                cheekL = Vec2(-42f, -54f),
                cheekR = Vec2(42f, -54f),
                shoulderL = Vec2(-48f, -14f),
                shoulderR = Vec2(48f, -14f),
                bellyL = Vec2(-36f, 0f),
                bellyR = Vec2(36f, 0f),
                hipL = Vec2(-48f, 14f),
                hipR = Vec2(48f, 14f),
                bottom = Vec2(0f, -6f),
            ),
        )
        PEAR -> BodyMorph(
            earStyle = keepEars,
            headScaleX = 0.86f,
            headScaleY = 1.08f,
            shoulderWidth = 0.84f,
            bellyWidth = 1.44f,
            torsoHeight = 1.04f,
            armThickness = 0.86f,
            legThickness = 1.12f,
            sculpt = BodySculpt(
                cheekL = Vec2(12f, 0f),
                cheekR = Vec2(-12f, 0f),
                bellyL = Vec2(-28f, 16f),
                bellyR = Vec2(28f, 16f),
                hipL = Vec2(-26f, 10f),
                hipR = Vec2(26f, 10f),
            ),
        )
        CHIBI -> BodyMorph(
            earStyle = if (keepEars == EarStyle.DEFAULT) EarStyle.ROUND else keepEars,
            headScaleX = 1.32f,
            headScaleY = 1.28f,
            shoulderWidth = 0.84f,
            bellyWidth = 0.92f,
            torsoHeight = 0.78f,
            armThickness = 0.82f,
            armLength = 0.76f,
            legThickness = 0.88f,
            legLength = 0.72f,
            sculpt = BodySculpt(
                top = Vec2(0f, 14f),
                cheekL = Vec2(-24f, 6f),
                cheekR = Vec2(24f, 6f),
                bottom = Vec2(0f, -14f),
            ),
        )
        TALL -> BodyMorph(
            earStyle = keepEars,
            headScaleX = 0.84f,
            headScaleY = 0.95f,
            shoulderWidth = 0.82f,
            bellyWidth = 0.78f,
            torsoHeight = 1.24f,
            armThickness = 0.74f,
            armLength = 1.22f,
            legThickness = 0.76f,
            legLength = 1.25f,
        )
        BUFF -> BodyMorph(
            earStyle = if (keepEars == EarStyle.DEFAULT) EarStyle.NONE else keepEars,
            headScaleX = 0.90f,
            headScaleY = 0.88f,
            shoulderWidth = 1.46f,
            bellyWidth = 0.86f,
            torsoHeight = 1.06f,
            armThickness = 1.42f,
            armLength = 1.08f,
            legThickness = 1.22f,
            sculpt = BodySculpt(
                shoulderL = Vec2(-34f, -16f),
                shoulderR = Vec2(34f, -16f),
                hipL = Vec2(16f, 0f),
                hipR = Vec2(-16f, 0f),
            ),
        )
        POTATO -> BodyMorph(
            earStyle = if (keepEars == EarStyle.DEFAULT) EarStyle.NONE else keepEars,
            headScaleX = 1.08f,
            headScaleY = 1.0f,
            shoulderWidth = 1.18f,
            bellyWidth = 1.38f,
            torsoHeight = 0.92f,
            armThickness = 0.70f,
            armLength = 0.78f,
            legThickness = 0.74f,
            legLength = 0.78f,
            sculpt = BodySculpt(
                top = Vec2(14f, 22f),
                cheekL = Vec2(-22f, 10f),
                cheekR = Vec2(30f, -10f),
                bellyL = Vec2(-26f, 8f),
                bellyR = Vec2(16f, 18f),
                bottom = Vec2(0f, -12f),
            ),
        )
    }
}

fun randomBodyMorph(seed: Random = Random.Default): BodyMorph {
    val preset = BodyShapePreset.entries.random(seed)
    val base = preset.toMorph(keepEars = EarStyle.entries.random(seed))
    fun jitter(v: Float, amp: Float, min: Float, max: Float) =
        (v + (seed.nextFloat() * 2f - 1f) * amp).coerceIn(min, max)
    return base.copy(
        headScaleX = jitter(base.headScaleX, 0.14f, 0.72f, 1.38f),
        headScaleY = jitter(base.headScaleY, 0.12f, 0.75f, 1.35f),
        shoulderWidth = jitter(base.shoulderWidth, 0.16f, 0.72f, 1.45f),
        bellyWidth = jitter(base.bellyWidth, 0.18f, 0.72f, 1.55f),
        torsoHeight = jitter(base.torsoHeight, 0.10f, 0.76f, 1.28f),
        armThickness = jitter(base.armThickness, 0.18f, 0.62f, 1.48f),
        armLength = jitter(base.armLength, 0.16f, 0.72f, 1.32f),
        legThickness = jitter(base.legThickness, 0.16f, 0.64f, 1.42f),
        legLength = jitter(base.legLength, 0.14f, 0.72f, 1.30f),
    )
}
