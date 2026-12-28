package dev.juanrincon.opensimmer.recipes.presentation.search.orbit

import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary

data class RecipeSearchState(
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val submittedQuery: String = "",
    val recipes: List<RecipeSummary> = emptyList(),
    val recentRecipes: List<RecipeSummary> = emptyList(),
    val recentQueries: List<String> = emptyList()
) {
    /** Recipes matching what's being typed. */
    val suggestions: List<RecipeSummary> get() = recipes.named(searchQuery)

    /** Recipes matching the submitted search. */
    val results: List<RecipeSummary> get() = recipes.named(submittedQuery)
}

private fun List<RecipeSummary>.named(query: String): List<RecipeSummary> =
    if (query.isEmpty()) emptyList() else filter { it.name.contains(query, ignoreCase = true) }
