package dev.juanrincon.opensimmer.recipes.presentation.list.filters

import dev.juanrincon.opensimmer.core.presentation.PluralKey
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asUiText
import dev.juanrincon.opensimmer.core.presentation.joined
import dev.juanrincon.opensimmer.core.presentation.joinedWords
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.recipes.domain.query.FilterAtom
import dev.juanrincon.opensimmer.recipes.domain.query.LastMadeFilter
import dev.juanrincon.opensimmer.recipes.domain.query.MinRating
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerFilter
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.recipes.domain.query.ReadyIn
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcut
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSort
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSortKey
import dev.juanrincon.opensimmer.recipes.domain.query.ShortcutKeys
import dev.juanrincon.opensimmer.recipes.domain.query.get
import kotlin.math.roundToInt
import kotlin.time.Instant

/** Names for ids: organizers by group, and people for "Added by". Unknown ids give "". */
interface FilterNames {
    fun organizer(group: OrganizerGroup, id: String): String
    fun member(userId: String): String
}

/** The words on the rail and the Sort and Filters sheets, shared by every platform. */
object FilterText {

    fun readyIn(value: ReadyIn): UiText = when (value) {
        ReadyIn.Any -> uiText(StringKey.FilterAnyTime)
        ReadyIn.Within15 -> uiText(StringKey.FilterWithin15Minutes)
        ReadyIn.Within30 -> uiText(StringKey.FilterWithin30Minutes)
        ReadyIn.Within60 -> uiText(StringKey.FilterWithinAnHour)
        ReadyIn.OverAnHour -> uiText(StringKey.FilterOverAnHour)
    }

    fun rating(value: MinRating): UiText = when (value) {
        MinRating.Any -> uiText(StringKey.FilterAnyRating)
        MinRating.Three -> uiText(StringKey.FilterThreeStars)
        MinRating.Four -> uiText(StringKey.FilterFourStars)
        MinRating.Five -> uiText(StringKey.FilterFiveStars)
    }

    fun lastMade(value: LastMadeFilter): UiText = when (value) {
        LastMadeFilter.Any -> uiText(StringKey.FilterAnyTime)
        LastMadeFilter.Never -> uiText(StringKey.FilterNeverMade)
        LastMadeFilter.NotInTheLastMonth -> uiText(StringKey.FilterNotInTheLastMonth)
    }

    fun groupTitle(group: OrganizerGroup): UiText = when (group) {
        OrganizerGroup.Categories -> uiText(StringKey.FilterCategories)
        OrganizerGroup.Foods -> uiText(StringKey.FilterIngredients)
        OrganizerGroup.Tags -> uiText(StringKey.FilterTags)
        OrganizerGroup.Tools -> uiText(StringKey.FilterTools)
    }

    fun groupOne(group: OrganizerGroup): UiText = when (group) {
        OrganizerGroup.Categories -> uiText(StringKey.FilterCategoryOne)
        OrganizerGroup.Foods -> uiText(StringKey.FilterIngredientOne)
        OrganizerGroup.Tags -> uiText(StringKey.FilterTagOne)
        OrganizerGroup.Tools -> uiText(StringKey.FilterToolOne)
    }

    fun pickerHint(group: OrganizerGroup): UiText? = when (group) {
        OrganizerGroup.Foods -> uiText(StringKey.FilterIngredientsHint)
        OrganizerGroup.Tools -> uiText(StringKey.FilterToolsHint)
        else -> null
    }

    fun sortLabel(key: RecipeSortKey): UiText = when (key) {
        RecipeSortKey.DateAdded -> uiText(StringKey.SortDateAdded)
        RecipeSortKey.Name -> uiText(StringKey.SortName)
        RecipeSortKey.Rating -> uiText(StringKey.SortRating)
        RecipeSortKey.TotalTime -> uiText(StringKey.SortTotalTime)
        RecipeSortKey.LastMade -> uiText(StringKey.SortLastMade)
        RecipeSortKey.LastEdited -> uiText(StringKey.SortLastEdited)
        RecipeSortKey.Random -> uiText(StringKey.SortRandom)
    }

    /** The two directions, default first; empty for "Surprise me". */
    fun sortDirections(key: RecipeSortKey): List<UiText> = when (key) {
        RecipeSortKey.DateAdded -> listOf(uiText(StringKey.SortNewestFirst), uiText(StringKey.SortOldestFirst))
        RecipeSortKey.Name -> listOf(uiText(StringKey.SortAToZ), uiText(StringKey.SortZToA))
        RecipeSortKey.Rating -> listOf(uiText(StringKey.SortHighestFirst), uiText(StringKey.SortLowestFirst))
        RecipeSortKey.TotalTime -> listOf(uiText(StringKey.SortQuickestFirst), uiText(StringKey.SortLongestFirst))
        RecipeSortKey.LastMade -> listOf(uiText(StringKey.SortLongestAgo), uiText(StringKey.SortMostRecent))
        RecipeSortKey.LastEdited -> listOf(uiText(StringKey.SortRecentlyEdited), uiText(StringKey.SortLeastRecent))
        RecipeSortKey.Random -> emptyList()
    }

    /** The Sort chip on the rail. */
    fun sortChip(sort: RecipeSort): UiText = when (sort.key) {
        RecipeSortKey.Random -> uiText(StringKey.SortShuffled)
        RecipeSortKey.LastMade -> if (sort.reversed) uiText(StringKey.SortMadeMostRecently) else uiText(StringKey.SortLongestSinceMade)
        else -> sortDirections(sort.key)[if (sort.reversed) 1 else 0]
    }

    fun shortcut(shortcut: RecipeShortcut): UiText = when (shortcut.key) {
        ShortcutKeys.FAVORITES -> uiText(StringKey.ShortcutFavorites)
        ShortcutKeys.QUICK -> uiText(StringKey.FilterWithin30Minutes)
        ShortcutKeys.NOT_LATELY -> uiText(StringKey.ShortcutNotLately)
        ShortcutKeys.TOP_RATED -> uiText(StringKey.FilterFourStars)
        else -> shortcut.label.orEmpty().asUiText()
    }

    /** Why a shortcut is in the row, under its name in its menu. */
    fun shortcutWhy(shortcut: RecipeShortcut, autoUpdate: Boolean): UiText {
        if (shortcut.pinned) return uiText(StringKey.ShortcutWhyPinned)
        val origin = uiText(if (isStarter(shortcut)) StringKey.ShortcutWhyStarter else StringKey.ShortcutWhyLearned)
        return if (autoUpdate) listOf(origin, uiText(StringKey.ShortcutGoesAway)).joined(" ") else origin
    }

    /** A shortcut's line in the Shortcuts list. */
    fun shortcutKind(shortcut: RecipeShortcut): UiText = when {
        shortcut.pinned -> uiText(StringKey.ShortcutPinned)
        isStarter(shortcut) -> uiText(StringKey.ShortcutStarter)
        else -> uiText(StringKey.ShortcutLearned)
    }

    /** One of the shortcuts the row starts with, rather than one learned from use. */
    fun isStarter(shortcut: RecipeShortcut): Boolean = ShortcutKeys.defaults.any { it.key == shortcut.key }

    /** A rail chip for a group: its title, or the first pick and how many more. */
    fun groupChip(group: OrganizerGroup, filter: OrganizerFilter, names: FilterNames): UiText {
        val picked = filter.ids.map { names.organizer(group, it) }.sorted()
        return when {
            picked.isEmpty() -> groupTitle(group)
            picked.size == 1 -> picked.single().asUiText()
            else -> "${picked.first()} +${picked.size - 1}".asUiText()
        }
    }

    /** One set filter's name, on the chip that removes it. */
    fun atom(atom: FilterAtom, names: FilterNames): UiText = when (atom) {
        FilterAtom.Favorites -> uiText(StringKey.ShortcutFavorites)
        is FilterAtom.Time -> readyIn(atom.readyIn)
        is FilterAtom.Rating -> rating(atom.rating)
        is FilterAtom.Made -> lastMade(atom.lastMade)
        // A name this device doesn't know yet: say which kind of filter it is instead.
        is FilterAtom.Organizer ->
            names.organizer(atom.group, atom.id).ifBlank { null }?.asUiText() ?: groupTitle(atom.group)
        is FilterAtom.MatchAll -> groupTitle(atom.group)
        is FilterAtom.AddedBy -> uiText(StringKey.FilterAddedByPerson, names.member(atom.userId))
    }

    /** A "loosen" suggestion when nothing matches. */
    fun loosen(atom: FilterAtom, names: FilterNames): UiText = when (atom) {
        FilterAtom.Favorites -> uiText(StringKey.FilterRemove, uiText(StringKey.ShortcutFavorites))
        is FilterAtom.Time -> uiText(StringKey.FilterRemove, readyIn(atom.readyIn))
        is FilterAtom.Rating -> uiText(StringKey.FilterRemove, rating(atom.rating))
        is FilterAtom.Made -> uiText(StringKey.FilterRemove, lastMade(atom.lastMade))
        is FilterAtom.Organizer -> uiText(StringKey.FilterRemove, names.organizer(atom.group, atom.id))
        is FilterAtom.MatchAll -> uiText(StringKey.FilterMatchAny, groupOne(atom.group))
        is FilterAtom.AddedBy -> uiText(StringKey.FilterRemoveAddedBy, names.member(atom.userId))
    }

    fun showRecipes(count: Int?): UiText = when (count) {
        null -> uiText(StringKey.FilterShowRecipes)
        0 -> uiText(StringKey.FilterNoRecipesMatch)
        else -> UiText.Plural(PluralKey.ShowRecipeCount, count)
    }

    /** What the list shows after a category or tag was tapped on a recipe, and the cookbook that closed. */
    fun showingOnly(group: OrganizerGroup, name: String, leftCookbook: String?): UiText {
        val showing = uiText(
            if (group == OrganizerGroup.Categories) StringKey.ShowingCategory else StringKey.ShowingTagged,
            name,
        )
        return if (leftCookbook == null) showing
        else listOf(showing, uiText(StringKey.LeftCookbook, leftCookbook)).joined(" ")
    }

    /** One sentence describing [filters], for Save as cookbook and a cookbook's header. */
    fun summary(filters: RecipeFilters, names: FilterNames): UiText {
        fun list(group: OrganizerGroup, lower: Boolean): UiText {
            val filter = filters[group]
            val words = filter.ids.map { names.organizer(group, it) }.filter { it.isNotBlank() }.sorted()
                .map { if (lower) it.lowercase() else it }
            // Names this device doesn't know (a saved cookbook's ingredients): say how many instead.
            if (words.size < filter.ids.size) return UiText.Plural(groupCount(group), filter.ids.size)
            return words.joinedWords(filter.matchAll)
        }
        val favorites = filters.favoritesOnly
        val lead = if (filters.categories.isActive) {
            uiText(
                if (favorites) StringKey.SummaryFavoriteCategoryRecipes else StringKey.SummaryCategoryRecipes,
                list(OrganizerGroup.Categories, lower = favorites),
            )
        } else {
            uiText(if (favorites) StringKey.SummaryFavoriteRecipes else StringKey.SummaryRecipes)
        }
        val parts = mutableListOf<UiText>()
        if (filters.foods.isActive) parts += uiText(StringKey.SummaryWith, list(OrganizerGroup.Foods, true))
        if (filters.tags.isActive) parts += uiText(StringKey.SummaryTagged, list(OrganizerGroup.Tags, false))
        if (filters.tools.isActive) parts += uiText(StringKey.SummaryUsing, list(OrganizerGroup.Tools, true))
        when (filters.readyIn) {
            ReadyIn.Any -> Unit
            ReadyIn.OverAnHour -> parts += uiText(StringKey.SummaryOverAnHour)
            ReadyIn.Within60 -> parts += uiText(StringKey.SummaryWithinAnHour)
            ReadyIn.Within15 -> parts += uiText(StringKey.SummaryWithinMinutes, 15)
            ReadyIn.Within30 -> parts += uiText(StringKey.SummaryWithinMinutes, 30)
        }
        when (filters.minRating) {
            MinRating.Any -> Unit
            MinRating.Five -> parts += uiText(StringKey.SummaryRatedFive)
            MinRating.Four -> parts += uiText(StringKey.SummaryRatedAtLeast, 4)
            MinRating.Three -> parts += uiText(StringKey.SummaryRatedAtLeast, 3)
        }
        when (filters.lastMade) {
            LastMadeFilter.Any -> Unit
            LastMadeFilter.Never -> parts += uiText(StringKey.SummaryNeverMade)
            LastMadeFilter.NotInTheLastMonth -> parts += uiText(StringKey.SummaryNotMadeLately)
        }
        if (filters.addedBy.isNotEmpty()) {
            parts += uiText(
                StringKey.SummaryAddedBy,
                filters.addedBy.map { names.member(it) }.sorted().joinedWords(all = false),
            )
        }
        // The first detail follows the lead without a comma: "Dinner recipes ready in 30 minutes".
        return if (parts.isEmpty()) uiText(StringKey.SummaryPlain, lead)
        else uiText(StringKey.SummaryDetailed, lead, parts.joined(", "))
    }

    /** A card's "last made" line while sorting by it. */
    fun madeAgo(lastMade: Instant?, now: Instant): UiText {
        if (lastMade == null) return uiText(StringKey.FilterNeverMade)
        val days = (now - lastMade).inWholeDays
        return when {
            days <= 0 -> uiText(StringKey.MadeToday)
            days == 1L -> uiText(StringKey.MadeYesterday)
            days < 14 -> UiText.Plural(PluralKey.MadeDaysAgo, days.toInt())
            days < 60 -> UiText.Plural(PluralKey.MadeWeeksAgo, (days / 7.0).roundToInt())
            else -> UiText.Plural(PluralKey.MadeMonthsAgo, (days / 30.0).roundToInt())
        }
    }

    private fun groupCount(group: OrganizerGroup): PluralKey = when (group) {
        OrganizerGroup.Categories -> PluralKey.CategoryCount
        OrganizerGroup.Foods -> PluralKey.IngredientCount
        OrganizerGroup.Tags -> PluralKey.TagCount
        OrganizerGroup.Tools -> PluralKey.ToolCount
    }
}
