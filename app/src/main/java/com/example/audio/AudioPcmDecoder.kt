package com.example.audio

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

/**
 * Shared PCM decoding, resampling, and WAV writing utilities used by
 * [AudioEngine], [VoiceCleanup], and [com.example.export.VideoExporter].
 */
object AudioPcmDecoder {
    const val VOICE_SAMPLE_RATE = 16_000

    /** Pure-JVM RIFF/WAVE decoder supporting metadata chunks, mono/multi-channel downmix, 16/24/32-bit PCM and 32-bit float. */
    fun decodeWavBytesMono(bytes: ByteArray, fallbackSampleRate: Int = 44_100): Pair<ShortArray, Int> {
        if (bytes.size <= 44) return ShortArray(0) to fallbackSampleRate
        if (String(bytes, 0, 4, Charsets.US_ASCII) != "RIFF" ||
            String(bytes, 8, 4, Charsets.US_ASCII) != "WAVE"
        ) {
            return ShortArray(0) to fallbackSampleRate
        }
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 12
        var audioFormat = 1
        var channels = 1
        var sampleRate = fallbackSampleRate.coerceAtLeast(8000)
        var bitsPerSample = 16
        var hasFmt = false
        var dataStart = -1
        var dataSize = 0

        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = bb.getInt(pos + 4)
            if (chunkSize < 0) break
            val payloadStart = pos + 8
            if (payloadStart > bytes.size) break
            val safeSize = min(chunkSize, bytes.size - payloadStart)
            when (id) {
                "fmt " -> if (safeSize >= 16) {
                    audioFormat = bb.getShort(payloadStart).toInt() and 0xFFFF
                    channels = bb.getShort(payloadStart + 2).toInt().coerceAtLeast(1)
                    sampleRate = bb.getInt(payloadStart + 4).coerceAtLeast(8000)
                    bitsPerSample = bb.getShort(payloadStart + 14).toInt()
                    hasFmt = true
                }
                "data" -> {
                    dataStart = payloadStart
                    dataSize = safeSize
                }
            }
            val next = payloadStart.toLong() + chunkSize.toLong() + (chunkSize and 1).toLong()
            if (next <= pos || next > bytes.size.toLong()) break
            pos = next.toInt()
        }

        if (!hasFmt || dataStart < 0 || dataSize <= 0) return ShortArray(0) to sampleRate

        val bytesPerSample = when {
            audioFormat == 3 && bitsPerSample == 32 -> 4
            audioFormat == 1 && (bitsPerSample == 16 || bitsPerSample == 24 || bitsPerSample == 32) -> bitsPerSample / 8
            else -> return ShortArray(0) to sampleRate
        }
        val frameSize = bytesPerSample * channels
        if (frameSize <= 0) return ShortArray(0) to sampleRate
        val frameCount = (dataSize / frameSize).coerceAtLeast(0)
        val mono = ShortArray(frameCount)
        for (i in 0 until frameCount) {
            var sum = 0f
            val base = dataStart + i * frameSize
            for (c in 0 until channels) {
                val off = base + c * bytesPerSample
                val sample = when {
                    audioFormat == 3 && bitsPerSample == 32 -> bb.getFloat(off) * 32767f
                    bitsPerSample == 16 -> bb.getShort(off).toFloat()
                    bitsPerSample == 24 -> {
                        val b0 = bytes[off].toInt() and 0xFF
                        val b1 = bytes[off + 1].toInt() and 0xFF
                        val b2 = bytes[off + 2].toInt()
                        ((b2 shl 16) or (b1 shl 8) or b0) / 256f
                    }
                    else -> bb.getInt(off) / 65536f
                }
                sum += sample
            }
            mono[i] = (sum / channels).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return mono to sampleRate
    }

    fun decodeWavMono(file: File, fallbackSampleRate: Int = 44_100): Pair<ShortArray, Int> {
        if (!file.exists()) return ShortArray(0) to fallbackSampleRate
        return decodeWavBytesMono(file.readBytes(), fallbackSampleRate)
    }

    fun decodeWithCodecMono(file: File, fallbackSampleRate: Int = 44_100): Pair<ShortArray, Int> {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
        } catch (_: Exception) {
            extractor.release()
            return ShortArray(0) to fallbackSampleRate
        }
        var audioTrack = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                audioTrack = i
                format = f
                break
            }
        }
        if (audioTrack < 0 || format == null) {
            extractor.release()
            return ShortArray(0) to fallbackSampleRate
        }
        extractor.selectTrack(audioTrack)
        val mime = format.getString(MediaFormat.KEY_MIME) ?: run {
            extractor.release()
            return ShortArray(0) to fallbackSampleRate
        }
        var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
        } else {
            fallbackSampleRate
        }
        var channels = (if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        } else {
            1
        }).coerceAtLeast(1)
        var isFloat = format.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
            format.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT

        val decoder = try {
            MediaCodec.createDecoderByType(mime).also {
                it.configure(format, null, null, 0)
                it.start()
            }
        } catch (_: Exception) {
            extractor.release()
            return ShortArray(0) to sampleRate
        }

        val collected = ArrayList<Short>(sampleRate * 4)
        val info = MediaCodec.BufferInfo()
        var sawInputEos = false
        var sawOutputEos = false
        var idle = 0
        var maxSamples = sampleRate * 180

        try {
            while (!sawOutputEos && idle < 300 && collected.size < maxSamples) {
                if (!sawInputEos) {
                    val inIdx = decoder.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = decoder.getInputBuffer(inIdx)
                        val sampleSize = if (buf != null) extractor.readSampleData(buf, 0) else -1
                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEos = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = decoder.dequeueOutputBuffer(info, 10_000)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val out = decoder.outputFormat
                    if (out.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = out.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
                        maxSamples = sampleRate * 180
                    }
                    if (out.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channels = out.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                    }
                    isFloat = out.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                        out.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                    idle = 0
                } else if (outIdx >= 0) {
                    idle = 0
                    val outBuf = decoder.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val ordered = outBuf.order(ByteOrder.LITTLE_ENDIAN)
                        if (isFloat) {
                            val floatBuf = ordered.asFloatBuffer()
                            val frames = floatBuf.remaining() / channels
                            var f = 0
                            while (f < frames && collected.size < maxSamples) {
                                var sum = 0f
                                for (c in 0 until channels) {
                                    sum += floatBuf.get(f * channels + c) * 32767f
                                }
                                collected.add(
                                    (sum / channels).toInt()
                                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                        .toShort(),
                                )
                                f++
                            }
                        } else {
                            val shortBuf = ordered.asShortBuffer()
                            val frames = shortBuf.remaining() / channels
                            var f = 0
                            while (f < frames && collected.size < maxSamples) {
                                var sum = 0
                                for (c in 0 until channels) {
                                    sum += shortBuf.get(f * channels + c).toInt()
                                }
                                collected.add(
                                    (sum / channels)
                                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                        .toShort(),
                                )
                                f++
                            }
                        }
                    }
                    decoder.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEos = true
                    }
                } else {
                    idle++
                }
            }
        } finally {
            runCatching { decoder.stop() }
            runCatching { decoder.release() }
            runCatching { extractor.release() }
        }
        return collected.toShortArray() to sampleRate
    }

    fun resampleMono(input: ShortArray, srcRate: Int, dstRate: Int): ShortArray {
        if (input.isEmpty() || srcRate <= 0 || dstRate <= 0 || srcRate == dstRate) return input
        val outLen = ((input.size.toLong() * dstRate.toLong()) / srcRate.toLong()).toInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        for (i in 0 until outLen) {
            val pos = i * ratio
            val idx0 = pos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceAtMost(input.lastIndex)
            val frac = (pos - idx0).toFloat()
            val v = input[idx0] + (input[idx1] - input[idx0]) * frac
            out[i] = v.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    /** Encodes 16-bit mono PCM samples into a standard 44-byte RIFF/WAVE payload. */
    fun encodeWav16MonoBytes(pcm: ShortArray, sampleRate: Int): ByteArray {
        val dataBytes = pcm.size * 2
        val totalBytes = 44 + dataBytes
        val out = ByteBuffer.allocate(totalBytes).order(ByteOrder.LITTLE_ENDIAN)
        out.put('R'.code.toByte())
        out.put('I'.code.toByte())
        out.put('F'.code.toByte())
        out.put('F'.code.toByte())
        out.putInt(36 + dataBytes)
        out.put('W'.code.toByte())
        out.put('A'.code.toByte())
        out.put('V'.code.toByte())
        out.put('E'.code.toByte())
        out.put('f'.code.toByte())
        out.put('m'.code.toByte())
        out.put('t'.code.toByte())
        out.put(' '.code.toByte())
        out.putInt(16) // PCM fmt chunk size
        out.putShort(1) // PCM format
        out.putShort(1) // mono
        out.putInt(sampleRate)
        out.putInt(sampleRate * 2) // byte rate
        out.putShort(2) // block align
        out.putShort(16) // bits per sample
        out.put('d'.code.toByte())
        out.put('a'.code.toByte())
        out.put('t'.code.toByte())
        out.put('a'.code.toByte())
        out.putInt(dataBytes)
        out.asShortBuffer().put(pcm)
        return out.array()
    }

    fun writeWav16Mono(file: File, pcm: ShortArray, sampleRate: Int) {
        file.parentFile?.mkdirs()
        file.writeBytes(encodeWav16MonoBytes(pcm, sampleRate))
    }

    /**
     * Converts any imported audio file (MP3, M4A, OGG, non-standard WAV) to a cached 16 kHz mono WAV
     * named `dub_imp_<hash>.wav` inside [outDir] so [VoiceCleanup] effects and AI denoise can run on it.
     */
    fun decodeToWav16kMono(src: File, outDir: File): File? {
        if (!src.exists()) return null
        outDir.mkdirs()
        val key = "${src.absolutePath}:${src.length()}:${src.lastModified()}".hashCode().toUInt().toString(16)
        val cached = File(outDir, "dub_imp_$key.wav")
        if (cached.exists() && cached.length() > 44L) return cached
        val (pcm, rate) = if (src.extension.equals("wav", ignoreCase = true)) {
            decodeWavMono(src, VOICE_SAMPLE_RATE)
        } else {
            decodeWithCodecMono(src, VOICE_SAMPLE_RATE)
        }
        if (pcm.isEmpty()) return null
        val pcm16k = if (rate != VOICE_SAMPLE_RATE) resampleMono(pcm, rate, VOICE_SAMPLE_RATE) else pcm
        writeWav16Mono(cached, pcm16k, VOICE_SAMPLE_RATE)
        return cached
    }
}
