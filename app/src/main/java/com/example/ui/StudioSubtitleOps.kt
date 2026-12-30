package com.example.ui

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
