package com.example.service

import android.content.Context
import com.example.data.model.EditorSettings
import com.example.data.model.VideoProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class ProjectStorageService(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val projectsFile: File get() = File(context.filesDir, "shav_projects.json")
    private val settingsFile: File get() = File(context.filesDir, "shav_settings.json")
    private val favoriteAudioFile: File get() = File(context.filesDir, "shav_favorite_audio.json")
    private val recentFontsFile: File get() = File(context.filesDir, "shav_recent_fonts.json")
    private val activeDraftIdFile: File get() = File(context.filesDir, "shav_active_draft_id.txt")

    suspend fun loadProjects(): List<VideoProject> = withContext(Dispatchers.IO) {
        if (!projectsFile.exists()) return@withContext emptyList()
        runCatching {
            json.decodeFromString<List<VideoProject>>(projectsFile.readText())
                .sortedByDescending { it.updatedAtMs }
        }.getOrDefault(emptyList())
    }

    suspend fun saveProjects(projects: List<VideoProject>) = withContext(Dispatchers.IO) {
        runCatching {
            val tmp = File(context.filesDir, "shav_projects.tmp")
            tmp.writeText(json.encodeToString(projects))
            tmp.renameTo(projectsFile)
        }
    }

    suspend fun saveProject(project: VideoProject) {
        val current = loadProjects().toMutableList()
        val index = current.indexOfFirst { it.id == project.id }
        if (index >= 0) {
            current[index] = project
        } else {
            current.add(0, project)
        }
        saveProjects(current.sortedByDescending { it.updatedAtMs })
    }

    suspend fun deleteProject(projectId: String) {
        val remaining = loadProjects().filterNot { it.id == projectId }
        saveProjects(remaining)
    }

    suspend fun loadSettings(): EditorSettings = withContext(Dispatchers.IO) {
        if (!settingsFile.exists()) return@withContext EditorSettings()
        runCatching {
            json.decodeFromString<EditorSettings>(settingsFile.readText())
        }.getOrDefault(EditorSettings())
    }

    suspend fun saveSettings(settings: EditorSettings) = withContext(Dispatchers.IO) {
        runCatching {
            settingsFile.writeText(json.encodeToString(settings))
        }
    }

    suspend fun loadFavoriteAudioIds(): Set<String> = withContext(Dispatchers.IO) {
        if (!favoriteAudioFile.exists()) return@withContext emptySet()
        runCatching {
            json.decodeFromString<List<String>>(favoriteAudioFile.readText()).toSet()
        }.getOrDefault(emptySet())
    }

    suspend fun saveFavoriteAudioIds(ids: Set<String>) = withContext(Dispatchers.IO) {
        runCatching {
            favoriteAudioFile.writeText(json.encodeToString(ids.toList()))
        }
    }

    suspend fun loadRecentFonts(): List<String> = withContext(Dispatchers.IO) {
        if (!recentFontsFile.exists()) return@withContext emptyList()
        runCatching {
            json.decodeFromString<List<String>>(recentFontsFile.readText())
        }.getOrDefault(emptyList())
    }

    suspend fun saveRecentFonts(fonts: List<String>) = withContext(Dispatchers.IO) {
        runCatching {
            recentFontsFile.writeText(json.encodeToString(fonts.distinct().take(12)))
        }
    }

    suspend fun setActiveDraftId(projectId: String?) = withContext(Dispatchers.IO) {
        runCatching {
            if (projectId == null) {
                activeDraftIdFile.delete()
            } else {
                activeDraftIdFile.writeText(projectId)
            }
        }
    }

    suspend fun getActiveDraftId(): String? = withContext(Dispatchers.IO) {
        if (!activeDraftIdFile.exists()) return@withContext null
        runCatching { activeDraftIdFile.readText().trim().ifBlank { null } }.getOrNull()
    }
}
