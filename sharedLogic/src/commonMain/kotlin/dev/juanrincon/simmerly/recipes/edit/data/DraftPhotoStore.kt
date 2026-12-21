package dev.juanrincon.simmerly.recipes.edit.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray

/**
 * Photos picked in the recipe editor, kept on disk until Save uploads them so a draft's photo
 * survives the app closing. One file per recipe: `<directory>/<recipeId>.<extension>`.
 */
open class DraftPhotoStore(directory: String) {
    private val dir = Path(directory)

    /** Writes [bytes] as [recipeId]'s pending photo, replacing any older one. Returns its path. */
    open suspend fun write(recipeId: String, bytes: ByteArray, extension: String): String = withContext(Dispatchers.IO) {
        SystemFileSystem.createDirectories(dir)
        deleteFiles(recipeId)
        val target = Path(dir, "$recipeId.$extension")
        SystemFileSystem.sink(target).buffered().use { it.write(bytes) }
        target.toString()
    }

    open suspend fun read(path: String): ByteArray? = withContext(Dispatchers.IO) {
        val p = Path(path)
        if (!SystemFileSystem.exists(p)) null else SystemFileSystem.source(p).buffered().use { it.readByteArray() }
    }

    open suspend fun delete(recipeId: String) = withContext(Dispatchers.IO) { deleteFiles(recipeId) }

    private fun deleteFiles(recipeId: String) {
        if (!SystemFileSystem.exists(dir)) return
        SystemFileSystem.list(dir)
            .filter { it.name.substringBeforeLast('.') == recipeId }
            .forEach { SystemFileSystem.delete(it, mustExist = false) }
    }
}
