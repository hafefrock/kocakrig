package com.example.ai

import android.content.Context
import android.os.Looper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

sealed interface ModelDownloadState {
    data object NotDownloaded : ModelDownloadState
    data class Downloading(
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : ModelDownloadState
    data class Ready(val bytes: Long) : ModelDownloadState
    data class Error(val message: String) : ModelDownloadState
}

/** Semua model AI diunduh dari dalam aplikasi (langsung dari Pengaturan atau saat pertama dipakai), lalu disimpan di HP. */
object ModelStore {
    class Part(
        val path: String,
        val url: String,
        val hash: String,
        val algorithm: String = "SHA-256",
    )

    class Model(
        val id: String,
        val title: String,
        val description: String,
        val megabytes: Int,
        val parts: List<Part>,
    )

    /** progress null = sedang menunggu persetujuan. */
    data class Prompt(
        val modelId: String,
        val title: String,
        val megabytes: Int,
        val progress: Float?,
    )

    val prompt = MutableStateFlow<Prompt?>(null)

    private val _states = MutableStateFlow<Map<String, ModelDownloadState>>(emptyMap())
    val states: StateFlow<Map<String, ModelDownloadState>> = _states.asStateFlow()

    private val promptLock = Any()
    private val modelLocks = ConcurrentHashMap<String, Any>()
    private val cancelledIds = ConcurrentHashMap.newKeySet<String>()
    private val activeConnections = ConcurrentHashMap<String, HttpURLConnection>()
    private val declined = ConcurrentHashMap.newKeySet<String>()

    @Volatile private var latch: CountDownLatch? = null
    @Volatile private var accepted = false

    val cutout = Model(
        id = "cutout",
        title = "Auto-Cutout",
        description = "Memotong latar foto stiker & properti secara otomatis offline (U2Net-p).",
        megabytes = 5,
        parts = listOf(
            Part(
                path = "u2netp.onnx",
                url = "https://github.com/danielgatis/rembg/releases/download/v0.0.0/u2netp.onnx",
                hash = "309c8469258dda742793dce0ebea8e6dd393174f89934733ecc8b14c76f4ddd8",
            ),
        ),
    )

    val phones = Model(
        id = "phones",
        title = "Lip-Sync F/V dan M",
        description = "Mendeteksi bunyi huruf F/V dan M dari suara untuk gerak mulut lebih akurat (PocketSphinx).",
        megabytes = 7,
        parts = listOf(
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
                path = "phones-5.0.3/$name",
                url = "https://raw.githubusercontent.com/cmusphinx/pocketsphinx/v5.0.3/model/en-us/$folder$name",
                hash = hash,
            )
        },
    )

    val whisper = Model(
        id = "whisper",
        title = "Auto-Subtitle",
        description = "Mengubah rekaman suara menjadi teks dialog berwaktu secara offline (Whisper base).",
        megabytes = 148,
        parts = listOf(
            Part(
                path = "ggml-base.bin",
                url = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin",
                hash = "465707469ff3a37a2b9b8d8f89f2f99de7299dac",
                algorithm = "SHA-1",
            ),
        ),
    )

    val color = Model(
        id = "color",
        title = "Warnai AI",
        description = "Mewarnai sketsa garis otomatis dari titik warna petunjuk di layar Gambar.",
        megabytes = 178,
        parts = listOf(
            Part(
                path = "ai/warna.onnx",
                url = "https://github.com/rapidrabbit76/SketchColorization/releases/download/1.0.0/SketchColorizationModel.onnx",
                hash = "bac9b178fcba278602e352396e565d9d52f4a0953f90c80d882fba52c6be5bbf",
            ),
        ),
    )

    val allModels: List<Model> = listOf(cutout, phones, whisper, color)

    fun file(context: Context, model: Model) = File(context.filesDir, model.parts.first().path)

    fun isInstalled(context: Context, model: Model): Boolean =
        model.parts.all { File(context.filesDir, it.path).exists() }

    fun usedBytes(context: Context, model: Model): Long =
        model.parts.sumOf { part ->
            val f = File(context.filesDir, part.path)
            if (f.exists()) f.length() else 0L
        }

    fun totalUsedBytes(context: Context): Long =
        allModels.sumOf { usedBytes(context, it) }

    fun refresh(context: Context) {
        val snapshot = _states.value
        val next = allModels.associate { model ->
            val current = snapshot[model.id]
            val state = when {
                current is ModelDownloadState.Downloading -> current
                isInstalled(context, model) -> ModelDownloadState.Ready(usedBytes(context, model))
                current is ModelDownloadState.Error -> current
                else -> ModelDownloadState.NotDownloaded
            }
            model.id to state
        }
        _states.value = next
    }

    /** Unduh model langsung dari layar Pengaturan tanpa dialog konfirmasi ulang. */
    suspend fun downloadDirect(context: Context, model: Model): Boolean = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val lock = modelLocks.getOrPut(model.id) { Any() }
        synchronized(lock) {
            if (isInstalled(app, model)) {
                setState(model.id, ModelDownloadState.Ready(usedBytes(app, model)))
                return@synchronized true
            }
            downloadParts(app, model, showPromptProgress = false)
        }
    }

    /** Hapus berkas model dari HP untuk menghemat ruang penyimpanan. */
    suspend fun delete(context: Context, model: Model) = withContext(Dispatchers.IO) {
        cancel(model.id)
        val app = context.applicationContext
        val lock = modelLocks.getOrPut(model.id) { Any() }
        synchronized(lock) {
            model.parts.forEach { part ->
                val target = File(app.filesDir, part.path)
                File(target.path + ".tmp").delete()
                target.delete()
                val parent = target.parentFile
                if (parent != null && parent != app.filesDir && parent.listFiles().isNullOrEmpty()) {
                    parent.delete()
                }
            }
            if (model.id == whisper.id) {
                File(app.filesDir, "ggml-tiny.bin").delete()
            }
            setState(model.id, ModelDownloadState.NotDownloaded)
        }
    }

    /** Batalkan unduhan model yang sedang berjalan (atau tutup dialog konfirmasi aktif). */
    fun cancel(modelId: String) {
        cancelledIds.add(modelId)
        val currentPrompt = prompt.value
        if (currentPrompt != null && currentPrompt.modelId == modelId && currentPrompt.progress == null) {
            answer(false)
        }
        activeConnections.remove(modelId)?.let { conn ->
            Thread { runCatching { conn.disconnect() } }.start()
        }
    }

    /**
     * Pastikan model ada; kalau belum, tanya pengguna lalu unduh. Memblokir, jadi dari thread utama
     * langsung mengembalikan false. [askOnce] = jangan tanya lagi di sesi ini setelah ditolak.
     */
    fun ensure(context: Context, model: Model, askOnce: Boolean = false): Boolean {
        val app = context.applicationContext
        if (isInstalled(app, model)) {
            setState(model.id, ModelDownloadState.Ready(usedBytes(app, model)))
            return true
        }
        if (Looper.myLooper() == Looper.getMainLooper() || (askOnce && model.id in declined)) return false

        val shouldProceed = synchronized(promptLock) {
            if (isInstalled(app, model)) return true
            val wait = CountDownLatch(1)
            accepted = false
            latch = wait
            prompt.value = Prompt(model.id, model.title, model.megabytes, null)
            try {
                wait.await(5, TimeUnit.MINUTES)
                if (!accepted) {
                    declined.add(model.id)
                    prompt.value = null
                    return false
                }
                true
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                prompt.value = null
                return false
            } finally {
                latch = null
            }
        }
        if (!shouldProceed) return false

        val lock = modelLocks.getOrPut(model.id) { Any() }
        return synchronized(lock) {
            try {
                if (isInstalled(app, model)) {
                    setState(model.id, ModelDownloadState.Ready(usedBytes(app, model)))
                    true
                } else {
                    downloadParts(app, model, showPromptProgress = true)
                }
            } finally {
                if (prompt.value?.modelId == model.id) {
                    prompt.value = null
                }
            }
        }
    }

    fun answer(ok: Boolean) {
        accepted = ok
        if (ok) {
            prompt.value = prompt.value?.copy(progress = 0f)
        } else {
            prompt.value = null
        }
        latch?.countDown()
    }

    private fun downloadParts(context: Context, model: Model, showPromptProgress: Boolean): Boolean {
        val missing = model.parts.filter { !File(context.filesDir, it.path).exists() }
        if (missing.isEmpty()) {
            setState(model.id, ModelDownloadState.Ready(usedBytes(context, model)))
            return true
        }

        cancelledIds.remove(model.id)
        declined.remove(model.id)
        if (model.id == whisper.id) {
            File(context.filesDir, "ggml-tiny.bin").delete()
        }

        val approxTotalBytes = model.megabytes.toLong() * 1_000_000L
        var doneBytes = usedBytes(context, model)
        var knownTotalBytes = approxTotalBytes
        setState(model.id, ModelDownloadState.Downloading(0f, doneBytes, knownTotalBytes))
        if (showPromptProgress) {
            prompt.value = Prompt(model.id, model.title, model.megabytes, 0f)
        }

        return try {
            missing.forEach { part ->
                if (model.id in cancelledIds) throw CancelledException()
                downloadSinglePart(
                    context = context,
                    modelId = model.id,
                    part = part,
                    onContentLength = { partLength ->
                        if (missing.size == 1 && partLength > 0L) {
                            knownTotalBytes = partLength
                        }
                    },
                    onBytes = { bytes ->
                        doneBytes += bytes
                        val denom = knownTotalBytes.coerceAtLeast(1L).toFloat()
                        val step = (doneBytes / denom).coerceIn(0f, 0.99f)
                        val prevState = _states.value[model.id] as? ModelDownloadState.Downloading
                        if (prevState == null || step - prevState.progress >= 0.01f) {
                            setState(model.id, ModelDownloadState.Downloading(step, doneBytes, knownTotalBytes))
                            if (showPromptProgress && prompt.value?.modelId == model.id) {
                                prompt.value = Prompt(model.id, model.title, model.megabytes, step)
                            }
                        }
                    },
                )
            }
            setState(model.id, ModelDownloadState.Ready(usedBytes(context, model)))
            true
        } catch (_: CancelledException) {
            setState(model.id, ModelDownloadState.NotDownloaded)
            false
        } catch (e: Throwable) {
            if (model.id in cancelledIds) {
                setState(model.id, ModelDownloadState.NotDownloaded)
            } else {
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "Gagal mengunduh model"
                setState(model.id, ModelDownloadState.Error(msg))
            }
            false
        } finally {
            cancelledIds.remove(model.id)
            activeConnections.remove(model.id)
            if (showPromptProgress && prompt.value?.modelId == model.id) {
                prompt.value = null
            }
        }
    }

    private fun downloadSinglePart(
        context: Context,
        modelId: String,
        part: Part,
        onContentLength: (Long) -> Unit,
        onBytes: (Int) -> Unit,
    ) {
        val target = File(context.filesDir, part.path)
        target.parentFile?.mkdirs()
        val temp = File(target.path + ".tmp")
        val connection = URL(part.url).openConnection() as HttpURLConnection
        connection.connectTimeout = 20_000
        connection.readTimeout = 30_000
        connection.instanceFollowRedirects = true
        activeConnections[modelId] = connection
        try {
            if (modelId in cancelledIds) throw CancelledException()
            val code = connection.responseCode
            check(code == HttpURLConnection.HTTP_OK) { "Unduhan gagal (HTTP $code)" }
            val len = connection.contentLengthLong
            if (len > 0L) onContentLength(len)

            val digest = MessageDigest.getInstance(part.algorithm)
            connection.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(1 shl 16)
                    while (true) {
                        if (modelId in cancelledIds) throw CancelledException()
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        digest.update(buffer, 0, n)
                        onBytes(n)
                    }
                }
            }
            if (modelId in cancelledIds) throw CancelledException()
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            check(hash == part.hash) { "Berkas model rusak, silakan coba lagi" }
            if (target.exists()) target.delete()
            check(temp.renameTo(target)) { "Gagal menyimpan berkas model" }
        } finally {
            activeConnections.remove(modelId, connection)
            temp.delete()
            runCatching { connection.disconnect() }
        }
    }

    private fun setState(modelId: String, state: ModelDownloadState) {
        _states.update { it + (modelId to state) }
    }

    private class CancelledException : RuntimeException("Unduhan dibatalkan")
}

fun formatModelSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024f * 1024f)
    return if (mb >= 10f) "${mb.toInt()} MB" else "%.1f MB".format(mb)
}

@Composable
fun ModelDownloadDialog() {
    val prompt by ModelStore.prompt.collectAsState()
    val current = prompt ?: return
    val progress = current.progress

    AlertDialog(
        onDismissRequest = { if (progress == null) ModelStore.answer(false) },
        containerColor = StudioSurfaceElevated,
        title = {
            Text(
                text = if (progress == null) "Unduh model AI?" else "Mengunduh ${current.title}",
                color = TextPrimary,
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            if (progress == null) {
                Text(
                    text = "${current.title} butuh model sekitar ${current.megabytes} MB. " +
                        "Cukup diunduh sekali; sebaiknya pakai Wi-Fi. Kamu juga bisa mengunduhnya lewat menu Pengaturan.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = SketchYellow,
                        trackColor = StudioOutline,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Menyimpan ke perangkat...",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = "${(progress * 100).toInt()}%",
                            color = SketchYellow,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (progress == null) {
                Button(
                    onClick = { ModelStore.answer(true) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SketchYellow,
                        contentColor = OnSketchYellow,
                    ),
                    modifier = Modifier.testTag("model_prompt_download_button"),
                ) {
                    Text("Unduh")
                }
            }
        },
        dismissButton = {
            if (progress == null) {
                TextButton(
                    onClick = { ModelStore.answer(false) },
                    modifier = Modifier.testTag("model_prompt_later_button"),
                ) {
                    Text("Nanti", color = TextSecondary)
                }
            } else {
                TextButton(
                    onClick = { ModelStore.cancel(current.modelId) },
                    modifier = Modifier.testTag("model_prompt_cancel_button"),
                ) {
                    Text("Batal", color = ElectricCoral)
                }
            }
        },
    )
}
