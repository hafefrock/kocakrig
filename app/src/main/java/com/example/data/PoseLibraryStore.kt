package com.example.data

import android.content.Context
import com.example.model.SavedPose
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Menyimpan library pose sebagai JSON di filesDir (tanpa mengubah skema Room). */
object PoseLibraryStore {
    private const val FILE_NAME = "saved_poses.json"

    private val moshi: Moshi by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    }

    private val listAdapter by lazy {
        val type = Types.newParameterizedType(List::class.java, SavedPose::class.java)
        moshi.adapter<List<SavedPose>>(type)
    }

    private fun storeFile(context: Context): File = File(context.filesDir, FILE_NAME)

    suspend fun loadAll(context: Context): List<SavedPose> = withContext(Dispatchers.IO) {
        val file = storeFile(context)
        if (!file.exists()) return@withContext emptyList()
        runCatching { listAdapter.fromJson(file.readText()).orEmpty() }.getOrDefault(emptyList())
    }

    suspend fun saveAll(context: Context, list: List<SavedPose>) = withContext(Dispatchers.IO) {
        runCatching { storeFile(context).writeText(listAdapter.toJson(list)) }
    }
}
