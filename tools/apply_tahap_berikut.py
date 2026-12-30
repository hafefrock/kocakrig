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

M = J + "model/StudioModels.kt"
R = J + "rig/CharacterCanvasRenderer.kt"

# ---------- Fisika tahap 2: benda jatuh ----------
tulis(C + "drop.cpp", r'''// Balok dan bola jatuh (Box2D). Disimulasikan ulang dari awal siklus setiap
// frame agar pratinjau, scrub, dan ekspor identik.
#include <box2d/box2d.h>
#include <jni.h>

#include <algorithm>
#include <cmath>

namespace {
constexpr int kCount = 14;
constexpr float kStep = 1.0f / 60.0f;
constexpr float kCycle = 6.0f;
}  // namespace

// out: x, y (satuan lebar = 1000), sudut radian; per benda.
extern "C" JNIEXPORT void JNICALL
Java_com_example_rig_DropPhysics_simulate(JNIEnv *env, jobject, jfloat time, jfloat height,
                                          jfloatArray out) {
    if (env->GetArrayLength(out) < kCount * 3 || height <= 0.0f) return;
    const float floorY = height / 100.0f;
    b2World world(b2Vec2(0.0f, 14.0f));
    b2BodyDef staticDef;
    b2Body *ground = world.CreateBody(&staticDef);
    b2EdgeShape edge;
    edge.SetTwoSided(b2Vec2(0.0f, floorY), b2Vec2(10.0f, floorY));
    ground->CreateFixture(&edge, 0.0f);
    edge.SetTwoSided(b2Vec2(0.0f, -40.0f), b2Vec2(0.0f, floorY));
    ground->CreateFixture(&edge, 0.0f);
    edge.SetTwoSided(b2Vec2(10.0f, -40.0f), b2Vec2(10.0f, floorY));
    ground->CreateFixture(&edge, 0.0f);

    b2Body *bodies[kCount];
    for (int i = 0; i < kCount; ++i) {
        b2BodyDef def;
        def.type = b2_dynamicBody;
        def.position.Set(0.8f + std::fmod(i * 3.7f, 8.4f), -0.8f - i * 1.3f);
        def.angle = i * 0.7f;
        def.angularVelocity = (i % 3 - 1) * 2.0f;
        bodies[i] = world.CreateBody(&def);
        b2FixtureDef fixture;
        fixture.density = 1.0f;
        fixture.restitution = 0.35f;
        fixture.friction = 0.4f;
        b2CircleShape circle;
        b2PolygonShape box;
        if (i % 2 == 0) {
            circle.m_radius = 0.35f;
            fixture.shape = &circle;
        } else {
            box.SetAsBox(0.34f, 0.34f);
            fixture.shape = &box;
        }
        bodies[i]->CreateFixture(&fixture);
    }

    const float local = std::fmod(std::max(0.0f, time), kCycle);
    const int steps = static_cast<int>(local / kStep);
    for (int s = 0; s < steps; ++s) world.Step(kStep, 6, 2);

    float result[kCount * 3];
    for (int i = 0; i < kCount; ++i) {
        result[i * 3] = bodies[i]->GetPosition().x * 100.0f;
        result[i * 3 + 1] = bodies[i]->GetPosition().y * 100.0f;
        result[i * 3 + 2] = bodies[i]->GetAngle();
    }
    env->SetFloatArrayRegion(out, 0, kCount * 3, result);
}
''')

tulis(J + "rig/DropPhysics.kt", '''package com.example.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint

/** Balok dan bola jatuh memantul di depan panggung (src/main/cpp/drop.cpp). */
internal object DropPhysics {
    private const val COUNT = 14

    init {
        System.loadLibrary("meshwarp")
    }

    private val colors = intArrayOf(
        Color.rgb(239, 68, 68), Color.rgb(250, 204, 21), Color.rgb(56, 189, 248), Color.rgb(74, 222, 128),
    )
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = Color.rgb(26, 26, 26)
    }

    fun draw(canvas: Canvas, w: Float, h: Float, timeSec: Float) {
        if (w <= 0f || h <= 0f) return
        val data = FloatArray(COUNT * 3)
        simulate(timeSec, h / w * 1000f, data)
        canvas.save()
        canvas.scale(w / 1000f, w / 1000f)
        for (i in 0 until COUNT) {
            canvas.save()
            canvas.translate(data[i * 3], data[i * 3 + 1])
            canvas.rotate(Math.toDegrees(data[i * 3 + 2].toDouble()).toFloat())
            fill.color = colors[i % colors.size]
            if (i % 2 == 0) {
                canvas.drawCircle(0f, 0f, 35f, fill)
                canvas.drawCircle(0f, 0f, 35f, stroke)
                canvas.drawLine(0f, 0f, 35f, 0f, stroke)
            } else {
                canvas.drawRect(-34f, -34f, 34f, 34f, fill)
                canvas.drawRect(-34f, -34f, 34f, 34f, stroke)
            }
            canvas.restore()
        }
        canvas.restore()
    }

    private external fun simulate(time: Float, height: Float, out: FloatArray)
}
''')

a = '    CAPE("Jubah Fisika", false, VfxCategory.FILTER),\n'
ganti(M, a, a + '    PHYSICS_DROP("Benda Jatuh", false, VfxCategory.ACTION),\n')
F = J + "rig/ExtraScreenFxRenderer.kt"
a = "    GpuParticles.draw(canvas, w, h, activeVfx, timeSec)\n"
ganti(F, a, "    if (activeVfx.contains(ComicVfx.PHYSICS_DROP)) DropPhysics.draw(canvas, w, h, timeSec)\n" + a)

# ---------- Transisi Glitch & Warp ----------
ganti(M, '    IRIS("Iris"),\n}', '    IRIS("Iris"),\n    GLITCH("Glitch"),\n    WARP("Warp"),\n}')

tulis(C + "warp.cpp", r'''// Jaring pusaran untuk transisi Warp.
#include <jni.h>

#include <cmath>
#include <vector>

extern "C" JNIEXPORT void JNICALL
Java_com_example_rig_TransitionFx_swirl(JNIEnv *env, jobject, jfloat width, jfloat height,
                                        jfloat amount, jint cols, jint rows, jfloatArray out) {
    const jsize size = (cols + 1) * (rows + 1) * 2;
    if (cols <= 0 || rows <= 0 || env->GetArrayLength(out) < size) return;
    std::vector<float> v(size);
    const float cx = width * 0.5f, cy = height * 0.5f;
    const float radius = std::hypot(cx, cy);
    int i = 0;
    for (int row = 0; row <= rows; ++row) {
        for (int col = 0; col <= cols; ++col) {
            const float dx = width * col / cols - cx, dy = height * row / rows - cy;
            const float fall = 1.0f - std::hypot(dx, dy) / radius;
            const float a = amount * 3.2f * fall * fall;
            v[i++] = cx + dx * std::cos(a) - dy * std::sin(a);
            v[i++] = cy + dx * std::sin(a) + dy * std::cos(a);
        }
    }
    env->SetFloatArrayRegion(out, 0, size, v.data());
}
''')

tulis(J + "rig/TransitionFx.kt", '''package com.example.rig

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.sin

/** Transisi Glitch dan Warp; adegan dirender sekali ke bitmap lalu diolah. */
internal object TransitionFx {
    private const val COLS = 24
    private const val ROWS = 24
    private const val BANDS = 18

    init {
        System.loadLibrary("meshwarp")
    }

    // Bergiliran karena canvas hardware membaca bitmap belakangan
    private val frames = arrayOfNulls<Bitmap>(3)
    private var index = 0
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val tint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }

    private fun capture(w: Float, h: Float, draw: (Canvas) -> Unit): Bitmap {
        val bw = w.toInt().coerceAtLeast(1)
        val bh = h.toInt().coerceAtLeast(1)
        index = (index + 1) % frames.size
        val bitmap = frames[index]?.takeIf { it.width == bw && it.height == bh }
            ?: Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { frames[index] = it }
        bitmap.eraseColor(Color.BLACK)
        draw(Canvas(bitmap))
        return bitmap
    }

    /** [p] 0..1; paruh pertama adegan lama, paruh kedua adegan baru. */
    @Synchronized
    fun glitch(canvas: Canvas, w: Float, h: Float, p: Float, draw: (Canvas) -> Unit) {
        val frame = capture(w, h, draw)
        val power = 1f - kotlin.math.abs(p * 2f - 1f)
        val step = (p * 14f).toInt()
        canvas.drawBitmap(frame, null, RectF(0f, 0f, w, h), paint)
        for (i in 0 until BANDS) {
            val r = sin((i * 37 + step * 91) * 12.9898f)
            if (kotlin.math.abs(r) < 0.35f) continue
            val top = frame.height * i / BANDS
            val bottom = frame.height * (i + 1) / BANDS
            val dx = r * power * w * 0.18f
            val y0 = h * i / BANDS
            val y1 = h * (i + 1) / BANDS
            canvas.drawBitmap(frame, Rect(0, top, frame.width, bottom), RectF(dx, y0, w + dx, y1), paint)
            tint.color = if (r > 0) Color.argb((90 * power).toInt(), 255, 0, 80)
            else Color.argb((90 * power).toInt(), 0, 220, 255)
            canvas.drawRect(0f, y0, w, y1, tint)
        }
    }

    @Synchronized
    fun warp(canvas: Canvas, w: Float, h: Float, p: Float, draw: (Canvas) -> Unit) {
        val frame = capture(w, h, draw)
        val amount = 1f - kotlin.math.abs(p * 2f - 1f)
        val vertices = FloatArray((COLS + 1) * (ROWS + 1) * 2)
        swirl(w, h, amount, COLS, ROWS, vertices)
        canvas.drawColor(Color.BLACK)
        canvas.drawBitmapMesh(frame, COLS, ROWS, vertices, 0, null, 0, paint)
    }

    private external fun swirl(width: Float, height: Float, amount: Float, cols: Int, rows: Int, out: FloatArray)
}
''')

a = "            SceneTransition.NONE -> drawCurrent()\n"
def cabang(nama, fn):
    return (f"            SceneTransition.{nama} -> {{\n"
            "                val old = p < 0.5f\n"
            f"                TransitionFx.{fn}(canvas, stageW, stageH, p) {{ target ->\n"
            "                    renderScene(\n"
            "                        target, stageW, stageH, if (old) prevScene ?: scene else scene,\n"
            "                        if (old) prevTimeSec else timeSec, if (old) prevBgBitmap else bgBitmap,\n"
            "                        null, 0f, null, false, 1, isExport, titleTypeface, null,\n"
            "                        captionFonts, false, if (old) prevTimeSec else captionTimeSec,\n"
            "                        isPreviewingCaption = old, selectedPropId = null,\n"
            "                    )\n"
            "                }\n"
            "            }\n")
ganti(R, a, a + cabang("GLITCH", "glitch") + cabang("WARP", "warp"))

# ---------- Audio DSP tahap 2: efek suara (pitch) ----------
D = C + "voicedsp.cpp"
ganti(D, "}  // namespace\n", r'''// Geser nada tanpa mengubah durasi (WSOLA lalu resampling), agar lip-sync tetap pas.
std::vector<float> shiftPitch(const std::vector<float> &x, float ratio, int rate) {
    const int n = x.size();
    const int win = rate / 25, hop = win / 2, seek = rate / 100;
    const int len = static_cast<int>(n * ratio) + win;
    std::vector<float> stretched(len, 0.0f);
    int prev = 0;
    for (int out = 0; out + win < len; out += hop) {
        int pos = static_cast<int>(out / ratio);
        if (out > 0) {
            const int ideal = prev + hop;
            float best = -1e30f;
            int bestPos = pos;
            for (int d = -seek; d <= seek; d += 2) {
                const int c = pos + d;
                if (c < 0 || c + hop >= n || ideal + hop >= n) continue;
                float score = 0;
                for (int i = 0; i < hop; i += 4) score += x[c + i] * x[ideal + i];
                if (score > best) { best = score; bestPos = c; }
            }
            pos = bestPos;
        }
        for (int i = 0; i < win; ++i) {
            const float hann = 0.5f - 0.5f * std::cos(2.0f * 3.14159265f * i / win);
            if (pos + i < n) stretched[out + i] += x[pos + i] * hann;
        }
        prev = pos;
    }
    std::vector<float> result(n);
    for (int i = 0; i < n; ++i) {
        const float s = i * ratio;
        const int k = static_cast<int>(s);
        const float f = s - k;
        result[i] = k + 1 < len ? stretched[k] * (1 - f) + stretched[k + 1] * f : 0.0f;
    }
    return result;
}

// mode: 1 tupai, 2 raksasa, 3 radio
void effect(std::vector<int16_t> &pcm, int rate, int mode) {
    const int n = pcm.size();
    if (n == 0 || rate <= 0) return;
    std::vector<float> x(n);
    for (int i = 0; i < n; ++i) x[i] = pcm[i] / 32768.0f;
    if (mode == 1) x = shiftPitch(x, 1.45f, rate);
    if (mode == 2) x = shiftPitch(x, 0.72f, rate);
    if (mode == 3) {
        float low = 0, base = 0;
        const float kl = 1 - std::exp(-2.0f * 3.14159265f * 2800.0f / rate);
        const float kh = 1 - std::exp(-2.0f * 3.14159265f * 500.0f / rate);
        for (float &v : x) {
            low += kl * (v - low);
            base += kh * (low - base);
            v = std::tanh((low - base) * 4.0f) * 0.7f;
        }
    }
    for (int i = 0; i < n; ++i) pcm[i] = static_cast<int16_t>(std::clamp(x[i], -1.0f, 1.0f) * 32767.0f);
}

}  // namespace
''')
s = baca(D)
tulis(D, s + r'''
extern "C" JNIEXPORT void JNICALL
Java_com_example_audio_VoiceCleanup_effect(JNIEnv *env, jobject, jshortArray pcm, jint rate, jint mode) {
    const jsize n = env->GetArrayLength(pcm);
    std::vector<int16_t> buffer(n);
    env->GetShortArrayRegion(pcm, 0, n, reinterpret_cast<jshort *>(buffer.data()));
    effect(buffer, rate, mode);
    env->SetShortArrayRegion(pcm, 0, n, reinterpret_cast<const jshort *>(buffer.data()));
}
''')

K = J + "audio/VoiceCleanup.kt"
ganti(K, "    private external fun process(", '''    private val suffix = Regex("_fx[0-9]$")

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

    private external fun effect(pcm: ShortArray, sampleRate: Int, mode: Int)

    private external fun process(''')

V = J + "ui/StudioViewModel.kt"
a = "    // ---- Audio Tab: Saved Audio Library"
ganti(V, a, '''    fun applyVoiceEffect(mode: Int) {
        val scene = _uiState.value.activeScene
        val source = com.example.audio.VoiceCleanup.sourceOf(scene.audioPath) ?: return
        stopPlayback()
        viewModelScope.launch {
            val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { com.example.audio.VoiceCleanup.applyEffect(source, mode) }.getOrNull()
            } ?: return@launch
            val env = audioEngine.analyzeAudioFile(file.absolutePath)
            audioEnvelopes[scene.id] = env
            updateActiveScene { if (it.id == scene.id) it.copy(audioPath = file.absolutePath) else it }
            _uiState.update {
                it.copy(waveformBars = env.waveformBars, waveformMap = it.waveformMap + (scene.id to env.waveformBars))
            }
        }
    }

''' + a)

U = J + "ui/components/AudioTab.kt"
a = '''        StudioChip(
            label = if (proj.bgmAutoDuck)'''
ganti(U, a, '''        if (com.example.audio.VoiceCleanup.sourceOf(scene.audioPath) != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("Normal", "Tupai", "Raksasa", "Radio").forEachIndexed { mode, nama ->
                    val path = scene.audioPath.orEmpty()
                    StudioChip(
                        label = nama,
                        selected = if (mode == 0) !path.contains("_fx") else path.endsWith("_fx$mode.wav"),
                        onClick = { viewModel.applyVoiceEffect(mode) },
                        accent = HandleSky,
                        onAccent = StudioBg,
                        modifier = Modifier.weight(1f),
                        tag = "voice_fx_$mode",
                    )
                }
            }
        }

''' + a)

ganti(C + "CMakeLists.txt", "cape.cpp voicedsp.cpp)", "cape.cpp voicedsp.cpp drop.cpp warp.cpp)")

# ---------- ROADMAP + daftar pengujian ----------
P = "ROADMAP.md"
ganti(P, "rambut, topi, tali, dan benda jatuh.", "rambut, topi, dan tali.")
ganti(P, "  - [x] Tahap 1: **Jubah Fisika** (Box2D, filter di tab FX).\n",
      "  - [x] Tahap 1: **Jubah Fisika** (Box2D, filter di tab FX).\n"
      "  - [x] Tahap 2: **Benda Jatuh** memantul (Box2D, tab FX).\n")
ganti(P, "latency rendah (Oboe), EQ, pitch/formant shift.", "latency rendah (Oboe) dan EQ.")
ganti(P, "  - [ ] Berikutnya: latency rendah",
      "  - [x] Tahap 2: efek suara **Tupai, Raksasa, Radio** (tab Audio, Mixer) tanpa mengubah durasi.\n"
      "  - [ ] Berikutnya: latency rendah")
baris = next(l for l in baca(P).splitlines(True) if l.startswith("- [ ] **FFmpeg Penuh:**"))
baru = baris.replace("**60 FPS / 4K / HEVC**", "maksimal **1080p 60 FPS**, HEVC")
ganti(P, baris, baru + "  - [x] Transisi **Glitch** dan **Warp** (tanpa FFmpeg).\n")

s = baca("PENGUJIAN.md")
tulis("PENGUJIAN.md", s.replace("# Daftar Pengujian per Tahap\n",
      "# Daftar Pengujian per Tahap\n\nDijalankan setelah seluruh roadmap selesai. Ekspor diuji sampai maksimal 1080p 60 FPS.\n")
      + """
## Tambahan
- [ ] Fisika tahap 2: **Benda Jatuh** memantul di lantai, berulang tiap 6 detik, sama di MP4.
- [ ] Transisi: **Glitch** dan **Warp** antar adegan, di pratinjau, MP4, dan GIF.
- [ ] Audio tahap 2: Tupai, Raksasa, Radio, lalu Normal; durasi tetap dan lip-sync pas.
""")

os.remove(__file__)
