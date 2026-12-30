// Jaring pusaran untuk transisi Warp.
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
