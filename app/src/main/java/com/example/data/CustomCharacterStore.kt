package com.example.data

import android.content.Context
import com.example.model.CustomCharacterTemplate
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Persists user-created custom character templates locally as JSON inside filesDir
 * so they remain reusable across all projects without altering the Room schema.
 */
object CustomCharacterStore {
    private const val FILE_NAME = "custom_characters.json"

    private val moshi: Moshi by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    }

    private val listAdapter by lazy {
        val type = Types.newParameterizedType(List::class.java, CustomCharacterTemplate::class.java)
        moshi.adapter<List<CustomCharacterTemplate>>(type)
    }

    private fun storeFile(context: Context): File = File(context.filesDir, FILE_NAME)

    suspend fun loadAll(context: Context): List<CustomCharacterTemplate> = withContext(Dispatchers.IO) {
        val file = storeFile(context)
        val saved = if (file.exists()) {
            // File rusak jangan ditimpa
            runCatching { listAdapter.fromJson(file.readText()).orEmpty() }
                .getOrElse { return@withContext builtinCharacters() }
        } else {
            emptyList()
        }
        // Tokoh bawaan selalu ada; versi yang sudah diedit pengguna dipakai kalau ada.
        val ids = saved.map { it.id }.toSet()
        saved + builtinCharacters().filterNot { it.id in ids }
    }

    suspend fun saveAll(context: Context, list: List<CustomCharacterTemplate>) = withContext(Dispatchers.IO) {
        runCatching {
            val file = storeFile(context)
            file.writeText(listAdapter.toJson(list))
        }
    }
}
