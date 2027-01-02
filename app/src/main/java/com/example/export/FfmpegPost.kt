package com.example.export

import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File

/** Pengolahan akhir dengan FFmpeg. Jika gagal, berkas asli tetap dipakai dan mengembalikan false. */
internal object FfmpegPost {
    /** MP4 H.264 ke HEVC dengan encoder perangkat keras. */
    fun toHevc(file: File, bitrate: Int): Boolean =
        replace(file, "mp4") { out ->
            arrayOf(
                "-y", "-i", file.absolutePath, "-c:v", "hevc_mediacodec", "-b:v", bitrate.toString(),
                "-tag:v", "hvc1", "-c:a", "copy", out,
            )
        }

    /** Warna green screen di GIF menjadi transparan. */
    fun transparentGif(file: File): Boolean =
        replace(file, "gif") { out ->
            arrayOf(
                "-y", "-i", file.absolutePath, "-filter_complex",
                "[0:v]colorkey=0x00FF00:0.12:0,split[a][b];[a]palettegen=reserve_transparent=1[p];" +
                    "[b][p]paletteuse=alpha_threshold=128",
                "-gifflags", "-offsetting-transdiff", out,
            )
        }

    private fun replace(file: File, extension: String, args: (String) -> Array<String>): Boolean {
        val out = File(file.parentFile, file.nameWithoutExtension + "_ff." + extension)
        // Throwable: di HP 32-bit (armeabi-v7a) pustaka FFmpeg tidak tersedia
        val ok = try {
            val session = FFmpegKit.executeWithArguments(args(out.absolutePath))
            ReturnCode.isSuccess(session.returnCode) && out.length() > 0
        } catch (_: Throwable) {
            false
        }
        val moved = ok && out.renameTo(file)
        if (!moved) out.delete()
        return moved
    }
}
