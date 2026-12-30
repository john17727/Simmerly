package dev.juanrincon.opensimmer.search.presentation.orbit

import dev.juanrincon.opensimmer.mealplan.domain.MealType
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import kotlinx.datetime.LocalDate

/** What a search looks through: the filter chips above the results. */
enum class SearchScope { All, Recipes, Lists, Items, MealPlan }

data class SearchState(
    val query: String = "",
    val scope: SearchScope = SearchScope.All,
    /** Everything that matches [query], whatever the [scope]. */
    val recipes: List<RecipeSummary> = emptyList(),
    val lists: List<ListResult> = emptyList(),
    val items: List<ItemResult> = emptyList(),
    val plans: List<PlanResult> = emptyList(),
    val recentRecipes: List<RecipeSummary> = emptyList(),
    val recentQueries: List<String> = emptyList(),
    /** The server hasn't answered yet; what's saved here is already in the results. */
    val isSearching: Boolean = false,
    /** The server didn't answer, so these are only what's saved on this device. */
    val isOffline: Boolean = false,
) {
    val isBlank: Boolean get() = query.isBlank()

    // What the current scope shows: everything of one kind, or the first few of each.
    val shownRecipes: List<RecipeSummary> get() = recipes.shownIn(SearchScope.Recipes)
    val shownLists: List<ListResult> get() = lists.shownIn(SearchScope.Lists)
    val shownItems: List<ItemResult> get() = items.shownIn(SearchScope.Items)
    val shownPlans: List<PlanResult> get() = plans.shownIn(SearchScope.MealPlan)

    /** Nothing in the current scope matches, and no answer is on its way. */
    val foundNothing: Boolean
        get() = !isBlank && !isSearching && shownRecipes.isEmpty() && shownLists.isEmpty() &&
            shownItems.isEmpty() && shownPlans.isEmpty()

    private fun <T> List<T>.shownIn(own: SearchScope): List<T> = when (scope) {
        own -> this
        SearchScope.All -> take(PREVIEW)
        else -> emptyList()
    }

    companion object {
        /** How many results of one kind show while searching everything; "See all" has the rest. */
        const val PREVIEW = 4
    }
}

data class ListResult(val id: String, val name: String, val itemCount: Int, val checkedCount: Int)

data class ItemResult(
    val id: String,
    val listId: String,
    val listName: String,
    /** "2 cups"; empty when there's no amount to show. */
    val quantity: String,
    val name: String,
    val checked: Boolean,
)

data class PlanResult(
    val id: Int,
    val date: LocalDate,
    /** Planned for any day of the week that starts on [date]. */
    val isWholeWeek: Boolean,
    val type: MealType,
    val title: String,
)
