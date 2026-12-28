package dev.juanrincon.opensimmer.cookbooks.data.remote.dto

import dev.juanrincon.opensimmer.recipes.data.remote.dto.QueryFilterDto
import kotlinx.serialization.Serializable

/** `CookBookOut`. */
@Serializable
internal data class CookbookDto(
    val id: String,
    val name: String,
    val description: String = "",
    val slug: String? = null,
    val position: Int = 1,
    val public: Boolean = false,
    val queryFilterString: String = "",
    val groupId: String,
    val householdId: String,
    val queryFilter: QueryFilterDto = QueryFilterDto(),
    val household: CookbookHouseholdDto? = null,
)

@Serializable
internal data class CookbookHouseholdDto(
    val id: String,
    val name: String,
)

/**
 * `CookBookCreate`, also the body of `PUT /{id}`. No defaults: the shared Json omits default
 * values, and every field should reach the server.
 */
@Serializable
internal data class CookbookInDto(
    val name: String,
    val description: String,
    val position: Int,
    val public: Boolean,
    val queryFilterString: String,
)

/** `CookBookUpdate`, one row of the reorder `PUT` on the collection. */
@Serializable
internal data class CookbookUpdateDto(
    val id: String,
    val groupId: String,
    val householdId: String,
    val name: String,
    val description: String,
    val slug: String,
    val position: Int,
    val public: Boolean,
    val queryFilterString: String,
)

/** Only what a cover needs from a recipe summary. */
@Serializable
internal data class CoverRecipeDto(val id: String)

@Serializable
internal data class SelfHouseholdIdDto(val id: String)

/** Only the slug of `GET /api/groups/self`, for links into Mealie's web pages. */
@Serializable
internal data class SelfGroupSlugDto(val slug: String)
