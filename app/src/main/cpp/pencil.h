#pragma once
#include <math.h>
#include <stdint.h>
#include <string.h>
#include <vector>
extern "C" {
#include "mypaint.h"
#include "mypaint-brush.h"
#include "mypaint-fixed-tiled-surface.h"
}

/** Tinta basah: isi tembus pandang (coretan bertumpuk jadi lebih pekat), pinggir sedikit lebih gelap. */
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

/** Lukis satu coretan pensil libmypaint ke buffer RGBA (premultiplied). xy = x0,y0,x1,y1,... dalam piksel. */
inline void renderPencil(const float* xy, int n, float radius, uint32_t argb,
                         uint8_t* out, int w, int h, int stride, int mode = 0) {
    const bool marker = mode == 1, wet = mode >= 2;  // wet: membaca warna yang sudah ada di buffer
    MyPaintBrush* brush = mypaint_brush_new();  // benih acak tetap: hasil sama di preview dan ekspor
    mypaint_brush_from_defaults(brush);

    const float r = ((argb >> 16) & 255) / 255.0f, g = ((argb >> 8) & 255) / 255.0f, b = (argb & 255) / 255.0f;
    const float mx = fmaxf(r, fmaxf(g, b)), d = mx - fminf(r, fminf(g, b));
    float hue = 0.0f;
    if (d > 0) {
        hue = mx == r ? (g - b) / d : mx == g ? (b - r) / d + 2 : (r - g) / d + 4;
        hue /= 6.0f;
        if (hue < 0) hue += 1.0f;
    }
    auto set = [brush](MyPaintBrushSetting s, float v) { mypaint_brush_set_base_value(brush, s, v); };
    set(MYPAINT_BRUSH_SETTING_COLOR_H, hue);
    set(MYPAINT_BRUSH_SETTING_COLOR_S, mx > 0 ? d / mx : 0);
    set(MYPAINT_BRUSH_SETTING_COLOR_V, mx);
    // Butiran pensil: dab agak keras, sedikit disebar, lalu diberi serat kertas
    set(MYPAINT_BRUSH_SETTING_RADIUS_LOGARITHMIC, logf(fmaxf(radius * 0.8f, 0.8f)));
    set(MYPAINT_BRUSH_SETTING_OPAQUE, 0.7f);
    set(MYPAINT_BRUSH_SETTING_OPAQUE_MULTIPLY, 1.0f);
    set(MYPAINT_BRUSH_SETTING_HARDNESS, 0.6f);
    set(MYPAINT_BRUSH_SETTING_DABS_PER_ACTUAL_RADIUS, 6.0f);
    set(MYPAINT_BRUSH_SETTING_OFFSET_BY_RANDOM, 0.15f);
    set(MYPAINT_BRUSH_SETTING_RADIUS_BY_RANDOM, 0.08f);

    if (marker) {  // spidol: ujung bulat penuh, tepi tegas, tanpa sebaran
        set(MYPAINT_BRUSH_SETTING_RADIUS_LOGARITHMIC, logf(fmaxf(radius, 0.8f)));
        set(MYPAINT_BRUSH_SETTING_OPAQUE, 1.0f);
        set(MYPAINT_BRUSH_SETTING_HARDNESS, 0.85f);
        set(MYPAINT_BRUSH_SETTING_OFFSET_BY_RANDOM, 0.0f);
        set(MYPAINT_BRUSH_SETTING_RADIUS_BY_RANDOM, 0.0f);
    }

    if (wet) {
        const bool water = mode == 2;
        set(MYPAINT_BRUSH_SETTING_RADIUS_LOGARITHMIC, logf(fmaxf(radius * (water ? 1.3f : 1.1f), 0.8f)));
        set(MYPAINT_BRUSH_SETTING_OPAQUE, water ? 0.65f : 1.0f);
        set(MYPAINT_BRUSH_SETTING_HARDNESS, water ? 0.25f : 0.45f);
        set(MYPAINT_BRUSH_SETTING_SMUDGE, water ? 0.35f : 1.0f);
        set(MYPAINT_BRUSH_SETTING_SMUDGE_LENGTH, water ? 0.5f : 0.7f);
        set(MYPAINT_BRUSH_SETTING_OFFSET_BY_RANDOM, 0.0f);
        set(MYPAINT_BRUSH_SETTING_RADIUS_BY_RANDOM, 0.0f);
    }

    MyPaintFixedTiledSurface* fixed = mypaint_fixed_tiled_surface_new(w, h);
    MyPaintSurface* surface = mypaint_fixed_tiled_surface_interface(fixed);
    // libmypaint mengisi buffer awal dengan 0xFF, jadi kosongkan dulu setiap tile
    const int T = MYPAINT_TILE_SIZE;
    MyPaintTiledSurface* tiled = (MyPaintTiledSurface*)surface;
    for (int ty = 0; ty * T < h; ty++) {
        for (int tx = 0; tx * T < w; tx++) {
            MyPaintTileRequest req;
            mypaint_tile_request_init(&req, 0, tx, ty, 0);
            mypaint_tiled_surface_tile_request_start(tiled, &req);
            memset(req.buffer, 0, T * T * 4 * sizeof(uint16_t));
            if (wet) {
                for (int y = 0; y < T && ty * T + y < h; y++)
                    for (int x = 0; x < T && tx * T + x < w; x++) {
                        const uint8_t* src = out + (size_t)(ty * T + y) * stride + (tx * T + x) * 4;
                        for (int c = 0; c < 4; c++)
                            req.buffer[(y * T + x) * 4 + c] = (uint16_t)((src[c] * 32768u + 127u) / 255u);
                    }
            }
            mypaint_tiled_surface_tile_request_end(tiled, &req);
        }
    }
    mypaint_surface_begin_atomic(surface);
    mypaint_brush_stroke_to(brush, surface, xy[0], xy[1], 0.0f, 0, 0, 10.0);
    mypaint_brush_stroke_to(brush, surface, xy[0], xy[1], 0.8f, 0, 0, 0.01);
    if (n == 1) mypaint_brush_stroke_to(brush, surface, xy[0] + 1.0f, xy[1], 0.8f, 0, 0, 0.01);
    for (int i = 1; i < n; i++) {
        mypaint_brush_stroke_to(brush, surface, xy[2 * i], xy[2 * i + 1], 0.8f, 0, 0, 0.01);
    }
    MyPaintRectangle roi;
    mypaint_surface_end_atomic(surface, &roi);

    for (int ty = 0; ty * T < h; ty++) {
        for (int tx = 0; tx * T < w; tx++) {
            MyPaintTileRequest req;
            mypaint_tile_request_init(&req, 0, tx, ty, 1);
            mypaint_tiled_surface_tile_request_start(tiled, &req);
            for (int y = 0; y < T && ty * T + y < h; y++) {
                for (int x = 0; x < T && tx * T + x < w; x++) {
                    const uint16_t* src = req.buffer + (y * T + x) * 4;
                    uint8_t* dst = out + (size_t)(ty * T + y) * stride + (tx * T + x) * 4;
                    // Serat kertas: acak tapi tetap per piksel, diterapkan ke warna dan alpha sekaligus
                    if (marker || wet) {
                        for (int c = 0; c < 4; c++) dst[c] = (uint8_t)((src[c] * 255u + (1u << 14)) >> 15);
                        continue;
                    }
                    uint32_t seed = (uint32_t)(tx * T + x) * 374761393u + (uint32_t)(ty * T + y) * 668265263u;
                    seed = (seed ^ (seed >> 13)) * 1274126177u;
                    const uint32_t grain = 110u + ((seed >> 16) % 146u);  // 110..255
                    for (int c = 0; c < 4; c++) {
                        const uint32_t v = (src[c] * 255u + (1u << 14)) >> 15;
                        dst[c] = (uint8_t)((v * grain + 127u) / 255u);
                    }
                }
            }
            mypaint_tiled_surface_tile_request_end(tiled, &req);
        }
    }
    if (marker) wetInk(out, w, h, stride, (int)fmaxf(radius * 0.3f, 1.0f));
    mypaint_surface_unref(surface);
    mypaint_brush_unref(brush);
}
