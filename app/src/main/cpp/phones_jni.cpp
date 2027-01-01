#include <jni.h>
#include "phones.h"

extern "C" JNIEXPORT jintArray JNICALL
Java_com_example_audio_NativePhones_find(JNIEnv* env, jobject, jstring modelDir, jshortArray pcm) {
    const char* dir = env->GetStringUTFChars(modelDir, nullptr);
    jshort* samples = env->GetShortArrayElements(pcm, nullptr);
    const std::vector<int> found = findPhones(dir, samples, env->GetArrayLength(pcm));
    env->ReleaseShortArrayElements(pcm, samples, JNI_ABORT);
    env->ReleaseStringUTFChars(modelDir, dir);
    jintArray out = env->NewIntArray((jsize)found.size());
    env->SetIntArrayRegion(out, 0, (jsize)found.size(), found.data());
    return out;
}
