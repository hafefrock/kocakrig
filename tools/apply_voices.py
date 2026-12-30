"""Patch sekali jalan: 20 efek suara tambahan. Menghapus dirinya sendiri."""
from pathlib import Path

J = "app/src/main/java/com/example/"


def sub(path, old, new):
    p = Path(path)
    s = p.read_text()
    assert s.count(old) == 1, f"{path}: jangkar tidak cocok: {old!r}"
    p.write_text(s.replace(old, new))


cpp = "app/src/main/cpp/voicedsp.cpp"
sub(cpp, "// mode: 1 tupai,", """using Buf = std::vector<float>;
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

// mode: 1 tupai,""")
sub(cpp, "    if (mode >= 4) {\n        float peak = 0;",
    "    if (mode >= 6) extraVoice(x, rate, mode);\n    if (mode >= 4) {\n        float peak = 0;")

sub(J + "audio/VoiceCleanup.kt", 'Regex("_fx[0-9]$")', 'Regex("_fx[0-9]+$")')

tab = J + "ui/components/AudioTab.kt"
sub(tab, 'listOf("Normal", "Tupai", "Raksasa", "Radio", "Jernih", "Hangat").withIndex().chunked(3).forEach { baris ->',
    '''listOf(
                "Normal", "Tupai", "Raksasa", "Radio", "Jernih", "Hangat",
                "Anak Kecil", "Kakek", "Robot", "Monster", "Alien", "Hantu", "Gema", "Telepon",
                "Bawah Air", "Megafon", "Bayi", "Ibu-ibu", "Bapak-bapak", "Raja Iblis", "Cempreng",
                "Pilek", "Gemetar", "Walkie-Talkie", "TV Jadul", "Speaker Masjid",
            ).withIndex().chunked(9).forEach { baris ->''')
p = Path(tab)
s = p.read_text()
a = s.index("chunked(9).forEach { baris ->")
b = s.index('tag = "voice_fx_$mode",', a)
block = s[a:b]
block = block.replace("modifier = Modifier.fillMaxWidth()) {",
                      "modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {", 1)
block = block.replace("                            modifier = Modifier.weight(1f),\n", "")
assert "horizontalScroll" in block and "weight(1f)" not in block
s = s[:a] + block + s[b:]
for imp in ("androidx.compose.foundation.horizontalScroll", "androidx.compose.foundation.rememberScrollState"):
    if f"import {imp}\n" not in s:
        s = s.replace("import ", f"import {imp}\nimport ", 1)
p.write_text(s)

sub("ROADMAP.md", "- [ ] **Voice Cleanup & Voice Changer AI", "- [x] **Voice Cleanup & Voice Changer AI")
sub("ROADMAP.md", " Voice changer AI belum ada.\n",
    "\n  - [x] Tahap 2: 20 efek suara tambahan (tanpa AI, pengganti RVC yang terlalu berat untuk HP).\n")
with open("PENGUJIAN.md", "a") as f:
    f.write("- [ ] Efek suara tambahan: tab Audio, Mixer; coba 20 efek satu per satu pada satu rekaman, lalu Normal; durasi tetap, MP4 sama.\n")

Path(__file__).unlink()
