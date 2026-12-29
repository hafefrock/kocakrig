package com.example.data

import com.example.model.BgmPreset
import com.example.model.ProjectData
import com.example.model.SfxPreset
import com.squareup.moshi.FromJson
import com.squareup.moshi.Moshi
import com.squareup.moshi.ToJson
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private object LegacyAudioEnumAdapters {
    @FromJson
    fun sfxPresetFromJson(value: String?): SfxPreset =
        SfxPreset.entries.firstOrNull { it.name == value } ?: SfxPreset.CUSTOM

    @ToJson
    fun sfxPresetToJson(value: SfxPreset): String = value.name

    @FromJson
    fun bgmPresetFromJson(value: String?): BgmPreset =
        BgmPreset.entries.firstOrNull { it.name == value } ?: BgmPreset.NONE

    @ToJson
    fun bgmPresetToJson(value: BgmPreset): String = value.name
}

class ProjectRepository(private val dao: StudioProjectDao) {
    private val moshi: Moshi = Moshi.Builder()
        .add(LegacyAudioEnumAdapters)
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val adapter = moshi.adapter(ProjectData::class.java)

    val allProjects: Flow<List<ProjectData>> = dao.observeAll().map { entities ->
        entities.mapNotNull { entity ->
            runCatching { adapter.fromJson(entity.jsonData) }.getOrNull()
        }
    }

    suspend fun saveProject(project: ProjectData) {
        val updated = project.copy(updatedAt = System.currentTimeMillis())
        val json = adapter.toJson(updated)
        dao.upsert(
            StudioProjectEntity(
                id = updated.id,
                name = updated.name,
                jsonData = json,
                updatedAt = updated.updatedAt,
            ),
        )
    }

    suspend fun deleteProject(id: String) {
        dao.deleteById(id)
    }
}
