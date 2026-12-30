package com.example.audio

/** Mikrofon lewat Oboe (src/main/cpp/recorder.cpp). Dipakai dari satu thread perekam. */
internal object OboeInput {
    init {
        System.loadLibrary("meshwarp")
    }

    external fun open(sampleRate: Int): Boolean

    /** Jumlah sampel yang terbaca, atau -1 bila gagal. */
    external fun read(buffer: ShortArray): Int

    external fun close()
}
