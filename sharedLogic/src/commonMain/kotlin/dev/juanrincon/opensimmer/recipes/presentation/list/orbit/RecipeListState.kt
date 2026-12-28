package dev.juanrincon.opensimmer.recipes.presentation.list.orbit

import dev.juanrincon.opensimmer.recipes.domain.query.FilterAtom
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQuery
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcutSettings
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.FilterNames

data class RecipeListState(
    val searchQuery: String = "",
    /** Filters and sort for the list. The default query is the plain, unfiltered list. */
    val query: RecipeQuery = RecipeQuery(),
    /** How many recipes [query] matches; null until counted, or while nothing is filtered. */
    val resultCount: Int? = null,
    /** How many recipes there are in all, for "N of M recipes". */
    val libraryCount: Int? = null,
    /** The server couldn't be asked, so filters run over the recipes on this device. */
    val offline: Boolean = false,
    /** When nothing matches: filters to give up, the ones that bring back the most first. */
    val suggestions: List<LoosenSuggestion> = emptyList(),
    /** Categories, tags and tools for the pickers. Ingredients are searched: see [foodSearch]. */
    val organizers: Map<OrganizerGroup, List<Organizer>> = emptyMap(),
    /** Names of the ingredients picked so far, which aren't kept on the device. */
    val foodNames: Map<String, String> = emptyMap(),
    val foodSearch: FoodSearch = FoodSearch(),
    /** People in the household, for "Added by". */
    val members: List<Organizer> = emptyList(),
    val shortcuts: RecipeShortcutSettings = RecipeShortcutSettings(),
    val isSavingCookbook: Boolean = false,
) : FilterNames {
    val filters: RecipeFilters get() = query.filters

    override fun organizer(group: OrganizerGroup, id: String): String =
        if (group == OrganizerGroup.Foods) foodNames[id].orEmpty()
        else organizers[group]?.firstOrNull { it.id == id }?.name.orEmpty()

    override fun member(userId: String): String = members.firstOrNull { it.id == userId }?.name.orEmpty()
}

/** A "loosen" choice on the no-matches screen: drop [atom] and get [count] recipes back. */
data class LoosenSuggestion(val atom: FilterAtom, val count: Int, val filters: RecipeFilters)

/** The ingredient picker's server search. */
data class FoodSearch(
    val query: String = "",
    val results: List<Organizer> = emptyList(),
    val isLoading: Boolean = false,
    val failed: Boolean = false,
)
