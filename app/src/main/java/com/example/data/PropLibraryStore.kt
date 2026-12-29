package com.example.data

import android.content.Context
import com.example.model.SavedPropItem
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Persists user-imported PNG/image stage props locally inside filesDir
 * so imported props are saved automatically and reusable across shots and projects.
 */
object PropLibraryStore {
    private const val FILE_NAME = "prop_library.json"

    private val moshi: Moshi by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    }

    private val listAdapter by lazy {
        val type = Types.newParameterizedType(List::class.java, SavedPropItem::class.java)
        moshi.adapter<List<SavedPropItem>>(type)
    }

    private fun storeFile(context: Context): File = File(context.filesDir, FILE_NAME)

    suspend fun loadAll(context: Context): List<SavedPropItem> = withContext(Dispatchers.IO) {
        val file = storeFile(context)
        if (!file.exists()) return@withContext emptyList()
        val parsed = runCatching {
            listAdapter.fromJson(file.readText()).orEmpty()
        }.getOrDefault(emptyList())
        val valid = parsed.filter { File(it.path).exists() }
        if (valid.size != parsed.size) {
            runCatching { file.writeText(listAdapter.toJson(valid)) }
        }
        valid
    }

    suspend fun saveAll(context: Context, list: List<SavedPropItem>) = withContext(Dispatchers.IO) {
        runCatching {
            storeFile(context).writeText(listAdapter.toJson(list))
        }
    }

    suspend fun deletePropFile(path: String) = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(path)
            if (f.exists()) f.delete()
        }
    }
}
