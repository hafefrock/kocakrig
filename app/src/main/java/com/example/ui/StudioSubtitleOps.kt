package com.example.ui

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
