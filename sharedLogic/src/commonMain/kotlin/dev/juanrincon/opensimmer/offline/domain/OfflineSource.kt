package dev.juanrincon.opensimmer.offline.domain

import arrow.core.Either
import dev.juanrincon.opensimmer.settings.domain.OfflinePhotos
import kotlin.time.Instant

/** A recipe on the server and when it last changed, for deciding what to download again. */
data class ServerRecipe(val id: String, val updatedAt: Instant)

/** Everything a sync needs from the server, kept behind one seam so the sync is easy to test. */
interface OfflineSource {
    suspend fun signedIn(): Boolean

    /** Every recipe on the server. */
    suspend fun serverRecipes(): Either<Unit, List<ServerRecipe>>

    /** How many recipes the server has, for the "All recipes" estimate. */
    suspend fun serverRecipeCount(): Either<Unit, Int>

    /**
     * Recipes planned in this week and next plus favorites, refreshed from the server first when
     * [refresh] (falling back to what is cached when that fails).
     */
    suspend fun plannedAndFavorites(refresh: Boolean): Set<String>

    /** Downloads a recipe's details into the local database. Returns their size in bytes. */
    suspend fun downloadDetails(recipeId: String): Either<Unit, Long>

    /** What names [recipeId]'s current photo, from the local database; a new photo changes it. */
    suspend fun photoKey(recipeId: String): String?

    /** Downloads a recipe's main photo in [size]. Right(null) when the recipe has no photo. */
    suspend fun downloadPhoto(recipeId: String, size: OfflinePhotos): Either<Unit, ByteArray?>
}
