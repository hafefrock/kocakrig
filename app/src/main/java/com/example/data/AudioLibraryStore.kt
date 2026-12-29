package com.example.data

import android.content.Context
import com.example.model.SavedAudioItem
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Persists user-imported SFX and BGM audio items locally as JSON inside filesDir
 * so imported audio files are saved automatically and reusable across all projects.
 */
object AudioLibraryStore {
    private const val FILE_NAME = "audio_library.json"

    private val moshi: Moshi by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    }

    private val listAdapter by lazy {
        val type = Types.newParameterizedType(List::class.java, SavedAudioItem::class.java)
        moshi.adapter<List<SavedAudioItem>>(type)
    }

    private fun storeFile(context: Context): File = File(context.filesDir, FILE_NAME)

    suspend fun loadAll(context: Context): List<SavedAudioItem> = withContext(Dispatchers.IO) {
        val file = storeFile(context)
        if (!file.exists()) return@withContext emptyList()
        val parsed = runCatching {
            listAdapter.fromJson(file.readText()).orEmpty()
        }.getOrDefault(emptyList())
        // Drop entries whose underlying file was removed externally
        val valid = parsed.filter { File(it.path).exists() }
        if (valid.size != parsed.size) {
            runCatching { file.writeText(listAdapter.toJson(valid)) }
        }
        valid
    }

    suspend fun saveAll(context: Context, list: List<SavedAudioItem>) = withContext(Dispatchers.IO) {
        runCatching {
            storeFile(context).writeText(listAdapter.toJson(list))
        }
    }

    suspend fun deleteAudioFile(path: String) = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(path)
            if (f.exists()) f.delete()
        }
    }

    suspend fun cleanupLegacySynthAssets(context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "audio_assets")
            if (dir.exists()) dir.deleteRecursively()
        }
    }
}
