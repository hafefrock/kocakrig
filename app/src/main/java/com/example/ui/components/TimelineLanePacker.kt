package com.example.ui.components

import com.example.model.TimelineCue

/** CapCut-style timeline focus filters so users can isolate audio, text, or FX/keyframes. */
enum class TrackFilter(val label: String) {
    ALL("Semua"),
    AUDIO("Audio"),
    TEXT("Teks"),
    FX_KF("FX·KF"),
}

/** Separate keyframe diamond lanes so pose, camera, and expression never collide on one row. */
enum class KeyframeLaneKind(val label: String) {
    POSE("Pose"),
    CAMERA("Kamera"),
    EXPR("Ekspresi"),
}

/** Pre-positioned SFX chip inside a scene group timeline (coordinates in dp). */
data class PackedSfxItem(
    val globalShotIndex: Int,
    val eventId: String,
    val label: String,
    val startDp: Float,
    val endDp: Float,
    val timeMs: Long,
)

/** Conservative width estimate in dp for a slim SFX pill (icon + label + horizontal padding). */
fun estimateSfxPillWidthDp(label: String): Float {
    val cleanLen = label.trim().length.coerceAtLeast(2)
    return (24f + cleanLen * 5.2f).coerceIn(44f, 112f)
}

/**
 * Greedy interval packing: assigns every SFX pill to the first horizontal lane where it does
 * not overlap any previous pill (with [gapDp] breathing room), creating extra lanes on collision.
 */
fun packSfxIntoLanes(
    items: List<PackedSfxItem>,
    gapDp: Float = 3f,
): List<List<PackedSfxItem>> {
    if (items.isEmpty()) return emptyList()
    val sorted = items.sortedWith(compareBy<PackedSfxItem> { it.startDp }.thenBy { it.label })
    val lanes = mutableListOf<MutableList<PackedSfxItem>>()
    for (item in sorted) {
        val targetLane = lanes.firstOrNull { lane ->
            val last = lane.last()
            item.startDp >= last.endDp + gapDp
        }
        if (targetLane != null) {
            targetLane.add(item)
        } else {
            lanes.add(mutableListOf(item))
        }
    }
    return lanes
}

/** Classifies a [TimelineCue] into one or more dedicated lanes so concurrent cues never overlap. */
fun classifyCueLanes(cue: TimelineCue): Set<KeyframeLaneKind> {
    val out = linkedSetOf<KeyframeLaneKind>()
    if (cue.pose != null || cue.anim != null || cue.posX != null || cue.posY != null || cue.scale != null) {
        out.add(KeyframeLaneKind.POSE)
    }
    if (cue.camZoom != null || cue.camX != null || cue.camY != null || cue.camTilt != null || cue.camera != null) {
        out.add(KeyframeLaneKind.CAMERA)
    }
    if (cue.brow != null || cue.mouth != null || cue.eyeScaleY != null || cue.pupilX != null || cue.pupilY != null) {
        out.add(KeyframeLaneKind.EXPR)
    }
    if (out.isEmpty()) out.add(KeyframeLaneKind.POSE)
    return out
}
