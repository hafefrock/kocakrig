package com.example

import com.example.model.BrowMode
import com.example.model.CameraPreset
import com.example.model.RigPose
import com.example.model.TimelineCue
import com.example.ui.components.KeyframeLaneKind
import com.example.ui.components.PackedSfxItem
import com.example.ui.components.classifyCueLanes
import com.example.ui.components.estimateSfxPillWidthDp
import com.example.ui.components.packSfxIntoLanes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineLanePackerTest {

    @Test
    fun `non overlapping sfx stay in a single lane`() {
        val items = listOf(
            PackedSfxItem(0, "a", "Pop", startDp = 0f, endDp = 44f, timeMs = 0L),
            PackedSfxItem(0, "b", "Bonk", startDp = 80f, endDp = 124f, timeMs = 800L),
            PackedSfxItem(1, "c", "Zap", startDp = 150f, endDp = 194f, timeMs = 100L),
        )
        val lanes = packSfxIntoLanes(items, gapDp = 3f)
        assertEquals(1, lanes.size)
        assertEquals(listOf("a", "b", "c"), lanes.first().map { it.eventId })
    }

    @Test
    fun `overlapping sfx split into extra lanes with zero collisions`() {
        val items = listOf(
            PackedSfxItem(0, "1", "Boom", startDp = 10f, endDp = 60f, timeMs = 100L),
            PackedSfxItem(0, "2", "Whoosh", startDp = 25f, endDp = 85f, timeMs = 250L),
            PackedSfxItem(0, "3", "Pop", startDp = 30f, endDp = 74f, timeMs = 300L),
            PackedSfxItem(0, "4", "Ding", startDp = 65f, endDp = 110f, timeMs = 650L),
        )
        val gap = 3f
        val lanes = packSfxIntoLanes(items, gapDp = gap)

        assertEquals(3, lanes.size)
        lanes.forEach { lane ->
            for (i in 1 until lane.size) {
                assertTrue(
                    "Overlap found in lane: ${lane[i - 1]} vs ${lane[i]}",
                    lane[i].startDp >= lane[i - 1].endDp + gap,
                )
            }
        }
        assertEquals(4, lanes.flatten().size)
    }

    @Test
    fun `classifyCueLanes separates pose camera and expression and falls back cleanly`() {
        val multi = TimelineCue(
            timeMs = 500L,
            pose = RigPose(),
            camera = CameraPreset.ZOOM_ACTIVE,
            brow = BrowMode.ANGRY,
        )
        assertEquals(
            setOf(KeyframeLaneKind.POSE, KeyframeLaneKind.CAMERA, KeyframeLaneKind.EXPR),
            classifyCueLanes(multi),
        )

        val camOnly = TimelineCue(timeMs = 800L, camZoom = 1.4f)
        assertEquals(setOf(KeyframeLaneKind.CAMERA), classifyCueLanes(camOnly))

        val emptyCue = TimelineCue(timeMs = 1000L)
        assertEquals(setOf(KeyframeLaneKind.POSE), classifyCueLanes(emptyCue))
    }

    @Test
    fun `estimateSfxPillWidthDp stays within safe bounds`() {
        assertTrue(estimateSfxPillWidthDp("A") >= 44f)
        assertTrue(estimateSfxPillWidthDp("Suara ledakan komedi yang sangat panjang sekali") <= 112f)
    }
}
