"""Patch sekali jalan: Auto-Subtitle offline (whisper.cpp, Tahap 1). Menghapus dirinya sendiri."""
from pathlib import Path

J = "app/src/main/java/com/example/"


def sub(path, old, new):
    p = Path(path)
    s = p.read_text()
    assert s.count(old) == 1, f"{path}: jangkar tidak unik/tidak ada: {old!r}"
    p.write_text(s.replace(old, new))


Path("app/src/main/cpp/whisperjni.cpp").write_text('''// Auto-Subtitle: suara (PCM 16 kHz mono) menjadi teks dengan whisper.cpp.
#include <jni.h>
#include <string>
#include <thread>
#include <algorithm>
#include "whisper.h"

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_example_audio_Whisper_transcribe(JNIEnv *env, jobject, jstring modelPath, jfloatArray pcm) {
    const char *path = env->GetStringUTFChars(modelPath, nullptr);
    whisper_context_params cparams = whisper_context_default_params();
    cparams.use_gpu = false;
    whisper_context *ctx = whisper_init_from_file_with_params(path, cparams);
    env->ReleaseStringUTFChars(modelPath, path);
    if (ctx == nullptr) return nullptr;

    whisper_full_params params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.language = "id";
    params.translate = false;
    params.no_timestamps = true;
    params.print_progress = false;
    params.print_realtime = false;
    params.print_timestamps = false;
    params.n_threads = std::max(1, std::min(4, (int) std::thread::hardware_concurrency()));

    const jsize count = env->GetArrayLength(pcm);
    jfloat *samples = env->GetFloatArrayElements(pcm, nullptr);
    const int status = whisper_full(ctx, params, samples, count);
    env->ReleaseFloatArrayElements(pcm, samples, JNI_ABORT);

    std::string text;
    if (status == 0) {
        for (int i = 0; i < whisper_full_n_segments(ctx); i++) {
            text += whisper_full_get_segment_text(ctx, i);
        }
    }
    whisper_free(ctx);
    if (status != 0) return nullptr;

    // Byte UTF-8 mentah: NewStringUTF bisa crash pada karakter tertentu
    jbyteArray out = env->NewByteArray((jsize) text.size());
    env->SetByteArrayRegion(out, 0, (jsize) text.size(), reinterpret_cast<const jbyte *>(text.data()));
    return out;
}
''')

with open("app/src/main/cpp/CMakeLists.txt", "a") as f:
    f.write('''
# Auto-Subtitle (whisper.cpp). -O3 wajib: tanpa optimasi, build debug sangat lambat.
add_compile_options(-O3)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
FetchContent_Declare(whisper
    GIT_REPOSITORY https://github.com/ggml-org/whisper.cpp.git
    GIT_TAG v1.8.2)
FetchContent_MakeAvailable(whisper)

add_library(whisperjni SHARED whisperjni.cpp)
target_link_libraries(whisperjni PRIVATE whisper)
target_link_options(whisperjni PRIVATE "-Wl,-z,max-page-size=16384")
''')

Path(J + "audio/Whisper.kt").write_text('''package com.example.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Suara menjadi teks di HP (offline), model whisper "tiny" multibahasa. */
object Whisper {
    private const val RATE = 16000
    private const val MAX_SECONDS = 120

    private external fun transcribe(modelPath: String, pcm: FloatArray): ByteArray?

    /** Teks dari [audio], atau null jika gagal / tidak ada ucapan. */
    fun textOf(context: Context, audio: File): String? = try {
        System.loadLibrary("whisperjni")
        val bytes = transcribe(model(context).absolutePath, decode(audio))
        bytes?.toString(Charsets.UTF_8)
            // Buang penanda seperti [Musik] atau (tertawa)
            ?.replace(Regex("""\\[[^\\]]*]|\\([^)]*\\)"""), " ")
            ?.replace(Regex("""\\s+"""), " ")
            ?.trim()
            ?.ifEmpty { null }
    } catch (e: Throwable) {
        null
    }

    /** whisper.cpp butuh berkas biasa, jadi model disalin sekali dari APK. */
    private fun model(context: Context): File {
        val file = File(context.filesDir, "ggml-tiny.bin")
        if (!file.exists()) {
            val temp = File(context.filesDir, "ggml-tiny.tmp")
            context.assets.open("ggml-tiny.bin").use { input ->
                temp.outputStream().use { input.copyTo(it) }
            }
            check(temp.renameTo(file))
        }
        return file
    }

    /** Berkas audio apa pun menjadi PCM mono 16 kHz. */
    private fun decode(audio: File): FloatArray {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(audio.absolutePath)
            val track = (0 until extractor.trackCount).first {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("audio/")
            }
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var isFloat = false
            val pcm = ByteArrayOutputStream()
            val mime = format.getString(MediaFormat.KEY_MIME)!!

            if (mime == MediaFormat.MIMETYPE_AUDIO_RAW) {
                val buffer = ByteBuffer.allocate(1 shl 16)
                while (pcm.size() < rate * channels * 2 * MAX_SECONDS) {
                    val size = extractor.readSampleData(buffer, 0)
                    if (size < 0) break
                    pcm.write(buffer.array(), 0, size)
                    extractor.advance()
                }
            } else {
                val dec = MediaCodec.createDecoderByType(mime)
                codec = dec
                dec.configure(format, null, null, 0)
                dec.start()
                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var idle = 0
                while (idle < 200 && pcm.size() < rate * channels * 2 * MAX_SECONDS) {
                    if (!inputDone) {
                        val i = dec.dequeueInputBuffer(10_000)
                        if (i >= 0) {
                            val size = extractor.readSampleData(dec.getInputBuffer(i)!!, 0)
                            if (size < 0) {
                                dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                dec.queueInputBuffer(i, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    val o = dec.dequeueOutputBuffer(info, 10_000)
                    if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val out = dec.outputFormat
                        rate = out.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = out.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        isFloat = out.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                            out.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                    }
                    if (o >= 0) {
                        idle = 0
                        val chunk = ByteArray(info.size)
                        dec.getOutputBuffer(o)!!.apply { position(info.offset) }.get(chunk)
                        pcm.write(chunk)
                        dec.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    } else {
                        idle++
                    }
                }
            }

            val data = ByteBuffer.wrap(pcm.toByteArray()).order(ByteOrder.nativeOrder())
            val width = if (isFloat) 4 else 2
            val frames = data.limit() / (width * channels)
            val mono = FloatArray(frames) {
                var sum = 0f
                for (c in 0 until channels) {
                    sum += if (isFloat) data.getFloat() else data.getShort() / 32768f
                }
                sum / channels
            }
            return resample(mono, rate)
        } finally {
            codec?.release()
            extractor.release()
        }
    }

    /** Rata-rata tiap jendela, cukup untuk ucapan. */
    private fun resample(input: FloatArray, rate: Int): FloatArray {
        if (rate == RATE) return input
        val step = rate.toDouble() / RATE
        return FloatArray((input.size / step).toInt()) { i ->
            val from = (i * step).toInt()
            val to = ((i + 1) * step).toInt().coerceIn(from + 1, input.size)
            var sum = 0f
            for (j in from until to) sum += input[j]
            sum / (to - from)
        }
    }
}
''')

Path(J + "ui/StudioSubtitleOps.kt").write_text('''package com.example.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.audio.Whisper
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private var transcribing = false

/** Isi teks dialog shot aktif dari rekaman suaranya. */
fun StudioViewModel.autoSubtitle() {
    if (transcribing) return
    val scene = _uiState.value.activeScene
    val path = scene.audioPath ?: return
    transcribing = true
    _uiState.update { it.copy(statusToast = "Mengenali suara, tunggu...") }
    viewModelScope.launch {
        try {
            val text = withContext(Dispatchers.IO) {
                Whisper.textOf(getApplication<Application>(), File(path))
            }
            val now = _uiState.value.activeScene
            val message = when {
                text == null -> "Suara tidak bisa dikenali."
                now.id != scene.id || now.audioPath != path -> "Dibatalkan: shot atau suara berganti."
                else -> {
                    setCaption(text)
                    "Teks dialog terisi"
                }
            }
            _uiState.update { it.copy(statusToast = message) }
        } finally {
            transcribing = false
        }
    }
}
''')

tab = J + "ui/components/DialogTab.kt"
sub(tab, "import com.example.ui.StudioViewModel\n",
    "import com.example.ui.StudioViewModel\nimport com.example.ui.autoSubtitle\n")
sub(tab, "            // 3. Who speaks (controls lipSyncEnabled",
    """            if (scene.audioPath != null) {
                androidx.compose.material3.TextButton(onClick = { viewModel.autoSubtitle() }) {
                    Text("Teks otomatis dari suara", color = SketchYellow)
                }
            }

            // 3. Who speaks (controls lipSyncEnabled""")

gradle = "app/build.gradle.kts"
sub(gradle, "android {\n  namespace", """// Model Auto-Subtitle (whisper tiny, MIT), diunduh sekali saat build.
val whisperModel = file("src/main/assets/ggml-tiny.bin")
if (!whisperModel.exists()) {
  whisperModel.parentFile.mkdirs()
  val bytes = uri("https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin")
    .toURL().readBytes()
  val hash = MessageDigest.getInstance("SHA-1").digest(bytes)
    .joinToString("") { "%02x".format(it) }
  check(hash == "bd577a113a864445d4c299885e0cb97d4ba92b5f") { "Checksum ggml-tiny.bin tidak cocok" }
  whisperModel.writeBytes(bytes)
}

android {
  namespace""")

sub(".gitignore", "app/src/main/assets/u2netp.onnx", "app/src/main/assets/u2netp.onnx\napp/src/main/assets/ggml-tiny.bin")
sub("ROADMAP.md", "diubah menjadi teks subtitle sesuai ketukan bicara.\n",
    "diubah menjadi teks subtitle sesuai ketukan bicara.\n  - [x] Tahap 1: tombol **Teks otomatis dari suara** (model tiny, bahasa Indonesia) mengisi teks dialog shot. Waktu per ketukan bicara belum ada.\n")
with open("PENGUJIAN.md", "a") as f:
    f.write("- [ ] Auto-Subtitle: rekam kalimat pendek, tekan **Teks otomatis dari suara** dalam mode pesawat; teks terisi, catat lama proses dan kata yang salah. Coba juga impor MP3.\n")

Path(__file__).unlink()
