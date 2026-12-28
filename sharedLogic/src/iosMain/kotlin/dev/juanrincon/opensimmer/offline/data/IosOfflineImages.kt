package dev.juanrincon.opensimmer.offline.data

import dev.juanrincon.opensimmer.di.openSimmerKoin

/**
 * The offline copy of a recipe photo, for SwiftUI's image loader: the iOS side of the Compose
 * `OfflineImageMapper`. Any size of a recipe's main photo is served from its one saved copy.
 */
object IosOfflineImages {
    private val store: OfflinePhotoStore get() = openSimmerKoin.koin.get()

    /** The saved file's path for [url], or null to load it from the network. */
    fun localPath(url: String): String? = store.pathForUrl(url)

    /** [recipeId]'s saved photo, or null when none is on the device. */
    fun pathForRecipe(recipeId: String): String? = store.pathFor(recipeId)

    /** Reads which photos are on disk; once, at launch. */
    suspend fun load() = store.load()
}
