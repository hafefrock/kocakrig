package com.example.rig

import com.example.audio.AudioEnvelope
import com.example.model.AnimPreset
import com.example.model.MouthShape
import com.example.model.SceneState
import kotlin.math.sin

data class MultiCharLipSyncFrame(
    val mouths: Map<String, MouthShape> = emptyMap(),
    val nodYs: Map<String, Float> = emptyMap(),
    val maxLevel: Float = 0f,
)

/**
 * Evaluates per-character mouth shapes and head nods at [localMs] from all active [SceneState.effectiveVoiceClips].
 * - Clips with a non-null `characterId` animate ONLY that character.
 * - Clips with `characterId == null` animate characters with `lipSyncEnabled == true`.
 * - When multiple clips target the same character simultaneously, the louder clip wins.
 */
object VoiceClipLipSync {
    fun evaluateAtTime(
        scene: SceneState,
        effectiveScene: SceneState,
        localMs: Long,
        envelopes: Map<String, AudioEnvelope>,
    ): MultiCharLipSyncFrame {
        val clips = scene.effectiveVoiceClips()
        if (clips.isEmpty()) return MultiCharLipSyncFrame()

        val timeSec = localMs / 1000f
        val mouths = mutableMapOf<String, MouthShape>()
        val nodYs = mutableMapOf<String, Float>()
        val levels = mutableMapOf<String, Float>()
        var maxLevel = 0f

        for (clip in clips) {
            val relMs = localMs - clip.startMs
            val durMs = clip.durationMs.coerceAtLeast(1L)
            if (relMs < 0L || relMs > durMs) continue

            val env = envelopes[clip.id] ?: envelopes[scene.id] ?: continue
            if (env.rms.isEmpty()) continue

            val idx = ((relMs * 20L) / 1000L).toInt().coerceIn(0, env.rms.lastIndex)
            val vol = (env.rms[idx] * scene.lipSensitivity * clip.volume.coerceIn(0.1f, 1.5f)).coerceIn(0f, 1f)
            val zcr = env.zcr.getOrElse(idx) { 0f }
            if (vol > maxLevel) maxLevel = vol

            val targets = if (clip.characterId != null) {
                effectiveScene.characters.filter { it.id == clip.characterId }
            } else {
                effectiveScene.characters.filter { it.lipSyncEnabled }
            }
            if (targets.isEmpty()) continue

            val nod = if (scene.headNodOnTalk) vol * 6f * sin(timeSec * 9f) else 0f
            for (ch in targets) {
                val prevVol = levels[ch.id] ?: -1f
                if (vol >= prevVol) {
                    val baseMouth = RigAnimator.solveLipSyncMouth(vol, zcr, ch.anim)
                    val refined = TextLipSync.refine(
                        baseMouth,
                        scene.caption,
                        env.rms,
                        idx,
                        scene.lipSensitivity,
                        env.vowels,
                    )
                    levels[ch.id] = vol
                    mouths[ch.id] = refined
                    nodYs[ch.id] = nod
                }
            }
        }

        // If a shot has explicit per-character clips, ensure silent non-speaking characters stay closed?
        // Only characters present in `mouths` override their mouth; others keep their normal/idle mouth.
        return MultiCharLipSyncFrame(
            mouths = mouths,
            nodYs = nodYs,
            maxLevel = maxLevel,
        )
    }

    fun fallbackEnvelopeKey(scene: SceneState): String =
        scene.effectiveVoiceClips().firstOrNull()?.id ?: scene.id
}
