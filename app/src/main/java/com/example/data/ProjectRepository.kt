package com.example.data

import com.example.model.ProjectData
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ProjectRepository(private val dao: StudioProjectDao) {
    private val moshi: Moshi = Moshi.Builder()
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
