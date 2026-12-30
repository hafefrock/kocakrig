// Input mikrofon latency rendah dengan Oboe (AAudio / OpenSL ES), 16-bit mono.
#include <jni.h>
#include <oboe/Oboe.h>

#include <chrono>
#include <memory>
#include <thread>
#include <vector>

namespace {
std::shared_ptr<oboe::AudioStream> stream;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_audio_OboeInput_open(JNIEnv *, jobject, jint rate) {
    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Input)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setFormat(oboe::AudioFormat::I16)
        ->setChannelCount(1)
        ->setSampleRate(rate)
        ->setFormatConversionAllowed(true)
        ->setChannelConversionAllowed(true)
        ->setSampleRateConversionQuality(oboe::SampleRateConversionQuality::Medium);
    if (builder.openStream(stream) != oboe::Result::OK) return JNI_FALSE;
    if (stream->requestStart() != oboe::Result::OK) {
        stream->close();
        stream.reset();
        return JNI_FALSE;
    }
    return JNI_TRUE;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_example_audio_OboeInput_read(JNIEnv *env, jobject, jshortArray out) {
    if (!stream) return -1;
    const jsize size = env->GetArrayLength(out);
    std::vector<int16_t> buffer(size);
    const auto result = stream->read(buffer.data(), size, 100 * oboe::kNanosPerMillisecond);
    if (!result) {
        // Mis. headset dicabut: jangan memutar CPU tanpa henti
        std::this_thread::sleep_for(std::chrono::milliseconds(10));
        return -1;
    }
    env->SetShortArrayRegion(out, 0, result.value(), reinterpret_cast<const jshort *>(buffer.data()));
    return result.value();
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_audio_OboeInput_close(JNIEnv *, jobject) {
    if (!stream) return;
    stream->requestStop();
    stream->close();
    stream.reset();
}
