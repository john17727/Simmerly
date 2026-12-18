package dev.juanrincon.simmerly.cookbooks.presentation

import dev.juanrincon.simmerly.cookbooks.domain.Cookbook
import dev.juanrincon.simmerly.recipes.presentation.list.filters.FilterNames
import dev.juanrincon.simmerly.recipes.presentation.list.filters.FilterText

/** The words about cookbooks, shared by every platform. */
object CookbookText {

    /** "1 recipe", "12 recipes", or nothing while the count hasn't loaded. */
    fun recipeCount(count: Int?): String = when (count) {
        null -> ""
        1 -> "1 recipe"
        else -> "$count recipes"
    }

    /** The count, and whose it is when it's another household's. */
    fun meta(cookbook: Cookbook, withHousehold: Boolean = !cookbook.isMine): String =
        listOf(recipeCount(cookbook.total), cookbook.householdName.takeIf { withHousehold }.orEmpty())
            .filter { it.isNotEmpty() }
            .joinToString(" · ")

    /** The menu's subtitle: the count, and Public when it is. */
    fun menuMeta(cookbook: Cookbook): String =
        listOf(recipeCount(cookbook.total), if (cookbook.public) "Public" else "")
            .filter { it.isNotEmpty() }
            .joinToString(" · ")

    fun otherHouseholdNote(cookbook: Cookbook): String =
        "From ${cookbook.householdName}’s household. Only they can change it."

    /** What the cookbook shows, in words; a cookbook built in Mealie says so instead. */
    fun summary(cookbook: Cookbook, names: FilterNames): String =
        cookbook.filters?.let { FilterText.summary(it, names) }
            ?: "Set up in Mealie with filters Simmerly can’t show yet."

    /** "12 recipes would be in Quick dinners (now 9)." */
    fun filterComparison(count: Int?, name: String, now: Int?): String = when {
        count == null -> "Counting…"
        now == null -> "${recipeCount(count)} would be in $name."
        else -> "${recipeCount(count)} would be in $name (now $now)."
    }
}
