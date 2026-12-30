import pathlib

def sub(path, old, new, count=1):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == count, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

# Hanya ARM: library x86/x86_64 (native sendiri maupun dari AAR) tidak ikut APK
sub('app/build.gradle.kts', '    versionName = "1.0"\n', '    versionName = "1.0"\n\n    ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }\n')

h = 'app/src/main/cpp/pencil.h'
sub(h, 'uint8_t* out, int w, int h, int stride) {', 'uint8_t* out, int w, int h, int stride, bool marker = false) {')
sub(h, '    MyPaintFixedTiledSurface* fixed', '''    if (marker) {  // spidol: ujung bulat penuh, tepi tegas, tanpa sebaran
        set(MYPAINT_BRUSH_SETTING_RADIUS_LOGARITHMIC, logf(fmaxf(radius, 0.8f)));
        set(MYPAINT_BRUSH_SETTING_OPAQUE, 1.0f);
        set(MYPAINT_BRUSH_SETTING_HARDNESS, 0.85f);
        set(MYPAINT_BRUSH_SETTING_OFFSET_BY_RANDOM, 0.0f);
        set(MYPAINT_BRUSH_SETTING_RADIUS_BY_RANDOM, 0.0f);
    }

    MyPaintFixedTiledSurface* fixed''')
sub(h, '                    uint32_t seed', '''                    if (marker) continue;
                    uint32_t seed''')
sub(h, '    mypaint_surface_unref(surface);', '''    if (marker) wetInk(out, w, h, stride, (int)fmaxf(radius * 0.3f, 1.0f));
    mypaint_surface_unref(surface);''')
# salin piksel mentah untuk spidol sebelum melewati serat kertas
sub(h, '                    if (marker) continue;\n', '''                    if (marker) {
                        for (int c = 0; c < 4; c++) dst[c] = (uint8_t)((src[c] * 255u + (1u << 14)) >> 15);
                        continue;
                    }
''')
sub(h, '/** Lukis satu coretan', '''/** Tinta basah: isi tembus pandang (coretan bertumpuk jadi lebih pekat), pinggir sedikit lebih gelap. */
inline void wetInk(uint8_t* px, int w, int h, int stride, int rim) {
    std::vector<uint8_t> a((size_t)w * h);
    for (int y = 0; y < h; y++)
        for (int x = 0; x < w; x++) a[(size_t)y * w + x] = px[(size_t)y * stride + x * 4 + 3];
    auto outside = [&](int x, int y) { return x < 0 || y < 0 || x >= w || y >= h || a[(size_t)y * w + x] < 128; };
    for (int y = 0; y < h; y++) {
        for (int x = 0; x < w; x++) {
            const uint32_t alpha = a[(size_t)y * w + x];
            if (alpha == 0) continue;
            const bool edge = outside(x - rim, y) || outside(x + rim, y) || outside(x, y - rim) || outside(x, y + rim);
            const uint32_t k = edge ? 205u : 150u;  // dari 255
            uint8_t* p = px + (size_t)y * stride + x * 4;
            for (int c = 0; c < 4; c++) p[c] = (uint8_t)((p[c] * k + 127u) / 255u);
        }
    }
}

/** Lukis satu coretan''')
sub(h, '#include <string.h>\n', '#include <string.h>\n#include <vector>\n')

j = 'app/src/main/cpp/pencil_jni.cpp'
sub(j, 'jint color, jobject bitmap) {', 'jint color, jobject bitmap, jboolean marker) {')
sub(j, 'info.width, info.height, info.stride);', 'info.width, info.height, info.stride, marker == JNI_TRUE);')

J = 'app/src/main/java/com/example/'
k = J + 'rig/NativePencil.kt'
sub(k, 'color: Int, bitmap: Bitmap)', 'color: Int, bitmap: Bitmap, marker: Boolean)')
sub(k, '"${stroke.id}:', '"${stroke.brush}:${stroke.id}:')
sub(k, 'stroke.colorHex.toInt(), bitmap)', 'stroke.colorHex.toInt(), bitmap, stroke.brush == "marker")')
sub(J + 'rig/DrawingRenderer.kt', 'stroke.brush == "pencil" &&', 'stroke.brush != "line" &&')
sub(J + 'ui/components/DrawTab.kt', '"Pensil" to "pencil")', '"Pensil" to "pencil", "Spidol" to "marker")')

sub('ROADMAP.md', 'Pensil libmypaint sudah ada. Sisa: spidol,', 'Pensil dan spidol basah libmypaint sudah ada. Sisa:')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Spidol: pilih 'Spidol', tumpuk dua garis; bagian bertumpuk lebih pekat. Cek juga APK di HP 32-bit.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
