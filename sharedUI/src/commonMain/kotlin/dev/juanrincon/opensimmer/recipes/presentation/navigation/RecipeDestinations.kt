package dev.juanrincon.opensimmer.recipes.presentation.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay

/** Where a category or tag was tapped: Back from the filtered list returns to it. */
@Serializable
data class RecipeTrailStop(
    val backStack: kotlin.collections.List<RecipeDestinations>,
    /** The cookbook that was open, which Undo reopens. */
    val cookbookId: String?,
)

@Serializable
sealed interface RecipeDestinations : NavKey {
    @Serializable
    data object List : RecipeDestinations

    @Serializable
    data class Detail(
        val recipeId: String,
        /** Shows the "Give it a quick look" card. */
        val justImported: Boolean = false,
        /** Shows the "This is your copy" message. */
        val justDuplicated: Boolean = false,
    ) : RecipeDestinations

    @Serializable
    data class Comments(val recipeId: String) : RecipeDestinations

    @Serializable
    data class Timeline(val recipeId: String) : RecipeDestinations

    @Serializable
    data class TimelineEdit(val recipeId: String, val eventId: String) : RecipeDestinations

    @Serializable
    data class Edit(
        val recipeId: String,
        /** Goes straight to matching the plain text ingredients to foods. */
        val startMatching: Boolean = false,
    ) : RecipeDestinations

    /** One way of importing. [jobId] opens an import that already exists, from its card. */
    @Serializable
    data class Import(
        val way: ImportWay,
        val url: String? = null,
        val jobId: String? = null,
        /** Starts with the link's page open on this device. */
        val openPage: Boolean = false,
    ) : RecipeDestinations

    /** How a list of links went. */
    @Serializable
    data class ImportReport(val reportId: String) : RecipeDestinations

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
