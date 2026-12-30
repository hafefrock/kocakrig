import os

J = "app/src/main/java/com/example/"

def baca(p):
    return open(p, encoding="utf-8").read()

def tulis(p, s):
    open(p, "w", encoding="utf-8").write(s)

def ganti(p, lama, baru):
    s = baca(p)
    assert s.count(lama) == 1, f"anchor tidak unik/hilang: {p}: {lama!r}"
    tulis(p, s.replace(lama, baru))

a = "  implementation(libs.moshi.kotlin)\n"
ganti("app/build.gradle.kts", a, a +
      "  // FFmpeg (fork komunitas ffmpeg-kit, LGPL). Hanya arm64-v8a & x86_64.\n"
      '  implementation("dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.7")\n')

tulis(J + "export/GreenScreen.kt", '''package com.example.export

import android.graphics.BitmapFactory
import android.graphics.Color
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File

/** Membuang latar hijau dari foto impor dengan filter chromakey FFmpeg. */
internal object GreenScreen {
    /** Mengembalikan PNG transparan, atau [input] jika bukan foto green screen / FFmpeg gagal. */
    fun process(input: File): File {
        val key = detectKey(input) ?: return input
        val output = File(input.parentFile, input.nameWithoutExtension + "_key.png")
        // Throwable: di HP 32-bit pustaka FFmpeg tidak tersedia
        val ok = try {
            val filter = "chromakey=$key:0.14:0.06,despill=type=green,format=rgba"
            val session = FFmpegKit.executeWithArguments(
                arrayOf("-y", "-i", input.absolutePath, "-vf", filter, "-frames:v", "1", output.absolutePath),
            )
            ReturnCode.isSuccess(session.returnCode) && output.length() > 0
        } catch (e: Throwable) {
            false
        }
        return if (ok) output else input.also { output.delete() }
    }

    /** Warna latar jika minimal 3 dari 4 sudut hijau terang, selain itu null. */
    private fun detectKey(file: File): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        val options = BitmapFactory.Options().apply {
            inSampleSize = (maxOf(bounds.outWidth, bounds.outHeight) / 256).coerceAtLeast(1)
        }
        val bmp = BitmapFactory.decodeFile(file.path, options) ?: return null
        val x = bmp.width / 50
        val y = bmp.height / 50
        val corners = listOf(
            bmp.getPixel(x, y), bmp.getPixel(bmp.width - 1 - x, y),
            bmp.getPixel(x, bmp.height - 1 - y), bmp.getPixel(bmp.width - 1 - x, bmp.height - 1 - y),
        )
        bmp.recycle()
        val green = corners.filter {
            Color.alpha(it) == 255 && Color.green(it) > 90 &&
                Color.green(it) > Color.red(it) * 1.4f && Color.green(it) > Color.blue(it) * 1.4f
        }
        if (green.size < 3) return null
        return "0x%02X%02X%02X".format(
            green.sumOf { Color.red(it) } / green.size,
            green.sumOf { Color.green(it) } / green.size,
            green.sumOf { Color.blue(it) } / green.size,
        )
    }
}
''')

V = J + "ui/StudioViewModel.kt"
s = baca(V)
i = s.index("    fun importCustomImageStickerUri(uri: Uri) {")
j = s.index("// ---- Stage Props", i)
blok = s[i:j]
for lama, baru in [
    ("            withContext(Dispatchers.Main) {\n",
     "            val finalFile = if (ok) com.example.export.GreenScreen.process(outFile) else outFile\n"
     "            withContext(Dispatchers.Main) {\n"),
    (".copy(customImagePath = outFile.absolutePath)", ".copy(customImagePath = finalFile.absolutePath)"),
]:
    assert blok.count(lama) == 1, f"anchor impor foto: {lama!r}"
    blok = blok.replace(lama, baru)
tulis(V, s[:i] + blok + s[j:])

P = "ROADMAP.md"
lama = next(l for l in baca(P).splitlines(True) if l.startswith("- [ ] **Video Pro"))
ganti(P, lama,
      "- [ ] **FFmpeg Penuh:** *Chroma key* (green screen), transisi video kompleks (*glitch, warp, wipe*), ekspor **GIF transparan (alpha)**, serta HEVC maksimal **1080p 60 FPS**.\n"
      "  - [x] Tahap 1: FFmpeg terpasang; **green screen** otomatis pada **+ Foto** stiker.\n")
s = baca("PENGUJIAN.md")
tulis("PENGUJIAN.md", s + "- [ ] FFmpeg tahap 1: impor foto berlatar hijau sebagai stiker, latar hilang; foto biasa tidak berubah.\n")

os.remove(__file__)
