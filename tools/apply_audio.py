import os

J = "app/src/main/java/com/example/"
C = "app/src/main/cpp/"

def baca(p):
    return open(p, encoding="utf-8").read()

def tulis(p, s):
    open(p, "w", encoding="utf-8").write(s)

def ganti(p, lama, baru):
    s = baca(p)
    assert s.count(lama) == 1, f"anchor tidak unik/hilang: {p}: {lama!r}"
    tulis(p, s.replace(lama, baru))

# ---------- Rekaman latency rendah (Oboe) ----------
tulis(C + "recorder.cpp", r'''// Input mikrofon latency rendah dengan Oboe (AAudio / OpenSL ES), 16-bit mono.
#include <jni.h>
#include <oboe/Oboe.h>

#include <chrono>
#include <memory>
#include <thread>
#include <vector>

namespace {
std::shared_ptr<oboe::AudioStream> stream;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_audio_OboeInput_open(JNIEnv *, jobject, jint rate) {
    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Input)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setFormat(oboe::AudioFormat::I16)
        ->setChannelCount(1)
        ->setSampleRate(rate)
        ->setFormatConversionAllowed(true)
        ->setChannelConversionAllowed(true)
        ->setSampleRateConversionQuality(oboe::SampleRateConversionQuality::Medium);
    if (builder.openStream(stream) != oboe::Result::OK) return JNI_FALSE;
    if (stream->requestStart() != oboe::Result::OK) {
        stream->close();
        stream.reset();
        return JNI_FALSE;
    }
    return JNI_TRUE;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_example_audio_OboeInput_read(JNIEnv *env, jobject, jshortArray out) {
    if (!stream) return -1;
    const jsize size = env->GetArrayLength(out);
    std::vector<int16_t> buffer(size);
    const auto result = stream->read(buffer.data(), size, 100 * oboe::kNanosPerMillisecond);
    if (!result) {
        // Mis. headset dicabut: jangan memutar CPU tanpa henti
        std::this_thread::sleep_for(std::chrono::milliseconds(10));
        return -1;
    }
    env->SetShortArrayRegion(out, 0, result.value(), reinterpret_cast<const jshort *>(buffer.data()));
    return result.value();
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_audio_OboeInput_close(JNIEnv *, jobject) {
    if (!stream) return;
    stream->requestStop();
    stream->close();
    stream.reset();
}
''')

tulis(J + "audio/OboeInput.kt", '''package com.example.audio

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
''')

E = J + "audio/AudioEngine.kt"
s = baca(E)
i = s.index("            val rec = AudioRecord(\n")
j = s.index("            recordThread = Thread {", i)
tulis(E, s[:i] +
      "            // Oboe lebih dulu; AudioRecord sebagai cadangan\n"
      "            val oboe = runCatching { OboeInput.open(sampleRate) }.getOrDefault(false)\n"
      "            val rec = if (oboe) null else AudioRecord(\n"
      "                MediaRecorder.AudioSource.MIC,\n"
      "                sampleRate,\n"
      "                AudioFormat.CHANNEL_IN_MONO,\n"
      "                AudioFormat.ENCODING_PCM_16BIT,\n"
      "                minBuf * 2,\n"
      "            )\n"
      "            if (rec != null && rec.state != AudioRecord.STATE_INITIALIZED) {\n"
      "                rec.release()\n"
      "                return@runCatching false\n"
      "            }\n"
      "            audioRecord = rec\n"
      "            isRecordingFlag = true\n"
      "            rec?.startRecording()\n\n" + s[j:])
ganti(E, "                    val read = rec.read(buffer, 0, buffer.size)\n",
      "                    val read = rec?.read(buffer, 0, buffer.size) ?: OboeInput.read(buffer)\n")
ganti(E, "                pcmOut.flush()\n", "                if (oboe) OboeInput.close()\n                pcmOut.flush()\n")

# ---------- EQ 3 jalur sebagai preset ----------
D = C + "voicedsp.cpp"
ganti(D, "// mode: 1 tupai, 2 raksasa, 3 radio\n", r'''// EQ: biquad shelf / peak (rumus Audio EQ Cookbook). type: 0 low shelf, 1 peak, 2 high shelf
void equalize(std::vector<float> &x, int rate, int type, float freq, float db) {
    const float a = std::pow(10.0f, db / 40.0f);
    const float w = 2.0f * 3.14159265f * freq / rate;
    const float c = std::cos(w), alpha = std::sin(w) / 1.41421356f;
    const float k = 2.0f * std::sqrt(a) * alpha;
    float b0, b1, b2, a0, a1, a2;
    if (type == 1) {
        b0 = 1 + alpha * a; b1 = -2 * c; b2 = 1 - alpha * a;
        a0 = 1 + alpha / a; a1 = -2 * c; a2 = 1 - alpha / a;
    } else {
        const float s = type == 0 ? 1.0f : -1.0f;
        b0 = a * ((a + 1) - s * (a - 1) * c + k);
        b1 = s * 2 * a * ((a - 1) - s * (a + 1) * c);
        b2 = a * ((a + 1) - s * (a - 1) * c - k);
        a0 = (a + 1) + s * (a - 1) * c + k;
        a1 = -s * 2 * ((a - 1) + s * (a + 1) * c);
        a2 = (a + 1) + s * (a - 1) * c - k;
    }
    float x1 = 0, x2 = 0, y1 = 0, y2 = 0;
    for (float &v : x) {
        const float y = (b0 * v + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2) / a0;
        x2 = x1; x1 = v; y2 = y1; y1 = y;
        v = y;
    }
}

// mode: 1 tupai, 2 raksasa, 3 radio, 4 jernih, 5 hangat
''')
ganti(D, "    for (int i = 0; i < n; ++i) pcm[i] = static_cast<int16_t>(std::clamp(x[i], -1.0f, 1.0f) * 32767.0f);\n}",
      "    if (mode == 4) {\n"
      "        equalize(x, rate, 0, 200.0f, -4.0f);\n"
      "        equalize(x, rate, 1, 3000.0f, 5.0f);\n"
      "        equalize(x, rate, 2, 5000.0f, 3.0f);\n"
      "    }\n"
      "    if (mode == 5) {\n"
      "        equalize(x, rate, 0, 250.0f, 6.0f);\n"
      "        equalize(x, rate, 2, 4000.0f, -4.0f);\n"
      "    }\n"
      "    if (mode >= 4) {\n"
      "        float peak = 0;\n"
      "        for (float v : x) peak = std::max(peak, std::fabs(v));\n"
      "        if (peak > 0.95f) for (float &v : x) v *= 0.95f / peak;\n"
      "    }\n"
      "    for (int i = 0; i < n; ++i) pcm[i] = static_cast<int16_t>(std::clamp(x[i], -1.0f, 1.0f) * 32767.0f);\n}")

U = J + "ui/components/AudioTab.kt"
s = baca(U)
i = s.index("            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {\n                listOf(\"Normal\"")
j = s.index("        StudioChip(\n            label = if (proj.bgmAutoDuck)", i)
tulis(U, s[:i] +
      '            listOf("Normal", "Tupai", "Raksasa", "Radio", "Jernih", "Hangat").withIndex().chunked(3).forEach { baris ->\n'
      '                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {\n'
      '                    baris.forEach { (mode, nama) ->\n'
      '                        val path = scene.audioPath.orEmpty()\n'
      '                        StudioChip(\n'
      '                            label = nama,\n'
      '                            selected = if (mode == 0) !path.contains("_fx") else path.endsWith("_fx$mode.wav"),\n'
      '                            onClick = { viewModel.applyVoiceEffect(mode) },\n'
      '                            accent = HandleSky,\n'
      '                            onAccent = StudioBg,\n'
      '                            modifier = Modifier.weight(1f),\n'
      '                            tag = "voice_fx_$mode",\n'
      '                        )\n'
      '                    }\n'
      '                }\n'
      '            }\n'
      '        }\n\n' + s[j:])

M = C + "CMakeLists.txt"
ganti(M, "add_library(meshwarp SHARED meshwarp.cpp cape.cpp voicedsp.cpp drop.cpp warp.cpp)\ntarget_link_libraries(meshwarp PRIVATE box2d)\n",
      "FetchContent_Declare(oboe\n"
      "    GIT_REPOSITORY https://github.com/google/oboe.git\n"
      "    GIT_TAG 1.9.3)\n"
      "FetchContent_MakeAvailable(oboe)\n\n"
      "add_library(meshwarp SHARED meshwarp.cpp cape.cpp voicedsp.cpp drop.cpp warp.cpp recorder.cpp)\n"
      "target_link_libraries(meshwarp PRIVATE box2d oboe)\n")

P = "ROADMAP.md"
ganti(P, "  - [ ] Berikutnya: latency rendah (Oboe) dan EQ.\n",
      "  - [x] Tahap 3: rekaman latency rendah (**Oboe**) dan **EQ** preset *Jernih / Hangat*.\n")
ganti(P, "- [ ] **Audio DSP Native", "- [x] **Audio DSP Native")
tulis("PENGUJIAN.md", baca("PENGUJIAN.md") +
      "- [ ] Audio tahap 3: rekam dubbing (Oboe) dengan mikrofon HP dan headset; coba EQ Jernih & Hangat.\n")

os.remove(__file__)
