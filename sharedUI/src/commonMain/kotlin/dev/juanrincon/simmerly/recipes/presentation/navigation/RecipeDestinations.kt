package dev.juanrincon.simmerly.recipes.presentation.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface RecipeDestinations : NavKey {
    @Serializable
    data object List : RecipeDestinations

    @Serializable
    data class Detail(val recipeId: String) : RecipeDestinations

    @Serializable
    data class Comments(val recipeId: String) : RecipeDestinations

    @Serializable
    data class Timeline(val recipeId: String) : RecipeDestinations

    @Serializable
    data class TimelineEdit(val recipeId: String, val eventId: String) : RecipeDestinations

    @Serializable
    data object Search : RecipeDestinations

    @Serializable
    data class CookMode(val recipeId: String) : RecipeDestinations
}

/** The Recipes back stack that shows [recipeId]: the list with the recipe on top, as tapping it would. */
fun recipeDetailStack(recipeId: String): List<NavKey> =
    listOf(RecipeDestinations.List, RecipeDestinations.Detail(recipeId))
