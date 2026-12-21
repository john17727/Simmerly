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
    data class Edit(val recipeId: String) : RecipeDestinations

    @Serializable
    data object Search : RecipeDestinations

    @Serializable
    data class CookMode(val recipeId: String) : RecipeDestinations

    @Serializable
    data class Cookbook(val cookbookId: String) : RecipeDestinations

    /** All cookbooks; [reorder] opens it in reorder mode, from a cookbook's menu. */
    @Serializable
    data class Cookbooks(val reorder: Boolean = false) : RecipeDestinations

    @Serializable
    data class CookbookFilters(val cookbookId: String) : RecipeDestinations
}
