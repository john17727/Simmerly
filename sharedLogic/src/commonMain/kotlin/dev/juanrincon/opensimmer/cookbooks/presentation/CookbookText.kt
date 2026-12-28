package dev.juanrincon.opensimmer.cookbooks.presentation

import dev.juanrincon.opensimmer.cookbooks.domain.Cookbook
import dev.juanrincon.opensimmer.core.presentation.PluralKey
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asUiText
import dev.juanrincon.opensimmer.core.presentation.joined
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.FilterNames
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.FilterText

/** The words about cookbooks, shared by every platform. */
object CookbookText {

    /** "1 recipe", "12 recipes", or nothing while the count hasn't loaded. */
    fun recipeCount(count: Int?): UiText =
        if (count == null) UiText.Dynamic("") else UiText.Plural(PluralKey.RecipeCount, count)

    /** The count, and whose it is when it's another household's. */
    fun meta(cookbook: Cookbook, withHousehold: Boolean = !cookbook.isMine): UiText = listOfNotNull(
        cookbook.total?.let(::recipeCount),
        cookbook.householdName.takeIf { withHousehold && it.isNotEmpty() }?.asUiText(),
    ).joined(" · ")

    /** The menu's subtitle: the count, and Public when it is. */
    @Suppress("unused") // Used from Swift
    fun menuMeta(cookbook: Cookbook): UiText = listOfNotNull(
        cookbook.total?.let(::recipeCount),
        if (cookbook.public) uiText(StringKey.CookbookPublic) else null,
    ).joined(" · ")

    fun otherHouseholdNote(cookbook: Cookbook): UiText =
        uiText(StringKey.CookbookOtherHousehold, cookbook.householdName)

    /** What the cookbook shows, in words; a cookbook built in Mealie says so instead. */
    fun summary(cookbook: Cookbook, names: FilterNames): UiText =
        cookbook.filters?.let { FilterText.summary(it, names) } ?: uiText(StringKey.CookbookSetUpInMealie)

    /** "12 recipes would be in Quick dinners (now 9)." */
    fun filterComparison(count: Int?, name: String, now: Int?): UiText = when {
        count == null -> uiText(StringKey.CookbookCounting)
        now == null -> uiText(StringKey.CookbookWouldHold, recipeCount(count), name)
        else -> uiText(StringKey.CookbookWouldHoldNow, recipeCount(count), name, now)
    }
}
