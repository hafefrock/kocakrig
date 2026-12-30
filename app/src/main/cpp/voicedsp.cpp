// Pembersih rekaman suara: high-pass 80 Hz, noise gate, kompresor, normalisasi.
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

// Geser nada tanpa mengubah durasi (WSOLA lalu resampling), agar lip-sync tetap pas.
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

// EQ: biquad shelf / peak (rumus Audio EQ Cookbook). type: 0 low shelf, 1 peak, 2 high shelf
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

using Buf = std::vector<float>;
constexpr float TAU = 6.28318531f;

// Filter satu kutub, dua tahap
void lowpass(Buf &x, int rate, float hz) {
    const float k = 1 - std::exp(-TAU * hz / rate);
    float a = 0, b = 0;
    for (float &v : x) { a += k * (v - a); b += k * (a - b); v = b; }
}

void highpass(Buf &x, int rate, float hz) {
    Buf low = x;
    lowpass(low, rate, hz);
    for (size_t i = 0; i < x.size(); ++i) x[i] -= low[i];
}

void tremolo(Buf &x, int rate, float hz, float depth) {
    for (size_t i = 0; i < x.size(); ++i)
        x[i] *= 1 - depth * (0.5f + 0.5f * std::sin(TAU * hz * i / rate));
}

// Nada naik turun lewat jeda yang berubah-ubah
void vibrato(Buf &x, int rate, float hz, float ms) {
    const Buf in = x;
    const float depth = ms * rate / 1000.0f;
    for (size_t i = 0; i < x.size(); ++i) {
        const float s = std::max(0.0f, i - depth * (1 + std::sin(TAU * hz * i / rate)));
        const size_t k = static_cast<size_t>(s);
        const float f = s - k;
        x[i] = in[k] * (1 - f) + in[std::min(k + 1, in.size() - 1)] * f;
    }
}

void ring(Buf &x, int rate, float hz, float mix) {
    for (size_t i = 0; i < x.size(); ++i)
        x[i] *= 1 - mix + mix * std::sin(TAU * hz * i / rate);
}

void echo(Buf &x, int rate, float ms, float feedback) {
    const size_t d = static_cast<size_t>(ms * rate / 1000.0f);
    for (size_t i = d; i < x.size(); ++i) x[i] += x[i - d] * feedback;
}

void drive(Buf &x, float gain) {
    for (float &v : x) v = std::tanh(v * gain);
}

// Desis yang hanya muncul saat ada suara
void hiss(Buf &x, float level) {
    unsigned seed = 1;
    float env = 0;
    for (float &v : x) {
        env = std::max(std::fabs(v), env * 0.999f);
        seed = seed * 1103515245u + 12345u;
        v += ((seed >> 16 & 0x7fff) / 16384.0f - 1) * env * level;
    }
}

float peakOf(const Buf &x) {
    float p = 0;
    for (float v : x) p = std::max(p, std::fabs(v));
    return p;
}

void extraVoice(Buf &x, int rate, int mode) {
    const float before = peakOf(x);
    switch (mode) {
        case 6:  // anak kecil
            x = shiftPitch(x, 1.28f, rate); equalize(x, rate, 2, 3500.0f, 3.0f); break;
        case 7:  // kakek
            x = shiftPitch(x, 0.9f, rate); vibrato(x, rate, 5.5f, 1.2f);
            tremolo(x, rate, 6.0f, 0.35f); lowpass(x, rate, 3200); break;
        case 8:  // robot
            ring(x, rate, 55, 0.85f); echo(x, rate, 9, 0.6f); break;
        case 9:  // monster
            x = shiftPitch(x, 0.62f, rate); drive(x, 2.5f); tremolo(x, rate, 28, 0.45f); break;
        case 10:  // alien
            x = shiftPitch(x, 1.15f, rate); ring(x, rate, 180, 0.45f); vibrato(x, rate, 9, 1.5f); break;
        case 11:  // hantu
            vibrato(x, rate, 3, 3.5f); echo(x, rate, 170, 0.45f); echo(x, rate, 53, 0.4f);
            highpass(x, rate, 300); break;
        case 12:  // gema
            echo(x, rate, 260, 0.45f); break;
        case 13:  // telepon
            highpass(x, rate, 400); lowpass(x, rate, 3000); drive(x, 2.0f); break;
        case 14:  // bawah air
            vibrato(x, rate, 7, 2.5f); lowpass(x, rate, 600); tremolo(x, rate, 9, 0.4f); break;
        case 15:  // megafon
            highpass(x, rate, 600); lowpass(x, rate, 3500); drive(x, 7.0f); echo(x, rate, 60, 0.25f); break;
        case 16:  // bayi
            x = shiftPitch(x, 1.7f, rate); highpass(x, rate, 250); vibrato(x, rate, 6, 0.8f); break;
        case 17:  // ibu-ibu
            x = shiftPitch(x, 1.18f, rate); equalize(x, rate, 1, 2500.0f, 4.0f); break;
        case 18:  // bapak-bapak
            x = shiftPitch(x, 0.84f, rate); equalize(x, rate, 0, 250.0f, 4.0f); break;
        case 19:  // raja iblis
            x = shiftPitch(x, 0.55f, rate); echo(x, rate, 35, 0.55f); echo(x, rate, 210, 0.3f); drive(x, 1.8f); break;
        case 20:  // cempreng
            x = shiftPitch(x, 1.2f, rate); highpass(x, rate, 700); equalize(x, rate, 1, 2800.0f, 9.0f); break;
        case 21:  // pilek
            equalize(x, rate, 1, 300.0f, 8.0f); equalize(x, rate, 1, 1800.0f, -12.0f); lowpass(x, rate, 2800); break;
        case 22:  // gemetar
            vibrato(x, rate, 8, 1.6f); tremolo(x, rate, 8, 0.6f); break;
        case 23:  // walkie-talkie
            highpass(x, rate, 500); lowpass(x, rate, 2600); drive(x, 5.0f); hiss(x, 0.25f); break;
        case 24:  // TV jadul
            highpass(x, rate, 250); lowpass(x, rate, 4000); drive(x, 1.8f); hiss(x, 0.12f);
            tremolo(x, rate, 50, 0.15f); break;
        case 25:  // speaker masjid
            highpass(x, rate, 450); lowpass(x, rate, 3200); drive(x, 3.0f);
            echo(x, rate, 190, 0.4f); echo(x, rate, 330, 0.25f); break;
        default:
            return;
    }
    // Samakan kerasnya dengan rekaman asli
    const float after = peakOf(x);
    if (after > 0.001f) {
        const float gain = std::min(0.95f, before) / after;
        for (float &v : x) v *= gain;
    }
}

// mode: 1 tupai, 2 raksasa, 3 radio, 4 jernih, 5 hangat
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
    if (mode == 4) {
        equalize(x, rate, 0, 200.0f, -4.0f);
        equalize(x, rate, 1, 3000.0f, 5.0f);
        equalize(x, rate, 2, 5000.0f, 3.0f);
    }
    if (mode == 5) {
        equalize(x, rate, 0, 250.0f, 6.0f);
        equalize(x, rate, 2, 4000.0f, -4.0f);
    }
    if (mode >= 6) extraVoice(x, rate, mode);
    if (mode >= 4) {
        float peak = 0;
        for (float v : x) peak = std::max(peak, std::fabs(v));
        if (peak > 0.95f) for (float &v : x) v *= 0.95f / peak;
    }
    for (int i = 0; i < n; ++i) pcm[i] = static_cast<int16_t>(std::clamp(x[i], -1.0f, 1.0f) * 32767.0f);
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

extern "C" JNIEXPORT void JNICALL
Java_com_example_audio_VoiceCleanup_effect(JNIEnv *env, jobject, jshortArray pcm, jint rate, jint mode) {
    const jsize n = env->GetArrayLength(pcm);
    std::vector<int16_t> buffer(n);
    env->GetShortArrayRegion(pcm, 0, n, reinterpret_cast<jshort *>(buffer.data()));
    effect(buffer, rate, mode);
    env->SetShortArrayRegion(pcm, 0, n, reinterpret_cast<const jshort *>(buffer.data()));
}
