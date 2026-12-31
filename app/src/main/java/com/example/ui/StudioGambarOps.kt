package com.example.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.data.PropLibraryStore
import com.example.model.SavedPropItem
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

fun StudioViewModel.openGambar() {
    _uiState.update { it.copy(currentScreen = AppScreen.GAMBAR) }
}

fun StudioViewModel.showMessage(message: String) {
    _uiState.update { it.copy(statusToast = message) }
}

/** PNG dari layar Gambar masuk ke library Properti, siap dipakai di Studio. */
fun StudioViewModel.addDrawingProp(path: String) {
    var n = 1
    val used = _uiState.value.propLibrary.map { it.name }.toSet()
    while ("Gambar $n" in used) n++
    val item = SavedPropItem(name = "Gambar $n", path = path)
    _uiState.update {
        it.copy(propLibrary = listOf(item) + it.propLibrary, statusToast = "${item.name} masuk ke Properti di Studio")
    }
    viewModelScope.launch { PropLibraryStore.saveAll(getApplication<Application>(), _uiState.value.propLibrary) }
}
