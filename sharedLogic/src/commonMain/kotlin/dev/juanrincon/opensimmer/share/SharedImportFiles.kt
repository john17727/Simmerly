package dev.juanrincon.opensimmer.share

import dev.juanrincon.opensimmer.recipes.imports.data.local.RecipeImportDao
import dev.juanrincon.opensimmer.recipes.imports.data.local.RecipeImportEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM

/**
 * Link imports as files in a folder that the app and its share extension can both open, one each.
 * The extension keeps its unfinished imports here in place of a database, and the app moves them
 * into its own. Files, because a database shared between two processes gets an app killed when it's
 * suspended with the file locked.
 */
internal class SharedImportFiles(directory: String) : RecipeImportDao {

    private val folder: Path = directory.toPath()
    private val files = FileSystem.SYSTEM
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun getAll(): List<RecipeImportEntity> = withContext(Dispatchers.IO) {
        files.listOrNull(folder).orEmpty().filter { it.name.endsWith(SUFFIX) }.mapNotNull { path ->
            runCatching { json.decodeFromString<Row>(files.read(path) { readUtf8() }).toEntity() }.getOrNull()
        }.sortedByDescending { it.startedAt }
    }

    override suspend fun upsert(entity: RecipeImportEntity): Unit = withContext(Dispatchers.IO) {
        files.createDirectories(folder)
        // Moved into place whole: the other process never reads half a file.
        val draft = folder / "${entity.id}.tmp"
        files.write(draft) { writeUtf8(json.encodeToString(Row(entity))) }
        files.atomicMove(draft, path(entity.id))
    }

    override suspend fun delete(id: String): Unit = withContext(Dispatchers.IO) {
        files.delete(path(id), mustExist = false)
    }

    private fun path(id: String) = folder / "$id$SUFFIX"

    @Serializable
    private data class Row(
        val id: String,
        val status: String,
        val links: String,
        val includeTags: Boolean,
        val includeCategories: Boolean,
        val error: String?,
        val startedAt: Long,
        val serverStartedAt: Long?,
    ) {
        constructor(entity: RecipeImportEntity) : this(
            entity.id, entity.status, entity.links, entity.includeTags, entity.includeCategories,
            entity.error, entity.startedAt, entity.serverStartedAt,
        )

        fun toEntity() = RecipeImportEntity(
            id, status, links, includeTags, includeCategories, reportId = null, error, startedAt, serverStartedAt,
        )
    }

    private companion object {
        const val SUFFIX = ".json"
    }
}
