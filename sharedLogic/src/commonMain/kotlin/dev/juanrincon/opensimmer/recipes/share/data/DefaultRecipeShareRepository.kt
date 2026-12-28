package dev.juanrincon.opensimmer.recipes.share.data

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensureNotNull
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.recipes.share.data.remote.RecipeShareNetworkClient
import dev.juanrincon.opensimmer.recipes.share.data.remote.ShareTokenCreateDto
import dev.juanrincon.opensimmer.recipes.share.data.remote.ShareTokenDto
import dev.juanrincon.opensimmer.recipes.share.domain.RecipeShareRepository
import dev.juanrincon.opensimmer.recipes.share.domain.ShareLink
import io.ktor.http.Url
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

internal class DefaultRecipeShareRepository(
    private val networkClient: RecipeShareNetworkClient,
    private val sessionDataStore: SessionDataStore,
    private val clock: Clock = Clock.System,
    private val zone: () -> TimeZone = { TimeZoneContext.System.currentTimeZone() },
) : RecipeShareRepository {

    override suspend fun links(recipeId: String): Either<RecipesError, List<ShareLink>> = either {
        val tokens = networkClient.getTokens(recipeId).mapLeft { RecipesError.FetchError }.bind()
        if (tokens.isEmpty()) return@either emptyList()
        val base = pagesBaseUrl().bind()
        val now = clock.now()
        tokens.mapNotNull { it.toLink(base) }
            .filter { it.expiresAt > now }
            .sortedByDescending { it.createdAt ?: Instant.DISTANT_PAST }
    }

    override suspend fun create(recipeId: String, lastDay: LocalDate): Either<RecipesError, ShareLink> = either {
        // Asked for first: failing after the link exists would leave one nobody was shown.
        val base = pagesBaseUrl().bind()
        val expiresAt = lastDay.plus(1, DateTimeUnit.DAY).atStartOfDayIn(zone()) - 1.seconds
        val token = networkClient.createToken(ShareTokenCreateDto(recipeId, expiresAt.toString()))
            .mapLeft { RecipesError.UpdateError }.bind()
        ensureNotNull(token.toLink(base)) { RecipesError.UpdateError }
    }

    override suspend fun turnOff(linkId: String): Either<RecipesError, Unit> =
        networkClient.deleteToken(linkId).mapLeft { RecipesError.DeleteError }

    override suspend fun serverHost(): String? =
        sessionDataStore.getServerAddress()?.let { address -> runCatching { Url(address).host }.getOrNull() }
            ?.takeIf { it.isNotBlank() }

    /** Where the group's shared pages live, as Mealie's web app writes it. */
    private suspend fun pagesBaseUrl(): Either<RecipesError, String> = either {
        val host = ensureNotNull(sessionDataStore.getServerAddress()) { RecipesError.FetchError }
        val group = networkClient.getSelfGroup().mapLeft { RecipesError.FetchError }.bind()
        "${host.trimEnd('/')}/g/${group.slug}/shared/r"
    }

    private fun ShareTokenDto.toLink(base: String): ShareLink? {
        val expires = expiresAt.toUtcInstant() ?: return null
        return ShareLink(id = id, url = "$base/$id", expiresAt = expires, createdAt = createdAt?.toUtcInstant())
    }
}

/** Mealie keeps UTC, but some versions leave the offset out. */
private fun String.toUtcInstant(): Instant? =
    runCatching { Instant.parse(this) }.recoverCatching { Instant.parse("${this}Z") }.getOrNull()
