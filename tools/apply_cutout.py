"""Patch sekali jalan: Auto-Cutout (U2Net-p, ONNX Runtime). Menghapus dirinya sendiri."""
from pathlib import Path

J = "app/src/main/java/com/example/"


def sub(path, old, new):
    p = Path(path)
    s = p.read_text()
    assert s.count(old) == 1, f"{path}: jangkar tidak unik/tidak ada: {old!r}"
    p.write_text(s.replace(old, new))


Path(J + "export/AutoCutout.kt").write_text('''package com.example.export

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import java.io.File
import java.nio.FloatBuffer

/** Memotong latar foto di HP (offline) dengan model U2Net-p. */
internal object AutoCutout {
    private const val SIZE = 320
    private const val MAX_SIDE = 1600

    /** PNG transparan baru di samping [input], atau null jika objek tidak ditemukan / gagal. */
    fun process(context: Context, input: File): File? = try {
        cut(context, input)
    } catch (e: Throwable) {
        null
    }

    private fun cut(context: Context, input: File): File? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(input.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val src = BitmapFactory.decodeFile(input.path, options) ?: return null
        val w = src.width
        val h = src.height

        val mask = predict(context, src)
        var lo = Float.MAX_VALUE
        var hi = -Float.MAX_VALUE
        for (v in mask) {
            lo = minOf(lo, v)
            hi = maxOf(hi, v)
        }
        // Keluaran nyaris rata = tidak ada objek yang jelas
        if (hi - lo < 0.2f) return null

        val gray = IntArray(SIZE * SIZE) {
            val a = ((mask[it] - lo) / (hi - lo) * 255f).toInt().coerceIn(0, 255)
            Color.rgb(a, a, a)
        }
        val small = Bitmap.createBitmap(gray, SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val full = Bitmap.createScaledBitmap(small, w, h, true)

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val row = IntArray(w)
        val alpha = IntArray(w)
        for (y in 0 until h) {
            src.getPixels(row, 0, w, 0, y, w, 1)
            full.getPixels(alpha, 0, w, 0, y, w, 1)
            for (x in 0 until w) {
                val a = Color.alpha(row[x]) * Color.red(alpha[x]) / 255
                row[x] = (row[x] and 0x00FFFFFF) or (a shl 24)
            }
            out.setPixels(row, 0, w, 0, y, w, 1)
        }

        val file = File(input.parentFile, input.nameWithoutExtension + "_cut.png")
        val saved = file.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return if (saved) file else null
    }

    private fun predict(context: Context, src: Bitmap): FloatArray {
        val scaled = Bitmap.createScaledBitmap(src, SIZE, SIZE, true)
        val px = IntArray(SIZE * SIZE)
        scaled.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE)
        var peak = 1
        for (c in px) peak = maxOf(peak, Color.red(c), Color.green(c), Color.blue(c))

        // NCHW, normalisasi ImageNet
        val data = FloatArray(3 * SIZE * SIZE)
        val n = SIZE * SIZE
        for (i in 0 until n) {
            data[i] = (Color.red(px[i]) / peak.toFloat() - 0.485f) / 0.229f
            data[n + i] = (Color.green(px[i]) / peak.toFloat() - 0.456f) / 0.224f
            data[2 * n + i] = (Color.blue(px[i]) / peak.toFloat() - 0.406f) / 0.225f
        }

        val env = OrtEnvironment.getEnvironment()
        val model = context.assets.open("u2netp.onnx").use { it.readBytes() }
        val shape = longArrayOf(1, 3, SIZE.toLong(), SIZE.toLong())
        env.createSession(model).use { session ->
            OnnxTensor.createTensor(env, FloatBuffer.wrap(data), shape).use { tensor ->
                session.run(mapOf(session.inputNames.first() to tensor)).use { result ->
                    val buffer = (result.get(0) as OnnxTensor).floatBuffer
                    return FloatArray(n).also { buffer.get(it) }
                }
            }
        }
    }
}
''')

Path(J + "ui/StudioCutoutOps.kt").write_text('''package com.example.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.export.AutoCutout
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Potong latar stiker foto. Foto asli tetap ada, jadi bisa di-Undo. */
fun StudioViewModel.cutoutSticker(id: String) {
    val path = _uiState.value.activeScene.stickers
        .firstOrNull { it.id == id }?.customImagePath ?: return
    _uiState.update { it.copy(statusToast = "Memotong latar...") }
    viewModelScope.launch(Dispatchers.IO) {
        val result = AutoCutout.process(getApplication<Application>(), File(path))
        withContext(Dispatchers.Main) {
            if (result == null) {
                _uiState.update { it.copy(statusToast = "Latar tidak bisa dipotong.") }
                return@withContext
            }
            recordUndoSnapshot(force = true)
            _uiState.update { state ->
                val scenes = state.project.scenes.map { scene ->
                    scene.copy(
                        stickers = scene.stickers.map {
                            if (it.id == id) it.copy(customImagePath = result.absolutePath) else it
                        },
                    )
                }
                state.copy(project = state.project.copy(scenes = scenes), statusToast = "Latar dipotong")
            }
            scheduleAutoSave()
        }
    }
}
''')

sub(J + "ui/StudioViewModel.kt", "private fun scheduleAutoSave()", "internal fun scheduleAutoSave()")

tab = J + "ui/components/StickerTab.kt"
sub(tab, "import com.example.ui.StudioViewModel\n",
    "import com.example.ui.StudioViewModel\nimport com.example.ui.cutoutSticker\nimport androidx.compose.material3.TextButton\n")
sub(tab, "        if (selectedSticker != null) {\n",
    """        if (selectedSticker != null) {
            if (selectedSticker.type == StickerType.CUSTOM_IMAGE &&
                selectedSticker.customImagePath?.endsWith("_cut.png") == false
            ) {
                TextButton(
                    onClick = { viewModel.cutoutSticker(selectedSticker.id) },
                    modifier = Modifier.testTag("cutout_selected_sticker"),
                ) {
                    Text("Potong Latar", color = HandleSky)
                }
            }
""")

gradle = "app/build.gradle.kts"
sub(gradle, "android {\n  namespace", """// Model Auto-Cutout (U2Net-p, Apache 2.0) diunduh sekali saat build, lalu ikut di dalam APK.
val cutoutModel = file("src/main/assets/u2netp.onnx")
if (!cutoutModel.exists()) {
  cutoutModel.parentFile.mkdirs()
  val bytes = uri("https://github.com/danielgatis/rembg/releases/download/v0.0.0/u2netp.onnx")
    .toURL().readBytes()
  val hash = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
    .joinToString("") { "%02x".format(it) }
  check(hash == "309c8469258dda742793dce0ebea8e6dd393174f89934733ecc8b14c76f4ddd8") {
    "Checksum u2netp.onnx tidak cocok"
  }
  cutoutModel.writeBytes(bytes)
}

android {
  namespace""")
sub(gradle, "  // implementation(libs.okhttp)\n",
    '  implementation("com.microsoft.onnxruntime:onnxruntime-android:1.22.0")\n  // implementation(libs.okhttp)\n')

sub(".gitignore", ".android-preview/", ".android-preview/\napp/src/main/assets/u2netp.onnx")
sub("ROADMAP.md", "- [ ] **Auto-Cutout Background", "- [x] **Auto-Cutout Background")
with open("PENGUJIAN.md", "a") as f:
    f.write("- [ ] Auto-Cutout: **+ Foto**, pilih stikernya, tekan **Potong Latar** dalam mode pesawat; latar hilang, Undo mengembalikan, hasil ikut MP4.\n")

Path(__file__).unlink()
