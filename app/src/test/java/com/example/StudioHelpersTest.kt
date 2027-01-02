package com.example

import com.example.ai.formatModelSize
import com.example.model.AccessoryType
import com.example.model.CharacterState
import com.example.model.SceneState
import com.example.model.StickerType
import com.example.ui.buildNewCharacter
import com.example.ui.buildNewSticker
import com.example.ui.components.formatRelativeTime
import com.example.ui.toggleAccessoryOnChar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioHelpersTest {

    @Test
    fun `toggleAccessoryOnChar swaps head slots preserves face slots and clears on NONE`() {
        val base = CharacterState(id = "c1", name = "Tokoh 1")

        val withCap = toggleAccessoryOnChar(base, AccessoryType.CAP)
        assertEquals(AccessoryType.CAP, withCap.accessory)
        assertTrue(withCap.extraAccessories.isEmpty())

        val withCapAndGlasses = toggleAccessoryOnChar(withCap, AccessoryType.GLASSES)
        assertEquals(AccessoryType.CAP, withCapAndGlasses.accessory)
        assertEquals(listOf(AccessoryType.GLASSES), withCapAndGlasses.extraAccessories)

        val withCrownAndGlasses = toggleAccessoryOnChar(withCapAndGlasses, AccessoryType.CROWN)
        assertEquals(AccessoryType.CROWN, withCrownAndGlasses.accessory)
        assertEquals(listOf(AccessoryType.GLASSES), withCrownAndGlasses.extraAccessories)

        val glassesOff = toggleAccessoryOnChar(withCrownAndGlasses, AccessoryType.GLASSES)
        assertEquals(AccessoryType.CROWN, glassesOff.accessory)
        assertTrue(glassesOff.extraAccessories.isEmpty())

        val crownOff = toggleAccessoryOnChar(glassesOff, AccessoryType.CROWN)
        assertEquals(AccessoryType.NONE, crownOff.accessory)

        val cleared = toggleAccessoryOnChar(withCrownAndGlasses, AccessoryType.NONE)
        assertEquals(AccessoryType.NONE, cleared.accessory)
        assertTrue(cleared.extraAccessories.isEmpty())
    }

    @Test
    fun `toggleAccessoryOnChar migrates legacy face accessory when equipping head slot`() {
        val legacy = CharacterState(
            id = "c1",
            name = "Tokoh 1",
            accessory = AccessoryType.MUSTACHE,
            extraAccessories = emptyList(),
        )
        val updated = toggleAccessoryOnChar(legacy, AccessoryType.PECI)
        assertEquals(AccessoryType.PECI, updated.accessory)
        assertEquals(listOf(AccessoryType.MUSTACHE), updated.extraAccessories)
    }

    @Test
    fun `buildNewCharacter generates unique sequential names and ids`() {
        val first = buildNewCharacter(emptyList())
        val second = buildNewCharacter(listOf(first))
        val thirdWithGap = buildNewCharacter(listOf(second)) // "Tokoh 1" slot freed

        assertEquals("Tokoh 1", first.name)
        assertEquals("Tokoh 2", second.name)
        assertEquals("Tokoh 1", thirdWithGap.name)
        assertTrue(first.id.isNotBlank())
        assertFalse(first.id == second.id)
    }

    @Test
    fun `buildNewSticker keeps overlay inside safe stage bounds`() {
        val ch = CharacterState(id = "c1", name = "Tokoh 1", posX = 0.92f, posY = 0.85f)
        val scene = SceneState(id = "s1", title = "Scene 1", characters = listOf(ch))
        val sticker = buildNewSticker(scene, ch.id, StickerType.HEART)

        assertTrue(sticker.id.startsWith("stk_"))
        assertEquals(StickerType.HEART, sticker.type)
        assertTrue(sticker.posX in 0.15f..0.85f)
        assertTrue(sticker.posY in 0.16f..0.72f)
    }

    @Test
    fun `formatRelativeTime formats indonesian relative buckets deterministically`() {
        val now = 1_700_000_000_000L
        assertEquals("Baru saja", formatRelativeTime(now - 20_000L, nowMs = now))
        assertEquals("Baru saja", formatRelativeTime(now + 10_000L, nowMs = now))
        assertEquals("5 mnt lalu", formatRelativeTime(now - 5 * 60_000L, nowMs = now))
        assertEquals("3 jam lalu", formatRelativeTime(now - 3 * 3_600_000L, nowMs = now))
        assertEquals("2 hari lalu", formatRelativeTime(now - 2 * 86_400_000L, nowMs = now))
        assertEquals("2 mgg lalu", formatRelativeTime(now - 14 * 86_400_000L, nowMs = now))
    }

    @Test
    fun `formatModelSize formats zero small and large byte counts`() {
        assertEquals("0 MB", formatModelSize(0L))
        assertEquals("0 MB", formatModelSize(-100L))
        assertTrue(formatModelSize(5 * 1024L * 1024L).matches(Regex("""5[.,]0 MB""")))
        assertEquals("148 MB", formatModelSize(148L * 1024L * 1024L))
    }
}
