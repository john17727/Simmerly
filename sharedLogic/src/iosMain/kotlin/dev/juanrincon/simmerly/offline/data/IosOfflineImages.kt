package dev.juanrincon.simmerly.offline.data

import dev.juanrincon.simmerly.di.simmerlyKoin

/**
 * The offline copy of a recipe photo, for SwiftUI's image loader: the iOS side of the Compose
 * `OfflineImageMapper`. Any size of a recipe's main photo is served from its one saved copy.
 */
object IosOfflineImages {
    private val store: OfflinePhotoStore get() = simmerlyKoin.koin.get()

    /** `…/api/media/recipes/{id}/images/{original|min-original}.webp`, not timeline photos. */
    private val RECIPE_IMAGE = Regex("""/api/media/recipes/([^/]+)/images/[^/]+\.webp$""")

    /** The saved file's path for [url], or null to load it from the network. */
    fun localPath(url: String): String? {
        val recipeId = RECIPE_IMAGE.find(url)?.groupValues?.get(1) ?: return null
        return store.pathFor(recipeId)
    }

    /** [recipeId]'s saved photo, or null when none is on the device. */
    fun pathForRecipe(recipeId: String): String? = store.pathFor(recipeId)

    /** Reads which photos are on disk; once, at launch. */
    suspend fun load() = store.load()
}
