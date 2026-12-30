// Auto-Subtitle: suara (PCM 16 kHz mono) menjadi teks dengan whisper.cpp.
#include <jni.h>
#include <string>
#include <thread>
#include <algorithm>
#include "whisper.h"

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_example_audio_Whisper_transcribe(JNIEnv *env, jobject, jstring modelPath, jfloatArray pcm) {
    const char *path = env->GetStringUTFChars(modelPath, nullptr);
    whisper_context_params cparams = whisper_context_default_params();
    cparams.use_gpu = false;
    whisper_context *ctx = whisper_init_from_file_with_params(path, cparams);
    env->ReleaseStringUTFChars(modelPath, path);
    if (ctx == nullptr) return nullptr;

    whisper_full_params params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.language = "id";
    params.translate = false;
    params.no_timestamps = false;
    params.token_timestamps = true;
    params.max_len = 28;  // potongan pendek, dipisah di batas kata
    params.split_on_word = true;
    params.print_progress = false;
    params.print_realtime = false;
    params.print_timestamps = false;
    params.n_threads = std::max(1, std::min(4, (int) std::thread::hardware_concurrency()));

    const jsize count = env->GetArrayLength(pcm);
    jfloat *samples = env->GetFloatArrayElements(pcm, nullptr);
    const int status = whisper_full(ctx, params, samples, count);
    env->ReleaseFloatArrayElements(pcm, samples, JNI_ABORT);

    std::string text;
    if (status == 0) {
        for (int i = 0; i < whisper_full_n_segments(ctx); i++) {
            // Tiap baris: awal, akhir (satuan 10 ms), teks
            text += std::to_string(whisper_full_get_segment_t0(ctx, i)) + "\t";
            text += std::to_string(whisper_full_get_segment_t1(ctx, i)) + "\t";
            text += whisper_full_get_segment_text(ctx, i);
            text += "\n";
        }
    }
    whisper_free(ctx);
    if (status != 0) return nullptr;

    // Byte UTF-8 mentah: NewStringUTF bisa crash pada karakter tertentu
    jbyteArray out = env->NewByteArray((jsize) text.size());
    env->SetByteArrayRegion(out, 0, (jsize) text.size(), reinterpret_cast<const jbyte *>(text.data()));
    return out;
}
