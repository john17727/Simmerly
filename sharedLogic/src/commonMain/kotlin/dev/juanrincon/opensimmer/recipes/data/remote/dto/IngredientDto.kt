package dev.juanrincon.opensimmer.recipes.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class IngredientDto(
    val quantity: Double?,
    val unit: UnitDto?,
    val food: FoodDto?,
    val note: String?,
    val display: String,
    val title: String?,
    val originalText: String?,
    val referenceId: String,
    val substitutions: List<SubstitutionDto>? = null,
    val referencedRecipe: ReferencedRecipeDto? = null,
)

@Serializable
internal data class SubstitutionDto(
    val substituteFoodId: String? = null,
    val note: String? = null,
    val substituteFood: SubstituteFoodDto? = null,
)

@Serializable
internal data class SubstituteFoodDto(val id: String, val name: String)

/** The recipe an ingredient stands for. */
@Serializable
internal data class ReferencedRecipeDto(val name: String? = null)
