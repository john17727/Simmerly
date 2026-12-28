package dev.juanrincon.opensimmer.recipes.share.domain

import arrow.core.Either
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** A public page for one recipe, which anyone who has [url] can open until [expiresAt]. */
data class ShareLink(
    val id: String,
    val url: String,
    val expiresAt: Instant,
    val createdAt: Instant?,
)

/** Links to a recipe that work without an account. They live only on the server, so nothing is cached. */
interface RecipeShareRepository {
    /** The recipe's links that still work, newest first. Includes ones other people in the group made. */
    suspend fun links(recipeId: String): Either<RecipesError, List<ShareLink>>

    /** Makes a link that works through the end of [lastDay], local time. */
    suspend fun create(recipeId: String, lastDay: LocalDate): Either<RecipesError, ShareLink>

    /** Stops a link for good. */
    suspend fun turnOff(linkId: String): Either<RecipesError, Unit>

    /** The server's host as people would see it in a link, or null when not signed in. */
    suspend fun serverHost(): String?
}
