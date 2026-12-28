package dev.juanrincon.opensimmer.core.presentation.images

import coil3.Uri
import coil3.map.Mapper
import coil3.request.Options
import coil3.toUri
import dev.juanrincon.opensimmer.offline.data.OfflinePhotoStore

/**
 * Serves a recipe photo from its offline copy when there is one, whichever size was asked for,
 * so saved recipes show their photos without a connection. Other images pass through unchanged.
 */
class OfflineImageMapper(private val store: OfflinePhotoStore) : Mapper<String, Uri> {
    override fun map(data: String, options: Options): Uri? {
        val path = store.pathForUrl(data) ?: return null
        return "file://$path".toUri()
    }
}
