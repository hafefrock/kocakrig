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

    private external fun process(pcm: ShortArray, sampleRate: Int)
}
