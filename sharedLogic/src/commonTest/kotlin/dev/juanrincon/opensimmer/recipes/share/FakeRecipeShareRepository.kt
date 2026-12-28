package dev.juanrincon.opensimmer.recipes.share

import arrow.core.Either
import arrow.core.right
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.recipes.share.domain.RecipeShareRepository
import dev.juanrincon.opensimmer.recipes.share.domain.ShareLink
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

class FakeRecipeShareRepository : RecipeShareRepository {
    var linksResult: Either<RecipesError, List<ShareLink>> = emptyList<ShareLink>().right()
    var createResult: Either<RecipesError, ShareLink> = aShareLink("new").right()
    var turnOffResult: Either<RecipesError, Unit> = Unit.right()
    var host: String? = "mealie.example.com"
    val createdUntil = mutableListOf<LocalDate>()
    val turnedOff = mutableListOf<String>()

    override suspend fun links(recipeId: String) = linksResult

    override suspend fun create(recipeId: String, lastDay: LocalDate): Either<RecipesError, ShareLink> {
        createdUntil += lastDay
        return createResult
    }

    override suspend fun turnOff(linkId: String): Either<RecipesError, Unit> {
        turnedOff += linkId
        return turnOffResult
    }

    override suspend fun serverHost(): String? = host
}

fun aShareLink(id: String) = ShareLink(
    id = id,
    url = "https://mealie.example.com/g/home/shared/r/$id",
    expiresAt = Instant.parse("2027-01-22T23:59:59Z"),
    createdAt = Instant.parse("2026-11-30T10:00:00Z"),
)
