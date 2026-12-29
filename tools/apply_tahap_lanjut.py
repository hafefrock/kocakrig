import os

J = "app/src/main/java/com/example/"
C = "app/src/main/cpp/"

def baca(p):
    return open(p, encoding="utf-8").read()

def tulis(p, s):
    os.makedirs(os.path.dirname(p) or ".", exist_ok=True)
    open(p, "w", encoding="utf-8").write(s)

def ganti(p, lama, baru):
    s = baca(p)
    assert s.count(lama) == 1, f"anchor tidak unik/hilang: {p}: {lama!r}"
    tulis(p, s.replace(lama, baru))

# ---------- Mesh Warp tahap 2: kekuatan per tokoh + tengok ikut pandang ----------
W = C + "meshwarp.cpp"
ganti(W, "void fill(float time, float phase, int cols,", "void fill(float time, float phase, float strength, float gaze, int cols,")
ganti(W, "    const float turn = std::sin(time * 0.7f + phase);",
      "    const float turn = 0.5f * std::sin(time * 0.7f + phase)\n"
      "                       + std::clamp(gaze / 8.0f, -1.0f, 1.0f);")
ganti(W, "out[i++] = x + sway * 9.0f * t * t + (x - 300.0f) * 0.035f * breath * chest\n                       + turn * 16.0f * head;",
      "out[i++] = x + strength * (sway * 9.0f * t * t + (x - 300.0f) * 0.035f * breath * chest\n                                   + turn * 16.0f * head);")
ganti(W, "out[i++] = y - 4.0f * breath * lift;", "out[i++] = y - strength * 4.0f * breath * lift;")
ganti(W, "jfloat time, jfloat phase,\n", "jfloat time, jfloat phase, jfloat strength, jfloat gaze,\n")
ganti(W, "fill(time, phase, cols,", "fill(time, phase, strength, gaze, cols,")

K = J + "rig/MeshWarp.kt"
ganti(K, "        timeSec: Float,\n        content:", "        timeSec: Float,\n        strength: Float,\n        gaze: Float,\n        content:")
ganti(K, "vertices(timeSec, (key.hashCode() and 0xFF) * 0.1f)", "vertices(timeSec, (key.hashCode() and 0xFF) * 0.1f, strength, gaze)")
ganti(K, "private fun vertices(time: Float, phase: Float): FloatArray {", "private fun vertices(time: Float, phase: Float, strength: Float, gaze: Float): FloatArray {")
ganti(K, "fillVertices(time, phase, COLS,", "fillVertices(time, phase, strength, gaze, COLS,")
ganti(K, "time: Float, phase: Float, cols: Int,", "time: Float, phase: Float, strength: Float, gaze: Float, cols: Int,")

R = J + "rig/CharacterCanvasRenderer.kt"
ganti(R, "MeshWarp.draw(canvas, char.id, drawScale, timeSec, paintCharacter)",
      "MeshWarp.draw(canvas, char.id, drawScale, timeSec, char.meshStrength, eval.pupilX, paintCharacter)")

ganti(J + "model/StudioModels.kt", "    val outlineWidth: Float = 6.5f,\n",
      "    val outlineWidth: Float = 6.5f,\n    val meshStrength: Float = 1f,\n")
V = J + "ui/StudioViewModel.kt"
a = "    fun setOutlineWidth(width: Float) ="
ganti(V, a, "    fun setMeshStrength(value: Float) = updateSelectedChar { it.copy(meshStrength = value.coerceIn(0f, 2f)) }\n" + a)
T = J + "ui/components/CharacterTab.kt"
a = '            CompactSliderRow(\n                label = "Kasar",'
ganti(T, a,
      '            CompactSliderRow(\n'
      '                label = "Lentur",\n'
      '                value = ch.meshStrength,\n'
      '                range = 0f..2f,\n'
      '                valueLabel = "${(ch.meshStrength * 100).toInt()}%",\n'
      '                onValueChange = viewModel::setMeshStrength,\n'
      '            )\n' + a)

# ---------- Physics tahap 1: jubah Box2D ----------
tulis(C + "cape.cpp", r'''// Rantai jubah disimulasikan dengan Box2D. Selalu dihitung ulang dari riwayat
// posisi bahu, sehingga pratinjau, scrub, dan ekspor hasilnya sama.
#include <box2d/box2d.h>
#include <jni.h>

#include <cmath>
#include <vector>

namespace {

constexpr int kLinks = 5;
constexpr float kLink = 0.55f;   // meter (1 m = 100 px rig)
constexpr float kStep = 1.0f / 30.0f;

// anchors: pasangan x,y bahu (px rig) per langkah, lama -> baru.
void simulate(const float *anchors, int steps, float time, float *out) {
    b2World world(b2Vec2(0.0f, 9.8f));  // y ke bawah, seperti canvas
    b2BodyDef rootDef;
    rootDef.type = b2_kinematicBody;
    rootDef.position.Set(anchors[0] / 100.0f, anchors[1] / 100.0f);
    b2Body *root = world.CreateBody(&rootDef);

    b2Body *links[kLinks];
    b2Body *prev = root;
    for (int i = 0; i < kLinks; ++i) {
        b2BodyDef def;
        def.type = b2_dynamicBody;
        def.position.Set(rootDef.position.x, rootDef.position.y + kLink * (i + 1));
        def.linearDamping = 1.6f;
        links[i] = world.CreateBody(&def);
        b2CircleShape shape;
        shape.m_radius = 0.1f;
        b2FixtureDef fixture;
        fixture.shape = &shape;
        fixture.density = 1.0f;
        fixture.filter.maskBits = 0;  // tanpa tumbukan
        links[i]->CreateFixture(&fixture);
        b2DistanceJointDef joint;
        joint.bodyA = prev;
        joint.bodyB = links[i];
        joint.length = joint.minLength = joint.maxLength = kLink;
        world.CreateJoint(&joint);
        prev = links[i];
    }

    for (int s = 0; s < steps; ++s) {
        const b2Vec2 target(anchors[s * 2] / 100.0f, anchors[s * 2 + 1] / 100.0f);
        root->SetLinearVelocity((1.0f / kStep) * (target - root->GetPosition()));
        const float t = time - (steps - 1 - s) * kStep;
        for (int i = 0; i < kLinks; ++i) {
            const float wind = (2.2f * std::sin(t * 2.1f - i * 0.8f) + std::sin(t * 5.3f - i)) * (i + 1) / kLinks;
            links[i]->ApplyForceToCenter(b2Vec2(wind * links[i]->GetMass() * 2.0f, 0.0f), true);
        }
        world.Step(kStep, 6, 3);
    }

    out[0] = root->GetPosition().x * 100.0f;
    out[1] = root->GetPosition().y * 100.0f;
    for (int i = 0; i < kLinks; ++i) {
        out[(i + 1) * 2] = links[i]->GetPosition().x * 100.0f;
        out[(i + 1) * 2 + 1] = links[i]->GetPosition().y * 100.0f;
    }
}

}  // namespace

extern "C" JNIEXPORT void JNICALL
Java_com_example_rig_CapePhysics_simulate(JNIEnv *env, jobject, jfloatArray anchors, jfloat time,
                                          jfloatArray out) {
    const jsize n = env->GetArrayLength(anchors);
    if (n < 2 || env->GetArrayLength(out) < (kLinks + 1) * 2) return;
    std::vector<float> in(n);
    env->GetFloatArrayRegion(anchors, 0, n, in.data());
    float result[(kLinks + 1) * 2];
    simulate(in.data(), n / 2, time, result);
    env->SetFloatArrayRegion(out, 0, (kLinks + 1) * 2, result);
}
''')

tulis(J + "rig/CapePhysics.kt", '''package com.example.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.example.model.CharacterState

/** Jubah di belakang tokoh, ayunannya dihitung Box2D (src/main/cpp/cape.cpp). */
internal object CapePhysics {
    private const val STEPS = 45
    private const val STEP = 1f / 30f
    private const val POINTS = 6

    init {
        System.loadLibrary("meshwarp")
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(196, 43, 56)
    }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }

    /** Menggambar dalam koordinat rig; [speed] sama dengan pengali waktu animasi tokoh. */
    fun draw(canvas: Canvas, char: CharacterState, timeSec: Float, speed: Float) {
        val anchors = FloatArray(STEPS * 2)
        for (i in 0 until STEPS) {
            val t = timeSec - (STEPS - 1 - i) * STEP
            val pose = RigAnimator.evaluate(character = char, timeSec = t * speed).pose
            val x = 300f + pose.bodyX + pose.lean * 0.45f
            anchors[i * 2] = if (char.view.isFlipped) 600f - x else x
            anchors[i * 2 + 1] = 232f + pose.bodyY + pose.squash * 0.5f
        }
        val p = FloatArray(POINTS * 2)
        simulate(anchors, timeSec, p)

        val path = Path()
        path.moveTo(p[0] - half(0), p[1])
        for (i in 1 until POINTS) path.lineTo(p[i * 2] - half(i), p[i * 2 + 1])
        for (i in POINTS - 1 downTo 0) path.lineTo(p[i * 2] + half(i), p[i * 2 + 1])
        path.close()
        canvas.drawPath(path, fill)
        if (char.outlineEnabled) {
            stroke.color = char.lineColorHex.toInt()
            stroke.strokeWidth = char.outlineWidth
            canvas.drawPath(path, stroke)
        }
    }

    private fun half(i: Int) = 74f + i * 17f

    private external fun simulate(anchors: FloatArray, time: Float, out: FloatArray)
}
''')

ganti(R, "            val paintCharacter: (Canvas) -> Unit = { target ->\n",
      "            val paintCharacter: (Canvas) -> Unit = { target ->\n"
      "                if (scene.activeVfx.contains(ComicVfx.CAPE)) {\n"
      "                    CapePhysics.draw(target, char, timeSec, scene.animSpeed * char.animSpeed)\n"
      "                }\n")
a = '    MESH_WARP("Lentur Mesh", false, VfxCategory.FILTER),\n'
ganti(J + "model/StudioModels.kt", a, a + '    CAPE("Jubah Fisika", false, VfxCategory.FILTER),\n')

# ---------- Audio DSP tahap 1: bersihkan rekaman dubbing ----------
tulis(C + "voicedsp.cpp", r'''// Pembersih rekaman suara: high-pass 80 Hz, noise gate, kompresor, normalisasi.
#include <jni.h>

#include <algorithm>
#include <cmath>
#include <vector>

namespace {

void process(int16_t *pcm, int n, int rate) {
    if (n <= 0 || rate <= 0) return;
    std::vector<float> x(n);
    // High-pass biquad (Butterworth) untuk membuang dengung
    const float w = 2.0f * 3.14159265f * 80.0f / rate;
    const float cw = std::cos(w), alpha = std::sin(w) / 1.41421356f;
    const float a0 = 1 + alpha, b0 = (1 + cw) / 2 / a0, b1 = -(1 + cw) / a0;
    const float a1 = -2 * cw / a0, a2 = (1 - alpha) / a0;
    float x1 = 0, x2 = 0, y1 = 0, y2 = 0;
    for (int i = 0; i < n; ++i) {
        const float in = pcm[i] / 32768.0f;
        const float y = b0 * in + b1 * x1 + b0 * x2 - a1 * y1 - a2 * y2;
        x2 = x1; x1 = in; y2 = y1; y1 = y;
        x[i] = y;
    }

    // Lantai derau = persentil ke-10 dari RMS per 20 ms
    const int frame = std::max(1, rate / 50);
    std::vector<float> rms;
    for (int s = 0; s < n; s += frame) {
        const int end = std::min(n, s + frame);
        float sum = 0;
        for (int i = s; i < end; ++i) sum += x[i] * x[i];
        rms.push_back(std::sqrt(sum / (end - s)));
    }
    std::vector<float> sorted = rms;
    std::sort(sorted.begin(), sorted.end());
    // Dibatasi agar rekaman tanpa jeda tidak ikut teredam
    const float threshold = std::min(sorted[sorted.size() / 10] * 2.5f, sorted.back() * 0.2f);

    const float attack = std::exp(-1.0f / (0.005f * rate));
    const float release = std::exp(-1.0f / (0.080f * rate));
    float gate = 1.0f, env = 0.0f, peak = 0.0f;
    for (int i = 0; i < n; ++i) {
        const float target = rms[i / frame] < threshold ? 0.15f : 1.0f;
        const float g = target > gate ? attack : release;
        gate = g * gate + (1 - g) * target;
        const float v = x[i] * gate;
        const float level = std::fabs(v);
        const float c = level > env ? attack : release;
        env = c * env + (1 - c) * level;
        // Kompresor 3:1 di atas -18 dB
        const float comp = env > 0.125f ? std::pow(env / 0.125f, 1.0f / 3.0f - 1.0f) : 1.0f;
        x[i] = v * comp;
        peak = std::max(peak, std::fabs(x[i]));
    }

    const float gain = peak > 0.001f ? std::min(4.0f, 0.707f / peak) : 1.0f;
    for (int i = 0; i < n; ++i) {
        pcm[i] = static_cast<int16_t>(std::clamp(x[i] * gain, -1.0f, 1.0f) * 32767.0f);
    }
}

}  // namespace

extern "C" JNIEXPORT void JNICALL
Java_com_example_audio_VoiceCleanup_process(JNIEnv *env, jobject, jshortArray pcm, jint rate) {
    const jsize n = env->GetArrayLength(pcm);
    std::vector<int16_t> buffer(n);
    env->GetShortArrayRegion(pcm, 0, n, reinterpret_cast<jshort *>(buffer.data()));
    process(buffer.data(), n, rate);
    env->SetShortArrayRegion(pcm, 0, n, reinterpret_cast<const jshort *>(buffer.data()));
}
''')

tulis(J + "audio/VoiceCleanup.kt", '''package com.example.audio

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
''')

E = J + "audio/AudioEngine.kt"
ganti(E, "        audioRecord = null\n        recordThread = null\n        return recordingFile?.takeIf { it.exists() && it.length() > 44 }",
      "        audioRecord = null\n"
      "        val finished = recordThread?.isAlive != true\n"
      "        recordThread = null\n"
      "        val result = recordingFile?.takeIf { it.exists() && it.length() > 44 }\n"
      "        if (finished && result != null) runCatching { VoiceCleanup.clean(result, 16000) }\n"
      "        return result")

# ---------- CMake: Box2D + sumber baru ----------
M = C + "CMakeLists.txt"
ganti(M, "project(meshwarp CXX)", "project(meshwarp C CXX)")
ganti(M, "add_library(meshwarp SHARED meshwarp.cpp)\n",
      "set(CMAKE_POSITION_INDEPENDENT_CODE ON)\n"
      "include(FetchContent)\n"
      "set(BOX2D_BUILD_UNIT_TESTS OFF CACHE BOOL \"\" FORCE)\n"
      "set(BOX2D_BUILD_TESTBED OFF CACHE BOOL \"\" FORCE)\n"
      "FetchContent_Declare(box2d\n"
      "    GIT_REPOSITORY https://github.com/erincatto/box2d.git\n"
      "    GIT_TAG v2.4.2)\n"
      "FetchContent_MakeAvailable(box2d)\n\n"
      "add_library(meshwarp SHARED meshwarp.cpp cape.cpp voicedsp.cpp)\n"
      "target_link_libraries(meshwarp PRIVATE box2d)\n")

# ---------- ROADMAP + daftar pengujian ----------
P = "ROADMAP.md"
ganti(P, "  - [ ] Berikutnya: pengaturan kekuatan per tokoh & tengok mengikuti arah pandang.\n",
      "  - [x] Tahap 2: slider **Lentur** per tokoh (tab Tokoh, Detail) & tengok mengikuti arah pandang.\n")
def sesudah(awalan, tambahan):
    baris = next(l for l in baca(P).splitlines(True) if l.startswith(awalan))
    ganti(P, baris, baris + tambahan)
sesudah("- [ ] **Physics Engine",
        "  - [x] Tahap 1: **Jubah Fisika** (Box2D, filter di tab FX).\n"
        "  - [ ] Berikutnya: rambut, topi, tali, dan benda jatuh.\n")
sesudah("- [ ] **Audio DSP Native",
        "  - [x] Tahap 1: rekaman dubbing otomatis dibersihkan (high-pass, noise gate, kompresor, normalisasi).\n"
        "  - [ ] Berikutnya: latency rendah (Oboe), EQ, pitch/formant shift.\n")

tulis("PENGUJIAN.md", """# Daftar Pengujian per Tahap

Pasang APK dari GitHub Actions (Build APK, artefak KocakRig-debug-apk).
Centang jika lolos; jika gagal, catat tipe HP, versi Android, dan langkahnya.

## Renderer GPU
- [ ] Tahap 1 Glow: nyalakan **Glow GPU**, pendar terlihat di pratinjau dan MP4.
- [ ] Tahap 2 Bayangan: nyalakan **Bayangan**, bayangan lembut ada di bawah kaki dan ikut tokoh.
- [ ] Tahap 3 Motion blur: nyalakan **Blur Gerak**, ekspor MP4, gerak cepat tampak kabur (pratinjau tidak).
- [ ] Tahap 4 Cahaya 2D: nyalakan **Cahaya 2D**, kiri atas hangat, sisi jauh gelap, sama di MP4.
- [ ] Tahap 5 Partikel: nyalakan **Hujan, Asap, Api, Debu GPU** satu per satu lalu bersamaan; lancar dan ikut MP4.

## Mesh Warp
- [ ] Tahap 1: nyalakan **Lentur Mesh**; tokoh bernapas dan bergoyang, kaki diam, tidak terpotong (coba Klasik, Alien, badan diubah).
- [ ] Tahap 1: saat tokoh diedit, titik sendi tetap pas.
- [ ] Tahap 2: tab Tokoh > Detail, geser **Lentur** 0% (diam) sampai 200% (kuat); hanya tokoh terpilih yang berubah.
- [ ] Tahap 2: ubah arah pandang mata; kepala ikut menengok ke arah yang sama.
- [ ] Tahap 2: tutup lalu buka proyek; nilai Lentur tersimpan. Proyek lama tetap terbuka.

## Fisika
- [ ] Tahap 1: nyalakan **Jubah Fisika** (tab FX); jubah merah ada di belakang tokoh dan berkibar saat diputar.
- [ ] Tahap 1: pilih animasi yang banyak bergerak; jubah mengikuti dengan jeda, tidak lepas dari bahu.
- [ ] Tahap 1: coba semua arah hadap, 3 tokoh sekaligus, dan ukuran besar/kecil; tetap lancar.
- [ ] Tahap 1: ekspor MP4; gerak jubah sama dengan pratinjau.

## Audio DSP
- [ ] Tahap 1: rekam dubbing di ruangan berkipas; desis saat jeda jauh berkurang, suara tidak pecah.
- [ ] Tahap 1: rekam dengan suara pelan; hasilnya lebih keras. Lip-sync tetap bergerak.
- [ ] Tahap 1: rekam tanpa jeda bicara; awal dan akhir kata tidak terpotong.

## Umum
- [ ] Buka, simpan, backup (.kocak), dan ekspor MP4/GIF tetap normal.
- [ ] Tidak ada force close saat menyalakan semua efek sekaligus.
""")

os.remove(__file__)
