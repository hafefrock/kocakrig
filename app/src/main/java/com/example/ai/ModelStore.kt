package com.example.ai

import android.content.Context
import android.os.Looper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Semua model AI diunduh dari dalam aplikasi saat pertama dipakai, lalu disimpan di HP. */
object ModelStore {
    class Part(val path: String, val url: String, val hash: String, val algorithm: String = "SHA-256")

    class Model(val id: String, val title: String, val megabytes: Int, val parts: List<Part>)

    /** progress null = sedang menunggu persetujuan. */
    data class Prompt(val title: String, val megabytes: Int, val progress: Float?)

    val prompt = MutableStateFlow<Prompt?>(null)

    @Volatile private var latch: CountDownLatch? = null
    @Volatile private var accepted = false
    private val declined = HashSet<String>()

    val cutout = Model(
        "cutout", "Auto-Cutout", 5,
        listOf(
            Part(
                "u2netp.onnx", "https://github.com/danielgatis/rembg/releases/download/v0.0.0/u2netp.onnx",
                "309c8469258dda742793dce0ebea8e6dd393174f89934733ecc8b14c76f4ddd8",
            ),
        ),
    )

    val whisper = Model(
        "whisper", "Auto-Subtitle", 148,
        listOf(
            Part(
                "ggml-base.bin", "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin",
                "465707469ff3a37a2b9b8d8f89f2f99de7299dac", "SHA-1",
            ),
        ),
    )

    val color = Model(
        "color", "Warnai AI", 178,
        listOf(
            Part(
                "ai/warna.onnx",
                "https://github.com/rapidrabbit76/SketchColorization/releases/download/1.0.0/SketchColorizationModel.onnx",
                "bac9b178fcba278602e352396e565d9d52f4a0953f90c80d882fba52c6be5bbf",
            ),
        ),
    )

    val phones = Model(
        "phones", "Lip-Sync F/V dan M", 7,
        listOf(
            "feat.params" to "c982c5f75e2a30c34d2c9ef1f6b129a5a00e67e3e927565076b58664cc2404c9",
            "mdef" to "2360f9a86889c1cfee8bd618a0269387911e5fb2920a594f506b18b8c79683b0",
            "means" to "832019e32cac12eb318964f96f469034acb12d0348eeddc3831831a100cb4dd4",
            "noisedict" to "7295b07df2c204c4f87c6782b6be1a3859d7006d4e3864181c955d6dab105a33",
            "sendump" to "8c9564c0d5bef69ca9d9bf1014abe162f071644cf02cf1fa8a483c3dc165a7a8",
            "transition_matrices" to "c1f7f28ea43177be734be1f88bd7f1b9a853d0e660f8599c67c6eaeca8bb539a",
            "variances" to "b00d696f85e96834fc10f8e5f06428d8c4db6bffdbe5845b6f69bf6efbc48fa5",
            "en-us-phone.lm.bin" to "c57e0fa4191b096b1279cfe3a77927f52568fdecfc6624ddb5cec9527c763a54",
        ).map { (name, hash) ->
            val folder = if (name.endsWith(".lm.bin")) "" else "en-us/"
            Part(
                "phones-5.0.3/$name",
                "https://raw.githubusercontent.com/cmusphinx/pocketsphinx/v5.0.3/model/en-us/$folder$name",
                hash,
            )
        },
    )

    fun file(context: Context, model: Model) = File(context.filesDir, model.parts.first().path)

    /**
     * Pastikan model ada; kalau belum, tanya pengguna lalu unduh. Memblokir, jadi dari thread utama
     * langsung mengembalikan false. [askOnce] = jangan tanya lagi di sesi ini setelah ditolak.
     */
    @Synchronized
    fun ensure(context: Context, model: Model, askOnce: Boolean = false): Boolean {
        val missing = model.parts.filter { !File(context.filesDir, it.path).exists() }
        if (missing.isEmpty()) return true
        if (Looper.myLooper() == Looper.getMainLooper() || (askOnce && model.id in declined)) return false
        val wait = CountDownLatch(1)
        accepted = false
        latch = wait
        prompt.value = Prompt(model.title, model.megabytes, null)
        try {
            wait.await(5, TimeUnit.MINUTES)
            if (!accepted) {
                declined.add(model.id)
                return false
            }
            var done = 0L
            val total = model.megabytes * 1_000_000f
            missing.forEach { part ->
                download(context, part) { bytes ->
                    done += bytes
                    val step = (done / total).coerceAtMost(0.99f)
                    val shown = prompt.value?.progress
                    if (shown == null || step - shown >= 0.01f) {
                        prompt.value = Prompt(model.title, model.megabytes, step)
                    }
                }
            }
            return true
        } finally {
            prompt.value = null
            latch = null
        }
    }

    fun answer(ok: Boolean) {
        accepted = ok
        if (ok) prompt.value = prompt.value?.copy(progress = 0f)
        latch?.countDown()
    }

    private fun download(context: Context, part: Part, onBytes: (Int) -> Unit) {
        val target = File(context.filesDir, part.path)
        target.parentFile?.mkdirs()
        val temp = File(target.path + ".tmp")
        val connection = URL(part.url).openConnection() as HttpURLConnection
        connection.connectTimeout = 20_000
        connection.readTimeout = 30_000
        try {
            check(connection.responseCode == 200) { "Unduhan gagal (${connection.responseCode})" }
            val digest = MessageDigest.getInstance(part.algorithm)
            connection.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(1 shl 16)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        digest.update(buffer, 0, n)
                        onBytes(n)
                    }
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            check(hash == part.hash) { "Berkas model rusak, coba lagi" }
            check(temp.renameTo(target)) { "Gagal menyimpan model" }
        } finally {
            temp.delete()
            connection.disconnect()
        }
    }
}

@Composable
fun ModelDownloadDialog() {
    val prompt by ModelStore.prompt.collectAsState()
    val current = prompt ?: return
    val progress = current.progress
    AlertDialog(
        onDismissRequest = { if (progress == null) ModelStore.answer(false) },
        title = { Text(if (progress == null) "Unduh model AI?" else "Mengunduh ${current.title}") },
        text = {
            if (progress == null) {
                Text(
                    "${current.title} butuh model sekitar ${current.megabytes} MB. Cukup diunduh sekali; " +
                        "sebaiknya pakai Wi-Fi.",
                )
            } else {
                LinearProgressIndicator(progress = { progress })
            }
        },
        confirmButton = {
            if (progress == null) TextButton(onClick = { ModelStore.answer(true) }) { Text("Unduh") }
        },
        dismissButton = {
            if (progress == null) TextButton(onClick = { ModelStore.answer(false) }) { Text("Nanti") }
        },
    )
}
