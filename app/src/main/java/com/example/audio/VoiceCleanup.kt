package com.example.audio

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Membersihkan WAV 16-bit mono hasil rekam (src/main/cpp/voicedsp.cpp). */
internal object VoiceCleanup {
    private const val HEADER = 44

    init {
        System.loadLibrary("meshwarp")
    }

    /** Menimpa [file]; rekaman asli disimpan di sampingnya berakhiran .asli */
    fun clean(file: File, sampleRate: Int) {
        val bytes = file.readBytes()
        if (bytes.size <= HEADER + 1) return
        file.copyTo(File(file.path + ".asli"), overwrite = true)
        val count = (bytes.size - HEADER) / 2
        val pcm = ShortArray(count)
        ByteBuffer.wrap(bytes, HEADER, count * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm)
        process(pcm, sampleRate)
        val out = ByteBuffer.allocate(count * 2).order(ByteOrder.LITTLE_ENDIAN)
        out.asShortBuffer().put(pcm)
        RandomAccessFile(file, "rw").use {
            it.seek(HEADER.toLong())
            it.write(out.array())
        }
    }

    private val suffix = Regex("_fx[0-9]+$")

    /** Rekaman asli (tanpa efek) dari [path], atau null jika bukan rekaman aplikasi. */
    fun sourceOf(path: String?): File? {
        val file = File(path ?: return null)
        if (!file.name.startsWith("dub_") || file.extension != "wav") return null
        val source = File(file.parentFile, file.nameWithoutExtension.replace(suffix, "") + ".wav")
        return source.takeIf { it.exists() }
    }

    /** Membuat salinan [source] berefek [mode]; 0 mengembalikan [source]. */
    fun applyEffect(source: File, mode: Int): File {
        if (mode == 0) return source
        val bytes = source.readBytes()
        val count = (bytes.size - HEADER) / 2
        val pcm = ShortArray(count)
        ByteBuffer.wrap(bytes, HEADER, count * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm)
        effect(pcm, 16000, mode)
        ByteBuffer.wrap(bytes, HEADER, count * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(pcm)
        return File(source.parentFile, source.nameWithoutExtension + "_fx$mode.wav").apply { writeBytes(bytes) }
    }

    /** Membuat salinan [source] tanpa bising; [source] tidak diubah. */
    fun aiClean(source: File): File {
        val bytes = source.readBytes()
        val count = (bytes.size - HEADER) / 2
        val pcm = ShortArray(count)
        ByteBuffer.wrap(bytes, HEADER, count * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm)
        denoise(pcm)
        ByteBuffer.wrap(bytes, HEADER, count * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(pcm)
        return File(source.parentFile, source.nameWithoutExtension + "_ai.wav").apply { writeBytes(bytes) }
    }

    private external fun denoise(pcm: ShortArray)

    private external fun effect(pcm: ShortArray, sampleRate: Int, mode: Int)

    private external fun process(pcm: ShortArray, sampleRate: Int)
}
