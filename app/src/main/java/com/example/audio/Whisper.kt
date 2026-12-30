package com.example.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Suara menjadi teks di HP (offline), model whisper "base" multibahasa. */
object Whisper {
    private const val RATE = 16000
    private const val MAX_SECONDS = 120

    private external fun transcribe(modelPath: String, pcm: FloatArray): ByteArray?

    /** Teks dari [audio], atau null jika gagal / tidak ada ucapan. */
    fun textOf(context: Context, audio: File): String? = try {
        System.loadLibrary("whisperjni")
        val bytes = transcribe(model(context).absolutePath, decode(audio))
        bytes?.toString(Charsets.UTF_8)
            // Buang penanda seperti [Musik] atau (tertawa)
            ?.replace(Regex("""\[[^\]]*]|\([^)]*\)"""), " ")
            ?.replace(Regex("""\s+"""), " ")
            ?.trim()
            ?.ifEmpty { null }
    } catch (e: Throwable) {
        null
    }

    /** whisper.cpp butuh berkas biasa, jadi model disalin sekali dari APK. */
    private fun model(context: Context): File {
        val file = File(context.filesDir, "ggml-base.bin")
        File(context.filesDir, "ggml-tiny.bin").delete()
        if (!file.exists()) {
            val temp = File(context.filesDir, "ggml-base.tmp")
            context.assets.open("ggml-base.bin").use { input ->
                temp.outputStream().use { input.copyTo(it) }
            }
            check(temp.renameTo(file))
        }
        return file
    }

    /** Berkas audio apa pun menjadi PCM mono 16 kHz. */
    private fun decode(audio: File): FloatArray {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(audio.absolutePath)
            val track = (0 until extractor.trackCount).first {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("audio/")
            }
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var isFloat = false
            val pcm = ByteArrayOutputStream()
            val mime = format.getString(MediaFormat.KEY_MIME)!!

            if (mime == MediaFormat.MIMETYPE_AUDIO_RAW) {
                val buffer = ByteBuffer.allocate(1 shl 16)
                while (pcm.size() < rate * channels * 2 * MAX_SECONDS) {
                    val size = extractor.readSampleData(buffer, 0)
                    if (size < 0) break
                    pcm.write(buffer.array(), 0, size)
                    extractor.advance()
                }
            } else {
                val dec = MediaCodec.createDecoderByType(mime)
                codec = dec
                dec.configure(format, null, null, 0)
                dec.start()
                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var idle = 0
                while (idle < 200 && pcm.size() < rate * channels * 2 * MAX_SECONDS) {
                    if (!inputDone) {
                        val i = dec.dequeueInputBuffer(10_000)
                        if (i >= 0) {
                            val size = extractor.readSampleData(dec.getInputBuffer(i)!!, 0)
                            if (size < 0) {
                                dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                dec.queueInputBuffer(i, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    val o = dec.dequeueOutputBuffer(info, 10_000)
                    if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val out = dec.outputFormat
                        rate = out.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = out.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        isFloat = out.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                            out.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                    }
                    if (o >= 0) {
                        idle = 0
                        val chunk = ByteArray(info.size)
                        dec.getOutputBuffer(o)!!.apply { position(info.offset) }.get(chunk)
                        pcm.write(chunk)
                        dec.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    } else {
                        idle++
                    }
                }
            }

            val data = ByteBuffer.wrap(pcm.toByteArray()).order(ByteOrder.nativeOrder())
            val width = if (isFloat) 4 else 2
            val frames = data.limit() / (width * channels)
            val mono = FloatArray(frames) {
                var sum = 0f
                for (c in 0 until channels) {
                    sum += if (isFloat) data.getFloat() else data.getShort() / 32768f
                }
                sum / channels
            }
            return resample(mono, rate)
        } finally {
            codec?.release()
            extractor.release()
        }
    }

    /** Rata-rata tiap jendela, cukup untuk ucapan. */
    private fun resample(input: FloatArray, rate: Int): FloatArray {
        if (rate == RATE) return input
        val step = rate.toDouble() / RATE
        return FloatArray((input.size / step).toInt()) { i ->
            val from = (i * step).toInt()
            val to = ((i + 1) * step).toInt().coerceIn(from + 1, input.size)
            var sum = 0f
            for (j in from until to) sum += input[j]
            sum / (to - from)
        }
    }
}
