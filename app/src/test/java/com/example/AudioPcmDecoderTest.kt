package com.example

import com.example.audio.AudioPcmDecoder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class AudioPcmDecoderTest {

    @Test
    fun `encode and decode 16bit mono wav round trips samples and sample rate`() {
        val original = shortArrayOf(0, 1200, -1200, 16000, -16000, Short.MAX_VALUE, Short.MIN_VALUE)
        val wav = AudioPcmDecoder.encodeWav16MonoBytes(original, 16_000)
        val (decoded, rate) = AudioPcmDecoder.decodeWavBytesMono(wav)

        assertEquals(16_000, rate)
        assertArrayEquals(original, decoded)
    }

    @Test
    fun `decode skips arbitrary metadata chunk before data chunk`() {
        val samples = shortArrayOf(100, -250, 3000, -4000, 500)
        val dataBytes = samples.size * 2
        val junkPayload = ByteArray(19) { 0x42 } // odd size exercises chunk padding byte
        val junkChunkSize = 8 + junkPayload.size + 1 // +1 padding byte
        val totalSize = 12 + 24 + junkChunkSize + 8 + dataBytes
        val bb = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)

        bb.put("RIFF".toByteArray(Charsets.US_ASCII))
        bb.putInt(totalSize - 8)
        bb.put("WAVE".toByteArray(Charsets.US_ASCII))

        // fmt chunk (PCM 16-bit mono, 22050 Hz)
        bb.put("fmt ".toByteArray(Charsets.US_ASCII))
        bb.putInt(16)
        bb.putShort(1)
        bb.putShort(1)
        bb.putInt(22_050)
        bb.putInt(22_050 * 2)
        bb.putShort(2)
        bb.putShort(16)

        // JUNK metadata chunk placed before data chunk (header > 44 bytes)
        bb.put("JUNK".toByteArray(Charsets.US_ASCII))
        bb.putInt(junkPayload.size)
        bb.put(junkPayload)
        bb.put(0) // word-alignment pad byte

        // data chunk
        bb.put("data".toByteArray(Charsets.US_ASCII))
        bb.putInt(dataBytes)
        samples.forEach { bb.putShort(it) }

        val (decoded, rate) = AudioPcmDecoder.decodeWavBytesMono(bb.array())
        assertEquals(22_050, rate)
        assertArrayEquals(samples, decoded)
    }

    @Test
    fun `decode downmixes stereo 16bit pcm to mono`() {
        val frames = 3
        val dataBytes = frames * 4
        val bb = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)

        bb.put("RIFF".toByteArray(Charsets.US_ASCII))
        bb.putInt(36 + dataBytes)
        bb.put("WAVE".toByteArray(Charsets.US_ASCII))
        bb.put("fmt ".toByteArray(Charsets.US_ASCII))
        bb.putInt(16)
        bb.putShort(1) // PCM
        bb.putShort(2) // stereo
        bb.putInt(44_100)
        bb.putInt(44_100 * 4)
        bb.putShort(4)
        bb.putShort(16)
        bb.put("data".toByteArray(Charsets.US_ASCII))
        bb.putInt(dataBytes)
        bb.putShort(1000).putShort(3000)
        bb.putShort(-4000).putShort(4000)
        bb.putShort(-2000).putShort(-6000)

        val (decoded, rate) = AudioPcmDecoder.decodeWavBytesMono(bb.array())
        assertEquals(44_100, rate)
        assertArrayEquals(shortArrayOf(2000, 0, -4000), decoded)
    }

    @Test
    fun `decode supports 32bit ieee float wav`() {
        val floats = floatArrayOf(0f, 0.5f, -0.5f, 1.0f, -1.0f)
        val dataBytes = floats.size * 4
        val bb = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)

        bb.put("RIFF".toByteArray(Charsets.US_ASCII))
        bb.putInt(36 + dataBytes)
        bb.put("WAVE".toByteArray(Charsets.US_ASCII))
        bb.put("fmt ".toByteArray(Charsets.US_ASCII))
        bb.putInt(16)
        bb.putShort(3) // IEEE float
        bb.putShort(1) // mono
        bb.putInt(48_000)
        bb.putInt(48_000 * 4)
        bb.putShort(4)
        bb.putShort(32)
        bb.put("data".toByteArray(Charsets.US_ASCII))
        bb.putInt(dataBytes)
        floats.forEach { bb.putFloat(it) }

        val (decoded, rate) = AudioPcmDecoder.decodeWavBytesMono(bb.array())
        assertEquals(48_000, rate)
        assertEquals(floats.size, decoded.size)
        assertEquals(0, decoded[0].toInt())
        assertTrue("Expected ~16383, got ${decoded[1]}", abs(decoded[1] - 16383) <= 2)
        assertTrue("Expected ~-16383, got ${decoded[2]}", abs(decoded[2] + 16383) <= 2)
        assertEquals(32767, decoded[3].toInt())
        assertEquals(-32767, decoded[4].toInt())
    }

    @Test
    fun `decode rejects non riff bytes safely`() {
        val garbage = ByteArray(128) { it.toByte() }
        val (decoded, rate) = AudioPcmDecoder.decodeWavBytesMono(garbage, fallbackSampleRate = 16_000)
        assertEquals(0, decoded.size)
        assertEquals(16_000, rate)
    }

    @Test
    fun `resampleMono preserves identity and scales length proportionally`() {
        val input = ShortArray(480) { 1234 }
        val same = AudioPcmDecoder.resampleMono(input, 48_000, 48_000)
        assertArrayEquals(input, same)

        val down = AudioPcmDecoder.resampleMono(input, 48_000, 16_000)
        assertEquals(160, down.size)
        assertTrue(down.all { abs(it - 1234) <= 1 })
    }
}
