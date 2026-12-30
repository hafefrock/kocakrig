"""Patch sekali jalan: peredam bising AI (RNNoise, Tahap 1). Menghapus dirinya sendiri."""
from pathlib import Path

J = "app/src/main/java/com/example/"


def sub(path, old, new):
    p = Path(path)
    s = p.read_text()
    assert s.count(old) == 1, f"{path}: jangkar tidak unik/tidak ada: {old!r}"
    p.write_text(s.replace(old, new))


Path("app/src/main/cpp/aidenoise.cpp").write_text('''// Hapus bising dengan RNNoise. RNNoise bekerja di 48 kHz, rekaman kita 16 kHz.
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
''')

with open("app/src/main/cpp/CMakeLists.txt", "a") as f:
    f.write('''
# Peredam bising AI (RNNoise, BSD). v0.1.1 sudah membawa bobot modelnya.
FetchContent_Declare(rnnoise
    GIT_REPOSITORY https://github.com/xiph/rnnoise.git
    GIT_TAG v0.1.1)
FetchContent_MakeAvailable(rnnoise)
set(RN ${rnnoise_SOURCE_DIR}/src)
target_sources(meshwarp PRIVATE aidenoise.cpp
    ${RN}/denoise.c ${RN}/rnn.c ${RN}/rnn_data.c ${RN}/rnn_reader.c
    ${RN}/pitch.c ${RN}/kiss_fft.c ${RN}/celt_lpc.c)
target_include_directories(meshwarp PRIVATE ${rnnoise_SOURCE_DIR}/include)
''')

kt = J + "audio/VoiceCleanup.kt"
sub(kt, "    private external fun effect(",
    """    /** Membuat salinan [source] tanpa bising; [source] tidak diubah. */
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

    private external fun effect(""")

sub(J + "ui/StudioViewModel.kt", "    fun applyVoiceEffect(mode: Int) {",
    """    fun cleanVoiceAi() {
        val scene = _uiState.value.activeScene
        val source = com.example.audio.VoiceCleanup.sourceOf(scene.audioPath) ?: return
        stopPlayback()
        _uiState.update { it.copy(statusToast = "Membersihkan suara...") }
        viewModelScope.launch {
            val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { com.example.audio.VoiceCleanup.aiClean(source) }.getOrNull()
            }
            if (file == null || _uiState.value.activeScene.audioPath != scene.audioPath) {
                _uiState.update { it.copy(statusToast = "Suara tidak dibersihkan.") }
                return@launch
            }
            val env = audioEngine.analyzeAudioFile(file.absolutePath)
            audioEnvelopes[scene.id] = env
            updateActiveScene { if (it.id == scene.id) it.copy(audioPath = file.absolutePath) else it }
            _uiState.update {
                it.copy(
                    waveformBars = env.waveformBars,
                    waveformMap = it.waveformMap + (scene.id to env.waveformBars),
                    statusToast = "Suara dibersihkan",
                )
            }
        }
    }

    fun applyVoiceEffect(mode: Int) {""")

sub(J + "ui/components/DialogTab.kt", "            // 3. Who speaks (controls lipSyncEnabled",
    """            val recording = scene.audioPath?.substringAfterLast('/').orEmpty()
            if (recording.startsWith("dub_") && !recording.contains("_ai")) {
                androidx.compose.material3.TextButton(onClick = { viewModel.cleanVoiceAi() }) {
                    Text("Bersihkan bising (AI)", color = SketchYellow)
                }
            }

            // 3. Who speaks (controls lipSyncEnabled""")

sub("ROADMAP.md", "mengubah suara karakter langsung di HP.\n",
    "mengubah suara karakter langsung di HP.\n  - [x] Tahap 1: tombol **Bersihkan bising (AI)** untuk rekaman dubbing (RNNoise, pengganti DeepFilterNet yang lebih ringan). Voice changer AI belum ada.\n")
with open("PENGUJIAN.md", "a") as f:
    f.write("- [ ] Peredam bising AI: rekam di dekat kipas, tekan **Bersihkan bising (AI)**; desis hilang, suara tidak terputus, Undo mengembalikan rekaman, efek Tupai masih bisa dipakai setelahnya.\n")

Path(__file__).unlink()
