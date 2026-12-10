package dev.juanrincon.simmerly.core.presentation.images

import coil3.Uri
import coil3.map.Mapper
import coil3.request.Options
import coil3.toUri
import dev.juanrincon.simmerly.offline.data.OfflinePhotoStore

/**
 * Serves a recipe photo from its offline copy when there is one, whichever size was asked for,
 * so saved recipes show their photos without a connection. Other images pass through unchanged.
 */
class OfflineImageMapper(private val store: OfflinePhotoStore) : Mapper<String, Uri> {
    override fun map(data: String, options: Options): Uri? {
        val recipeId = RECIPE_IMAGE.find(data)?.groupValues?.get(1) ?: return null
        val path = store.pathFor(recipeId) ?: return null
        return "file://$path".toUri()
    }

    private companion object {
        /** `…/api/media/recipes/{id}/images/{original|min-original}.webp`, not timeline photos. */
        val RECIPE_IMAGE = Regex("""/api/media/recipes/([^/]+)/images/[^/]+\.webp$""")
    }
}
