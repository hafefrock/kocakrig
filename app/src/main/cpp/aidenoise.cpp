// Hapus bising dengan RNNoise. RNNoise bekerja di 48 kHz, rekaman kita 16 kHz.
#include <jni.h>
#include <algorithm>
#include <cstdint>
#include <vector>

extern "C" {
#include "rnnoise.h"
}

inline void denoise16k(int16_t *pcm, int n) {
    const int frame = 480, factor = 3, delay = 480;
    const int total = ((n * factor + delay) / frame + 1) * frame;
    std::vector<float> in(total, 0.0f), out(total, 0.0f);
    for (int i = 0; i < n * factor; ++i) {
        const int a = i / factor, b = std::min(n - 1, a + 1);
        const float t = (i % factor) / static_cast<float>(factor);
        in[i] = pcm[a] * (1 - t) + pcm[b] * t;
    }
    DenoiseState *state = rnnoise_create(nullptr);
    for (int s = 0; s < total; s += frame) rnnoise_process_frame(state, &out[s], &in[s]);
    rnnoise_destroy(state);
    // Keluaran terlambat satu frame, lalu dirata-rata tiap 3 sampel
    for (int i = 0; i < n; ++i) {
        const int s = delay + i * factor;
        const float v = (out[s] + out[s + 1] + out[s + 2]) / 3.0f;
        pcm[i] = static_cast<int16_t>(std::clamp(v, -32768.0f, 32767.0f));
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_audio_VoiceCleanup_denoise(JNIEnv *env, jobject, jshortArray pcm) {
    const jsize n = env->GetArrayLength(pcm);
    if (n <= 0) return;
    jshort *data = env->GetShortArrayElements(pcm, nullptr);
    denoise16k(data, n);
    env->ReleaseShortArrayElements(pcm, data, 0);
}
