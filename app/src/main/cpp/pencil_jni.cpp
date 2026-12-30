#include <android/bitmap.h>
#include <jni.h>
#include "pencil.h"

extern "C" JNIEXPORT void JNICALL
Java_com_example_rig_NativePencil_render(JNIEnv* env, jobject, jfloatArray points, jfloat radius,
                                         jint color, jobject bitmap, jboolean marker) {
    AndroidBitmapInfo info;
    void* pixels = nullptr;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS) return;
    if (info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) return;
    const int n = env->GetArrayLength(points) / 2;
    if (n < 1) return;
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) != ANDROID_BITMAP_RESULT_SUCCESS) return;
    jfloat* xy = env->GetFloatArrayElements(points, nullptr);
    renderPencil(xy, n, radius, (uint32_t)color, (uint8_t*)pixels, info.width, info.height, info.stride, marker == JNI_TRUE);
    env->ReleaseFloatArrayElements(points, xy, JNI_ABORT);
    AndroidBitmap_unlockPixels(env, bitmap);
}
