package com.example.ui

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
