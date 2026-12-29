// Deformasi jaring tokoh (napas, goyang lentur, tengok kepala) untuk MeshWarp.kt.
#include <jni.h>

#include <algorithm>
#include <cmath>
#include <vector>

namespace {

inline float gauss(float v) { return std::exp(-v * v); }

// out berisi pasangan x,y untuk (cols + 1) * (rows + 1) titik, koordinat rig.
void fill(float time, float phase, float strength, float gaze, int cols, int rows,
          float left, float top, float width, float height, float *out) {
    const float breath = std::sin(time * 2.4f + phase);
    const float sway = std::sin(time * 1.6f + phase);
    const float turn = 0.5f * std::sin(time * 0.7f + phase)
                       + std::clamp(gaze / 8.0f, -1.0f, 1.0f);
    int i = 0;
    for (int row = 0; row <= rows; ++row) {
        const float y = top + height * row / rows;
        // 0 di kaki (diam), makin ke atas makin lentur
        const float t = std::clamp((560.0f - y) / 460.0f, 0.0f, 1.2f);
        const float chest = gauss((y - 330.0f) / 90.0f);
        const float lift = std::clamp((420.0f - y) / 120.0f, 0.0f, 1.0f);
        for (int col = 0; col <= cols; ++col) {
            const float x = left + width * col / cols;
            const float head = gauss((x - 300.0f) / 110.0f) * gauss((y - 170.0f) / 100.0f);
            out[i++] = x + strength * (sway * 9.0f * t * t + (x - 300.0f) * 0.035f * breath * chest
                                   + turn * 16.0f * head);
            out[i++] = y - strength * 4.0f * breath * lift;
        }
    }
}

}  // namespace

extern "C" JNIEXPORT void JNICALL
Java_com_example_rig_MeshWarp_fillVertices(JNIEnv *env, jobject, jfloat time, jfloat phase, jfloat strength, jfloat gaze,
                                           jint cols, jint rows, jfloat left, jfloat top,
                                           jfloat width, jfloat height, jfloatArray out) {
    const jsize size = (cols + 1) * (rows + 1) * 2;
    if (cols <= 0 || rows <= 0 || env->GetArrayLength(out) < size) return;
    std::vector<float> buffer(size);
    fill(time, phase, strength, gaze, cols, rows, left, top, width, height, buffer.data());
    env->SetFloatArrayRegion(out, 0, size, buffer.data());
}
