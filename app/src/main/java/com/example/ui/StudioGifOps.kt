package com.example.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.export.GifExporter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

fun StudioViewModel.exportGif() {
    if (_uiState.value.isPlaying) stopPlayback()
    _uiState.update { it.copy(showExportOptionsDialog = false, exportState = ExportUiState.Running(0f)) }
    viewModelScope.launch {
        GifExporter.exportProjectGif(
            context = getApplication<Application>(),
            project = _uiState.value.project,
            onProgress = { p -> _uiState.update { it.copy(exportState = ExportUiState.Running(p)) } },
        ).fold(
            onSuccess = { out -> _uiState.update { it.copy(exportState = ExportUiState.Success(out)) } },
            onFailure = { err -> _uiState.update { it.copy(exportState = ExportUiState.Error(err.message ?: "Gagal ekspor GIF")) } },
        )
    }
}
