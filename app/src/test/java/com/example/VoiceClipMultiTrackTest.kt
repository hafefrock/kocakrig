package com.example

import com.example.audio.AudioEnvelope
import com.example.model.CharacterState
import com.example.model.LEGACY_VOICE_CLIP_PREFIX
import com.example.model.SceneState
import com.example.model.VoiceClip
import com.example.rig.VoiceClipLipSync
import com.example.ui.components.PackedVoiceClipItem
import com.example.ui.components.packVoiceClipsByCharacter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceClipMultiTrackTest {

    @Test
    fun `packVoiceClipsByCharacter gives distinct characters separate lanes even at same start`() {
        val items = listOf(
            PackedVoiceClipItem(0, "c_all", null, "Semua", 0xFF38BDF8L, "All", 0f, 80f, 0L, 1000L),
            PackedVoiceClipItem(0, "c_a1", "char_a", "Budi", 0xFFFFFE22L, "Line1", 0f, 60f, 0L, 800L),
            PackedVoiceClipItem(0, "c_b1", "char_b", "Ani", 0xFFFF79B9L, "Line2", 0f, 60f, 0L, 800L),
            PackedVoiceClipItem(0, "c_a2", "char_a", "Budi", 0xFFFFFE22L, "Line3", 20f, 90f, 300L, 900L),
        )
        val lanes = packVoiceClipsByCharacter(items, gapDp = 2f)

        // Budi gets 2 sub-lanes because c_a1 & c_a2 overlap, Ani gets 1 lane, Semua (null) goes last
        assertEquals(4, lanes.size)
        assertEquals("char_a", lanes[0].characterId)
        assertEquals(0, lanes[0].subLaneIndex)
        assertEquals("char_a", lanes[1].characterId)
        assertEquals(1, lanes[1].subLaneIndex)
        assertEquals("char_b", lanes[2].characterId)
        assertNull(lanes[3].characterId)
    }

    @Test
    fun `effectiveVoiceClips falls back to legacy audioPath and materializeVoiceClips promotes cleanly`() {
        val charA = CharacterState(id = "a", name = "Budi", lipSyncEnabled = true)
        val charB = CharacterState(id = "b", name = "Ani", lipSyncEnabled = false)
        val legacyScene = SceneState(
            id = "sc1",
            characters = listOf(charA, charB),
            audioPath = "/tmp/old.wav",
            audioName = "dialog_lama.wav",
            audioDurationMs = 2400L,
        )

        val effective = legacyScene.effectiveVoiceClips()
        assertEquals(1, effective.size)
        assertEquals("${LEGACY_VOICE_CLIP_PREFIX}sc1", effective.first().id)
        assertEquals("a", effective.first().characterId)
        assertEquals("/tmp/old.wav", effective.first().path)
        assertEquals(2400L, effective.first().durationMs)

        val migrated = legacyScene.materializeVoiceClips()
        assertNull(migrated.audioPath)
        assertEquals(1, migrated.voiceClips.size)
        assertFalse(migrated.voiceClips.first().id.startsWith(LEGACY_VOICE_CLIP_PREFIX))
        assertEquals("a", migrated.voiceClips.first().characterId)
        assertEquals("/tmp/old.wav", migrated.voiceClips.first().path)
    }

    @Test
    fun `VoiceClipLipSync animates only the owning character during each clip window`() {
        val charA = CharacterState(id = "a", name = "Budi", lipSyncEnabled = false)
        val charB = CharacterState(id = "b", name = "Ani", lipSyncEnabled = false)
        val clipA = VoiceClip(id = "clip_a", characterId = "a", path = "/a.wav", startMs = 0L, durationMs = 1000L)
        val clipB = VoiceClip(id = "clip_b", characterId = "b", path = "/b.wav", startMs = 1200L, durationMs = 1000L)
        val scene = SceneState(
            characters = listOf(charA, charB),
            voiceClips = listOf(clipA, clipB),
        )
        val loudEnv = AudioEnvelope(
            rms = FloatArray(25) { 0.8f },
            zcr = FloatArray(25) { 0.1f },
            durationMs = 1000L,
            waveformBars = List(8) { 0.8f },
        )
        val envs = mapOf("clip_a" to loudEnv, "clip_b" to loudEnv)

        // At 500ms only Budi speaks
        val frameA = VoiceClipLipSync.evaluateAtTime(scene, scene, 500L, envs)
        assertTrue(frameA.mouths.containsKey("a"))
        assertFalse(frameA.mouths.containsKey("b"))

        // At 1100ms silence gap
        val frameGap = VoiceClipLipSync.evaluateAtTime(scene, scene, 1100L, envs)
        assertTrue(frameGap.mouths.isEmpty())

        // At 1500ms only Ani speaks
        val frameB = VoiceClipLipSync.evaluateAtTime(scene, scene, 1500L, envs)
        assertFalse(frameB.mouths.containsKey("a"))
        assertTrue(frameB.mouths.containsKey("b"))
    }
}
