package com.example.data.db

import com.example.data.model.DawJsonCodec
import com.example.data.model.DawProject
import com.example.data.model.GenrePresets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

data class ProjectSummary(
    val id: String,
    val name: String,
    val genre: String,
    val bpm: Int,
    val updatedAt: Long,
    val isAutosave: Boolean
)

class ProjectRepository(private val dao: ProjectDao) {

    val projects: Flow<List<ProjectSummary>> = dao.observeAllProjects().map { list ->
        list.map {
            ProjectSummary(
                id = it.id,
                name = it.name,
                genre = it.genre,
                bpm = it.bpm,
                updatedAt = it.updatedAt,
                isAutosave = it.isAutosave
            )
        }
    }

    suspend fun saveProject(project: DawProject, isAutosave: Boolean = false) {
        val stamped = project.copy(updatedAt = System.currentTimeMillis())
        val entity = ProjectEntity(
            id = stamped.id,
            name = stamped.name,
            genre = stamped.genre.title,
            bpm = stamped.bpm,
            jsonData = DawJsonCodec.encode(stamped),
            updatedAt = stamped.updatedAt,
            isAutosave = isAutosave
        )
        dao.upsertProject(entity)
    }

    suspend fun loadProject(id: String): DawProject? {
        val entity = dao.getProjectById(id) ?: return null
        return runCatching { DawJsonCodec.decode(entity.jsonData) }.getOrNull()
    }

    suspend fun loadLatestOrCreateStarter(): DawProject {
        val latest = dao.getLatestProject()
        if (latest != null) {
            val decoded = runCatching { DawJsonCodec.decode(latest.jsonData) }.getOrNull()
            if (decoded != null) return decoded
        }
        val empty = GenrePresets.createEmptyProject("My First Project")
        saveProject(empty, isAutosave = false)
        return empty
    }

    suspend fun loadOrCreateEmpty(): DawProject {
        val latest = dao.getLatestProject()
        if (latest != null) {
            val decoded = runCatching { DawJsonCodec.decode(latest.jsonData) }.getOrNull()
            if (decoded != null) return decoded
        }
        val empty = GenrePresets.createEmptyProject("Untitled Project")
        saveProject(empty, isAutosave = false)
        return empty
    }

    suspend fun duplicateProject(id: String): DawProject? {
        val original = loadProject(id) ?: return null
        val copy = original.copy(
            id = UUID.randomUUID().toString(),
            name = "${original.name} (Copy)",
            updatedAt = System.currentTimeMillis()
        )
        saveProject(copy)
        return copy
    }

    suspend fun renameProject(id: String, newName: String): DawProject? {
        val original = loadProject(id) ?: return null
        val renamed = original.copy(name = newName.trim().ifBlank { original.name }, updatedAt = System.currentTimeMillis())
        saveProject(renamed)
        return renamed
    }

    suspend fun deleteProject(id: String) {
        dao.deleteProjectById(id)
    }

    suspend fun importJson(json: String): DawProject? {
        val decoded = runCatching { DawJsonCodec.decode(json) }.getOrNull() ?: return null
        val fresh = decoded.copy(id = UUID.randomUUID().toString(), updatedAt = System.currentTimeMillis())
        saveProject(fresh)
        return fresh
    }
}
