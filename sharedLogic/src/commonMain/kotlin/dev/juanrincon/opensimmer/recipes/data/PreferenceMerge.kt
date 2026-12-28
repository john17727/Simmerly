package dev.juanrincon.opensimmer.recipes.data

import androidx.paging.PagingData
import androidx.paging.map
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.UserRecipePreferenceEntity
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Applies the user's own favorite flag and rating to every item. Paging sources only read
 * preferences when they load a page, so they are merged here, which keeps a list in step with
 * `user_recipe_preferences` without reloading any pages.
 */
internal fun Flow<PagingData<RecipeSummary>>.withPreferences(
    preferences: Flow<List<UserRecipePreferenceEntity>>,
): Flow<PagingData<RecipeSummary>> = combine(this, preferences) { recipes, prefs ->
    val preferenceById = prefs.associateBy { it.recipeId }
    recipes.map { recipe ->
        val preference = preferenceById[recipe.id]
        val isFavorite = preference?.isFavorite ?: false
        // Like the details screen: the user's own rating wins over the recipe's.
        val rating = preference?.rating ?: recipe.rating
        // Hand back the same instance when nothing changed, so a preference change for one
        // recipe leaves every other card equal (and skippable) instead of rebuilding them all.
        if (recipe.isFavorite == isFavorite && recipe.rating == rating) recipe
        else recipe.copy(isFavorite = isFavorite, rating = rating)
    }
}
