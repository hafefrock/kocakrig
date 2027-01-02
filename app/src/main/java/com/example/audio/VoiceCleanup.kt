package com.example.audio

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Membersihkan dan memberi efek pada WAV 16-bit mono (src/main/cpp/voicedsp.cpp). */
internal object VoiceCleanup {
    init {
        System.loadLibrary("meshwarp")
    }

    /** Menimpa [file]; rekaman asli disimpan di sampingnya berakhiran .asli */
    fun clean(file: File, sampleRate: Int) {
        val (pcm, decodedRate) = AudioPcmDecoder.decodeWavMono(file, sampleRate)
        if (pcm.isEmpty()) return
        file.copyTo(File(file.path + ".asli"), overwrite = true)
        process(pcm, decodedRate)
        AudioPcmDecoder.writeWav16Mono(file, pcm, decodedRate)
    }

    private val suffix = Regex("_fx[0-9]+$")

    /** Rekaman asli (tanpa efek) dari [path], atau null jika bukan file WAV hasil rekam/konversi aplikasi. */
    fun sourceOf(path: String?): File? {
        val file = File(path ?: return null)
        if (!file.name.startsWith("dub_") || !file.extension.equals("wav", ignoreCase = true)) return null
        val source = File(file.parentFile, file.nameWithoutExtension.replace(suffix, "") + ".wav")
        return source.takeIf { it.exists() }
    }

    /** Membuat salinan [source] berefek [mode]; 0 mengembalikan [source]. */
    fun applyEffect(source: File, mode: Int): File {
        if (mode == 0) return source
        val (rawPcm, rawRate) = AudioPcmDecoder.decodeWavMono(source, AudioPcmDecoder.VOICE_SAMPLE_RATE)
        val pcm = if (rawRate != AudioPcmDecoder.VOICE_SAMPLE_RATE) {
            AudioPcmDecoder.resampleMono(rawPcm, rawRate, AudioPcmDecoder.VOICE_SAMPLE_RATE)
        } else {
            rawPcm
        }
        effect(pcm, AudioPcmDecoder.VOICE_SAMPLE_RATE, mode)
        return File(source.parentFile, source.nameWithoutExtension + "_fx$mode.wav").also {
            AudioPcmDecoder.writeWav16Mono(it, pcm, AudioPcmDecoder.VOICE_SAMPLE_RATE)
        }
    }

    /** Membuat salinan [source] tanpa bising; [source] tidak diubah. */
    fun aiClean(source: File): File {
        val (rawPcm, rawRate) = AudioPcmDecoder.decodeWavMono(source, AudioPcmDecoder.VOICE_SAMPLE_RATE)
        val pcm = if (rawRate != AudioPcmDecoder.VOICE_SAMPLE_RATE) {
            AudioPcmDecoder.resampleMono(rawPcm, rawRate, AudioPcmDecoder.VOICE_SAMPLE_RATE)
        } else {
            rawPcm
        }
        denoise(pcm)
        return File(source.parentFile, source.nameWithoutExtension + "_ai.wav").also {
            AudioPcmDecoder.writeWav16Mono(it, pcm, AudioPcmDecoder.VOICE_SAMPLE_RATE)
        }
    }

    private external fun denoise(pcm: ShortArray)

    private external fun effect(pcm: ShortArray, sampleRate: Int, mode: Int)

    private external fun process(pcm: ShortArray, sampleRate: Int)
}
