"""Patch sekali jalan: subtitle mengikuti waktu bicara. Menghapus dirinya sendiri."""
from pathlib import Path

J = "app/src/main/java/com/example/"


def sub(path, old, new, count=1):
    p = Path(path)
    s = p.read_text()
    assert s.count(old) == count, f"{path}: jangkar tidak cocok: {old!r}"
    p.write_text(s.replace(old, new))


cpp = "app/src/main/cpp/whisperjni.cpp"
sub(cpp, "params.no_timestamps = true;", """params.no_timestamps = false;
    params.token_timestamps = true;
    params.max_len = 28;  // potongan pendek, dipisah di batas kata
    params.split_on_word = true;""")
sub(cpp, "            text += whisper_full_get_segment_text(ctx, i);\n",
    """            // Tiap baris: awal, akhir (satuan 10 ms), teks
            text += std::to_string(whisper_full_get_segment_t0(ctx, i)) + "\\t";
            text += std::to_string(whisper_full_get_segment_t1(ctx, i)) + "\\t";
            text += whisper_full_get_segment_text(ctx, i);
            text += "\\n";
""")

kt = Path(J + "audio/Whisper.kt")
s = kt.read_text()
a = s.index("    /** Teks dari [audio]")
b = s.index("    /** whisper.cpp butuh")
s = s[:a] + '''    data class Line(val startMs: Long, val endMs: Long, val text: String)

    /** Potongan ucapan beserta waktunya; kosong jika gagal / tidak ada ucapan. */
    fun linesOf(context: Context, audio: File): List<Line> = try {
        System.loadLibrary("whisperjni")
        val pcm = decode(audio)
        val bytes = transcribe(model(context).absolutePath, pcm)
        parse(bytes?.toString(Charsets.UTF_8).orEmpty(), pcm)
    } catch (e: Throwable) {
        emptyList()
    }

    /** Waktu whisper sering ikut menghitung jeda, jadi dirapatkan ke bagian yang bersuara. */
    internal fun parse(raw: String, pcm: FloatArray): List<Line> {
        val step = RATE / 50 // 20 ms
        val loud = FloatArray(pcm.size / step) { f ->
            var sum = 0f
            for (i in f * step until (f + 1) * step) sum += pcm[i] * pcm[i]
            kotlin.math.sqrt(sum / step)
        }
        val threshold = (loud.maxOrNull() ?: 0f) * 0.15f
        // Buang penanda seperti [Musik] atau (tertawa)
        val marks = Regex("""\\[[^\\]]*]|\\([^)]*\\)""")
        return raw.lines().mapNotNull { row ->
            val part = row.split('\\t', limit = 3)
            if (part.size < 3) return@mapNotNull null
            val text = part[2].replace(marks, " ").replace(Regex("""\\s+"""), " ").trim()
            if (text.isEmpty()) return@mapNotNull null
            var start = (part[0].toLongOrNull() ?: return@mapNotNull null) * 10
            var end = (part[1].toLongOrNull() ?: return@mapNotNull null) * 10
            val first = (start / 20).toInt().coerceAtLeast(0)
            val last = (end / 20).toInt().coerceAtMost(loud.size) - 1
            val voiced = (first..last).filter { loud[it] > threshold }
            if (voiced.isNotEmpty()) {
                start = voiced.first() * 20L
                end = (voiced.last() + 1) * 20L
            }
            Line(start, end, text)
        }
    }

''' + s[b:]
kt.write_text(s)

Path(J + "ui/StudioSubtitleOps.kt").write_text('''package com.example.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.audio.Whisper
import com.example.model.SceneState
import com.example.model.TimelineCue
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private var transcribing = false

/** Awalan id cue buatan subtitle otomatis. */
internal const val SUBTITLE_CUE = "sub_"

private fun subtitleCue(timeMs: Long, text: String) =
    TimelineCue(id = SUBTITLE_CUE + UUID.randomUUID(), timeMs = timeMs, caption = text)

/** Pasang potongan teks sebagai cue; teks shot tetap utuh untuk lip-sync dan panel. */
private fun withSubtitles(scene: SceneState, lines: List<Whisper.Line>): SceneState {
    val others = scene.cues.filterNot { it.id.startsWith(SUBTITLE_CUE) }.map { it.copy(caption = null) }
    val subs = mutableListOf<TimelineCue>()
    if (lines.first().startMs > 0L) subs += subtitleCue(0L, "")
    lines.forEachIndexed { i, line ->
        subs += subtitleCue(line.startMs, line.text)
        // Jeda panjang: teks disembunyikan
        val next = lines.getOrNull(i + 1)?.startMs ?: scene.durationMs
        if (next - line.endMs > 600L) subs += subtitleCue(line.endMs + 200L, "")
    }
    return scene.copy(
        caption = lines.joinToString(" ") { it.text },
        cues = (others + subs).sortedBy { it.timeMs },
    )
}

/** Isi teks dialog shot aktif dari rekaman suaranya. */
fun StudioViewModel.autoSubtitle() {
    if (transcribing) return
    val scene = _uiState.value.activeScene
    val path = scene.audioPath ?: return
    transcribing = true
    _uiState.update { it.copy(statusToast = "Mengenali suara, tunggu...") }
    viewModelScope.launch {
        try {
            val lines = withContext(Dispatchers.IO) {
                Whisper.linesOf(getApplication<Application>(), File(path))
            }
            val now = _uiState.value.activeScene
            val message = when {
                lines.isEmpty() -> "Suara tidak bisa dikenali."
                now.id != scene.id || now.audioPath != path -> "Dibatalkan: shot atau suara berganti."
                else -> {
                    updateActiveScene { withSubtitles(it, lines) }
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

# Animasi teks mulai lagi di tiap potongan
sub(J + "model/StudioModels.kt", '    val caption: String = "",\n    val captionStyle: CaptionStyle = CaptionStyle(),\n    val characters',
    '    val caption: String = "",\n    @Transient val captionStartSec: Float = 0f,\n    val captionStyle: CaptionStyle = CaptionStyle(),\n    val characters')
ev = J + "rig/KeyframeEvaluator.kt"
sub(ev, "        var caption = scene.caption\n", "        var caption = scene.caption\n        var captionStart = 0f\n")
sub(ev, "            if (cue.caption != null) caption = cue.caption\n",
    """            if (cue.caption != null) {
                caption = cue.caption
                captionStart = if (cue.id.startsWith("sub_")) cue.timeMs / 1000f else 0f
            }
""")
sub(ev, "            caption = caption,\n", "            caption = caption,\n            captionStartSec = captionStart,\n")
sub(J + "rig/CharacterCanvasRenderer.kt", "                timeSec = captionTimeSec,\n",
    "                timeSec = (captionTimeSec - scene.captionStartSec).coerceAtLeast(0f),\n")

# Keyframe baru tidak boleh menimpa potongan subtitle dengan teks utuh
ops = J + "ui/StudioKeyframeOps.kt"
for name in ("sc", "snapshotScene"):
    sub(ops, f"caption = {name}.caption.ifBlank {{ null }},",
        f"caption = {name}.caption.ifBlank {{ null }}.takeIf {{ {name}.cues.none {{ it.id.startsWith(SUBTITLE_CUE) }} }},")

# Mengedit satu potongan: teks utuh disusun ulang dari semua potongan
sub(J + "ui/StudioSceneOps.kt", "    return sc.copy(caption = text, cues = updatedCues)\n",
    """    val isSubtitle = activeCueIdx != null && sc.cues[activeCueIdx].id.startsWith(SUBTITLE_CUE)
    val full = if (isSubtitle) {
        updatedCues.filter { it.id.startsWith(SUBTITLE_CUE) }.sortedBy { it.timeMs }
            .mapNotNull { it.caption?.ifBlank { null } }.joinToString(" ")
    } else text
    return sc.copy(caption = full, cues = updatedCues)
""")

sub("ROADMAP.md", "- [ ] **Auto-Subtitle Offline", "- [x] **Auto-Subtitle Offline")
sub("ROADMAP.md", " Waktu per ketukan bicara belum ada.\n",
    "\n  - [x] Tahap 2: teks bergantian mengikuti waktu bicara.\n")
with open("PENGUJIAN.md", "a") as f:
    f.write("- [ ] Subtitle berwaktu: rekam 'halo semua', diam 1 detik, 'apa kabar'; tekan **Teks otomatis dari suara**; dua potongan muncul bergantian, jeda kosong, sama di MP4.\n")

Path(__file__).unlink()
